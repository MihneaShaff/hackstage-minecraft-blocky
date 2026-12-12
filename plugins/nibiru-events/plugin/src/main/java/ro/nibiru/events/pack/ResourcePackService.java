package ro.nibiru.events.pack;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import ro.nibiru.events.api.analytics.AnalyticsService;
import ro.nibiru.events.util.Text;

/**
 * Trimite resource pack-ul Nibiru (flacari, fum, logo-uri, sunete) fiecarui jucator la intrare.
 * Pack-ul se construieste cu {@code ./gradlew packZip} si se urca pe un host public (CDN, GitHub Releases...).
 */
public final class ResourcePackService implements Listener {

    private final AnalyticsService analytics;
    private ResourcePackRequest request;
    /** Set when NibiruCore owns the server pack (its mode is core or external): then we never send ours. */
    private volatile String ownedBy;

    public void setOwnedBy(String owner) {
        this.ownedBy = owner;
    }

    public String ownedBy() {
        return ownedBy;
    }

    public ResourcePackService(AnalyticsService analytics) {
        this.analytics = analytics;
    }

    /**
     * {@code resource-pack.mode}: {@code self} = trimitem noi pack-ul ({@code url} + {@code sha1});
     * {@code itemsadder} = ItemsAdder trimite un singur pack care contine si asset-urile noastre
     * (copiate cu {@code ./gradlew itemsAdderContents}); {@code off} = nu trimitem nimic.
     */
    public void load(ConfigurationSection config) {
        request = null;
        if (config == null) {
            return;
        }
        String mode = config.getString("mode", "self").trim().toLowerCase(java.util.Locale.ROOT);
        if (!mode.equals("self")) {
            return;
        }
        String url = config.getString("url", "").trim();
        String sha1 = config.getString("sha1", "").trim();
        if (url.isEmpty()) {
            return;
        }
        // Acelasi URL -> acelasi id, ca clientul sa nu descarce pack-ul de doua ori.
        UUID id = UUID.nameUUIDFromBytes(url.getBytes(StandardCharsets.UTF_8));
        ResourcePackInfo info = ResourcePackInfo.resourcePackInfo(id, URI.create(url), sha1);
        request = ResourcePackRequest.resourcePackRequest()
                .packs(info)
                .required(config.getBoolean("required", true))
                .prompt(Text.mm(config.getString("prompt", "")))
                .build();
    }

    public boolean isConfigured() {
        return request != null;
    }

    public void send(Player player) {
        if (request != null && ownedBy == null) {
            player.sendResourcePacks(request);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        send(event.getPlayer());
    }

    @EventHandler
    public void onStatus(PlayerResourcePackStatusEvent event) {
        analytics.track("pack.status", event.getPlayer().getUniqueId(), Map.of("status", event.getStatus().name()));
    }
}
