package ro.nibiru.core.gen.site;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Neighbour-derived geometry for physics-free pastes. Directions run clockwise from north. */
public final class Connect {
    static final String[] DIR = {"north", "east", "south", "west", "up", "down"};
    static final int[] DX = {0, 1, 0, -1}, DZ = {-1, 0, 1, 0};
    private static final Map<String, Schema> BLOCKS = load();
    private final Map<String, State> cache = new HashMap<>();
    private final VoxelBuffer out;

    // See tools/vanilla-faces. Bits 0..5 are full support, 6..10 cover the wall
    // arms and post from above, 11..12 are centre support, 13 is empty collision.
    private record Schema(Map<String, List<String>> properties, int[] masks) {}

    private static Map<String, Schema> load() {
        var result = new HashMap<String, Schema>();
        var resource = Objects.requireNonNull(Connect.class.getResourceAsStream("/vanilla-faces.txt"));
        try (var reader = new BufferedReader(new InputStreamReader(resource, StandardCharsets.UTF_8))) {
            for (String line : reader.lines().toList()) {
                String[] parts = line.split("[|]");
                var properties = new LinkedHashMap<String, List<String>>();
                if (!parts[1].isEmpty()) for (String pair : parts[1].split(";")) {
                    int eq = pair.indexOf('=');
                    properties.put(pair.substring(0, eq), List.of(pair.substring(eq + 1).split(",")));
                }
                var schema = new Schema(properties, Arrays.stream(parts[2].split(",")).mapToInt(Integer::parseInt).toArray());
                for (String name : parts[0].split(",")) result.put(name, schema);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return result;
    }

    static final class State {
        final String name;
        final Map<String, String> values = new TreeMap<>();
        final int mask;
        final boolean pane, fence, gate, wall, stairs, chain, rod;

        State(String raw) {
            int bracket = raw.indexOf('[');
            name = raw.substring(raw.startsWith("minecraft:") ? 10 : 0, bracket < 0 ? raw.length() : bracket);
            Schema schema = BLOCKS.get(name);
            if (schema == null) throw new IllegalArgumentException("Unknown 26.4 block " + raw);
            if (bracket >= 0) for (String pair : raw.substring(bracket + 1, raw.length() - 1).split(",")) {
                String[] p = pair.split("=");
                if (!schema.properties.getOrDefault(p[0], List.of()).contains(p[1]))
                    throw new IllegalArgumentException("Invalid 26.4 state " + raw);
                values.put(p[0], p[1]);
            }
            int index = 0;
            if (schema.masks.length > 1) for (var entry : schema.properties.entrySet()) {
                List<String> options = entry.getValue();
                index = index * options.size() + options.indexOf(values.getOrDefault(entry.getKey(), options.getFirst()));
            }
            mask = schema.masks[index];
            pane = name.endsWith("_bars") || name.endsWith("_pane");
            fence = name.endsWith("_fence");
            gate = name.endsWith("_fence_gate");
            wall = name.endsWith("_wall");
            stairs = name.endsWith("_stairs");
            chain = name.endsWith("_chain");
            rod = name.equals("end_rod") || name.endsWith("lightning_rod");
        }

        boolean has(int bit) { return (mask & (1 << bit)) != 0; }
        String get(String key) { return values.getOrDefault(key, BLOCKS.get(name).properties.get(key).getFirst()); }
        int facing() { return Arrays.asList(DIR).indexOf(get("facing")); }
        boolean exception() {
            return name.endsWith("_leaves") || name.endsWith("shulker_box") || switch (name) {
                case "barrier", "pumpkin", "carved_pumpkin", "jack_o_lantern", "melon" -> true;
                default -> false;
            };
        }
        boolean overridesPost() {
            return name.endsWith("_sign") && !name.endsWith("_hanging_sign") || name.endsWith("_banner")
                    || name.endsWith("_pressure_plate") || name.endsWith("_mushroom")
                    || name.endsWith("torch") && !name.contains("wall_") || name.equals("tripwire") || name.equals("cactus_flower");
        }
    }

    private Connect(VoxelBuffer out) { this.out = out; }

    private State at(int x, int y, int z) {
        String raw = out.get(x, y, z);
        return cache.computeIfAbsent(raw == null ? VoxelBuffer.AIR : raw, State::new);
    }

    public static void apply(VoxelBuffer out) {
        Connect pass = new Connect(out);
        List<Cell> shapes = new ArrayList<>(), rails = new ArrayList<>(), walls = new ArrayList<>();
        var palette = out.palette();
        State[] types = new State[palette.size()];
        for (int i = 1; i < types.length; i++) types[i] = pass.cache.computeIfAbsent(palette.get(i), State::new);
        out.forEach((x, y, z, id) -> {
            State b = types[id];
            if (b.stairs || b.gate || b.chain || b.rod) shapes.add(new Cell(x, y, z, b));
            else if (b.pane || b.fence) rails.add(new Cell(x, y, z, b));
            else if (b.wall) walls.add(new Cell(x, y, z, b));
        });
        shapes.forEach(pass::resolve);
        rails.forEach(pass::resolve);
        // A lower wall samples the completed collision shape and post of the wall above.
        walls.sort(Comparator.comparingInt(Cell::y).reversed());
        walls.forEach(pass::resolve);
    }

    private record Cell(int x, int y, int z, State b) {}

    private State side(Cell c, int d) { return at(c.x + DX[d], c.y, c.z + DZ[d]); }

    private void resolve(Cell c) {
        State b = c.b;
        var p = new TreeMap<>(b.values);
        if (b.stairs) p.put("shape", corner(c));
        else if (b.gate) {
            int d = (b.facing() + 1) % 4;
            p.put("in_wall", String.valueOf(side(c, d).wall || side(c, d ^ 2).wall));
        } else if (b.chain || b.rod) {
            // Placement properties, never overwritten when explicitly authored.
            String key = b.chain ? "axis" : "facing";
            if (p.containsKey(key)) return;
            boolean x = run(c, 1), z = run(c, 0);
            p.put(key, x == z ? (b.chain ? "y" : "up") : b.chain ? (x ? "x" : "z") : (x ? "east" : "south"));
        } else {
            State above = at(c.x, c.y + 1, c.z);
            int arms = 0, tall = 0;
            for (int d = 0; d < 4; d++) {
                State n = side(c, d);
                boolean gate = n.gate && (n.facing() & 1) != (d & 1);
                boolean joined = n.has(d ^ 2) && !n.exception();
                if (b.fence) joined |= gate || n.fence && b.name.equals("nether_brick_fence") == n.name.equals("nether_brick_fence");
                else joined |= n.pane || n.wall || b.wall && gate;
                if (joined) arms |= 1 << d;
                boolean high = joined && above.has(6 + d);
                if (high) tall |= 1 << d;
                p.put(DIR[d], b.wall ? (!joined ? "none" : high ? "tall" : "low") : String.valueOf(joined));
            }
            if (b.wall) {
                boolean symmetric = arms == 5 || arms == 10 || arms == 15;
                boolean pair = (tall & 5) == 5 || (tall & 10) == 10;
                boolean post = above.wall && above.get("up").equals("true") || !symmetric
                        || !pair && (above.overridesPost() || above.has(10));
                p.put("up", String.valueOf(post));
            }
        }
        var state = new StringJoiner(",", "minecraft:" + b.name + "[", "]");
        p.forEach((key, value) -> state.add(key + "=" + value));
        out.set(c.x, c.y, c.z, state.toString());
    }

    private boolean run(Cell c, int d) {
        for (int i : new int[]{d, d ^ 2}) {
            State n = side(c, i);
            if (c.b.chain ? n.chain : n.rod) return true;
        }
        return side(c, d).has(d ^ 2) && side(c, d ^ 2).has(d);
    }

    private String corner(Cell c) {
        int f = c.b.facing();
        for (boolean outer : new boolean[]{true, false}) {
            State turn = side(c, outer ? f : f ^ 2);
            if (!turn.stairs || !turn.get("half").equals(c.b.get("half")) || (turn.facing() & 1) == (f & 1)) continue;
            State guard = side(c, outer ? turn.facing() ^ 2 : turn.facing());
            if (guard.stairs && guard.facing() == f && guard.get("half").equals(c.b.get("half"))) continue;
            return (outer ? "outer_" : "inner_") + (turn.facing() == (f + 3) % 4 ? "left" : "right");
        }
        return "straight";
    }
}
