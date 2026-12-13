package ro.nibiru.events.sponsor;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import ro.nibiru.events.util.Props;

/** The host shoots things into the crowd. A ring on the ground shows where each one lands: be inside it. */
final class Cannon extends Mechanic {

    private static final double REACH = 1.7;

    private final List<Thing> things = new ArrayList<>();

    Cannon(MomentSpec.Moment moment, Floor floor) {
        super(moment, floor);
    }

    @Override
    void tick(int tick) {
        List<Player> audience = floor.audience();
        if (tick % moment.shotEvery() == 0 && tick < moment.length() - moment.flight()) {
            // One shot for every four people, so a full crowd has something to run for.
            for (int i = 0; i < Math.clamp((audience.size() + 3) / 4, 1, 4); i++) {
                Location spot = floor.spot(2.5, 6.5);
                if (spot != null) things.add(new Thing(floor.hands(), spot, moment));
            }
            floor.hostDoes("wave");
            Location hands = floor.hands();
            audience.forEach(p -> p.playSound(hands, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 3, 0.7f));
        }
        for (var it = things.iterator(); it.hasNext(); ) {
            Thing thing = it.next();
            thing.age++;
            double t = Math.min(1, thing.age / (double) moment.flight());
            if (thing.age % 4 == 0) ring(thing.to, t);
            if (t < 1) {
                if (thing.age % 2 != 0) continue;
                Location at = thing.from.clone().add(thing.to.toVector().subtract(thing.from.toVector()).multiply(t));
                at.add(0, 4 * 5.5 * t * (1 - t), 0);
                thing.move(at);
                continue;
            }
            Player by = audience.stream().filter(p -> thing.touches(p, thing.to, REACH))
                    .min(java.util.Comparator.comparingDouble(p -> p.getLocation().distanceSquared(thing.to))).orElse(null);
            if (by != null) caught(by, "Prinse:");
            Props.playersNear(thing.to, 40).forEach(p -> {
                p.spawnParticle(by != null ? Particle.HAPPY_VILLAGER : Particle.CLOUD, thing.to.clone().add(0, 0.4, 0), 8, 0.4, 0.3, 0.4, 0.02);
                p.playSound(thing.to, Sound.ENTITY_ITEM_PICKUP, 0.8f, by != null ? 1.4f : 0.6f);
            });
            thing.remove();
            it.remove();
        }
    }

    /** Gold when there is time, red just before it lands. */
    private static void ring(Location spot, double t) {
        var dust = new Particle.DustOptions(t < 0.7 ? Color.fromRGB(0xffd05a) : Color.fromRGB(0xff5f5f), 1.3f);
        for (Player p : Props.playersNear(spot, 40)) {
            for (int i = 0; i < 16; i++) {
                double a = Math.PI * 2 * i / 16;
                p.spawnParticle(Particle.DUST, spot.getX() + Math.cos(a) * REACH, spot.getY() + 0.12, spot.getZ() + Math.sin(a) * REACH, 1, 0, 0, 0, 0, dust);
            }
        }
    }

    @Override
    void clean() {
        things.forEach(Thing::remove);
        things.clear();
    }
}
