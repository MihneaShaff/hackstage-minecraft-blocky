package ro.nibiru.circus;

import com.google.gson.Gson;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/** {@code layouts/<box>.json}: where the models stand and the named places of the games, in world coordinates. */
record Layout(List<Model> models, Map<String, double[]> points, Map<String, double[]> boxes) {

    record Model(String id, double[] at, double yaw) {
    }

    static Layout read(String name) {
        InputStream in = Layout.class.getResourceAsStream("/" + name + ".json");
        if (in == null) throw new IllegalStateException(name + ".json is missing from the jar");
        try (Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return new Gson().fromJson(r, Layout.class);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(name + ".json: " + e, e);
        }
    }

    /** x, y, z, yaw. */
    double[] point(String name) {
        double[] p = points.get(name);
        if (p == null) throw new IllegalStateException("The layout has no point '" + name + "'");
        return p;
    }

    /** x0, y0, z0, x1, y1, z1. */
    double[] box(String name) {
        double[] b = boxes.get(name);
        if (b == null) throw new IllegalStateException("The layout has no box '" + name + "'");
        return b;
    }
}
