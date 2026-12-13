package ro.nibiru.events.sponsor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import ro.nibiru.events.util.Text;

/** What the crowd does during a moment. One instance per run. */
abstract class Mechanic {

    /** What a mechanic may use of the stage. */
    interface Floor {
        List<Player> audience();

        /** A free spot on the ground near the crowd, or null. */
        Location spot(double from, double to);

        /** The host's hands. */
        Location hands();

        void hostDoes(String movement);

        /** The photo flash: one soft burst of the front lamps. */
        void flash();
    }

    final MomentSpec.Moment moment;
    final Floor floor;
    final Map<UUID, Integer> catches = new HashMap<>();

    Mechanic(MomentSpec.Moment moment, Floor floor) {
        this.moment = moment;
        this.floor = floor;
    }

    /** @param tick from 0 to {@code moment.length()}, every tick */
    abstract void tick(int tick);

    abstract void clean();

    void caught(Player player, String what) {
        int n = catches.merge(player.getUniqueId(), 1, Integer::sum);
        player.sendActionBar(Text.mm("<gold><b>" + what + " " + n + "</b> <gray>(" + moment.points(n) + "/" + moment.most() + " puncte)"));
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, Math.min(2f, 0.9f + n * 0.06f));
    }

    static Mechanic of(MomentSpec.Moment moment, Floor floor) {
        return switch (moment.mechanic()) {
            case "cannon" -> new Cannon(moment, floor);
            case "photo" -> new Photo(moment, floor);
            default -> new Rain(moment, floor);
        };
    }
}
