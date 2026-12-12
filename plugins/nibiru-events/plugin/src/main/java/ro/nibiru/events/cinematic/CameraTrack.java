package ro.nibiru.events.cinematic;

import java.util.List;

/**
 * One shot's camera move, with anchors already turned into world positions. Position follows a Catmull-Rom curve
 * through the keys; time along it is eased over the whole shot. Rotation: when every key looks at a point, the
 * camera tracks the (also smoothed) look point, so an orbit stays locked on its target; otherwise yaw and pitch are
 * smoothed through the keys the short way round. Plain numbers, no Bukkit.
 */
public final class CameraTrack {

    /** A resolved keyframe at {@code time} seconds into the shot. {@code look} is null when yaw/pitch are fixed. */
    public record Key(double time, double x, double y, double z, double yaw, double pitch, double[] look) {
    }

    /** Where the camera is and where it looks. Yaw in [-180, 180), pitch in [-90, 90]. */
    public record Pose(double x, double y, double z, float yaw, float pitch) {
    }

    private final double duration;
    private final Easing easing;
    private final double[] times;
    private final double[] xs;
    private final double[] ys;
    private final double[] zs;
    private final double[] yaws;
    private final double[] pitches;
    private final double[][] looks;

    public CameraTrack(List<Key> keys, double duration, Easing easing) {
        if (keys.isEmpty()) {
            throw new IllegalArgumentException("camera fara keyframe-uri");
        }
        this.duration = Math.max(0.05, duration);
        this.easing = easing;
        int n = keys.size();
        times = new double[n];
        xs = new double[n];
        ys = new double[n];
        zs = new double[n];
        double[] rawYaw = new double[n];
        pitches = new double[n];
        boolean tracking = true;
        for (int i = 0; i < n; i++) {
            Key k = keys.get(i);
            times[i] = i > 0 ? Math.max(k.time(), times[i - 1]) : k.time();
            xs[i] = k.x();
            ys[i] = k.y();
            zs[i] = k.z();
            if (k.look() != null) {
                double dx = k.look()[0] - k.x();
                double dy = k.look()[1] - k.y();
                double dz = k.look()[2] - k.z();
                rawYaw[i] = Spline.yaw(dx, dz);
                pitches[i] = Spline.pitch(dx, dy, dz);
            } else {
                tracking = false;
                rawYaw[i] = k.yaw();
                pitches[i] = k.pitch();
            }
        }
        yaws = Spline.unwrap(rawYaw);
        if (tracking) {
            looks = new double[3][n];
            for (int i = 0; i < n; i++) {
                for (int a = 0; a < 3; a++) {
                    looks[a][i] = keys.get(i).look()[a];
                }
            }
        } else {
            looks = null;
        }
    }

    public double duration() {
        return duration;
    }

    /** The pose {@code seconds} into the shot (clamped to the shot). */
    public Pose at(double seconds) {
        double time = easing.apply(seconds / duration) * duration;
        double x = Spline.at(times, xs, time);
        double y = Spline.at(times, ys, time);
        double z = Spline.at(times, zs, time);
        double yaw;
        double pitch;
        if (looks != null) {
            double dx = Spline.at(times, looks[0], time) - x;
            double dy = Spline.at(times, looks[1], time) - y;
            double dz = Spline.at(times, looks[2], time) - z;
            if (dx * dx + dy * dy + dz * dz < 1.0E-6) {
                yaw = Spline.at(times, yaws, time);
                pitch = Spline.at(times, pitches, time);
            } else {
                yaw = Spline.yaw(dx, dz);
                pitch = Spline.pitch(dx, dy, dz);
            }
        } else {
            yaw = Spline.at(times, yaws, time);
            pitch = Spline.at(times, pitches, time);
        }
        return new Pose(x, y, z, (float) Spline.wrap(yaw), (float) Math.max(-90, Math.min(90, pitch)));
    }

    public Pose start() {
        return at(0);
    }

    public Pose end() {
        return at(duration);
    }
}
