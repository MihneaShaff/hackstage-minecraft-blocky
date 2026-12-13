package ro.nibiru.plaza.games;

import ro.nibiru.plaza.Court.Prop;
import ro.nibiru.plaza.Court.Spark;
import ro.nibiru.plaza.Game;
import ro.nibiru.plaza.Runner;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** OPA!, freeze: get into the frame on the floor, take the pose, and don't move when the two lenses flash. */
public final class Photo extends Game {

    enum Pose {
        ANY("<white>Stai nemiscat!"), DOWN("<aqua>GHEMUIT! <white>(shift)"), UP("<yellow>Uita-te in SUS!"), BACK("<light_purple>Cu SPATELE la ecran!");

        final String say;

        Pose(String say) {
            this.say = say;
        }

        boolean fits(Runner r) {
            return switch (this) {
                case ANY -> true;
                case DOWN -> r.sneaking;
                case UP -> r.pitch < -35;
                case BACK -> Math.abs(r.yaw) > 115;
            };
        }
    }

    static final double STILL = 0.35, HOLD = 0.55;

    private final List<Prop> frame = new ArrayList<>();
    private final Set<Runner> moved = new HashSet<>(), posed = new HashSet<>();
    private Prop sign;
    double u, v, half, flash;
    Pose pose = Pose.ANY;
    boolean flashed;
    private int shot, beeps, good;
    private double next = 0.8;

    @Override
    public int length() {
        return 40;
    }

    @Override
    protected void start() {
        sign = court.text("", 0, 3.4, 4, 1.5);
        for (int side : new int[]{-1, 1}) {
            court.block("black_concrete", side * 2.4, 2.2, 4.2, 1.1, 1.1, 0.4);
            court.block("light_blue_stained_glass", side * 2.4, 2.45, 4.0, 0.6, 0.6, 0.2);
        }
    }

    private void frame() {
        half = (runners.size() <= 2 ? 1.7 : runners.size() <= 5 ? 2.2 : 2.9) - Math.min(0.4, shot * 0.06);
        u = between(-4.4 + half, 4.4 - half);
        v = between(-4.4 + half, 3.4 - half);
        Pose[] all = Pose.values();
        pose = shot < 2 ? Pose.ANY : all[1 + (shot + random.nextInt(2)) % 3];
        flash = now + mix(4, 2.9, shot / 8.0);
        beeps = 0;
        flashed = false;
        moved.clear();
        posed.clear();
        for (int su : new int[]{-1, 1}) for (int sv : new int[]{-1, 1}) {
            frame.add(court.panel(u + su * (half - 0.4), v + sv * half, 0.8, 0.22, "white_concrete"));
            frame.add(court.panel(u + su * half, v + sv * (half - 0.4), 0.22, 0.8, "white_concrete"));
        }
        frame.add(court.panel(u, v, half * 2 - 0.5, half * 2 - 0.5, "pink_stained_glass"));
        sign.look(pose.say);
        court.note(8);
    }

    boolean inside(Runner r) {
        return Math.abs(r.u - u) <= half && Math.abs(r.v - v) <= half;
    }

    @Override
    protected void tick() {
        if (frame.isEmpty()) {
            if (now >= next && length() - now > 4) frame();
            return;
        }
        while (beeps < 3 && now >= flash - 1.5 + beeps * 0.5) court.note(2 * beeps++);
        if (now < flash) return;
        if (!flashed) {
            flashed = true;
            for (int side : new int[]{-1, 1}) court.spark(Spark.FLASH, side * 2.4, 2.7, 3.8, 1, 0);
            court.sound("entity.firework_rocket.blast", 0.7, 1.8);
        }
        for (Runner r : runners) {
            if (now - flash > 0.12 && r.speed > STILL || r.y > 0.2) moved.add(r); // the reaction of a blink is forgiven
            if (pose.fits(r)) posed.add(r);
        }
        if (now < flash + HOLD) return;
        boolean any = false;
        for (Runner r : runners) {
            if (!inside(r)) miss(r, "N-ai incaput in poza!");
            else if (moved.contains(r)) miss(r, "Miscat! Arta moderna.");
            else {
                any = true;
                boolean style = pose != Pose.ANY && posed.contains(r);
                gain(r, style || pose == Pose.ANY ? 3 : 1, style ? "Coperta de revista!" : pose == Pose.ANY ? "Perfect!" : "Si poza ceruta?");
                court.spark(Spark.HEART, r.u, r.y + 2.2, r.v, 4, 0.3);
            }
        }
        marks.add(any);
        if (any) good++;
        shot++;
        frame.forEach(Prop::remove);
        frame.clear();
        sign.look(any ? "<green><b>Se developeaza..." : "<gray>Poza cu nimeni. Clasic.");
        next = now + 0.9;
    }

    @Override
    public double progress() {
        return Math.min(1, good / 6.0);
    }

    @Override
    public int par(int team) {
        return 17;
    }

    @Override
    protected String hint(Runner who) {
        if (frame.isEmpty()) return "Urmeaza alta poza...";
        return inside(who) ? now > flash - 1.2 ? "<red><b>INGHEATA!" : pose.say : "Intra in rama de pe jos!";
    }

    @Override
    protected void finale(double t, boolean full) {
        if (t < 4 && beat(t, full ? 0.4 : 1)) {
            court.spark(Spark.FLASH, beats() % 2 == 0 ? -2.4 : 2.4, 2.7, 3.8, 1, 0);
            court.sound("entity.firework_rocket.blast", 0.5, 1.8);
            if (full) {
                court.spark(Spark.CONFETTI, between(-3.5, 3.5), 3.5, between(-3, 3), 25, 0.6);
                court.note(beats());
            }
        }
    }
}
