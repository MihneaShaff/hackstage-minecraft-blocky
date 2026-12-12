package ro.nibiru.core.api.audience;

import net.kyori.adventure.audience.Audience;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Collection;
import java.util.function.Consumer;

/**
 * Effects go to an audience, never to the whole server. Pick viewers (players in a zone, near a point), then send
 * particles, sounds, titles or entities only to them:
 *
 * <pre>{@code
 * var viewers = api.audiences().inZone("arena");
 * api.audiences().of(viewers).showTitle(Title.title(Component.text("Opening show"), Component.empty()));
 * api.audiences().particle(viewers, Particle.FIREWORK, stageCentre, 40, 2, 4, 2, 0.05, null);
 * TextDisplay label = api.audiences().spawnFor(plugin, loc, TextDisplay.class, viewers, d -> d.text(...));
 * }</pre>
 *
 * Main thread only. Collections returned are snapshots.
 */
public interface Audiences {

    /** Online players currently in the zone. */
    Collection<Player> inZone(String zoneId);

    /** Online players currently in any zone carrying {@code tag}, without duplicates. */
    Collection<Player> inZonesTagged(String tag);

    /** Online players in the same world within {@code radius} blocks of {@code center}. */
    Collection<Player> near(Location center, double radius);

    /** An Adventure audience over these players (chat, titles, sounds, boss bars, action bars). */
    Audience of(Collection<? extends Player> players);

    /** Shortcut for {@code of(inZone(zoneId))}: a snapshot of the zone's players at call time. */
    default Audience zone(String zoneId) {
        return of(inZone(zoneId));
    }

    /** Spawns a particle for each viewer only (never {@code World#spawnParticle}). */
    <T> void particle(Collection<? extends Player> viewers, Particle particle, Location at, int count,
                      double offsetX, double offsetY, double offsetZ, double extra, T data);

    /**
     * Spawns a non-persistent entity hidden from everyone ({@code visibleByDefault = false}), runs {@code setup}
     * before it is added to the world, then shows it to {@code viewers}. Show it to players who arrive later with
     * {@link #show} (e.g. from a {@code ZoneEnterEvent} handler).
     */
    <T extends Entity> T spawnFor(Plugin owner, Location at, Class<T> type, Collection<? extends Player> viewers,
                                  Consumer<? super T> setup);

    /** Makes the entity visible to these players. */
    void show(Plugin owner, Entity entity, Collection<? extends Player> viewers);

    /** Hides the entity from these players. */
    void hide(Plugin owner, Entity entity, Collection<? extends Player> viewers);
}
