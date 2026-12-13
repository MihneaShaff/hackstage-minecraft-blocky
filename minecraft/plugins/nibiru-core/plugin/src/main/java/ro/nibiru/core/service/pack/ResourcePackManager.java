package ro.nibiru.core.service.pack;

import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.Plugin;
import ro.nibiru.core.api.Ids;
import ro.nibiru.core.api.pack.PackContribution;
import ro.nibiru.core.api.pack.ResourcePackMode;
import ro.nibiru.core.api.pack.ResourcePackService;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** {@link ResourcePackService} driven by the {@code resource-pack} config section. */
public final class ResourcePackManager implements ResourcePackService, Listener {

    private final Plugin plugin;
    private final Path root;
    private final Map<String, PackContribution> contributions = new LinkedHashMap<>();
    private ResourcePackMode mode = ResourcePackMode.CORE;
    private String url = "";
    private String sha1 = "";
    private boolean required;
    private String prompt = "";
    private List<String> include = List.of();
    private boolean warnedIncomplete;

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
        UUID id = UUID.nameUUIDFromBytes(("nibiru-pack:" + sha1).getBytes(StandardCharsets.UTF_8));
        ResourcePackRequest.Builder request = ResourcePackRequest.resourcePackRequest()
                .packs(ResourcePackInfo.resourcePackInfo(id, URI.create(url), sha1))
                .required(required)
                .replace(true);
        if (!prompt.isBlank()) request.prompt(MiniMessage.miniMessage().deserialize(prompt));
        player.sendResourcePacks(request.build());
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

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        send(event.getPlayer());
    }
}
