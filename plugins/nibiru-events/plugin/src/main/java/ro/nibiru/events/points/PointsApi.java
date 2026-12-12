package ro.nibiru.events.points;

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
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.Plugin;

/**
 * Small HTTP API for the website (server to server, never called from a browser). Off by default.
 * <ul>
 *   <li>{@code POST /v1/link/redeem} {@code {"token"}}: the account a personal link belongs to (used up);</li>
 *   <li>{@code GET /v1/players/<uuid>}: balance and lifetime points;</li>
 *   <li>{@code POST /v1/players/<uuid>/spend} {@code {"amount","order","reason"}}: spend points for a reward, once per order;</li>
 *   <li>{@code GET /v1/health}.</li>
 * </ul>
 * Every call except health needs {@code Authorization: Bearer <secret>}. The secret is generated on the first start into
 * {@code data/points/api-secret.txt} and given to the website by hand; it never goes in the repo. Too many bad secrets
 * from one address lock that address out for 10 minutes. Contract: docs/POINTS.md.
 */
public final class PointsApi {

    private static final int MAX_BODY = 4096;
    private static final int MAX_FAILS = 10;

    private final Plugin plugin;
    private final PointsService points;
    private final Gson gson = new Gson();
    private final Map<String, int[]> fails = new ConcurrentHashMap<>();
    private final Map<String, Long> lockedUntil = new ConcurrentHashMap<>();
    private HttpServer server;
    private byte[] secret;

    public PointsApi(Plugin plugin, PointsService points) {
        this.plugin = plugin;
        this.points = points;
    }

