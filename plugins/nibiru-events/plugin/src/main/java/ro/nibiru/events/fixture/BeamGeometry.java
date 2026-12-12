package ro.nibiru.events.fixture;

record BeamGeometry(float yaw, float pitch) {
    static BeamGeometry fan(float yaw, float pitch, float spread, int index, int count) {
        return new BeamGeometry(yaw + (count <= 1 ? 0 : spread * (index / (float) (count - 1) - 0.5f)), pitch);
    }

    /** Rotate a circle in the plane normal to the central axis, including at steep pitches. */
    static BeamGeometry cone(float yaw, float pitch, float spread, int index, int count, double phase) {
        double angle = phase + Math.TAU * index / count;
        double radius = Math.toRadians(spread / 2);
        double p = Math.toRadians(pitch);
        double x = Math.sin(radius) * Math.cos(angle);
        double y = Math.sin(radius) * Math.sin(angle);
        double z = Math.cos(radius);
        double down = z * Math.sin(p) + y * Math.cos(p);
        double ahead = z * Math.cos(p) - y * Math.sin(p);
        return new BeamGeometry(yaw + (float) Math.toDegrees(Math.atan2(x, ahead)),
                (float) Math.toDegrees(Math.atan2(down, Math.hypot(x, ahead))));
    }
}
