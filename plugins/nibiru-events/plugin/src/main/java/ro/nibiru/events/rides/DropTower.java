package ro.nibiru.events.rides;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.title.Title;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.joml.Vector3f;
import ro.nibiru.events.util.Text;

/**
 * Drop tower ({@code Fun.dropTower}): seats in a ring around the 2x2 mast, facing out. A slow eased lift to the
 * top, a pause with a 3-2-1 countdown, a free fall and a magnetic brake that stops exactly at the base.
 */
final class DropTower extends CycleRide {
    private final int count;
    private final double radius, base;
    private final RideMath.Drop drop;
    private final Location centre;
    private int lastCount = -1;
    private long lastClatter = -1;
    private boolean fell, braked;
    private Scene.Piece ring;

    DropTower(RidesService service, String id, ConfigurationSection cfg, Location anchor) {
        super(service, id, cfg, anchor);
        count = cfg.getInt("seats", 8);
        radius = cfg.getDouble("radius", 4.3);
        base = cfg.getDouble("seat-height", .6);
        drop = new RideMath.Drop(cfg.getDouble("height", 36), cfg.getDouble("lift", 16), cfg.getDouble("pause", 5),
                cfg.getDouble("brake-height", 10));
        centre = at("centre", .5, 0, .5);
    }

    @Override int capacity() { return count; }

    @Override double runSeconds() { return drop.duration() + 1.5; }

    @Override Location centre() { return centre; }

    @Override
    List<String> models() {
        return List.of("rides_drop_tower_crown", "rides_drop_tower_gondola");
    }

    @Override
    String misfit() {
        return changed(Map.of("seats", 8.0, "radius", 4.3, "seat-height", .6, "height", 36.0));
    }

    @Override
    void build() {
        scene.add("rides_drop_tower_crown", centre, Pose.REST);
        ring = scene.add("rides_drop_tower_gondola", centre, Pose.REST);
    }

    @Override
    void pose(double t) {
        ring.move(centre.clone().add(0, drop.at(t), 0), Pose.REST);
    }

    @Override
    Location seatAt(int slot, double t) {
        double a = slot * 2 * Math.PI / count;
        var at = centre.clone().add(Math.cos(a) * radius, base + drop.at(t), Math.sin(a) * radius);
        at.setYaw((float) RideMath.yaw(Math.cos(a), Math.sin(a)));
        return at;
    }

    @Override
    Seat seat(int slot, Location at) {
        // A magenta backrest between the rider and the mast (the display faces outward, the rest sits behind).
        return new Seat(at, "minecraft:magenta_concrete", new Vector3f(.9f, 1.3f, .18f), new Vector3f(-.45f, -.35f, -.5f));
    }

    @Override
    void started() {
        lastCount = -1;
        lastClatter = -1;
        fell = braked = false;
    }

    @Override
    void effects(double t, Instant now) {
        int countdown = drop.countdown(t);
        if (countdown != lastCount) {
            lastCount = countdown;
            if (countdown > 0 && countdown <= 3) {
                for (Player p : seats.keySet()) {
                    p.showTitle(Title.title(Text.mm("<light_purple><bold>" + countdown + "</bold></light_purple>"),
                            Text.mm("<gray>Tine-te bine!</gray>"),
                            Title.Times.times(Duration.ZERO, Duration.ofMillis(800), Duration.ofMillis(150))));
                    p.playSound(p.getLocation(), "minecraft:block.note_block.pling", 1, countdown == 1 ? 1.5f : 1f);
                }
            } else if (countdown > 3) {
                for (Player p : seats.keySet())
                    p.sendActionBar(Text.mm("<light_purple>Sus de tot! Priveste Lunapark-ul de la " + (int) drop.height() + " m</light_purple>"));
            }
        }
        if (t < drop.lift()) {
            long index = (long) Math.floor(t / .5);
            if (index != lastClatter) {
                lastClatter = index;
                for (Player p : seats.keySet()) p.playSound(p.getLocation(), "minecraft:block.chain.step", .5f, .7f);
            }
        }
        double fall = t - drop.dropAt();
        if (fall >= 0 && !fell) {
            fell = true;
            for (Player p : seats.keySet()) {
                p.clearTitle();
                p.playSound(p.getLocation(), "minecraft:item.elytra.flying", .8f, 1.4f);
            }
        }
        if (fall >= drop.fallTime() && !braked) {
            braked = true;
            for (Player p : service.audience(centre, 32)) {
                p.playSound(centre, "minecraft:block.piston.contract", 1, .6f);
                p.spawnParticle(Particle.CLOUD, centre.clone().add(0, base + drop.brake() / 2, 0), 30, 2.5, 1.5, 2.5, .02);
            }
            for (Player p : seats.keySet()) p.stopSound("minecraft:item.elytra.flying");
        }
    }

    @Override
    void left(Player player) {
        super.left(player);
        player.stopSound("minecraft:item.elytra.flying");
        player.clearTitle();
    }
}
