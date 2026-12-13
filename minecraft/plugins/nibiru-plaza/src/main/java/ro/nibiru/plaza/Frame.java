package ro.nibiru.plaza;

/** Where a court lies in the world: its middle on the floor and where somebody looks who faces the screen. */
record Frame(double x, double y, double z, double yaw) {

    double worldX(double u, double v) {
        double a = Math.toRadians(yaw);
        return x - Math.cos(a) * u - Math.sin(a) * v;
    }

    double worldZ(double u, double v) {
        double a = Math.toRadians(yaw);
        return z - Math.sin(a) * u + Math.cos(a) * v;
    }

    double u(double wx, double wz) {
        double a = Math.toRadians(yaw);
        return -Math.cos(a) * (wx - x) - Math.sin(a) * (wz - z);
    }

    double v(double wx, double wz) {
        double a = Math.toRadians(yaw);
        return -Math.sin(a) * (wx - x) + Math.cos(a) * (wz - z);
    }

    /** 0 looks at the screen, 90 to the right. */
    double turn(double worldYaw) {
        return Runner.wrap(worldYaw - yaw);
    }
}
