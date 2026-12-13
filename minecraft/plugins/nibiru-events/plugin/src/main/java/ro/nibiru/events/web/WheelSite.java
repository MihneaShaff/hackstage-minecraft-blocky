package ro.nibiru.events.web;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import ro.nibiru.events.points.PointsService;
import ro.nibiru.events.util.EventClock;
import ro.nibiru.events.util.Text;

/**
 * The prize wheel website (Roata norocului): serves the static site of the repo's {@code web/} folder from the jar and
 * its JSON API under {@code /api/}. Players sign in with the one-time link of {@code /ne site} (the token travels in the
 * URL fragment and is posted to {@code /api/login}), get an HttpOnly session cookie, and spend points on spins. The prize
 * is drawn here, never in the browser. Every points change runs on the main thread through {@link PointsService}.
 * State in {@code data/wheel/}: {@code state.yml} (spins and stock of the day), {@code wins.jsonl} (append-only).
 * Docs: docs/PRIZE-WHEEL.md.
 */
public final class WheelSite {
    private static final int MAX_BODY = 2048, MAX_LOGIN_FAILS = 10;
    private static final String COOKIE = "nbr_session";
    private static final Map<String, String> TYPES = Map.of("html", "text/html; charset=utf-8", "css", "text/css; charset=utf-8",
            "js", "text/javascript; charset=utf-8", "svg", "image/svg+xml", "png", "image/png", "json", "application/json",
            "ico", "image/x-icon", "webp", "image/webp", "woff2", "font/woff2");

    record Session(UUID player, String name, long expires) {}

    private final Plugin plugin;
    private final PointsService points;
    private final ZoneId zone;
    private final SecureRandom random = new SecureRandom();
    private final Gson gson = new Gson();
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final Map<String, int[]> loginFails = new ConcurrentHashMap<>();
    private final Map<String, Long> lockedUntil = new ConcurrentHashMap<>();
    private final Map<String, byte[]> files = new ConcurrentHashMap<>();
    /** Main thread only: the day's spins per player, prizes given per id, every win per player. */
    private final Map<UUID, Integer> spins = new HashMap<>();
    private final Map<String, Integer> stock = new HashMap<>();
    private final Map<UUID, List<Map<String, Object>>> wins = new HashMap<>();
    private LocalDate day;
    private HttpServer server;
    private Wheel wheel;
    private File dir;
    private Duration sessionLength = Duration.ofHours(12);
    private boolean secure;

    public WheelSite(Plugin plugin, PointsService points, ZoneId zone) {
        this.plugin = plugin;
        this.points = points;
        this.zone = zone;
    }

    /** (Re)starts the site from wheel.yml. Main thread. */
    public void load(File yamlFile, File dataDir) {
        stop();
        dir = dataDir;
        var yaml = YamlConfiguration.loadConfiguration(yamlFile);
        var site = yaml.getConfigurationSection("site");
        if (site == null || !site.getBoolean("enabled", false)) return;
        try {
            wheel = Wheel.load(yaml);
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("wheel.yml: " + ex.getMessage() + " - roata ramane oprita");
            return;
        }
        String url = site.getString("public-url", "");
        if (!url.isBlank()) points.setWebsiteUrl(url);
        secure = url.startsWith("https://");
        sessionLength = Duration.ofHours(Math.max(1, site.getInt("session-hours", 12)));
        loadState();
        try {
            server = HttpServer.create(new InetSocketAddress(site.getString("bind", "0.0.0.0"), site.getInt("port", 7010)), 32);
            server.createContext("/", this::handle);
            server.setExecutor(Executors.newFixedThreadPool(4, r -> {
                Thread t = new Thread(r, "NibiruEvents-wheel-site");
                t.setDaemon(true);
                return t;
            }));
            server.start();
            plugin.getLogger().info("Roata norocului pornita pe portul " + site.getInt("port", 7010) + " (" + url + ")");
        } catch (IOException | RuntimeException ex) {
            plugin.getLogger().log(Level.WARNING, "Roata norocului nu a pornit", ex);
            server = null;
        }
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
        files.clear();
    }

    public boolean running() { return server != null; }

    // ------------------------------------------------------------------ http

