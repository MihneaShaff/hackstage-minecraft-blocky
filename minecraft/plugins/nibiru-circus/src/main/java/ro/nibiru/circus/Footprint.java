package ro.nibiru.circus;

import java.util.ArrayList;
import java.util.List;

/**
 * The ground a model covers: x0, z0, x1, z1 and the height, in blocks around its anchor, with the front to the north
 * (from the bbmodels, idle animation at rest).
 */
record Footprint(double x0, double z0, double x1, double z1, double height) {

    record Spot(double x, double z) {
    }

    /** Points at most half a block apart that cover the model at this place, grown by {@code margin} on every side. */
    List<Spot> cover(double x, double z, double yaw, double margin) {
        double a = Math.toRadians(yaw - 180), cos = Math.cos(a), sin = Math.sin(a);
        double w = x1 - x0 + 2 * margin, d = z1 - z0 + 2 * margin;
        int nx = Math.max(1, (int) Math.ceil(w * 2)), nz = Math.max(1, (int) Math.ceil(d * 2));
        List<Spot> spots = new ArrayList<>();
        for (int i = 0; i <= nx; i++)
            for (int k = 0; k <= nz; k++) {
                double lx = x0 - margin + w * i / nx, lz = z0 - margin + d * k / nz;
                spots.add(new Spot(x + lx * cos - lz * sin, z + lx * sin + lz * cos));
            }
        return spots;
    }
}
