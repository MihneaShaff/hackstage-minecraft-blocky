package ro.nibiru.circus;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Mannequin;
import org.bukkit.util.BoundingBox;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/** Looks at the real blocks under and around every beach scene: {@code /nebuniru circus check}. Main thread. */
final class Check {

    /** Plain beach. Anything else under a scene is a path, a floor or somebody's build. */
    private static final Set<Material> BEACH = EnumSet.of(Material.SAND, Material.RED_SAND, Material.SANDSTONE, Material.SMOOTH_SANDSTONE);
    /** Where the zipline lets people down (docs/COAST.md), with a block to spare. */
    private static final BoundingBox LANDING = new BoundingBox(199, 0, 372, 216, 320, 416);
    private static final double ROOM = .6;
    private static final int SEARCH = 12;

    private final Stage stage;
    private final List<Layout.Model> models;
    private final Map<String, Footprint> sizes;

    Check(Stage stage, List<Layout.Model> models, Map<String, Footprint> sizes) {
        this.stage = stage;
        this.models = models;
        this.sizes = sizes;
    }

    /** Loads the chunks first, then reports one line per bad place and a summary. */
    void run(Consumer<String> say) {
        next(0, new int[1], say);
    }

    private void next(int i, int[] bad, Consumer<String> say) {
        if (i == models.size()) {
            say.accept("Verificat: " + models.size() + " locuri, " + bad[0] + " de mutat.");
            return;
        }
        Layout.Model m = models.get(i);
        int cx = (int) Math.floor(m.at()[0]) >> 4, cz = (int) Math.floor(m.at()[2]) >> 4;
        List<CompletableFuture<?>> chunks = new ArrayList<>();
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) chunks.add(stage.world.getChunkAtAsync(cx + a, cz + b));
        CompletableFuture.allOf(chunks.toArray(CompletableFuture[]::new)).thenRun(() -> stage.later(1, () -> {
            Set<String> wrong = problems(m, m.at()[0], m.at()[2]);
            if (!wrong.isEmpty()) {
                bad[0]++;
                double[] to = better(m);
                say.accept(m.id() + " " + m.at()[0] + " " + m.at()[1] + " " + m.at()[2] + ": " + String.join(", ", wrong)
                        + (to == null ? " | niciun loc bun la " + SEARCH + " blocuri" : " | muta la " + to[0] + " " + m.at()[1] + " " + to[1]));
            }
            next(i + 1, bad, say);
        }));
    }

    /** One model where somebody stands, facing where they look (rounded to a quarter turn). */
    void here(String id, Location at, Consumer<String> say) {
        double yaw = Math.round(at.getYaw() / 90.0) * 90;
        Layout.Model m = new Layout.Model(id, new double[]{Math.floor(at.getX()) + .5, Math.floor(at.getY()), Math.floor(at.getZ()) + .5}, yaw);
        Set<String> wrong = problems(m, m.at()[0], m.at()[2]);
        say.accept(id + " aici: " + (wrong.isEmpty() ? "loc bun" : String.join(", ", wrong)));
    }

    private double[] better(Layout.Model m) {
        double[] best = null;
        double far = SEARCH + 1;
        for (int a = -SEARCH; a <= SEARCH; a++)
            for (int b = -SEARCH; b <= SEARCH; b++) {
                double d = Math.hypot(a, b);
                if (d < far && problems(m, m.at()[0] + a, m.at()[2] + b).isEmpty()) {
                    far = d;
                    best = new double[]{m.at()[0] + a, m.at()[2] + b};
                }
            }
        return best;
    }

    private Set<String> problems(Layout.Model m, double x, double z) {
        Set<String> wrong = new TreeSet<>();
        Footprint size = sizes.get(m.id());
        if (size == null) return Set.of("model necunoscut");
        int y = (int) Math.floor(m.at()[1]);
        double yaw = m.yaw();
        for (var s : size.cover(x, z, yaw, ROOM)) {
            Block ground = block(s, y - 1);
            if (!ground.isSolid()) wrong.add("fara pamant sub el (" + name(ground) + ")");
            else if (!BEACH.contains(ground.getType())) wrong.add("pe drum sau podea (" + name(ground) + ")");
            if (LANDING.contains(s.x(), y, s.z())) wrong.add("pe aterizarea tirolienei");
        }
        for (var s : size.cover(x, z, yaw, 0))
            for (int h = 0; h < Math.ceil(size.height()); h++) {
                Block b = block(s, y + h);
                if (!b.isEmpty()) wrong.add("bloc inauntru (" + name(b) + ")");
            }
        // Room to walk up to a door, a point people are sent to, somebody else's game.
        for (int a = -4; a <= 4; a++)
            for (int b = -4; b <= 4; b++)
                for (int h = 0; h <= 2; h++) {
                    Material t = stage.world.getBlockAt((int) Math.floor(x) + a, y + h, (int) Math.floor(z) + b).getType();
                    if (Tag.DOORS.isTagged(t) || Tag.FENCE_GATES.isTagged(t)) wrong.add("langa o usa");
                }
        Location at = stage.at(x, y, z);
        for (var p : stage.api.points().list()) {
            Location l = p.toLocation().orElse(null);
            if (l != null && l.getWorld() == stage.world && l.distanceSquared(at) < 20) wrong.add("pe punctul " + p.id());
        }
        for (Entity e : stage.world.getNearbyEntities(at, 4, 3, 4, e -> e instanceof Interaction || e instanceof Mannequin))
            if (!stage.ours(e)) wrong.add("langa alt joc sau personaj");
        for (Layout.Model o : models) {
            if (o == m || Math.abs(o.at()[0] - x) > 8 || Math.abs(o.at()[2] - z) > 8) continue;
            Set<Long> cells = new java.util.HashSet<>();
            for (var s : sizes.get(o.id()).cover(o.at()[0], o.at()[2], o.yaw(), ROOM)) cells.add(cell(s));
            if (size.cover(x, z, yaw, 0).stream().anyMatch(s -> cells.contains(cell(s)))) wrong.add("peste " + o.id());
        }
        return wrong;
    }

    private static long cell(Footprint.Spot s) {
        return (long) Math.floor(s.x()) << 32 ^ (long) Math.floor(s.z()) & 0xffffffffL;
    }

    private Block block(Footprint.Spot s, int y) {
        return stage.world.getBlockAt((int) Math.floor(s.x()), y, (int) Math.floor(s.z()));
    }

    private static String name(Block b) {
        return b.getType().getKey().getKey();
    }

    static Map<String, Footprint> sizes(org.bukkit.configuration.ConfigurationSection yml) {
        Map<String, Footprint> out = new HashMap<>();
        for (String id : yml.getKeys(false)) {
            List<Double> b = yml.getDoubleList(id + ".size");
            out.put(id, new Footprint(b.get(0), b.get(1), b.get(2), b.get(3), b.get(4)));
        }
        return out;
    }
}
