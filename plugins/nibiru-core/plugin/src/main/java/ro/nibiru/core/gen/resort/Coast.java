package ro.nibiru.core.gen.resort;

import ro.nibiru.core.gen.site.*;
import ro.nibiru.core.gen.tex.*;

import static ro.nibiru.core.gen.site.Draw.*;
import static ro.nibiru.core.gen.site.SiteMap.*;

/** The old rectangle is read-only except for air above the two street easements. */
public final class Coast {
    public static final int WEST = -768, EAST = 719, NORTH = -720, SOUTH = 799;
    private static final Mix DRY = Mix.of("sand", 78, "sandstone", 12, "smooth_sandstone", 10).clump(.86, 5);
    private static final Mix LAGOON = Mix.of("sand", 67, "smooth_sandstone", 20, "calcite", 13).clump(.9, 7);
    private static final Mix REEF = Mix.of("prismarine", 40, "clay", 35, "sandstone", 25).clump(.95, 14);
    private final VoxelBuffer out = new VoxelBuffer();

    private Coast() {}

    public static VoxelBuffer build() {
        Coast coast = new Coast();
        for (int z = NORTH; z <= SOUTH; z++)
            for (int x = WEST; x <= EAST; x++)
                if (!Terrain.inside(x, z)) coast.column(x, z);
        ShoreLife.build(coast.out);
        coast.streets();
        Connect.apply(coast.out);
        return coast.out;
    }

    static boolean plot(int x, int z) {
        if (z < 236 || z > 372) return false;
        if (x >= -90 && x <= 110) return true;
        if (x < 114 || x > 230) return false;
        return z >= 300 || z <= 296 && (x <= 160 || x >= 164);
    }

    // Distance from the union of two footprints gives the headlands a rounded toe.
    static double distance(int x, int z) {
        double old = Math.hypot(Math.max(0, Math.max(MIN_X - x, x - 245)),
                Math.max(0, Math.max(MIN_Z - z, z - MAX_Z)));
        double newTown = Math.hypot(Math.max(0, Math.max(-100 - x, x - 230)),
                Math.max(0, Math.max(230 - z, z - 372)));
        return Math.min(old, newTown);
    }

    static double shore(int x, int z, double d) {
        double width = 39 + 36 * Noise.fbm(102, x, z, 63) + 6 * Noise.value(24, x, z, 6);
        // Meet the last sand and glass columns on the live north and south borders.
        if (x > 243) {
            double blend = Math.clamp((z < MIN_Z ? MIN_Z - z : z - MAX_Z) / 42.0, 0, 1);
            return (d - width) * blend + (x - (z < MIN_Z ? 306 : 275)) * (1 - blend);
        }
        return d - width;
    }

    private void column(int x, int z) {
        double d = distance(x, z);
        double surf = shore(x, z, d);
        if (surf >= 0) {
            // Compress the remote seabed beyond the reef. Hold the water in at the far border.
            int depth = Math.min(6, 1 + (int)(surf / 5));
            if (surf > 90) depth = Math.max(2, 6 - (int)((surf - 90) / 8));
            int bed = 78 - depth;
            boolean rim = x == WEST || x == EAST || z == NORTH || z == SOUTH;
            if (surf < 130) out.set(x, bed - 1, z, "minecraft:sandstone");
            out.set(x, bed, z, depth < 5 && surf < 50 ? LAGOON : REEF);
            for (int y = bed + 1; y <= 78; y++)
                out.set(x, y, z, rim ? "minecraft:barrier" : "minecraft:water");
            if (surf > 6 && surf < 65 && Noise.value(91, x, z, 5) > .67) {
                double r = Noise.hash(73, x, z);
                if (r < .46) out.set(x, bed + 1, z, "minecraft:seagrass");
                else if (r < .50) out.set(x, bed + 1, z, "minecraft:sea_pickle[pickles=3,waterlogged=true]");
            }
            return;
        }
        if (d == 0) {
            out.set(x, 78, z, "minecraft:dirt");
            out.set(x, 79, z, plot(x, z) ? "minecraft:grass_block" : street(x, z));
            return;
        }
        int y = surf > -3 ? 78 : 79;
        out.set(x, y - 1, z, "minecraft:sandstone");
        if (d >= 8 && d <= 14) {
            out.set(x, y, z, d < 9 || d >= 13 ? "minecraft:stripped_spruce_wood"
                    : ((x + z) % 12 == 0 ? "minecraft:bamboo_mosaic" : "minecraft:birch_planks"));
            return;
        }
        // Windward ridges are behind the bathing strip. Keep the piers and bar decks level.
        boolean ridge = d > 16 && d < 32 && surf < -9 && ShoreLife.dune(x, z);
        if (ridge) {
            double h = (1 - Math.abs(d - 24) / 8) * (Noise.fbm(86, x, z, 13) * 6 - 1);
            for (int i = 0; i < (int)h; i++) out.set(x, y++, z, "minecraft:sandstone");
            if (Noise.value(42, x, z, 6) > .53 && Noise.hash(75, x, z) < .32)
                out.set(x, y + 1, z, Noise.hash(33, x, z) < .7 ? "minecraft:short_dry_grass" : "minecraft:tall_dry_grass");
        }
        out.set(x, y, z, surf > -4 ? Palettes.WET_SAND : DRY);
    }

