package ro.nibiru.events.cinematic;

import java.util.Collection;
import java.util.logging.Logger;
import org.bukkit.Location;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;
import ro.nibiru.events.fixture.SimpleFixtureService;
import ro.nibiru.events.life.LifeService;
import ro.nibiru.events.util.Frames;
import ro.nibiru.events.util.Text;

/**
 * A stage host / hype-man: a mannequin that paces left and right on the deck, pumps the mic on the beat, shouts hype
 * lines in a speech bubble and raises its arms (and jumps) on the drops. Every move is computed from the clock.
 */
final class StageHost {

    private static final double HOP_SECONDS = 0.5;
    private static final double HOP_HEIGHT = 0.6;
    private static final long BUBBLE_MILLIS = 2800;
    private static final long RAISE_MILLIS = 1600;

    /** The last shot (0-based) it stays for. */
    final long lastShot;
    private final CinematicSpec.Host spec;
    private final Mannequin npc;
    private final TextDisplay bubble;
    private final Location base;
    private final Vector right;
    private final float faceYaw;
    private final long start;
    private final double bpm;
    private final long origin;
    private final ItemStack handItem;
    private final ItemStack raiseItem;
    private double nextLineAt;
    private int line;
    private long bubbleUntil;
    private long hopStart = -1;
    private long raiseUntil;
    private long lastSwing;
    private boolean raising;
    private double lastBeat = Double.NaN;

    StageHost(Plugin plugin, Logger log, CinematicSpec.Host spec, Location anchor, Location face, int shot,
              Collection<? extends Player> viewers, double bpm, long origin, long now) {
        this.spec = spec;
        this.lastShot = (long) shot + spec.shots() - 1;
        this.bpm = bpm;
        this.origin = origin;
        this.start = now;
        Location at = Actors.ground(SimpleFixtureService.offset(anchor, spec.offset()));
        if (face != null) {
            Vector d = face.toVector().subtract(at.toVector());
            faceYaw = (float) Spline.yaw(d.getX(), d.getZ());
        } else {
            faceYaw = anchor.getYaw();
        }
        at.setYaw(faceYaw);
        at.setPitch(0);
        this.base = at;
        this.right = Frames.right(faceYaw);
        this.handItem = LifeService.item(spec.item()).orElse(null);
        this.raiseItem = LifeService.item(spec.raiseItem()).orElse(null);
        this.npc = Actors.mannequin(plugin, at, spec.skin(), spec.name(), spec.everyone(), viewers, log);
        npc.setGravity(false);
        if (handItem != null) {
            npc.getEquipment().setItemInMainHand(handItem);
        }
        this.bubble = Actors.text(plugin, at.clone().add(0, 2.4, 0), spec.everyone(), viewers, 3);
        this.nextLineAt = 0.6;
    }

    void tick(long now) {
        if (!npc.isValid()) {
            return;
        }
        double t = (now - start) / 1000.0;
        double phase = 2 * Math.PI * t / spec.pace();
        double s = Math.sin(phase);
        double v = Math.cos(phase);
        double hop = 0;
        if (hopStart >= 0) {
            double h = (now - hopStart) / 1000.0 / HOP_SECONDS;
            if (h >= 1) {
                hopStart = -1;
            } else {
                hop = 4 * HOP_HEIGHT * h * (1 - h);
            }
        }
        Location at = base.clone().add(right.clone().multiply(s * spec.walk()));
        at.setY(base.getY() + hop);
        at.setYaw(faceYaw + (float) (spec.walk() > 0 ? v * 40 : 0));
        at.setPitch(raising ? -25 : 0);
        npc.teleport(at);
        bubble.teleport(at.clone().add(0, 2.4, 0));

        if (!spec.lines().isEmpty() && t >= nextLineAt) {
            say(spec.lines().get(line++ % spec.lines().size()), now);
            nextLineAt += spec.every();
        }
        if (bubbleUntil > 0 && now >= bubbleUntil) {
            Actors.fade(bubble, false);
            bubbleUntil = 0;
        }
        if (raising) {
            if (now >= raiseUntil) {
                lower();
            } else if (now - lastSwing >= 250) {
                npc.swingOffHand();
                lastSwing = now;
            }
            return;
        }
        double beat = CrowdLayout.beat(origin, now, bpm);
        if (!Double.isNaN(lastBeat) && CrowdLayout.crossed(lastBeat, beat) > 0 && Math.floorMod((int) Math.floor(beat), 2) == 0) {
            npc.swingMainHand();
        }
        lastBeat = beat;
    }

    /** A drop: hands up, a jump and, if given, a line. */
    void drop(String text, long now) {
        if (!npc.isValid()) {
            return;
        }
        hopStart = now;
        raiseUntil = now + RAISE_MILLIS;
        lastSwing = now;
        npc.swingOffHand();
        if (!raising && raiseItem != null) {
            try {
                npc.getEquipment().setItemInMainHand(raiseItem.clone());
                npc.startUsingItem(EquipmentSlot.HAND);
            } catch (RuntimeException ignored) {
                // an item without a use animation: the jump and the swings still play
            }
        }
        raising = true;
        if (text != null && !text.isBlank()) {
            say(text, now);
        }
    }

    private void lower() {
        raising = false;
        try {
            npc.clearActiveItem();
        } catch (RuntimeException ignored) {
            // nothing was in use
        }
        npc.getEquipment().setItemInMainHand(handItem == null ? null : handItem.clone());
    }

    private void say(String text, long now) {
        bubble.text(Text.mm(text)); // the display wraps long lines itself (line width 180)
        Actors.fade(bubble, true);
        bubbleUntil = now + BUBBLE_MILLIS;
    }

    void remove() {
        npc.remove();
        bubble.remove();
    }
}
