package ro.nibiru.events.cinematic;

import java.util.List;
import java.util.Map;

/**
 * What a {@code cinematics/<id>.yml} file describes: an ordered list of shots, each with a camera move, text
 * overlays and timed actions. Parsing is in {@link CinematicLoader}; {@link CinematicService} plays it.
 * Every place is an anchor from zones.yml plus an offset {@code [right, up, forward]} in the anchor's frame.
 * Format: docs/CINEMATIC.md.
 */
public record CinematicSpec(
        String id,
        String name,
        CameraMode camera,
        int smoothing,
        double bpm,
        boolean stopShows,
        boolean skippable,
        boolean showPoints,
        List<Shot> shots) {

    /** {@code entity}: the viewer spectates an invisible display entity; {@code player}: the viewer is teleported. */
    public enum CameraMode { ENTITY, PLAYER }

    public double length() {
        return shots.stream().mapToDouble(Shot::duration).sum();
    }

    /** Every anchor the file uses (to check them before playing and to help {@code /ne cinematic here}). */
    public java.util.Set<String> anchors() {
        java.util.Set<String> out = new java.util.LinkedHashSet<>();
        for (Shot shot : shots) {
            for (Key key : shot.keys()) {
                out.add(key.anchor());
                if (key.lookAt() != null) {
                    out.add(key.lookAt());
                }
            }
            if (shot.orbit() != null) {
                out.add(shot.orbit().anchor());
                out.add(shot.orbit().lookAt());
            }
            for (Action action : shot.actions()) {
                switch (action) {
                    case Crowd c -> {
                        out.add(c.anchor());
                        if (c.face() != null) out.add(c.face());
                    }
                    case Host h -> {
                        out.add(h.anchor());
                        if (h.face() != null) out.add(h.face());
                    }
                    case Points p -> {
                        if (p.anchor() != null) out.add(p.anchor());
                    }
                    default -> {
                    }
                }
            }
        }
        return out;
    }

    /**
     * A shot. {@code glide}: start from where the previous shot ended instead of cutting. {@code orbit} is null for
     * keyframed shots; for an orbit, {@code keys} holds the keyframes generated from it.
     */
    public record Shot(
            int number,
            String id,
            double duration,
            Easing easing,
            boolean glide,
            String chapter,
            List<Key> keys,
            Orbit orbit,
            List<Overlay> texts,
            List<Action> actions) {

        /** "shot 3 'stage'" for error messages. */
        public String label() {
            return "shot " + number + " '" + id + "'";
        }
    }

    /**
     * A camera keyframe, {@code at} seconds into the shot (keys written without {@code at} are spread evenly by the
     * loader). Either {@code yaw}/{@code pitch} (yaw relative to the anchor's facing: 0 = the way the anchor faces,
     * 180 = looking back at it) or {@code lookAt} + {@code lookOffset} ({@code lookAt} null = use yaw/pitch).
     */
    public record Key(double at, String anchor, double[] offset, double yaw, double pitch, String lookAt,
                      double[] lookOffset) {
    }

    /**
     * Circle around {@code anchor}: angle 0 = in front of it (its facing), 90 = to its right. The loader turns it
     * into keyframes ({@link Shot#keys()}), one every 15 degrees.
     */
    public record Orbit(String anchor, double radius, double height, double fromAngle, double toAngle, String lookAt,
                        double[] lookOffset) {
    }

    // ------------------------------------------------------------------ overlays

    public sealed interface Overlay permits Title, Lower {
        double at();
    }

    /** A big title and subtitle (Adventure title). Times in seconds. */
    public record Title(double at, String title, String subtitle, double fadeIn, double stay, double fadeOut)
            implements Overlay {
    }

    /** A lower-third line, held for {@code seconds}: in the action bar or a boss bar. */
    /** A framed text box at the bottom of the picture; {@code right} puts it on the right. */
    public record Lower(double at, String text, double seconds, boolean right, String color) implements Overlay {
    }

    // ------------------------------------------------------------------ actions

    public sealed interface Action permits PlayShow, StopShow, Fixture, Preset, Points, Crowd, Host, Drop, Sound,
            Time, Weather {
        double at();
    }

    /** {@code audience}: {@code viewer} (default), {@code world} or {@code all}. */
    public record PlayShow(double at, String show, String audience, boolean loop) implements Action {
    }

    /** {@code show}: an id, or {@code all} for every show this cinematic started. */
    public record StopShow(double at, String show) implements Action {
    }

    public record Fixture(double at, List<String> targets, String action, String pattern, Map<String, Object> params,
                          String audience) implements Action {
    }

    public record Preset(double at, String name, String audience) implements Action {
    }

    /** A demo "+N points" popup. No real points change hands. {@code anchor} null = floats in front of the camera. */
    public record Points(double at, int amount, String label, String anchor, double[] offset) implements Action {
    }

    /** {@code keep: shot} = 1, {@code keep: 3} = this shot and the next two, {@code keep: cinematic} = to the end. */
    public static final int KEEP_TO_END = Integer.MAX_VALUE;

    /** A dancing crowd. {@code shots}: how many shots it stays (see {@link #KEEP_TO_END}). */
    public record Crowd(double at, String anchor, double[] offset, int count, boolean grid, int rows, double spacing,
                        double radius, String face, List<String> skins, double bpm, double energy, boolean everyone,
                        int shots, long seed) implements Action {
    }

    /** A stage host. {@code shots}: how many shots it stays (see {@link #KEEP_TO_END}). */
    public record Host(double at, String anchor, double[] offset, String skin, String name, String face, double walk,
                       double pace, List<String> lines, double every, String item, String raiseItem, boolean everyone,
                       int shots) implements Action {
    }

    /** A drop: the host raises its arms (and says {@code line} if set), the crowd jumps together. */
    public record Drop(double at, String line) implements Action {
    }

    public record Sound(double at, String sound, float volume, float pitch) implements Action {
    }

    /** Time of day for the viewer only (ticks, 0-24000). Reset when the cinematic ends. */
    public record Time(double at, long ticks) implements Action {
    }

    /** Weather for the viewer only. Reset when the cinematic ends. */
    public record Weather(double at, boolean clear) implements Action {
    }
}
