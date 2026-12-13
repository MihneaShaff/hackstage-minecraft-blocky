package ro.nibiru.plaza;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.UUID;

/** One player on a court, in the measures of {@link Court}. */
public final class Runner {

    /** Where somebody is right now. {@code yaw} 0 looks at the screen, 90 to the right; {@code pitch} -90 up. */
    public record Seen(UUID id, String name, double u, double y, double v, double yaw, double pitch, boolean sneaking) {
        boolean onCourt() {
            return Math.abs(u) <= Court.EDGE + 0.2 && Math.abs(v) <= Court.EDGE + 0.2 && y > -0.6 && y < 4.8;
        }
    }

    private record Step(double t, double u, double v) {
    }

    private static final double WINDOW = 0.25;

    public final UUID id;
    public final String name;
    public double u, y, v, yaw, pitch;
    public boolean sneaking;
    /** Blocks per second over the floor, over the last quarter of a second. */
    public double speed;
    public double travelled;
    public int score, streak;

    boolean here = true;
    double goneAt = -1, shoutUntil = -1, clickedAt = -1;
    String shout = "";
    private final Deque<Step> steps = new ArrayDeque<>();

    public Runner(UUID id, String name) {
        this.id = id;
        this.name = name;
    }

    public void see(Seen s, double t) {
        if (!steps.isEmpty()) travelled += Math.hypot(s.u() - u, s.v() - v);
        u = s.u();
        y = s.y();
        v = s.v();
        yaw = wrap(s.yaw());
        pitch = s.pitch();
        sneaking = s.sneaking();
        steps.addLast(new Step(t, u, v));
        while (steps.size() > 2 && t - steps.getFirst().t() > WINDOW) steps.removeFirst();
        Step first = steps.getFirst();
        double time = t - first.t();
        if (time > 0.04) speed = Math.hypot(u - first.u(), v - first.v()) / time;
    }

    public double distance(double u, double v) {
        return Math.hypot(this.u - u, this.v - v);
    }

    public boolean near(double u, double v, double reach) {
        return distance(u, v) <= reach;
    }

    public static double wrap(double degrees) {
        double d = degrees % 360;
        return d > 180 ? d - 360 : d <= -180 ? d + 360 : d;
    }
}