    /** (Re)starts the API from the {@code points.api} section of activations.yml. */
    public void load(ConfigurationSection settings, File dataDir) {
        stop();
        if (settings == null || !settings.getBoolean("enabled", false)) {
            return;
        }
        try {
            secret = secret(new File(dataDir, "api-secret.txt"));
            String bind = settings.getString("bind", "0.0.0.0");
            int port = settings.getInt("port", 8765);
            server = HttpServer.create(new InetSocketAddress(bind, port), 16);
            server.createContext("/v1/", this::handle);
            server.setExecutor(Executors.newFixedThreadPool(2, r -> {
                Thread thread = new Thread(r, "NibiruEvents-points-api");
                thread.setDaemon(true);
                return thread;
            }));
            server.start();
            plugin.getLogger().info("API puncte pornit pe " + bind + ":" + port + " (secret in data/points/api-secret.txt).");
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "API puncte nu a pornit", e);
            server = null;
        }
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
    }

    public boolean running() {
        return server != null;
    }

    private void handle(HttpExchange ex) throws IOException {
        try (ex) {
            String path = ex.getRequestURI().getPath();
            String method = ex.getRequestMethod();
            if (path.equals("/v1/health")) {
                send(ex, 200, Map.of("ok", true));
                return;
            }
            String ip = ex.getRemoteAddress().getAddress().getHostAddress();
            Long until = lockedUntil.get(ip);
            if (until != null && until > System.currentTimeMillis()) {
                send(ex, 429, Map.of("error", "too_many_attempts"));
                return;
            }
            if (!authorized(ex.getRequestHeaders().getFirst("Authorization"))) {
                fail(ip);
                send(ex, 401, Map.of("error", "unauthorized"));
                return;
            }
            fails.remove(ip);

            if (method.equals("POST") && path.equals("/v1/link/redeem")) {
                JsonObject body = body(ex);
                String token = string(body, "token");
                var entry = onMain(() -> points.redeemLink(token));
                if (entry.isEmpty()) {
                    send(ex, 404, Map.of("error", "invalid_or_expired"));
                    return;
                }
                send(ex, 200, accountJson(entry.get().player(), entry.get().name()));
                return;
            }
            String[] parts = path.split("/");
            // ["", "v1", "players", "<uuid>", ("spend")]
            if (parts.length >= 4 && parts[2].equals("players")) {
                UUID player;
                try {
                    player = UUID.fromString(parts[3]);
                } catch (IllegalArgumentException e) {
                    send(ex, 400, Map.of("error", "bad_uuid"));
                    return;
                }
                if (parts.length == 4 && method.equals("GET")) {
                    var account = onMain(() -> points.account(player));
                    if (account.isEmpty()) {
                        send(ex, 404, Map.of("error", "unknown_player"));
                    } else {
                        send(ex, 200, accountJson(player, account.get().name()));
                    }
                    return;
                }
                if (parts.length == 5 && parts[4].equals("spend") && method.equals("POST")) {
                    JsonObject body = body(ex);
                    int amount = body.has("amount") ? body.get("amount").getAsInt() : 0;
                    String order = string(body, "order");
                    String reason = string(body, "reason");
                    PointsService.Spend result = onMain(() -> points.spend(player, amount, order, reason));
                    int status = switch (result.status()) {
                        case OK, ALREADY_DONE -> 200;
                        case NOT_ENOUGH -> 409;
                        case UNKNOWN_PLAYER -> 404;
                        case BAD_REQUEST -> 400;
                    };
                    send(ex, status, Map.of("status", result.status().name().toLowerCase(), "balance", result.balance()));
                    return;
                }
            }
            send(ex, 404, Map.of("error", "not_found"));
        } catch (JsonParseException | IllegalStateException | NumberFormatException | UnsupportedOperationException e) {
            send(ex, 400, Map.of("error", "bad_request"));
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "API puncte: eroare la " + ex.getRequestURI().getPath(), e);
            send(ex, 500, Map.of("error", "server_error"));
        }
    }

    private Map<String, Object> accountJson(UUID player, String name) throws Exception {
        var account = onMain(() -> points.account(player));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("player", player.toString());
        out.put("name", account.map(PointsLedger.Account::name).orElse(name));
        out.put("balance", account.map(PointsLedger.Account::balance).orElse(0));
        out.put("lifetime", account.map(PointsLedger.Account::lifetime).orElse(0));
        out.put("unit", points.unit());
        return out;
    }

    private boolean authorized(String header) {
        if (header == null || !header.startsWith("Bearer ") || secret == null) {
            return false;
        }
        byte[] given = header.substring(7).trim().getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(given, secret);
    }

    private void fail(String ip) {
        long now = System.currentTimeMillis();
        int[] count = fails.computeIfAbsent(ip, k -> new int[1]);
        if (++count[0] >= MAX_FAILS) {
            lockedUntil.put(ip, now + TimeUnit.MINUTES.toMillis(10));
            fails.remove(ip);
            plugin.getLogger().warning("API puncte: prea multe incercari gresite de la " + ip + ", blocat 10 minute.");
        }
    }

    private <T> T onMain(Callable<T> task) throws Exception {
        return Bukkit.getScheduler().callSyncMethod(plugin, task).get(5, TimeUnit.SECONDS);
    }

    private static JsonObject body(HttpExchange ex) throws IOException {
        try (InputStream in = ex.getRequestBody()) {
            byte[] bytes = in.readNBytes(MAX_BODY + 1);
            if (bytes.length > MAX_BODY) {
                throw new JsonParseException("body too large");
            }
            return JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static String string(JsonObject body, String key) {
        return body.has(key) && !body.get(key).isJsonNull() ? body.get(key).getAsString() : null;
    }

    private void send(HttpExchange ex, int status, Map<String, Object> json) throws IOException {
        byte[] bytes = gson.toJson(json).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(bytes);
        }
    }

    /** Reads the shared secret, creating a random one the first time. */
    private static byte[] secret(File file) throws IOException {
        if (!file.isFile()) {
            Files.createDirectories(file.getParentFile().toPath());
            byte[] raw = new byte[32];
            new SecureRandom().nextBytes(raw);
            Files.writeString(file.toPath(), Base64.getUrlEncoder().withoutPadding().encodeToString(raw) + "\n",
                    StandardCharsets.UTF_8);
        }
        String value = Files.readString(file.toPath(), StandardCharsets.UTF_8).trim();
        if (value.length() < 32) {
            throw new IOException("api-secret.txt e prea scurt (minim 32 de caractere)");
        }
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
