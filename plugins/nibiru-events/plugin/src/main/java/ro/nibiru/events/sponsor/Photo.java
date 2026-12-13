package ro.nibiru.events.sponsor;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import ro.nibiru.events.util.Text;

/** A crowd photo: the pose, 3, 2, 1, flash. Whoever holds the pose at the flash is in the picture. */
final class Photo extends Mechanic {

    /** Ticks from one shot to the next. One flash in five seconds is far under the limit of three in one. */
    static final int ROUND = 100;
    private static final int FLASH_AT = 80;
    private static final Map<String, String> ORDERS = Map.of("jump", "SARITI!", "sneak", "GHEMUIT!", "wave", "MAINILE SUS!");
    private static final Map<String, String> HOW = Map.of("jump", "sari chiar inainte de blitz", "sneak", "tine Shift apasat", "wave", "loveste in aer");
    private static final Title.Times QUICK = Title.Times.times(Duration.ZERO, Duration.ofMillis(1100), Duration.ofMillis(150));

    private final Map<UUID, Long> swings = new HashMap<>();
    private final Map<UUID, Long> jumps = new HashMap<>();
    private long now;

    Photo(MomentSpec.Moment moment, Floor floor) {
        super(moment, floor);
    }

    void swung(Player player) {
        swings.put(player.getUniqueId(), now);
    }

    @SuppressWarnings("deprecation") // isOnGround is what the client says; a cheat here wins a picture
    @Override
    void tick(int tick) {
        now = tick;
        List<Player> audience = floor.audience();
        int at = tick % ROUND;
        String pose = moment.shots().get(Math.min(tick / ROUND, moment.shots().size() - 1));
        // Remembered for half a second: nobody should lose the photo to a slow connection.
        for (Player p : audience) if (!p.isOnGround() && !p.isFlying()) jumps.put(p.getUniqueId(), now);
        if (at == 0) floor.hostDoes("photo");
        if (at < FLASH_AT && at % 20 == 0) {
            int count = (FLASH_AT - at) / 20;
            for (Player p : audience) {
                p.showTitle(Title.title(Text.mm("<#ffd05a><b>" + ORDERS.get(pose)), Text.mm("<white>" + (count > 3 ? HOW.get(pose) : String.valueOf(count))), QUICK));
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.8f, count == 1 ? 1.6f : 1.1f);
            }
        }
        if (at != FLASH_AT) return;
        floor.flash();
        for (Player p : audience) {
            boolean in = switch (pose) {
                case "jump" -> now - jumps.getOrDefault(p.getUniqueId(), -99L) <= 10;
                case "sneak" -> p.isSneaking();
                default -> now - swings.getOrDefault(p.getUniqueId(), -99L) <= 16;
            };
            p.playSound(p.getLocation(), Sound.BLOCK_STONE_BUTTON_CLICK_ON, 1, 1.8f);
            if (in) caught(p, "In poza:");
            p.showTitle(Title.title(Component.empty(), Text.mm(in ? "<green>Esti in poza!" : "<gray>Ai iesit miscat. Mai incearca!"), QUICK));
        }
    }

    @Override
    void clean() {
        swings.clear();
        jumps.clear();
    }
}
