package ro.nibiru.events.points;

import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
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
 * daily cap, every change written to an append-only ledger. Later a website turns them into ticket discounts;
 * {@link #linkCode} gives the player a one-time code to connect their account there. Format: docs/POINTS.md.
 */
public final class PointsService {

    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final Logger logger;
    private final AnalyticsService analytics;
    private final ZoneId timezone;
    private final PointsLedger ledger = new PointsLedger(300);
    private final Map<String, LinkCode> codes = new HashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final ExecutorService writer = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "NibiruEvents-points");
        thread.setDaemon(true);
        return thread;
    });

    private File dir;
    private String unit = "puncte";
    private Duration codeLifetime = Duration.ofMinutes(10);
    private boolean dirty;

    /** A one-time code that links a Minecraft account to a website account. */
    public record LinkCode(String code, UUID player, String name, Instant expires) {
    }

    public PointsService(Logger logger, AnalyticsService analytics, ZoneId timezone) {
        this.logger = logger;
        this.analytics = analytics;
        this.timezone = timezone;
    }

    // ------------------------------------------------------------------ load / save

    public void load(ConfigurationSection settings, File dataDir) {
        this.dir = dataDir;
        if (settings != null) {
            ledger.setDailyCap(settings.getInt("daily-cap", 300));
            unit = settings.getString("unit", "puncte");
            codeLifetime = Duration.ofMinutes(Math.max(1, settings.getInt("link-code-minutes", 10)));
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
            player.sendMessage(Text.prefixed("<gold>+" + given + " " + unit + "</gold> <gray>" + Text.escape(reason)
                    + " · total <white>" + ledger.balance(player.getUniqueId()) + "</white></gray>"));
        } else if (amount > 0) {
            player.sendMessage(Text.prefixed("<gray>Ai atins limita de azi (" + ledger.dailyCap() + " " + unit
                    + "). Mâine poți strânge din nou.</gray>"));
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

    // ------------------------------------------------------------------ website link codes

    /** A fresh one-time code (8 characters) for the player to type on the website. Saved to link-codes.yml. */
    public LinkCode linkCode(Player player) {
        purgeExpired();
        codes.values().removeIf(c -> c.player().equals(player.getUniqueId()));
        String code;
        do {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 8; i++) {
                sb.append(CODE_ALPHABET.charAt(random.nextInt(CODE_ALPHABET.length())));
            }
            code = sb.toString();
        } while (codes.containsKey(code));
        LinkCode link = new LinkCode(code, player.getUniqueId(), player.getName(), EventClock.now().plus(codeLifetime));
        codes.put(code, link);
        saveCodes();
        analytics.track("puncte.cod_cont", player.getUniqueId(), Map.of());
        return link;
    }

    public Duration codeLifetime() {
        return codeLifetime;
    }

    private void purgeExpired() {
        Instant now = EventClock.now();
        for (Iterator<LinkCode> it = codes.values().iterator(); it.hasNext(); ) {
            if (it.next().expires().isBefore(now)) {
                it.remove();
            }
        }
    }

    private void saveCodes() {
        if (dir == null) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.options().setHeader(List.of("Coduri de legare cu website-ul (docs/POINTS.md). Expira singure."));
        codes.values().forEach(c -> {
            yaml.set("codes." + c.code() + ".player", c.player().toString());
            yaml.set("codes." + c.code() + ".name", c.name());
            yaml.set("codes." + c.code() + ".expires", c.expires().toString());
        });
        try {
            Files.createDirectories(dir.toPath());
            yaml.save(new File(dir, "link-codes.yml"));
        } catch (IOException e) {
            logger.log(Level.WARNING, "Nu am putut salva codurile de legare", e);
        }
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
