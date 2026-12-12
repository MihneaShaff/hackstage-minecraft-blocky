package ro.nibiru.events.life;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The camera flight of a zone intro: keyframes (time, position, point looked at), smoothed with a Catmull-Rom
 * curve so the camera glides through them instead of turning sharp corners. Plain numbers, no Bukkit.
 */
public final class CameraPath {

    /** A keyframe: at {@code seconds}, the camera is at {@code pos} and looks at {@code look}. */
    public record Key(double seconds, double[] pos, double[] look) {
    }

    /** Where the camera is and where it looks, at one moment. */
    public record Pose(double x, double y, double z, float yaw, float pitch) {
    }

    private final List<Key> keys;

    public CameraPath(List<Key> keys) {
        if (keys.isEmpty()) {
            throw new IllegalArgumentException("camera path needs at least one keyframe");
        }
        List<Key> sorted = new ArrayList<>(keys);
        sorted.sort(Comparator.comparingDouble(Key::seconds));
        this.keys = List.copyOf(sorted);
    }

    public double length() {
        return keys.getLast().seconds();
    }

    public Pose at(double seconds) {
        double[] pos;
        double[] look;
        if (keys.size() == 1 || seconds <= keys.getFirst().seconds()) {
            pos = keys.getFirst().pos();
            look = keys.getFirst().look();
        } else if (seconds >= keys.getLast().seconds()) {
            pos = keys.getLast().pos();
            look = keys.getLast().look();
        } else {
            int i = 0;
            while (keys.get(i + 1).seconds() < seconds) {
                i++;
            }
            Key a = keys.get(i);
            Key b = keys.get(i + 1);
            double span = b.seconds() - a.seconds();
            double t = span <= 0 ? 1 : (seconds - a.seconds()) / span;
            double s = t * t * (3 - 2 * t); // ease in and out between keyframes
            Key before = keys.get(Math.max(0, i - 1));
            Key after = keys.get(Math.min(keys.size() - 1, i + 2));
            pos = catmullRom(before.pos(), a.pos(), b.pos(), after.pos(), s);
            look = lerp(a.look(), b.look(), s);
        }
        return pose(pos, look);
    }

    static Pose pose(double[] pos, double[] look) {
        double dx = look[0] - pos[0];
        double dy = look[1] - pos[1];
        double dz = look[2] - pos[2];
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) Math.toDegrees(-Math.atan2(dy, horizontal));
        return new Pose(pos[0], pos[1], pos[2], yaw, pitch);
    }

    static double[] lerp(double[] a, double[] b, double t) {
        return new double[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
    }

    static double[] catmullRom(double[] p0, double[] p1, double[] p2, double[] p3, double t) {
        double t2 = t * t;
        double t3 = t2 * t;
        double[] out = new double[3];
        for (int k = 0; k < 3; k++) {
            out[k] = 0.5 * ((2 * p1[k]) + (-p0[k] + p2[k]) * t
                    + (2 * p0[k] - 5 * p1[k] + 4 * p2[k] - p3[k]) * t2
                    + (-p0[k] + 3 * p1[k] - 3 * p2[k] + p3[k]) * t3);
        }
        return out;
    }
}
