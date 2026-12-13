package ro.nibiru.events.fixture;

/** Position in the cannon's local frame. Fast decelerating launch, then a drag-limited descent. */
record PaperFlight(double across, double forward, double height, double phase) {
    record Pose(double x, double y, double z, double roll, double spin, double unfurl) {}

    static int count(int requested, int remaining) {
        return Math.clamp(requested, 0, Math.max(0, Math.min(150, remaining)));
    }

    Pose at(double fraction) {
        double t = Math.clamp(fraction, 0, 1);
        double up = Math.min(1, t / 0.18);
        double launch = up * (2 - up);
        double fall = Math.max(0, (t - 0.18) / 0.82);
        double wave = phase + 21 * t;
        double drift = launch * (0.74 + t * 0.26);
        return new Pose(across * drift + fall * Math.sin(wave) * 0.85 + fall * 1.4,
                height * (launch - fall * (0.78 + 0.22 * fall)),
                forward * drift + fall * Math.cos(wave * 0.7),
                Math.sin(wave) * 0.7, phase + 33 * t, launch);
    }
}
