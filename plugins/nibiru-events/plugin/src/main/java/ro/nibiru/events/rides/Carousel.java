package ro.nibiru.events.rides;

import java.time.Instant;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.joml.Vector3f;

/**
 * Carousel ({@code Fun.carousel}): 12 horses at radius 7 on the deck (top at anchor + 1), between ey's block
 * horses at radius 6. They turn with the platform and bob up and down, to a small waltz on note blocks.
 */
final class Carousel extends CycleRide {
    private static final String[] HORSES = {"white_wool", "pink_wool", "light_blue_wool", "yellow_wool"};
    /** Our own waltz in 3/4, semitones over F#3 (note block range 0..24); the bass plays on each bar's first beat. */
    private static final int[] TUNE = {12, 16, 19, 16, 19, 24, 21, 19, 17, 16, 17, 19,
            14, 17, 21, 17, 21, 23, 24, 21, 19, 16, 14, 12};
    private static final int[] BASS = {0, 5, 7, 0, 2, 7, 5, 0};

    private final int count;
    private final double radius, height, omega, ramp, run, bob, beat;
    private long lastBeat = -1;

    Carousel(RidesService service, String id, ConfigurationSection cfg, Location anchor) {
        super(service, id, cfg, anchor);
        count = cfg.getInt("seats", 12);
        radius = cfg.getDouble("radius", 7);
        height = cfg.getDouble("seat-height", 1.75);
        omega = cfg.getDouble("speed", .5);
        ramp = cfg.getDouble("ramp", 5);
        run = cfg.getDouble("run", 45);
        bob = cfg.getDouble("bob", .45);
        beat = cfg.getDouble("beat", .42);
    }

    @Override int capacity() { return count; }

    @Override double runSeconds() { return run; }

    private double angle(int slot, double t) {
        return slot * 2 * Math.PI / count + Math.PI / count + RideMath.spinAngle(t, run, ramp, omega);
    }

    @Override
    Location seatAt(int slot, double t) {
        double a = angle(slot, t);
        double up = RideMath.bob(t, slot, bob, 2.6) * Math.min(1, RideMath.spinSpeed(t, run, ramp, omega) / omega);
        var at = anchor.clone().add(Math.cos(a) * radius, height + up, Math.sin(a) * radius);
        // Facing along the turn: the platform turns toward increasing angle.
        at.setYaw((float) RideMath.yaw(-Math.sin(a), Math.cos(a)));
        return at;
    }

    @Override
    Seat seat(int slot, Location at) {
        var seat = new Seat(at, "minecraft:" + HORSES[slot % HORSES.length], new Vector3f(.45f, .55f, 1.15f),
                new Vector3f(-.225f, -.62f, -.575f));
        var pole = anchor.clone().add(at.getX() - anchor.getX(), 1, at.getZ() - anchor.getZ());
        seat.part(pole, "minecraft:end_rod[facing=up]", new Vector3f(1, 5.2f, 1), new Vector3f(-.5f, 0, -.5f));
        return seat;
    }

    @Override
    void parts(Seat seat, int slot, double t, Location at) {
        for (var pole : seat.parts) Seat.move(pole, new Location(at.getWorld(), at.getX(), anchor.getY() + 1, at.getZ()));
    }

    @Override
    void effects(double t, Instant now) {
        long index = (long) Math.floor(t / beat);
        if (index == lastBeat) return;
        lastBeat = index;
        int note = TUNE[(int) (index % TUNE.length)];
        var listeners = service.audience(anchor, 24);
        for (Player p : listeners) {
            p.playSound(anchor, "minecraft:block.note_block.flute", .8f, pitch(note));
            if (index % 3 == 0)
                p.playSound(anchor, "minecraft:block.note_block.harp", .6f, pitch(BASS[(int) (index / 3 % BASS.length)]));
        }
        if (index % 2 == 0) {
            int slot = (int) (index / 2 % count);
            var at = seatAt(slot, t).add(0, 1.6, 0);
            for (Player p : listeners) p.spawnParticle(Particle.NOTE, at, 1, 0, 0, 0, note / 24.0);
        }
    }

    static float pitch(int semitones) {
        return (float) Math.pow(2, (semitones - 12) / 12.0);
    }

    @Override
    void started() {
        lastBeat = -1;
    }
}
