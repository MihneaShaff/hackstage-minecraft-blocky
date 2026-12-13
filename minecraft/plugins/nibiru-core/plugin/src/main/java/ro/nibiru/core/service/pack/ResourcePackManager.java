package ro.nibiru.core.service.pack;

import net.kyori.adventure.resource.ResourcePackCallback;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import ro.nibiru.core.api.Ids;
import ro.nibiru.core.api.pack.PackContribution;
import ro.nibiru.core.api.pack.ResourcePackMode;
import ro.nibiru.core.api.pack.ResourcePackService;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * {@link ResourcePackService} driven by the {@code resource-pack} config section.
 *
 * <p>The pack goes out while the client logs in ({@link LoginPackSender}, {@code at-login: true}); {@link #onJoin}
 * only sends it in the world when that did not happen, and replays the login answers as
 * {@link PlayerResourcePackStatusEvent}s so listeners learn who has the pack exactly as before. docs/RESOURCE-PACK.md.
 */
public final class ResourcePackManager implements ResourcePackService, Listener {

    /** The pack as it is sent: same id for the same sha1, so a client that already has it doesn't download it again. */
    record Offer(UUID id, String url, String sha1, boolean required, Component prompt) {

        ResourcePackRequest request(ResourcePackCallback callback) {
            ResourcePackRequest.Builder request = ResourcePackRequest.resourcePackRequest()
                    .packs(ResourcePackInfo.resourcePackInfo(id, URI.create(url), sha1))
                    .required(required)
                    .replace(true);
            if (prompt != null) request.prompt(prompt);
            if (callback != null) request.callback(callback);
            return request.build();
        }
    }

    private final Plugin plugin;
    private final Path root;
    private final Map<String, PackContribution> contributions = new LinkedHashMap<>();
    // Read from the login threads too: volatile.
    private volatile ResourcePackMode mode = ResourcePackMode.CORE;
    private volatile String url = "";
    private volatile String sha1 = "";
    private volatile boolean required;
    private volatile String prompt = "";
    private volatile boolean atLogin = true;
    private volatile Duration loginTimeout = Duration.ofSeconds(120);
    private List<String> include = List.of();
    private boolean warnedIncomplete;
    private LoginPackSender login;

    public ResourcePackManager(Plugin plugin) {
        this.plugin = plugin;
        this.root = plugin.getDataFolder().toPath().resolve("resourcepack");
    }

    /** Base pack folder: a copy of the repo's {@code resourcepack/}. */
    public Path baseFolder() {
        return root.resolve("base");
    }

    public Path buildZip() {
        return root.resolve("build").resolve("nibiru-pack.zip");
    }

    public void loadConfig() {
        ConfigurationSection c = plugin.getConfig().getConfigurationSection("resource-pack");
        String m = c == null ? "core" : c.getString("mode", "core");
        mode = parseMode(m).orElseGet(() -> {
            plugin.getLogger().warning("resource-pack.mode must be core, external or off (got '" + m + "'); using off");
            return ResourcePackMode.OFF;
        });
        url = c == null ? "" : c.getString("url", "").trim();
        sha1 = c == null ? "" : c.getString("sha1", "").trim().toLowerCase(Locale.ROOT);
        required = c != null && c.getBoolean("required", false);
        prompt = c == null ? "" : c.getString("prompt", "");
        atLogin = c == null || c.getBoolean("at-login", true);
        loginTimeout = Duration.ofSeconds(Math.max(5, c == null ? 120 : c.getLong("login-timeout-seconds", 120)));
        include = c == null ? List.of() : List.copyOf(c.getStringList("include"));
        warnedIncomplete = false;
        if (!sha1.isEmpty() && !PackBuilder.isSha1(sha1)) {
            plugin.getLogger().warning("resource-pack.sha1 is not a 40-char hex SHA-1; the pack will not be sent");
        }
    }

    public static Optional<ResourcePackMode> parseMode(String s) {
        if (s == null) return Optional.empty();
        return switch (s.trim().toLowerCase(Locale.ROOT)) {
            case "core" -> Optional.of(ResourcePackMode.CORE);
            case "external" -> Optional.of(ResourcePackMode.EXTERNAL);
            case "off", "false", "none" -> Optional.of(ResourcePackMode.OFF);
            default -> Optional.empty();
        };
    }

    /** Creates the base folder with a minimal pack.mcmeta if it does not exist yet. */
    public void ensureBase() {
        Path meta = baseFolder().resolve("pack.mcmeta");
        if (Files.exists(meta)) return;
        try (var in = plugin.getResource("resourcepack-default/pack.mcmeta")) {
            Files.createDirectories(baseFolder());
            if (in != null) Files.copy(in, meta);
            else Files.writeString(meta, "{\"pack\":{\"description\":\"NEBUNIRU\",\"min_format\":69,\"max_format\":999}}\n", StandardCharsets.UTF_8);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not create " + meta + ": " + e.getMessage());
        }
    }

    /** Registers the join listener and, when the server can, the login (configuration phase) sender. */
    public void register(PluginManager pm) {
        pm.registerEvents(this, plugin);
        try {
            Class.forName("io.papermc.paper.event.connection.configuration.AsyncPlayerConnectionConfigureEvent");
        } catch (ClassNotFoundException e) {
            plugin.getLogger().info("This server cannot send the resource pack during login: it is sent on join");
            return;
        }
        login = new LoginPackSender(this, plugin.getLogger());
        pm.registerEvents(login, plugin);
    }

    /** True when the pack goes out during login on this server ({@code at-login} on and the API present). */
    public boolean sendsAtLogin() {
        return atLogin && login != null;
    }

    Duration loginTimeout() {
        return loginTimeout;
    }

    /** What to send during login, or empty when nothing is (mode not core, url/sha1 missing, {@code at-login: false}). */
    Optional<Offer> loginOffer() {
        return atLogin ? offer() : Optional.empty();
    }

    /** The configured pack, if the mode is core and url and sha1 are set. */
    Optional<Offer> offer() {
        String u = url, s = sha1, p = prompt;
        if (mode != ResourcePackMode.CORE || u.isEmpty() || !PackBuilder.isSha1(s)) return Optional.empty();
        return Optional.of(new Offer(UUID.nameUUIDFromBytes(("nibiru-pack:" + s).getBytes(StandardCharsets.UTF_8)), u, s,
                required, p.isBlank() ? null : MiniMessage.miniMessage().deserialize(p)));
    }

    @Override
    public ResourcePackMode mode() {
        return mode;
    }

    @Override
    public synchronized void contribute(String moduleId, Path folder) {
        Ids.require(moduleId, "module");
        if (folder == null || !Files.isDirectory(folder)) {
            throw new IllegalArgumentException("Pack folder of " + moduleId + " does not exist: " + folder);
        }
        contributions.put(moduleId, new PackContribution(moduleId, folder));
    }

    @Override
    public synchronized boolean withdraw(String moduleId) {
        return contributions.remove(moduleId) != null;
    }

    @Override
    public synchronized List<PackContribution> contributions() {
        return List.copyOf(contributions.values());
    }

    @Override
    public Optional<String> url() {
        return url.isEmpty() ? Optional.empty() : Optional.of(url);
    }

    @Override
    public Optional<String> sha1() {
        return PackBuilder.isSha1(sha1) ? Optional.of(sha1) : Optional.empty();
    }

    @Override
    public boolean send(Player player) {
        if (mode != ResourcePackMode.CORE) return false;
        if (url().isEmpty() || sha1().isEmpty()) {
            if (!warnedIncomplete) {
                warnedIncomplete = true;
                plugin.getLogger().info("resource-pack.mode is core but url/sha1 are not set: no pack sent "
                        + "(build with /nebuniru pack build, upload, then set url + sha1)");
            }
            return false;
        }
        Optional<Offer> offer = offer();
        if (offer.isEmpty()) return false;
        player.sendResourcePacks(offer.get().request(null));
        return true;
    }

    @Override
    public BuildResult build() throws IOException {
        ensureBase();
        List<PackBuilder.Source> sources = new ArrayList<>();
        sources.add(new PackBuilder.Source("base", baseFolder()));
        for (PackContribution c : contributions()) sources.add(new PackBuilder.Source(c.moduleId(), c.folder()));
        Path data = plugin.getDataFolder().toPath();
        for (String s : include) sources.add(new PackBuilder.Source(s, data.resolve(s).normalize()));
        return PackBuilder.build(sources, buildZip());
    }

    /**
     * Sent during login: replays the client's answers as Bukkit events (next tick, after every join handler, which is
     * when they used to arrive) and sends nothing more. Not sent during login (no API, an error, at-login off), or the
     * pack changed in between with {@code /nebuniru reload}: sends it now, in the world.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        LoginRecord record = login == null ? null : login.take(player.getUniqueId());
        if (record != null) {
            List<PlayerResourcePackStatusEvent.Status> answers = record.statuses();
            if (!answers.isEmpty()) {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    for (PlayerResourcePackStatusEvent.Status s : answers) {
                        if (!player.isOnline()) return;
                        Bukkit.getPluginManager().callEvent(new PlayerResourcePackStatusEvent(player, record.packId(), s));
                    }
                });
            }
            // Same pack: done, even if the client is still downloading (its answer then arrives as a normal event).
            if (offer().map(o -> o.id().equals(record.packId())).orElse(true)) return;
        }
        send(player);
    }

    /** Players whose login answers are not collected yet (for /nebuniru pack). */
    public int loginPending() {
        return login == null ? 0 : login.pending();
    }
}
