package ro.nibiru.core.service.audience;

import net.kyori.adventure.audience.Audience;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import ro.nibiru.core.api.audience.Audiences;
import ro.nibiru.core.api.zone.Zone;
import ro.nibiru.core.api.zone.ZoneService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

public final class AudienceService implements Audiences {

    private final ZoneService zones;

    public AudienceService(ZoneService zones) {
        this.zones = zones;
    }

    @Override
    public Collection<Player> inZone(String zoneId) {
        return List.copyOf(zones.playersIn(zoneId));
    }

    @Override
    public Collection<Player> inZonesTagged(String tag) {
        Set<Player> out = new LinkedHashSet<>();
        for (Zone z : zones.withTag(tag)) out.addAll(zones.playersIn(z.id()));
        return List.copyOf(out);
    }

    @Override
    public Collection<Player> near(Location center, double radius) {
        if (center.getWorld() == null) return List.of();
        double r2 = radius * radius;
        List<Player> out = new ArrayList<>();
        for (Player p : center.getWorld().getPlayers()) {
            if (p.getLocation().distanceSquared(center) <= r2) out.add(p);
        }
        return out;
    }

    @Override
    public Audience of(Collection<? extends Player> players) {
        return Audience.audience(List.copyOf(players));
    }

    @Override
    public <T> void particle(Collection<? extends Player> viewers, Particle particle, Location at, int count,
                             double offsetX, double offsetY, double offsetZ, double extra, T data) {
        for (Player p : viewers) {
            if (p.getWorld().equals(at.getWorld())) p.spawnParticle(particle, at, count, offsetX, offsetY, offsetZ, extra, data);
        }
    }

    @Override
    public <T extends Entity> T spawnFor(Plugin owner, Location at, Class<T> type, Collection<? extends Player> viewers,
                                         Consumer<? super T> setup) {
        T entity = at.getWorld().spawn(at, type, e -> {
            e.setVisibleByDefault(false);
            e.setPersistent(false);
            if (setup != null) setup.accept(e);
        });
        show(owner, entity, viewers);
        return entity;
    }

    @Override
    public void show(Plugin owner, Entity entity, Collection<? extends Player> viewers) {
        for (Player p : viewers) p.showEntity(owner, entity);
    }

    @Override
    public void hide(Plugin owner, Entity entity, Collection<? extends Player> viewers) {
        for (Player p : viewers) p.hideEntity(owner, entity);
    }
}
