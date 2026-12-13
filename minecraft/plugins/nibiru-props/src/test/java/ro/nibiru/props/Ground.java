package ro.nibiru.props;

import com.google.gson.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import org.bukkit.configuration.file.YamlConfiguration;
import org.joml.Matrix4d;
import org.joml.Vector3d;
import ro.nibiru.core.gen.site.*;

/** The festival ground exactly as the world generator builds it, and the models' cubes. */
final class Ground {
  /** Corners of one model cube, in blocks and in the model's own axes. */
  record Cube(Vector3d[] corners) {}

  /** World bounds of one cube of a placed prop. */
  record Box(double x0, double y0, double z0, double x1, double y1, double z1) {
    boolean hits(Box o, double slack) {
      return x0 + slack < o.x1 && o.x0 + slack < x1 && y0 + slack < o.y1 && o.y0 + slack < y1 && z0 + slack < o.z1 && o.z0 + slack < z1;
    }

    Box and(Box o) {
      return new Box(
          Math.min(x0, o.x0), Math.min(y0, o.y0), Math.min(z0, o.z0), Math.max(x1, o.x1), Math.max(y1, o.y1), Math.max(z1, o.z1));
    }
  }

  static final int FLOOR = 80;
  static final File MAP = map();
  static final Site SITE = site();
  static final Map<String, List<Cube>> MODELS = models();

  /** The repo keeps the official map cropped to the site. SiteMap wants it at its full width. */
  private static File map() {
    try {
      var full = new BufferedImage(3840, 2016, BufferedImage.TYPE_INT_RGB);
      full.getGraphics().drawImage(ImageIO.read(new File("../../references/maps/nibiru-site-2026.png")), 3840 - 2346, 0, null);
      File f = File.createTempFile("map", ".png");
      f.deleteOnExit();
      ImageIO.write(full, "png", f);
      return f;
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static Site site() {
    try {
      return SiteBuilder.build(MAP);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  static YamlConfiguration yaml(String resource) {
    return YamlConfiguration.loadConfiguration(new InputStreamReader(Ground.class.getResourceAsStream("/" + resource)));
  }

  static String block(int x, int y, int z) {
    String s = SITE.out.get(x, y, z);
    return s == null ? Swap.AIR : s;
  }

  /** Things a player walks through and a model may stand in. */
  static boolean open(String state) {
    String m = Swap.material(state);
    return m.equals(Swap.AIR)
        || m.matches("minecraft:(short_grass|tall_grass|fern|large_fern|.*_tulip|poppy|dandelion|cornflower|allium|azure_bluet|oxeye_daisy"
            + "|lily_of_the_valley|pink_petals|wildflowers|bush|dead_bush|short_dry_grass|tall_dry_grass|firefly_bush|leaf_litter|.*_carpet)");
  }

  static List<Box> boxes(Prop p) {
    return MODELS.get(p.model()).stream()
        .map(
            c -> {
              var at = Arrays.stream(c.corners).map(v -> p.at(v.x, v.y, v.z)).toList();
              double[] lo = at.getFirst().clone(), hi = lo.clone();
              for (double[] v : at)
                for (int i = 0; i < 3; i++) {
                  lo[i] = Math.min(lo[i], v[i]);
                  hi[i] = Math.max(hi[i], v[i]);
                }
              return new Box(lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]);
            })
        .toList();
  }

  private static Map<String, List<Cube>> models() {
    var out = new TreeMap<String, List<Cube>>();
    try (var files = Files.walk(Path.of("../../models"))) {
      for (Path f : files.filter(f -> f.toString().endsWith(".bbmodel")).toList()) {
        JsonObject m = JsonParser.parseString(Files.readString(f)).getAsJsonObject();
        var elements = byId(m.getAsJsonArray("elements"));
        var groups = m.has("groups") ? byId(m.getAsJsonArray("groups")) : Map.<String, JsonObject>of();
        var cubes = new ArrayList<Cube>();
        for (JsonElement n : m.getAsJsonArray("outliner")) walk(n, new Matrix4d(), elements, groups, cubes);
        out.put(f.getFileName().toString().replace(".bbmodel", ""), cubes);
      }
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return out;
  }

  private static Map<String, JsonObject> byId(JsonArray a) {
    var out = new HashMap<String, JsonObject>();
    for (JsonElement e : a) out.put(e.getAsJsonObject().get("uuid").getAsString(), e.getAsJsonObject());
    return out;
  }

  private static void walk(
      JsonElement node, Matrix4d to, Map<String, JsonObject> elements, Map<String, JsonObject> groups, List<Cube> out) {
    if (node.isJsonPrimitive()) {
      JsonObject e = elements.get(node.getAsString());
      if (e == null || !e.has("from")) return;
      Matrix4d m = turn(to, e);
      double[] a = vec(e, "from"), b = vec(e, "to");
      var corners = new Vector3d[8];
      for (int i = 0; i < 8; i++)
        corners[i] = m.transformPosition(new Vector3d((i & 1) == 0 ? a[0] : b[0], (i & 2) == 0 ? a[1] : b[1], (i & 4) == 0 ? a[2] : b[2])).div(16);
      out.add(new Cube(corners));
    } else {
      JsonObject n = node.getAsJsonObject(), g = n.has("origin") ? n : groups.get(n.get("uuid").getAsString());
      for (JsonElement c : n.getAsJsonArray("children")) walk(c, turn(to, g), elements, groups, out);
    }
  }

  private static Matrix4d turn(Matrix4d to, JsonObject o) {
    double[] c = vec(o, "origin"), r = vec(o, "rotation");
    return new Matrix4d(to)
        .translate(c[0], c[1], c[2])
        .rotateZYX(Math.toRadians(r[2]), Math.toRadians(r[1]), Math.toRadians(r[0]))
        .translate(-c[0], -c[1], -c[2]);
  }

  private static double[] vec(JsonObject o, String key) {
    var out = new double[3];
    if (o.has(key)) for (int i = 0; i < 3; i++) out[i] = o.getAsJsonArray(key).get(i).getAsDouble();
    return out;
  }
}
