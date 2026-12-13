package ro.nibiru.events.rides;

import com.google.gson.Gson;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;
import org.bukkit.Location;
import org.bukkit.World;

/** Points and boxes of a {@code layouts/<box>.json}, absolute world coordinates (docs/RESORT-PLAN.md). */
record RideLayout(Map<String, double[]> points, Map<String, double[]> boxes) {
    static RideLayout read(InputStream json) {
        return new Gson().fromJson(new InputStreamReader(Objects.requireNonNull(json, "layouts"), StandardCharsets.UTF_8), RideLayout.class);
    }

    Location at(World world, String point) {
        double[] p = Objects.requireNonNull(points.get(point), point);
        return new Location(world, p[0], p[1], p[2], (float) p[3], 0);
    }

    double[] box(String name) {
        return Objects.requireNonNull(boxes.get(name), name);
    }
}
