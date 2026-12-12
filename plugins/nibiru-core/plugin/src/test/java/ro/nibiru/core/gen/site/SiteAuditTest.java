package ro.nibiru.core.gen.site;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static ro.nibiru.core.gen.site.Connect.*;
import static ro.nibiru.core.gen.site.SiteMap.*;

/** Audits the real final buffer, including late greenery and the UI's own coordinates. */
class SiteAuditTest {
    private static final Path ROOT = Path.of("../../..");
    private static final int Y = Draw.GROUND + 1;
    private static final Set<String> SOIL = Set.of("dirt", "grass_block", "coarse_dirt", "podzol", "rooted_dirt", "moss_block");
    private static final Set<String> HERBS = Set.of("short_grass", "tall_grass", "fern", "bush", "poppy", "dandelion",
            "cornflower", "oxeye_daisy", "azure_bluet", "allium", "pink_tulip", "white_tulip", "lily_of_the_valley", "wildflowers");
    private final Map<String, State> types = new HashMap<>();
    private final Map<String, Integer> counts = new TreeMap<>();
    private final Map<String, List<String>> examples = new TreeMap<>();
    private final Map<Integer, String> owners = new HashMap<>();
    private final Set<Integer> structure = new LinkedHashSet<>();
    private VoxelBuffer out;

    private void failAt(String issue, int x, int y, int z, String detail) {
        counts.merge(issue, 1, Integer::sum);
        var list = examples.computeIfAbsent(issue, k -> new ArrayList<>());
        if (list.size() < 12) list.add(detail + " @ " + x + "," + y + "," + z);
    }

    private static int key(int x, int y, int z) {
        return y << 20 | (z - MIN_Z + 32) << 10 | (x - MIN_X + 32);
    }

    private void write(String object, int x, int y, int z, String state) {
        int pos = key(x, y, z);
        String old = state.equals(VoxelBuffer.AIR) ? owners.remove(pos) : owners.put(pos, object);
        if (old != null && !old.equals(object))
            failAt(old.startsWith("tree ") || object.startsWith("tree ") ? "cut tree" : "overlap", x, y, z, old + " / " + object);
    }

    private State at(int x, int y, int z) {
        String raw = out.get(x, y, z);
        return types.computeIfAbsent(raw == null ? VoxelBuffer.AIR : raw, State::new);
    }

    private static boolean empty(State b) { return b.name.equals("air") || b.name.equals("water"); }

    private void cell(int x, int y, int z, int id) {
        if (y < Y - 3) return;
        State b = at(x, y, z);
        if (empty(b)) return;
        String n = b.name;
        if (y >= Y) structure.add(key(x, y, z));
        if (y < Y && !n.startsWith("kelp") && !n.equals("seagrass")) return;
        State below = at(x, y - 1, z), above = at(x, y + 1, z);
        String owner = owners.get(key(x, y, z));
        if ((b.pane || b.fence) && !b.get("north").equals("true") && !b.get("south").equals("true")
                && !b.get("east").equals("true") && !b.get("west").equals("true")
                && empty(above) && !(below.pane || below.fence)) {
            // Diagonal spokes of the legacy wheel and segmented crowd barriers
            // have explicit owners. They are replaced by independent generators.
            if (!"ferrisWheel".equals(owner) && !"arena".equals(owner))
                failAt("isolated post", x, y, z, n + "/" + owner);
        }
        boolean ok = true;
        if (n.equals("tall_grass") && b.get("half").equals("upper")) ok = below.name.equals(n) && below.get("half").equals("lower");
        else if (HERBS.contains(n)) ok = SOIL.contains(below.name) && (!n.equals("tall_grass") || above.name.equals(n) && above.get("half").equals("upper"));
        else if (n.endsWith("dry_grass") || n.equals("dead_bush")) ok = SOIL.contains(below.name) || below.name.equals("sand");
        else if (n.equals("seagrass") || n.startsWith("kelp")) ok = below.has(4) || below.name.equals("kelp_plant");
        else if (n.equals("cocoa")) ok = at(x + DX[b.facing()], y, z + DZ[b.facing()]).name.contains("jungle");
        else if (n.equals("ladder") || n.endsWith("wall_torch") || n.endsWith("_wall_sign")) {
            int f = b.facing();
            ok = at(x - DX[f], y, z - DZ[f]).has(f);
        } else if (n.endsWith("_wall_hanging_sign")) {
            int d = (b.facing() + 1) % 4;
            ok = at(x + DX[d], y, z + DZ[d]).has(d ^ 2) || at(x - DX[d], y, z - DZ[d]).has(d);
        } else if (n.endsWith("_hanging_sign")) ok = above.has(12);
        else if (n.endsWith("_sign") || n.endsWith("torch")) ok = below.has(11);
        else if (n.endsWith("lantern") && !n.equals("sea_lantern") && !n.equals("jack_o_lantern"))
            ok = b.get("hanging").equals("true") ? above.has(12) : below.has(11);
        else if (n.endsWith("_carpet") || n.equals("leaf_litter") || n.equals("rail")) ok = !empty(below);
        else if (n.endsWith("_door")) {
            boolean base = b.get("half").equals("lower");
            State other = base ? above : below;
            ok = other.name.equals(n) && !other.get("half").equals(b.get("half")) && b.facing() == other.facing() && (!base || below.has(4));
        } else if (n.endsWith("_bed")) {
            int d = b.facing() ^ (b.get("part").equals("foot") ? 0 : 2);
            State other = at(x + DX[d], y, z + DZ[d]);
            ok = other.name.equals(n) && b.facing() == other.facing() && !b.get("part").equals(other.get("part")) && !empty(below);
        }
        if (!ok) failAt("unsupported " + n, x, y, z, below.name + "/" + owner);
    }

