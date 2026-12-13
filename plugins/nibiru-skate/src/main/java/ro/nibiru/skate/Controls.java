package ro.nibiru.skate;

/** Keys held right now, and where the rider looks (degrees, Minecraft yaw; NaN = do not steer with the view). */
record Controls(boolean forward, boolean back, boolean left, boolean right, boolean jump, boolean sprint, double view) {
    static final Controls NONE = new Controls(false, false, false, false, false, false, Double.NaN);
}