    private void handle(HttpExchange ex) throws IOException {
        try (ex) {
            String path = ex.getRequestURI().getPath();
            if (path.startsWith("/api/")) api(ex, path, ex.getRequestMethod());
            else if (ex.getRequestMethod().equals("GET") || ex.getRequestMethod().equals("HEAD")) file(ex, path);
            else send(ex, 405, Map.of("error", "method"));
        } catch (JsonParseException | IllegalStateException | UnsupportedOperationException ex2) {
            send(ex, 400, Map.of("error", "bad_request"));
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "Roata: eroare la " + ex.getRequestURI().getPath(), e);
            send(ex, 500, Map.of("error", "server_error"));
        }
    }

    private void api(HttpExchange ex, String path, String method) throws Exception {
        if (method.equals("POST") && !String.valueOf(ex.getRequestHeaders().getFirst("Content-Type")).startsWith("application/json")) {
            // Forms from other sites cannot send JSON without a preflight; with SameSite=Strict this stops CSRF.
            send(ex, 415, Map.of("error", "json_only"));
            return;
        }
        switch (method + " " + path) {
            case "GET /api/wheel" -> send(ex, 200, wheel.json(points.unit()));
            case "POST /api/login" -> login(ex);
            case "POST /api/logout" -> {
                String token = cookie(ex);
                if (token != null) sessions.remove(token);
                ex.getResponseHeaders().add("Set-Cookie", COOKIE + "=; Path=/; Max-Age=0; HttpOnly; SameSite=Strict");
                ex.sendResponseHeaders(204, -1);
            }
            case "GET /api/me" -> {
                Session s = session(ex);
                if (s == null) { send(ex, 401, Map.of("error", "unauthorized")); return; }
                send(ex, 200, onMain(() -> me(s)));
            }
            case "GET /api/wins" -> {
                Session s = session(ex);
                if (s == null) { send(ex, 401, Map.of("error", "unauthorized")); return; }
                send(ex, 200, Map.of("wins", onMain(() -> {
                    var list = new ArrayList<>(wins.getOrDefault(s.player(), List.of()));
                    java.util.Collections.reverse(list);
                    return list;
                })));
            }
            case "POST /api/spin" -> {
                Session s = session(ex);
                if (s == null) { send(ex, 401, Map.of("error", "unauthorized")); return; }
                Result r = onMain(() -> spin(s));
                send(ex, r.status(), r.body());
            }
            default -> send(ex, 404, Map.of("error", "not_found"));
        }
    }

    private void login(HttpExchange ex) throws Exception {
        String ip = ex.getRemoteAddress().getAddress().getHostAddress();
        Long until = lockedUntil.get(ip);
        if (until != null && until > System.currentTimeMillis()) {
            send(ex, 429, Map.of("error", "too_many_attempts"));
            return;
        }
        JsonObject body = body(ex);
        String token = body.has("token") && body.get("token").isJsonPrimitive() ? body.get("token").getAsString() : "";
        var entry = token.isBlank() || token.length() > 128 ? java.util.Optional.<ro.nibiru.events.points.LinkTokens.Entry>empty()
                : onMain(() -> points.redeemLink(token));
        if (entry.isEmpty()) {
            int[] n = loginFails.computeIfAbsent(ip, k -> new int[1]);
            if (++n[0] >= MAX_LOGIN_FAILS) {
                lockedUntil.put(ip, System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(10));
                loginFails.remove(ip);
            }
            send(ex, 404, Map.of("error", "invalid_or_expired"));
            return;
        }
        loginFails.remove(ip);
        byte[] raw = new byte[32];
        random.nextBytes(raw);
        String id = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        long expires = System.currentTimeMillis() + sessionLength.toMillis();
        sessions.values().removeIf(s -> s.expires() < System.currentTimeMillis());
        Session s = new Session(entry.get().player(), entry.get().name(), expires);
        sessions.put(id, s);
        ex.getResponseHeaders().add("Set-Cookie", COOKIE + "=" + id + "; Path=/; Max-Age=" + sessionLength.toSeconds()
                + "; HttpOnly; SameSite=Strict" + (secure ? "; Secure" : ""));
        send(ex, 200, onMain(() -> me(s)));
    }

    private Session session(HttpExchange ex) {
        String token = cookie(ex);
        Session s = token == null ? null : sessions.get(token);
        if (s == null) return null;
        if (s.expires() < System.currentTimeMillis()) {
            sessions.remove(token);
            return null;
        }
        return s;
    }

    private static String cookie(HttpExchange ex) {
        for (String header : ex.getRequestHeaders().getOrDefault("Cookie", List.of()))
            for (String part : header.split(";")) {
                String p = part.trim();
                if (p.startsWith(COOKIE + "=")) return p.substring(COOKIE.length() + 1);
            }
        return null;
    }

    private void file(HttpExchange ex, String path) throws IOException {
        if (path.equals("/") || path.isEmpty()) path = "/index.html";
        String rel = path.substring(1);
        String ext = rel.contains(".") ? rel.substring(rel.lastIndexOf('.') + 1).toLowerCase() : "";
        if (rel.contains("..") || rel.contains("\\") || rel.contains("//") || !rel.matches("[A-Za-z0-9_./-]+") || !TYPES.containsKey(ext)) {
            send(ex, 404, Map.of("error", "not_found"));
            return;
        }
        byte[] bytes = files.computeIfAbsent(rel, r -> {
            try (InputStream in = plugin.getResource("web/" + r)) {
                return in == null ? new byte[0] : in.readAllBytes();
            } catch (IOException e) {
                return new byte[0];
            }
        });
        if (bytes.length == 0) {
            files.remove(rel);
            send(ex, 404, Map.of("error", "not_found"));
            return;
        }
        var h = ex.getResponseHeaders();
        h.set("Content-Type", TYPES.get(ext));
        // The site is ~45 KB: always revalidate, so a new plugin version reaches every browser at once.
        h.set("Cache-Control", "no-cache");
        h.set("X-Content-Type-Options", "nosniff");
        h.set("Referrer-Policy", "no-referrer");
        h.set("X-Frame-Options", "DENY");
        h.set("Content-Security-Policy", "default-src 'self'; img-src 'self' data:; style-src 'self' 'unsafe-inline'; "
                + "script-src 'self'; connect-src 'self'; frame-ancestors 'none'; base-uri 'none'; form-action 'self'");
        if (ex.getRequestMethod().equals("HEAD")) {
            ex.sendResponseHeaders(200, -1);
            return;
        }
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(bytes);
        }
    }

    // ------------------------------------------------------------------ wheel, main thread

    record Result(int status, Map<String, Object> body) {}

    private void rollDay() {
        LocalDate today = LocalDate.ofInstant(EventClock.now(), zone);
        if (!today.equals(day)) {
            day = today;
            spins.clear();
            stock.clear();
        }
    }

    private Map<String, Object> me(Session s) {
        rollDay();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", points.account(s.player()).map(a -> a.name()).orElse(s.name()));
        m.put("balance", points.balance(s.player()));
        m.put("unit", points.unit());
        m.put("cost", wheel.cost());
        m.put("spinsToday", spins.getOrDefault(s.player(), 0));
        m.put("dailySpins", wheel.dailySpins());
        return m;
    }

    private Result spin(Session s) {
        rollDay();
        UUID id = s.player();
        int done = spins.getOrDefault(id, 0);
        if (done >= wheel.dailySpins()) return new Result(429, Map.of("error", "daily_limit"));
        String order = "WHEEL-" + id.toString().substring(0, 8) + "-" + Long.toString(random.nextLong() & Long.MAX_VALUE, 36);
        var paid = points.spend(id, wheel.cost(), order, "Roata norocului");
        switch (paid.status()) {
            case OK -> { }
            case NOT_ENOUGH, UNKNOWN_PLAYER -> { return new Result(409, Map.of("error", "not_enough", "balance", paid.balance())); }
            default -> { return new Result(503, Map.of("error", "server_busy")); }
        }
        int index = wheel.draw(random.nextDouble(), prize -> stock.getOrDefault(prize, 0));
        Wheel.Segment prize = wheel.segments().get(index);
        stock.merge(prize.id(), 1, Integer::sum);
        spins.put(id, done + 1);
        String name = points.account(id).map(a -> a.name()).orElse(s.name());
        if (prize.points() > 0) points.adjust(id, name, prize.points(), "roata:" + prize.id());
        String code = prize.voucher() ? Wheel.code(random) : null;
        Map<String, Object> win = new LinkedHashMap<>();
        win.put("at", EventClock.now().toString());
        win.put("id", prize.id());
        win.put("title", prize.title());
        win.put("code", code);
        if (!prize.id().equals("retry")) wins.computeIfAbsent(id, k -> new ArrayList<>()).add(win);
        record(id, name, order, win);
        saveState();
        var online = Bukkit.getPlayer(id);
        if (online != null && !prize.id().equals("retry"))
            online.sendMessage(Text.prefixed("<gold>Roata norocului:</gold> <white>" + Text.escape(prize.title()) + "</white>"
                    + (code == null ? "" : " <gray>cod</gray> <yellow>" + code + "</yellow>")));
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("id", prize.id());
        p.put("title", prize.title());
        p.put("description", prize.description());
        p.put("code", code);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("segment", index);
        out.put("prize", p);
        out.put("balance", points.balance(id));
        out.put("spinsToday", done + 1);
        return new Result(200, out);
    }

    private void record(UUID player, String name, String order, Map<String, Object> win) {
        Map<String, Object> line = new LinkedHashMap<>(win);
        line.put("player", player.toString());
        line.put("name", name);
        line.put("order", order);
        String json = gson.toJson(line) + "\n";
        try {
            Files.createDirectories(dir.toPath());
            Files.writeString(new File(dir, "wins.jsonl").toPath(), json, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Roata: nu am putut scrie wins.jsonl", e);
        }
    }

    private void saveState() {
        var yaml = new YamlConfiguration();
        yaml.set("day", day.toString());
        spins.forEach((k, v) -> yaml.set("spins." + k, v));
        stock.forEach((k, v) -> yaml.set("stock." + k, v));
        try {
            Files.createDirectories(dir.toPath());
            yaml.save(new File(dir, "state.yml"));
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Roata: nu am putut salva state.yml", e);
        }
    }

    private void loadState() {
        spins.clear();
        stock.clear();
        wins.clear();
        var yaml = YamlConfiguration.loadConfiguration(new File(dir, "state.yml"));
        day = LocalDate.ofInstant(EventClock.now(), zone);
        if (day.toString().equals(yaml.getString("day"))) {
            var sp = yaml.getConfigurationSection("spins");
            if (sp != null) for (String k : sp.getKeys(false)) spins.put(UUID.fromString(k), sp.getInt(k));
            var st = yaml.getConfigurationSection("stock");
            if (st != null) for (String k : st.getKeys(false)) stock.put(k, st.getInt(k));
        }
        File log = new File(dir, "wins.jsonl");
        if (!log.isFile()) return;
        try {
            for (String line : Files.readAllLines(log.toPath(), StandardCharsets.UTF_8)) {
                if (line.isBlank()) continue;
                JsonObject o = JsonParser.parseString(line).getAsJsonObject();
                if (o.get("id").getAsString().equals("retry")) continue;
                Map<String, Object> win = new LinkedHashMap<>();
                win.put("at", o.get("at").getAsString());
                win.put("id", o.get("id").getAsString());
                win.put("title", o.get("title").getAsString());
                win.put("code", o.has("code") && !o.get("code").isJsonNull() ? o.get("code").getAsString() : null);
                wins.computeIfAbsent(UUID.fromString(o.get("player").getAsString()), k -> new ArrayList<>()).add(win);
            }
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "Roata: wins.jsonl nu se poate citi", e);
        }
    }

    // ------------------------------------------------------------------ helpers

    private <T> T onMain(Callable<T> task) throws Exception {
        return Bukkit.getScheduler().callSyncMethod(plugin, task).get(5, TimeUnit.SECONDS);
    }

    private static JsonObject body(HttpExchange ex) throws IOException {
        try (InputStream in = ex.getRequestBody()) {
            byte[] bytes = in.readNBytes(MAX_BODY + 1);
            if (bytes.length > MAX_BODY) throw new JsonParseException("body too large");
            String text = new String(bytes, StandardCharsets.UTF_8).trim();
            return text.isEmpty() ? new JsonObject() : JsonParser.parseString(text).getAsJsonObject();
        }
    }

    private void send(HttpExchange ex, int status, Object json) throws IOException {
        byte[] bytes = gson.toJson(json).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(bytes);
        }
    }

    /** Only for {@code /ne roata}: is the site up and where. */
    public String status() {
        if (server == null) return "<gray>Roata norocului e oprita (wheel.yml: site.enabled).</gray>";
        return "<gold>Roata norocului</gold> <gray>pornita · " + sessions.size() + " sesiuni · " + points.websiteUrl() + "</gray>";
    }

}
