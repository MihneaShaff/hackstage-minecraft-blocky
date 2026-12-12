package ro.nibiru.core.gen.zones;

import ro.nibiru.core.gen.site.Draw;
import ro.nibiru.core.gen.site.Out;
import ro.nibiru.core.gen.site.Prop;
import ro.nibiru.core.gen.site.Site;
import ro.nibiru.core.gen.tex.Palettes;

import static ro.nibiru.core.gen.site.Draw.GROUND;
import static ro.nibiru.core.gen.zones.Kit.Y;

/**
 * Food Corner (official map stalls 1–48) and Berăria beer garden (zone C).
 * Zone accent per STYLE.md: pink + purple, warm lighting.
 */
public final class FoodCourt {

    private FoodCourt() {
    }

    static final String[] NAMES = {"SHAORMA", "PIZZA", "BURGER", "LANGOSI", "CLATITE", "GOGOSI", "PORUMB", "MICI",
            "KURTOS", "GELATO", "SUSHI", "TACOS", "WAFFLES", "FRESH", "COCKTAILS", "PASTA", "HOT DOG", "POKE",
            "SMOOTHIE", "COVRIGI", "FRIES", "KEBAB", "NOODLES", "CHURROS"};

    public static void build(Site s) {
        s.object("northRow");
        northRow(s);
        s.object("crescent");
        crescent(s);
        s.object("eastRow");
        eastRow(s);
        s.object("beerGarden");
        beerGarden(s);
    }

    /** Stalls 1–14: a straight street along the north promenade, counters facing south, string lights over the walk. */
    private static void northRow(Site s) {
        Out o = s.out;
        int front = -186, n = 1;
        // Service building behind the row (white, 1 floor, pink fascia).
        s.reserve(-146, -201, 78, -176);
        Kit.modern(o, -142, -200, 74, -192, 1, Palettes.PINK);
        for (int x = -138; x <= 70; x += 16, n++) Kit.stall(s, x, front, "south", n, NAMES[(n-1) % NAMES.length]);
        s.object("promenade");
        // Walk in front: warm paving band with tuff cross-bands, lamps + benches, string lights zig-zag.
        for (int x = -142; x <= 74; x++)
            for (int z = front + 1; z <= front + 9; z++)
                o.set(x, GROUND, z, (x + 300) % 12 == 0 ? Palettes.INLAY.pick(x, GROUND, z) : Palettes.PAVING.pick(x, GROUND, z));
        for (int x = -138; x < 70; x += 16) {
            Kit.bench(o, x + 5, front + 8, "north", 3);
            Draw.box(o,x+4,Y,front-2,x+6,Y,front-2,"minecraft:spruce_planks");
            Draw.box(o,x+4,Y+1,front-2,x+6,Y+1,front-2,"minecraft:flowering_azalea_leaves[persistent=true]");
            Kit.stringLights(s, x, front + 9, x + 8, front + 3, 5, Kit.FESTIVAL_BULBS);
            Kit.stringLights(s, x + 8, front + 3, x + 16, front + 9, 5, Kit.FESTIVAL_BULBS);
        }
        Kit.totem(s, -146, front + 6, "FOOD CORNER", "stand 1–14", 90);
    }

    /** Central crescent (stalls 15–27, 41–48): two concentric arcs around the north edge of the central park. */
    private static void crescent(Site s) {
        double cx = 8, cz = -38;
        int n = 15;
        for (int ring = 0; ring < 2; ring++) {
            double rx = ring == 0 ? 64 : 50, rz = ring == 0 ? 74 : 60;
            int count = ring == 0 ? 13 : 10;
            if (ring == 1) n = 39;
            for (int i = 0; i < count; i++, n++) {
                double t = Math.toRadians(202 + 120.0*i/(count-1));
                int x = (int) Math.round(cx + rx * Math.cos(t)), z = (int) Math.round(cz + rz * Math.sin(t));
                double nx = Math.cos(t), nz = Math.sin(t); // outward normal (approx.)
                String facing = ring == 0 ? Kit.facingOf(-nx, -nz) : Kit.facingOf(nx, nz);
                Kit.stall(s, x, z, facing, n, NAMES[(n-1) % NAMES.length]);
            }
        }
        s.object("tables");
        // Dining plaza between the arcs: tables under parasols, warm string lights.
        Out o = s.out;
        String[] colors = {"magenta", "purple", "pink", "white"};
        int k = 0;
        for (double t = Math.toRadians(208); t <= Math.toRadians(316); t += Math.toRadians(9), k++) {
            int x = (int) Math.round(cx + 57 * Math.cos(t)), z = (int) Math.round(cz + 67 * Math.sin(t));
            Draw.disc(o,x,GROUND,z,3.2,Palettes.DECK);
            Draw.ring(o,x,GROUND,z,3.2,4,Palettes.INLAY);
            Kit.picnicTable(o, x, z, Math.abs(Math.sin(t)) > 0.7);
            if (k % 2 == 0) Kit.parasol(s, x, z, colors[k / 2 % colors.length]);
        }
        Kit.totem(s, (int) cx, (int) (cz - 80), "FOOD CORNER", "stand 15–27 · 39–48", 0);
    }

