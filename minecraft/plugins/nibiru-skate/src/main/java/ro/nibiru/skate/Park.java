package ro.nibiru.skate;

import com.google.gson.Gson;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** The skatepark as measured by {@code models/skate/surface.py}: wheel contact heights, rails, points, paths, boxes. */
final class Park {

    record Rail(String name, String kind, double width, double[][] points) {
        boolean coping() {
            return kind.equals("coping");
        }
    }

    record Surface(String file, double[] origin, int[] size, double spacing, double heightScale, Map<String, Integer> materials) {
    }

    private record Layout(Map<String, double[]> points, Map<String, double[]> boxes, Map<String, double[][]> paths,
                          List<Rail> rails, Surface surface) {
    }

    /** Steepest ramp in the park is under 2.5 m per metre; a bigger jump between two cells is a wall or an edge. */
    private static final double RAMP_STEP = .62, FLOOR_STEP = .2;
    /** Walls at least this high can be ridden over from above; the fences around the walking areas stand on the ground. */
    private static final double LIP = 81.5;

    final Map<String, double[]> points, boxes;
    final Map<String, double[][]> paths;
    final List<Rail> rails;
    final int floor, ramp, coping, wall, out;
    private final Surface surface;
    private final float[] heights;
    private final byte[] materials;

    Park(Surface surface, float[] heights, byte[] materials, List<Rail> rails, Map<String, double[]> points,
         Map<String, double[]> boxes, Map<String, double[][]> paths) {
        this.surface = surface;
        this.heights = heights;
        this.materials = materials;
        this.rails = List.copyOf(rails);
        this.points = points;
        this.boxes = boxes;
        this.paths = paths;
        var m = surface.materials();
        floor = m.get("floor");
        ramp = m.get("ramp");
        coping = m.get("coping");
        wall = m.get("wall");
        out = m.get("out");
    }

    static Park load() {
        try (InputStream json = resource("skate.json")) {
            Layout l = new Gson().fromJson(new InputStreamReader(json, StandardCharsets.UTF_8), Layout.class);
            int n = l.surface.size()[0] * l.surface.size()[1];
            float[] h = new float[n];
            byte[] m = new byte[n];
            try (InputStream bin = resource(l.surface.file())) {
                var data = ByteBuffer.wrap(bin.readAllBytes()).order(ByteOrder.LITTLE_ENDIAN);
                if (data.remaining() != n * 3) throw new IOException("Bad size of " + l.surface.file());
                for (int i = 0; i < n; i++) {
                    h[i] = (float) (data.getShort() / l.surface.heightScale());
                    m[i] = data.get();
                }
            }
            return new Park(l.surface, h, m, l.rails, l.points, l.boxes, l.paths);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static InputStream resource(String name) {
        return Objects.requireNonNull(Park.class.getResourceAsStream("/" + name), name);
    }

    private int cell(double x, double z) {
        int i = (int) Math.floor((x - surface.origin()[0]) / surface.spacing() + .5);
        int j = (int) Math.floor((z - surface.origin()[1]) / surface.spacing() + .5);
        return i < 0 || j < 0 || i >= surface.size()[0] || j >= surface.size()[1] ? -1 : j * surface.size()[0] + i;
    }

    int material(double x, double z) {
        int c = cell(x, z);
        return c < 0 ? out : materials[c];
    }

    /** True where wheels may go: not a wall, not the walking area, not outside. */
    boolean rideable(double x, double z) {
        int m = material(x, z);
        return m != wall && m != out;
    }

    /**
     * True if a board at height {@code y} may be here. The survey also marks the narrow tops of the jump lips as walls:
     * from below they are, but whoever arrives at their level or above rides over them.
     */
    boolean free(double x, double z, double y) {
        int c = cell(x, z);
        if (c < 0 || materials[c] == out) return false;
        return materials[c] != wall || heights[c] >= LIP && y >= heights[c] - .3;
    }

    /** Wheel contact height. Blends the four nearest samples on a slope and keeps the edges of walls and steps sharp. */
    double height(double x, double z) {
        int near = cell(x, z);
        if (near < 0) return Double.NaN;
        double fx = (x - surface.origin()[0]) / surface.spacing(), fz = (z - surface.origin()[1]) / surface.spacing();
        int w = surface.size()[0], i = (int) Math.floor(fx), j = (int) Math.floor(fz);
        if (i < 0 || j < 0 || i + 1 >= w || j + 1 >= surface.size()[1]) return heights[near];
        int a = j * w + i, b = a + 1, c = a + w, d = c + 1;
        boolean slope = false;
        double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
        for (int k : new int[]{a, b, c, d}) {
            if (materials[k] == wall || materials[k] == out) return heights[near];
            slope |= materials[k] == ramp;
            lo = Math.min(lo, heights[k]);
            hi = Math.max(hi, heights[k]);
        }
        double step = slope ? RAMP_STEP : FLOOR_STEP;
        if (hi - lo > step * 1.6 || Math.abs(heights[a] - heights[b]) > step || Math.abs(heights[c] - heights[d]) > step
                || Math.abs(heights[a] - heights[c]) > step || Math.abs(heights[b] - heights[d]) > step) return heights[near];
        double u = fx - i, v = fz - j;
        return (heights[a] * (1 - u) + heights[b] * u) * (1 - v) + (heights[c] * (1 - u) + heights[d] * u) * v;
    }

    /** Rise per metre at (x, z) along the unit direction (dx, dz), read on the near side of an edge. */
    double slope(double x, double z, double dx, double dz) {
        double r = .16, h = height(x, z);
        double f = rideable(x + dx * r, z + dz * r) ? height(x + dx * r, z + dz * r) - h : Double.NaN;
        double b = rideable(x - dx * r, z - dz * r) ? h - height(x - dx * r, z - dz * r) : Double.NaN;
        boolean okF = Math.abs(f) < .42, okB = Math.abs(b) < .42; // NaN fails both
        if (okF && okB) return (f + b) / (2 * r);
        return okF ? f / r : okB ? b / r : 0;
    }

    boolean inside(String box, double x, double y, double z) {
        double[] b = boxes.get(box);
        return b != null && x >= b[0] && y >= b[1] && z >= b[2] && x < b[3] && y < b[4] && z < b[5];
    }

    double[] point(String name) {
        return Objects.requireNonNull(points.get(name), name);
    }
}
