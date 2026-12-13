package ro.nibiru.events.sponsor;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import ro.nibiru.events.util.Props;

/** Things come down over the crowd; walk into one to catch it. */
final class Rain extends Mechanic {

    private static final double HEIGHT = 10;
    private static final int MOST_AT_ONCE = 70;

    private final List<Thing> things = new ArrayList<>();
    private double owed;

    Rain(MomentSpec.Moment moment, Floor floor) {
        super(moment, floor);
    }

    @Override
    void tick(int tick) {
        List<Player> audience = floor.audience();
        // Nothing starts that could not land before the end.
        if (tick < moment.length() - HEIGHT / moment.fall() * 20 + 10) {
            owed += moment.perSecond() / 20 * Math.clamp(audience.size() / 2.0, 1, 4);
            while (owed >= 1) {
                owed--;
                Location spot = things.size() >= MOST_AT_ONCE ? null : floor.spot(1.5, 7);
                if (spot != null) things.add(new Thing(spot.clone().add(0, HEIGHT, 0), spot, moment));
            }
        }
        if (tick % 2 != 0) return;
        for (var it = things.iterator(); it.hasNext(); ) {
            Thing thing = it.next();
            thing.age += 2;
            Location at = thing.from.clone().subtract(0, thing.age * moment.fall() / 20, 0);
            Player by = audience.stream().filter(p -> thing.touches(p, at, 1.1)).findFirst().orElse(null);
            if (by != null) {
                caught(by, "Prinse:");
                Props.playersNear(at, 40).forEach(p -> p.spawnParticle(Particle.WAX_ON, at, 6, 0.25, 0.25, 0.25, 0.1));
            }
            if (by != null || at.getY() < thing.to.getY() + 0.2) {
                thing.remove();
                it.remove();
            } else {
                thing.move(at);
            }
        }
    }

    @Override
    void clean() {
        things.forEach(Thing::remove);
        things.clear();
    }
}
