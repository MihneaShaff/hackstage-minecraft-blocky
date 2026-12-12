package ro.nibiru.events.cinematic;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.SplittableRandom;
import java.util.logging.Logger;
import org.bukkit.Location;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;
import ro.nibiru.events.fixture.SimpleFixtureService;

/**
 * A temporary crowd that dances on the beat: mannequins in a grid or a scatter around an anchor, each with its own
 * move (hop, bounce, fist pump, sway) so it doesn't look like a drill. Beats come from the clock and the BPM, never
 * from tick counts. Removed when its shot (or the cinematic) ends.
 */
final class DancingCrowd {

    private static final class Dancer {
        final Mannequin npc;
        final float yaw;
        final int style;
        boolean low;

        Dancer(Mannequin npc, float yaw, int style) {
            this.npc = npc;
            this.yaw = yaw;
            this.style = style;
        }
    }

    /** The last shot (0-based) it stays for. */
    final long lastShot;
    private final List<Dancer> dancers = new ArrayList<>();
    private final SplittableRandom random;
    private final double energy;
    private final double bpm;
    private final long origin;
    private double lastBeat = Double.NaN;

    /**
     * @param anchor  the crowd's anchor; {@code face} where they look (null = the anchor's facing)
     * @param origin  epoch millis of beat 0 (the show's music start, or the cinematic start)
     */
    DancingCrowd(Plugin plugin, Logger log, CinematicSpec.Crowd spec, Location anchor, Location face, int shot,
                 Collection<? extends Player> viewers, double bpm, long origin) {
        this.lastShot = (long) shot + spec.shots() - 1;
        this.random = new SplittableRandom(spec.seed() * 31 + shot);
        this.energy = spec.energy();
        this.bpm = bpm;
        this.origin = origin;
        Location center = SimpleFixtureService.offset(anchor, spec.offset());
        if (face != null) {
            // The front row is the one nearest to what they watch; the rows go back from it.
            Vector d = face.toVector().subtract(center.toVector());
            center.setYaw((float) Spline.yaw(d.getX(), d.getZ()));
        }
        List<double[]> spots = spec.grid()
                ? CrowdLayout.grid(spec.count(), spec.rows(), spec.spacing(), spec.spacing() * 0.2, spec.seed())
                : CrowdLayout.scatter(spec.count(), spec.radius(), 1.2, spec.seed());
        for (double[] spot : spots) {
            Location at = Actors.ground(SimpleFixtureService.offset(center, new double[]{spot[0], 0, spot[1]}));
            float yaw;
            if (face != null) {
                Vector d = face.toVector().subtract(at.toVector());
                yaw = (float) Spline.yaw(d.getX(), d.getZ());
            } else {
                yaw = anchor.getYaw();
            }
            yaw += (float) ((random.nextDouble() * 2 - 1) * 10);
            at.setYaw(yaw);
            at.setPitch(0);
            String skin = spec.skins().get(random.nextInt(spec.skins().size()));
            dancers.add(new Dancer(Actors.mannequin(plugin, at, skin, "", spec.everyone(), viewers, log), yaw,
                    random.nextInt(4)));
        }
    }

    void tick(long now) {
        double beat = CrowdLayout.beat(origin, now, bpm);
        if (Double.isNaN(lastBeat)) {
            lastBeat = beat;
            return;
        }
        boolean onBeat = CrowdLayout.crossed(lastBeat, beat) > 0;
        boolean half = !onBeat && CrowdLayout.crossed(lastBeat * 2, beat * 2) > 0;
        lastBeat = beat;
        if (!onBeat && !half) {
            return;
        }
        int n = (int) Math.floor(beat);
        for (Dancer d : dancers) {
            if (!d.npc.isValid()) {
                continue;
            }
            if (onBeat) {
                onBeat(d, n);
            } else {
                offBeat(d);
            }
        }
    }

    private void onBeat(Dancer d, int n) {
        if (random.nextDouble() > energy) {
            return;
        }
        Mannequin npc = d.npc;
        switch (d.style) {
            case 0 -> { // hop on 1 and 3, swing on 2 and 4
                if (Math.floorMod(n, 2) == 0) {
                    jump(npc, 0.34);
                } else {
                    npc.swingMainHand();
                }
            }
            case 1 -> { // knee bounce
                npc.setPose(Pose.SNEAKING, true);
                d.low = true;
                if (Math.floorMod(n, 4) == 0) {
                    npc.swingMainHand();
                }
            }
            case 2 -> { // fist pump and head bang
                npc.swingMainHand();
                if (Math.floorMod(n, 2) == 1) {
                    npc.swingOffHand();
                }
                npc.setRotation(d.yaw, 22);
            }
            default -> { // sway left and right
                npc.setRotation(d.yaw + (Math.floorMod(n, 2) == 0 ? 16 : -16), 6);
                if (Math.floorMod(n, 2) == 0) {
                    npc.swingOffHand();
                }
            }
        }
    }

    private static void offBeat(Dancer d) {
        Mannequin npc = d.npc;
        if (d.low) {
            npc.setPose(Pose.STANDING, false);
            d.low = false;
        }
        if (d.style == 2) {
            npc.setRotation(d.yaw, 0);
        }
    }

    /** A drop: everybody jumps with both hands. */
    void hype() {
        for (Dancer d : dancers) {
            if (d.npc.isValid()) {
                jump(d.npc, 0.42);
                d.npc.swingMainHand();
                d.npc.swingOffHand();
            }
        }
    }

    private static void jump(Mannequin npc, double power) {
        if (npc.isOnGround()) {
            npc.setVelocity(new Vector(0, power, 0));
        }
    }

    void remove() {
        dancers.forEach(d -> d.npc.remove());
        dancers.clear();
    }
}