    static String street(int x, int z) {
        int across = z <= 235 ? Math.abs(z - 233) : z >= 297 && z <= 299 ? Math.abs(z - 298)
                : Math.min(Math.abs(x - 112), Math.abs(x - 162));
        if (across == 2) return "minecraft:warped_planks";
        if (across == 1) return "minecraft:cherry_planks";
        if (across == 0 && Math.floorMod(x + z, 6) < 2) return "minecraft:yellow_concrete";
        return "minecraft:smooth_sandstone";
    }

    private void streets() {
        // The middle stays at grade. A string of coloured portals leaves the existing x=191 fence intact.
        for (int z : new int[]{150, 164, 178, 201, 215, 229}) {
            for (int x : new int[]{192, 200}) {
                box(out, x, 80, z, x, 84, z, "stripped_birch_log");
                out.set(x, 85, z, "minecraft:ochre_froglight");
                out.set(x, 86, z, "minecraft:warped_slab");
            }
            for (int x = 193; x <= 199; x++) {
                out.set(x, 85, z, "minecraft:iron_chain[axis=x]");
                if (x % 2 == 0) out.set(x, 84, z, x == 196 ? "minecraft:lantern[hanging=true]"
                        : z % 4 == 0 ? "minecraft:pink_wool" : "minecraft:cyan_wool");
            }
        }
        // Keep the meadow. The beach street runs along its southern edge, with a pergola and seats.
        // Gaps in the original wildflowers and tall grass, surveyed on the 26.4 world copy.
        int[][] bays = {{-94,227}, {-83,224}, {-63,225}, {-48,226}, {-32,227}, {-16,227},
                {0,226}, {16,228}, {32,227}, {48,227}, {64,228}, {79,228}};
        for (int n = 0; n < bays.length; n++) {
            int x = bays[n][0], z = bays[n][1];
            for (int dx : new int[]{0, 6}) {
                box(out, x + dx, 80, z, x + dx, 83, z, "stripped_jungle_log");
                out.set(x + dx, 84, z, "minecraft:ochre_froglight");
            }
            String stripe = n % 2 == 0 ? "pink_wool" : "orange_wool";
            for (int i = -1; i <= 7; i++)
                box(out, x+i, 85, z-1, x+i, 85, z+2, i % 2 == 0 ? "white_wool" : stripe);
            box(out, x+1, 80, z, x+5, 80, z, "bamboo_stairs[facing=north]");
        }
        for (int x : new int[]{-85,-68,-53,-37,-22,-5,11,26,42,59,75,83})
            Trees.palm(out, x, 222, 9 + Math.floorMod(x, 5), 260, x);
        // Keep two of three paving rows clear past each lamp.
        for (int x : new int[]{112, 162}) {
            for (int z = 244; z <= (x == 112 ? 372 : 296); z += 13) {
                box(out, x-1, 80, z, x-1, 83, z, "bamboo_fence");
                out.set(x-1, 84, z, "minecraft:verdant_froglight");
                out.set(x-1, 85, z, "minecraft:cherry_slab");
            }
        }
    }
}
