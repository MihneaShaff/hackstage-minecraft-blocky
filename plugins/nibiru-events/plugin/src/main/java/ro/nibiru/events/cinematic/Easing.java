package ro.nibiru.events.cinematic;

import java.util.Locale;

/** How a shot's time is spent along its camera path. Plain math, no Bukkit. */
public enum Easing {
    LINEAR,
    /** Slow start and slow stop (smootherstep: no jolt at either end). */
    EASE_IN_OUT,
    EASE_IN,
    EASE_OUT;

    /** {@code t} in [0, 1] (clamped) to eased progress in [0, 1]. */
    public double apply(double t) {
        double x = Math.max(0, Math.min(1, t));
        return switch (this) {
            case LINEAR -> x;
            case EASE_IN_OUT -> x * x * x * (x * (x * 6 - 15) + 10);
            case EASE_IN -> x * x * x;
            case EASE_OUT -> 1 - Math.pow(1 - x, 3);
        };
    }

    /** {@code linear}, {@code ease-in-out} (also {@code smooth}), {@code ease-in}, {@code ease-out}. */
    public static Easing parse(String raw) {
        String key = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT).replace('_', '-');
        return switch (key) {
            case "linear" -> LINEAR;
            case "ease-in-out", "smooth", "" -> EASE_IN_OUT;
            case "ease-in" -> EASE_IN;
            case "ease-out" -> EASE_OUT;
            default -> throw new IllegalArgumentException("easing necunoscut '" + raw
                    + "' (linear, ease-in-out, ease-in, ease-out)");
        };
    }
}
