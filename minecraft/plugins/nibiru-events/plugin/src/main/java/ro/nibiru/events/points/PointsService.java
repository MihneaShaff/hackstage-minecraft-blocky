package ro.nibiru.events.points;

import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import ro.nibiru.events.api.analytics.AnalyticsService;
import ro.nibiru.events.util.EventClock;
import ro.nibiru.events.util.Text;

/**
 * NIBIRU points: earned at brand activations (and anything else that calls {@link #award}), kept per player with a
 * daily cap, every change written to an append-only ledger. A website turns them into ticket discounts: {@link #link}
 * gives the player a personal one-time link, {@link PointsApi} lets the website read and spend points. docs/POINTS.md.
 */
public final class PointsService {

    private final Logger logger;
    private final AnalyticsService analytics;
    private final ZoneId timezone;
    private final PointsLedger ledger = new PointsLedger(300);
    private final LinkTokens links = new LinkTokens();
    private final Map<String, String> orders = new HashMap<>();
    private final List<Consumer<UUID>> listeners = new CopyOnWriteArrayList<>();
    private final ExecutorService writer = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "NibiruEvents-points");
        thread.setDaemon(true);
        return thread;
    });

    private File dir;
    private String unit = "puncte";
    private String websiteUrl = "https://nibiru.example/cont";
    private boolean dirty;

    public PointsService(Logger logger, AnalyticsService analytics, ZoneId timezone) {
        this.logger = logger;
        this.analytics = analytics;
        this.timezone = timezone;
    }

    // ------------------------------------------------------------------ load / save

    public void load(ConfigurationSection settings, File dataDir) {
        save(); // a reload must not lose what was earned since the last autosave
        this.dir = dataDir;
        if (settings != null) {
            ledger.setDailyCap(settings.getInt("daily-cap", 300));
            unit = settings.getString("unit", "puncte");
            links.setTtl(Duration.ofMinutes(Math.max(1, settings.getInt("link-minutes", settings.getInt("link-code-minutes", 10)))));
            links.setCooldown(Duration.ofSeconds(Math.max(0, settings.getInt("link-cooldown-seconds", 30))));
            websiteUrl = settings.getString("website-url", websiteUrl);
        }
        ledger.clear();
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(new File(dir, "balances.yml"));
        ConfigurationSection root = yaml.getConfigurationSection("players");
        if (root != null) {
            for (String key : root.getKeys(false)) {
                ConfigurationSection p = root.getConfigurationSection(key);
                if (p == null) {
                    continue;
                }
                try {
                    String day = p.getString("day");
                    ledger.restore(UUID.fromString(key), p.getString("name", ""), p.getInt("balance"), p.getInt("lifetime"),
                            day == null ? null : LocalDate.parse(day), p.getInt("today"));
                } catch (RuntimeException e) {
                    logger.warning("Puncte: intrarea '" + key + "' din balances.yml e invalida, o sar.");
                }
            }
        }
        dirty = false;
        loadLinks();
    }

    public void save() {
        if (dir == null || !dirty) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        ledger.accounts().forEach((id, account) -> {
            String base = "players." + id;
            yaml.set(base + ".name", account.name());
            yaml.set(base + ".balance", account.balance());
            yaml.set(base + ".lifetime", account.lifetime());
            yaml.set(base + ".day", account.day() == null ? null : account.day().toString());
            yaml.set(base + ".today", account.today());
        });
        try {
            Files.createDirectories(dir.toPath());
            yaml.save(new File(dir, "balances.yml"));
            dirty = false;
        } catch (IOException e) {
            logger.log(Level.WARNING, "Nu am putut salva punctele", e);
        }
    }

    public void shutdown() {
        save();
        writer.shutdown();
    }

    // ------------------------------------------------------------------ points

    /**
     * Gives earned points (limited by the daily cap) and tells the player. {@code source} is a stable id (for example
     * the activation id), {@code reason} the text shown to the player. Returns the points actually given.
     */
    public int award(Player player, int amount, String source, String reason) {
        LocalDate today = today();
        int given = ledger.earn(player.getUniqueId(), player.getName(), amount, today);
        if (given > 0) {
            dirty = true;
            record(player.getUniqueId(), player.getName(), given, source, reason);
            changed(player.getUniqueId());
            player.sendMessage(Text.prefixed("<gold>+" + given + " " + unit + "</gold> <gray>" + Text.escape(reason)
                    + " · total <white>" + ledger.balance(player.getUniqueId()) + "</white></gray>"));
        } else if (amount > 0) {
            player.sendMessage(Text.prefixed("<gray>Ai atins limita de azi (" + ledger.dailyCap() + " " + unit
                    + "). Maine poti strange din nou.</gray>"));
        }
        analytics.track("puncte.castig", player.getUniqueId(), Map.of("sursa", source, "cerut", amount, "primit", given));
        return given;
    }

    /** Admin change (positive or negative), outside the daily cap. Returns the real change. */
    public int adjust(UUID player, String name, int delta, String source) {
        int change = ledger.adjust(player, name, delta, today());
        if (change != 0) {
            dirty = true;
            record(player, name, change, source, "ajustare");
            changed(player);
        }
        return change;
    }

    public int balance(UUID player) {
        return ledger.balance(player);
    }

    public int earnedToday(UUID player) {
        return ledger.earnedToday(player, today());
    }

    public int dailyCap() {
        return ledger.dailyCap();
    }

    public String unit() {
        return unit;
    }

    /** The best balances, highest first. */
    public List<Map.Entry<String, Integer>> top(int limit) {
        List<Map.Entry<String, Integer>> all = new ArrayList<>();
        ledger.accounts().values().forEach(a -> all.add(Map.entry(a.name(), a.balance())));
        all.sort(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder()));
        return all.subList(0, Math.min(limit, all.size()));
    }

    /** Writes every balance to a CSV in the points folder, for the website or a report. Returns the file. */
    public File exportCsv() throws IOException {
        Files.createDirectories(dir.toPath());
        String stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm").format(EventClock.now().atZone(timezone));
        File file = new File(dir, "export-" + stamp + ".csv");
        StringBuilder csv = new StringBuilder("uuid,name,balance,lifetime\n");
        ledger.accounts().forEach((id, a) -> csv.append(id).append(',').append(a.name()).append(',')
                .append(a.balance()).append(',').append(a.lifetime()).append('\n'));
        Files.writeString(file.toPath(), csv, StandardCharsets.UTF_8);
        return file;
    }

    // ------------------------------------------------------------------ website links

    /** A personal website link (url), or how long to wait before asking again. */
    public record Link(String url, Duration retryIn) {
    }

    /**
     * A new personal link for the player: website url + one-time token in the fragment ({@code #t=...}, so it never
     * reaches web server logs or Referer headers). Only the newest link of a player works. The raw token is never
     * stored or logged; link-tokens.yml keeps only its hash.
     */
    public Link link(Player player) {
        Instant now = EventClock.now();
        Duration wait = links.waitFor(player.getUniqueId(), now);
        if (!wait.isZero()) {
            return new Link(null, wait);
        }
        String token = links.issue(player.getUniqueId(), player.getName(), now);
        saveLinks();
        analytics.track("puncte.link_site", player.getUniqueId(), Map.of());
        return new Link(websiteUrl + "#t=" + token, Duration.ZERO);
    }

    public Duration linkLifetime() {
        return links.ttl();
    }

    /** The website redeems a link: the account it belongs to (the token is used up). Main thread only. */
    public Optional<LinkTokens.Entry> redeemLink(String token) {
        Optional<LinkTokens.Entry> entry = links.redeem(token, EventClock.now());
        saveLinks();
        entry.ifPresent(e -> analytics.track("puncte.cont_legat", e.player(), Map.of()));
        return entry;
    }

    /** The player's account, if they ever had points. */
    public Optional<PointsLedger.Account> account(UUID player) {
        return Optional.ofNullable(ledger.accounts().get(player));
    }

    public enum SpendStatus { OK, ALREADY_DONE, NOT_ENOUGH, UNKNOWN_PLAYER, BAD_REQUEST }

    public record Spend(SpendStatus status, int balance) {
    }

    /**
     * The website spends points for a reward (a discount code, a ticket). {@code order} is the website's unique order
     * id: repeating the same order never spends twice. Main thread only.
     */
    public Spend spend(UUID player, int amount, String order, String reason) {
        if (amount <= 0 || order == null || order.isBlank() || order.length() > 64) {
            return new Spend(SpendStatus.BAD_REQUEST, balance(player));
        }
        PointsLedger.Account account = ledger.accounts().get(player);
        if (account == null) {
            return new Spend(SpendStatus.UNKNOWN_PLAYER, 0);
        }
        if (orders.containsKey(order)) {
            return new Spend(SpendStatus.ALREADY_DONE, account.balance());
        }
        if (account.balance() < amount) {
            return new Spend(SpendStatus.NOT_ENOUGH, account.balance());
        }
        ledger.adjust(player, account.name(), -amount, today());
        dirty = true;
        orders.put(order, player + ":" + amount);
        saveOrders();
        record(player, account.name(), -amount, "site:" + order, reason == null ? "recompensa" : reason);
        analytics.track("puncte.cheltuit", player, Map.of("puncte", amount));
        changed(player);
        return new Spend(SpendStatus.OK, ledger.balance(player));
    }

    /** Called with the player's id whenever their balance changes (the HUD listens). */
    public void onChange(Consumer<UUID> listener) {
        listeners.add(listener);
    }

    private void changed(UUID player) {
        listeners.forEach(l -> l.accept(player));
    }

    private void loadLinks() {
        links.clear();
        orders.clear();
        if (dir == null) {
            return;
        }
        ConfigurationSection root = YamlConfiguration.loadConfiguration(new File(dir, "link-tokens.yml")).getConfigurationSection("links");
        if (root != null) {
            for (String hash : root.getKeys(false)) {
                try {
                    ConfigurationSection l = root.getConfigurationSection(hash);
                    links.restore(hash, new LinkTokens.Entry(UUID.fromString(l.getString("player")), l.getString("name", ""),
                            Instant.parse(l.getString("issued")), Instant.parse(l.getString("expires"))));
                } catch (RuntimeException e) {
                    logger.warning("Puncte: linkul '" + hash + "' din link-tokens.yml e invalid, il sar.");
                }
            }
        }
        links.purge(EventClock.now());
        ConfigurationSection done = YamlConfiguration.loadConfiguration(new File(dir, "orders.yml")).getConfigurationSection("orders");
        if (done != null) {
            done.getKeys(false).forEach(k -> orders.put(k, done.getString(k, "")));
        }
    }

    private void saveLinks() {
        if (dir == null) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.options().setHeader(List.of("Linkuri personale catre site (docs/POINTS.md): doar hash-ul tokenului, nu tokenul.",
                "Fiecare merge o singura data si expira singur."));
        links.entries().forEach((hash, e) -> {
            yaml.set("links." + hash + ".player", e.player().toString());
            yaml.set("links." + hash + ".name", e.name());
            yaml.set("links." + hash + ".issued", e.issued().toString());
            yaml.set("links." + hash + ".expires", e.expires().toString());
        });
        saveYaml(yaml, "link-tokens.yml");
    }

    private void saveOrders() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.options().setHeader(List.of("Comenzi de pe site deja platite cu puncte (order -> jucator:puncte). Nu stergeti."));
        orders.forEach((k, v) -> yaml.set("orders." + k, v));
        saveYaml(yaml, "orders.yml");
    }

    private void saveYaml(YamlConfiguration yaml, String file) {
        if (dir == null) {
            return;
        }
        try {
            Files.createDirectories(dir.toPath());
            yaml.save(new File(dir, file));
        } catch (IOException e) {
            logger.log(Level.WARNING, "Nu am putut salva " + file, e);
        }
    }

    /** Points /ne site links somewhere else (the prize wheel site sets its own address). */
    public void setWebsiteUrl(String url) {
        websiteUrl = url;
    }

    /** The website address players get links to. */
    public String websiteUrl() {
        return websiteUrl;
    }

    // ------------------------------------------------------------------ ledger

    private void record(UUID player, String name, int delta, String source, String reason) {
        if (dir == null) {
            return;
        }
        Map<String, Object> line = new LinkedHashMap<>();
        line.put("ts", EventClock.now().toString());
        line.put("player", player.toString());
        line.put("name", name);
        line.put("delta", delta);
        line.put("balance", ledger.balance(player));
        line.put("source", source);
        line.put("reason", reason);
        String json = toJson(line);
        File file = new File(dir, "ledger.jsonl");
        writer.execute(() -> {
            try {
                Files.createDirectories(dir.toPath());
                try (BufferedWriter out = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
                    out.write(json);
                    out.write('\n');
                }
            } catch (IOException e) {
                logger.log(Level.WARNING, "Nu am putut scrie in ledger.jsonl", e);
            }
        });
    }

    private LocalDate today() {
        return EventClock.now().atZone(timezone).toLocalDate();
    }

    static String toJson(Map<String, Object> map) {
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, Object> e : map.entrySet()) {
            if (!first) {
                sb.append(',');
            }
            first = false;
            sb.append('"').append(escape(e.getKey())).append("\":");
            Object v = e.getValue();
            if (v instanceof Number || v instanceof Boolean) {
                sb.append(v);
            } else {
                sb.append('"').append(escape(String.valueOf(v))).append('"');
            }
        }
        return sb.append('}').toString();
    }

    private static String escape(String s) {
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }
}
