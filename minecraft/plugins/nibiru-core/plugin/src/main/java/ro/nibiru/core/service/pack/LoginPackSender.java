package ro.nibiru.core.service.pack;

import io.papermc.paper.connection.PlayerConfigurationConnection;
import io.papermc.paper.event.connection.configuration.AsyncPlayerConnectionConfigureEvent;
import net.kyori.adventure.resource.ResourcePackStatus;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerResourcePackStatusEvent.Status;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * Sends the pack while the client is logging in (configuration phase), like vanilla's {@code resource-pack=} in
 * server.properties: the client shows the download screen and enters the world with the pack loaded.
 *
 * <p>Paper runs {@link AsyncPlayerConnectionConfigureEvent} as a configuration task on a virtual thread and lets the
 * client into the world only when every listener has returned, so this listener blocks until the client's final
 * answer (or the timeout). The answers are kept in a {@link LoginRecord} for {@link ResourcePackManager#onJoin}.
 * Only loaded when the server has this event (Paper 1.21.7+); otherwise the core sends on join, as before.
 */
final class LoginPackSender implements Listener {

    /** A record whose player never reached the world (left during login) is dropped after this. */
    private static final Duration STALE = Duration.ofMinutes(10);

    private final ResourcePackManager packs;
    private final Logger log;
    private final Map<UUID, LoginRecord> records = new ConcurrentHashMap<>();

    LoginPackSender(ResourcePackManager packs, Logger log) {
        this.packs = packs;
        this.log = log;
    }

    @EventHandler
    public void onConfigure(AsyncPlayerConnectionConfigureEvent event) {
        PlayerConfigurationConnection connection = event.getConnection();
        UUID player = connection.getProfile().getId();
        if (player == null) return;
        // Reconfiguring someone already in the world: the client keeps its packs, nothing to send.
        if (Bukkit.getPlayer(player) != null) return;
        ResourcePackManager.Offer offer = packs.loginOffer().orElse(null);
        if (offer == null) return;

        Instant now = Instant.now();
        records.values().removeIf(r -> r.sentAt().isBefore(now.minus(STALE)));
        LoginRecord record = new LoginRecord(offer.id(), now);
        records.put(player, record);
        try {
            connection.getAudience().sendResourcePacks(offer.request((id, status, audience) -> record.add(id, toBukkit(status))));
        } catch (RuntimeException e) {
            // ResourcePackManager#onJoin sends it in the world instead.
            records.remove(player, record);
            log.warning("Could not send the resource pack during login to " + connection.getProfile().getName() + ": " + e);
            return;
        }

        boolean answered;
        try {
            answered = record.await(packs.loginTimeout(), connection::isConnected);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        }
        if (!answered) {
            if (connection.isConnected()) {
                log.info(connection.getProfile().getName() + " is still downloading the resource pack after "
                        + packs.loginTimeout().toSeconds() + " s; letting them in, the download goes on in the world");
            }
            return;
        }
        // Same rule as vanilla's require-resource-pack. A vanilla client quits by itself; this catches the others.
        if (offer.required() && record.result() == Status.DECLINED) {
            connection.disconnect(Component.translatable("multiplayer.requiredTexturePrompt.disconnect"));
        }
    }

    /** The login answers of this player, removed; null if the pack was not sent during their login. */
    LoginRecord take(UUID player) {
        return records.remove(player);
    }

    /** Players logging in right now, plus records not yet collected. */
    int pending() {
        return records.size();
    }

    private static Status toBukkit(ResourcePackStatus status) {
        try {
            return Status.valueOf(status.name());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