    /** Stalls 28–38: a row along the east promenade, counters facing west towards the park. */
    private static void eastRow(Site s) {
        int n = 28;
        s.reserve(122, -110, 138, -8);
        for (int z = -104; z <= -14; z += 9, n++) Kit.stall(s, 132, z, "west", n, NAMES[(n-1) % NAMES.length]);
        s.object("east promenade");
        for (int z = -104; z <= -14; z += 14) Kit.stringLights(s, 124, z, 124, z + 14, 5, Kit.FESTIVAL_BULBS);
        Kit.lamp(s.out, 124, -110, true);
        Kit.lamp(s.out, 124, -8, true);
    }

    /** Berăria (C): reed-roof beer hall with bar, garden of picnic tables, parasols and warm lights. */
    private static void beerGarden(Site s) {
        Out o = s.out;
        int x1 = -286, x2 = -228, z1 = -176, z2 = -114;
        s.reserve(x1 - 2, -200, x2 + 4, z2 + 2);
        // Garden floor: deck boards under the tables, gravel border.
        for (int x = x1; x <= x2; x++)
            for (int z = z1; z <= z2; z++) {
                boolean border = x == x1 || x == x2 || z == z1 || z == z2;
                o.set(x, GROUND, z, border ? Palettes.INLAY : Palettes.DECK);
            }
        // Beer hall (north): thatch pavilion, bar counter of barrels, kegs behind.
        Kit.pavilion(o, -286, -198, -246, -180, 5, true);
        for (int x = -282; x <= -250; x++) {
            o.set(x, Y, -184, "minecraft:barrel[facing=up]");
            o.set(x, Y + 1, -184, "minecraft:spruce_slab[type=bottom]");
            if (x % 3 == 0) o.set(x, Y, -194, "minecraft:barrel[facing=south]");
            if (x % 3 == 0) o.set(x, Y + 1, -194, "minecraft:barrel[facing=south]");
        }
        for (int x = -282; x <= -250; x += 4) {
            for (int z : new int[]{-190, -183}) {
                o.set(x,Y+4,z,"minecraft:iron_chain[axis=y]");
                o.set(x,Y+3,z,"minecraft:lantern[hanging=true]");
            }
            o.set(x,Y+1,-185,"minecraft:brewing_stand");
            o.set(x,Y,-185,"minecraft:barrel[facing=up]");
        }
        // A projecting timber gable and back-lit name board above the taps.
        for (int dx = -6; dx <= 6; dx++) {
            int peak = Y + 12 - Math.abs(dx);
            Draw.box(o,-266+dx,Y+5,-179,-266+dx,peak,-179,"minecraft:dark_oak_planks");
            Draw.box(o,-266+dx,peak,-182,-266+dx,peak,-178,"minecraft:stripped_spruce_log[axis=z]");
            o.set(-266+dx,Y+5,-178,dx%3 == 0 ? "minecraft:ochre_froglight" : "minecraft:cut_sandstone");
        }
        s.prop(Prop.text(-266, Y + 7.2, -177.9, "<bold><gradient:#ffcf4f:#ff8a3d>BERĂRIA</gradient></bold>\n<white>beer garden</white>", 3.5f, 0, "FIXED"));
        // Tables: rows of picnic tables with 3-wide aisles; parasols every second table.
        String[] colors = {"orange", "yellow", "red", "orange"};
        int k = 0;
        for (int x = x1 + 4; x <= x2 - 4; x += 6)
            for (int z = z1 + 4; z <= z2 - 4; z += 5, k++) {
                if (Math.abs(x + 258) <= 2 || Math.abs(z + 147) <= 2) {
                    Draw.box(o,x-1,GROUND,z-1,x+1,GROUND,z+1,"minecraft:cut_sandstone");
                    o.set(x,GROUND,z,"minecraft:ochre_froglight");
                    continue;
                }
                Kit.picnicTable(o, x, z, true);
                if (k % 2 == 0) Kit.parasol(s, x, z, colors[(k / 2) % colors.length]);
            }
        for (int x : new int[]{x1,x2}) for (int z = z1+4; z < z2-2; z+=8) {
            if (Math.abs(z + 145) < 6) continue;
            Draw.box(o,x,Y,z-2,x,Y,z+2,"minecraft:spruce_planks");
            Draw.box(o,x,Y+1,z-2,x,Y+1,z+2,"minecraft:azalea_leaves[persistent=true]");
            o.set(x,Y+1,z,"minecraft:ochre_froglight");
        }
        // Festoon lights criss-crossing the garden.
        for (int x = x1; x < x2; x += 12) Kit.stringLights(s, x, z1, x + 12, z2, 6, Kit.WARM_BULBS);
        for (int x = x1; x < x2; x += 12) Kit.stringLights(s, x + 12, z1, x, z2, 6, Kit.WARM_BULBS);
        Kit.totem(s, x2 + 3, z1 - 3, "BERĂRIA", "zona C", -90);
    }
}