    /** Corner contact counts for voxel sculptures and diagonal palm fronds.
     * Thin attachments still have to pass their individual support rules. */
    private void floating() {
        var queue = new ArrayDeque<Integer>();
        while (!structure.isEmpty()) {
            int seed = structure.iterator().next();
            structure.remove(seed);
            queue.add(seed);
            int size = 0;
            boolean rooted = false;
            while (!queue.isEmpty()) {
                int p = queue.removeFirst();
                size++;
                if ((p >> 20) == Y && !empty(at((p & 1023) + MIN_X - 32, Y - 1, ((p >> 10) & 1023) + MIN_Z - 32))) rooted = true;
                for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
                    int next = p + (dy << 20) + (dz << 10) + dx;
                    if (structure.remove(next)) queue.add(next);
                }
            }
            if (!rooted) failAt("floating component", (seed & 1023) + MIN_X - 32, seed >> 20, ((seed >> 10) & 1023) + MIN_Z - 32, size + "/" + owners.get(seed));
        }
    }

    private boolean passable(int x, int z) {
        return at(x, Y - 1, z).has(4) && at(x, Y, z).has(13) && at(x, Y + 1, z).has(13);
    }

    private void routes() throws Exception {
        var queue = new ArrayDeque<Integer>();
        boolean[][] seen = new boolean[Terrain.W][Terrain.H];
        queue.add(key(-300, 0, -246));
        while (!queue.isEmpty()) {
            int p = queue.removeFirst(), x = (p & 1023) + MIN_X - 32, z = (p >> 10) + MIN_Z - 32;
            if (!Terrain.inside(x, z) || seen[x - MIN_X][z - MIN_Z] || !passable(x, z)) continue;
            seen[x - MIN_X][z - MIN_Z] = true;
            for (int d = 0; d < 4; d++) queue.add(key(x + DX[d], 0, z + DZ[d]));
        }
        String yaml = Files.readString(ROOT.resolve("plugins/nibiru-ui/src/main/resources/festival.yml"));
        var places = Pattern.compile("at: \\[([-.0-9]+), (\\d+), ([-.0-9]+),").matcher(yaml.substring(yaml.indexOf("places:"), yaml.indexOf("tour:")));
        int total = 0;
        while (places.find()) {
            int x = (int)Math.floor(Double.parseDouble(places.group(1))), z = (int)Math.floor(Double.parseDouble(places.group(3)));
            assertEquals(Y, Integer.parseInt(places.group(2)));
            if (!out.isEmpty(x, Y, z) || !out.isEmpty(x, Y + 1, z) || !at(x, Y - 1, z).has(4))
                failAt("teleport", x, Y, z, at(x,Y,z).name);
            if (!seen[x - MIN_X][z - MIN_Z]) failAt("unreachable", x, Y, z, "UI");
            total++;
        }
        assertEquals(20, total);
        // Beyond the advertised stops, walk through the actual gateways, into
        // both sides of each net, and through the maze to the far opening.
        for (int[] p : new int[][]{{-99,-129},{-75,-131},{-65,-131},{-75,-119},{-65,-119},
                {-269,-72},{74,-44},{72,46},{172,140},{130,71},{229,-127},{-308,-96},
                {-258,142},{-266,-187},{62,102},{97,134},{-186,-202},{-30,-197}})
            if (!seen[p[0] - MIN_X][p[1] - MIN_Z]) failAt("unreachable", p[0], Y, p[1], "interior");
        for (int[] p : new int[][]{{-328,-246,1,0,28},{214,176,0,-1,20},{74,-20,0,-1,14},
                {-98,-144,0,1,13},{-269,-52,0,-1,10},{129,52,0,1,9},{229,-109,0,-1,7},
                {-308,-76,0,-1,8},{57,102,1,0,6},{-258,158,0,-1,10}}) {
            for (int i = 0; i <= p[4]; i++) {
                int x = p[0] + i * p[2], z = p[1] + i * p[3];
                if (!passable(x,z)) { failAt("blocked approach", x, Y, z, at(x,Y,z).name); break; }
            }
        }
    }

    @Test void festival() throws Exception {
        BufferedImage map = new BufferedImage(3840, 2016, BufferedImage.TYPE_INT_RGB);
        var crop = ImageIO.read(ROOT.resolve("references/maps/nibiru-site-2026.png").toFile());
        map.getRaster().setRect(1494, 0, crop.getRaster());
        out = SiteBuilder.build(new SiteMap(map), this::write).out;
        out.forEach(this::cell);
        floating();
        routes();
        System.out.println("Site audit " + counts);
        assertTrue(counts.isEmpty(), () -> counts + "\n" + examples);
    }
}
