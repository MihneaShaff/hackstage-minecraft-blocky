package ro.nibiru.core.gen.resort.lunapark;

import ro.nibiru.core.gen.Canvas;
import ro.nibiru.core.gen.site.*;

import static ro.nibiru.core.gen.site.Draw.*;

/**
 * The bumper car arena "Busculada" on the empty lawn north-east of the Lunapark, in world coordinates: paste at 0 0 0.
 * Every cell it writes was lawn, or a plant on it, in the world copy of 2026-12-13. What the plugin needs to know is in
 * {@code layouts/lunapark.json}. docs/BUMPER-GAME.md.
 */
public final class BumperArena {
    public static final String NAME = "nebuniru-busculada";
    /** The hall, rail included. Cars drive on the 34 x 23 blocks inside it. */
    static final int X1 = -137, X2 = -102, Z1 = -277, Z2 = -253;
    /** The stand east of the hall: it keeps two blocks away from the birch at z -274. */
    static final int STAND_X = -94, STAND_Z1 = -271, STAND_Z2 = -254;
    /** South edge of the lawn we pave, and its first free column on each row from z -252 down: the paving runs diagonally. */
    static final int SOUTH = -245;
    static final int[] LAWN = {-135, -130, -127, -124, -120, -117, -114, -110};
    /** The current collector of a car is 4.97 high and touches the grid. */
    static final int GRID = 85;

    private static final String[] CANDY = {"magenta", "yellow", "light_blue", "orange", "pink", "lime"};
    private static final String[][] FONT = {
            {"110", "101", "110", "101", "110"}, {"101", "101", "101", "101", "111"}, {"111", "100", "111", "001", "111"},
            {"111", "100", "100", "100", "111"}, {"101", "101", "101", "101", "111"}, {"100", "100", "100", "100", "111"},
            {"010", "101", "111", "101", "101"}, {"110", "101", "101", "101", "110"}, {"010", "101", "111", "101", "101"}};

    private final VoxelBuffer o = new VoxelBuffer();

    private BumperArena() {}

    public static Canvas build() {
        return canvas(blocks());
    }

    static Canvas canvas(VoxelBuffer b) {
        Canvas c = new Canvas();
        b.forEach((x, y, z, id) -> c.set(-x, y, -z, b.palette().get(id)));
        return c;
    }

    static VoxelBuffer blocks() {
        BumperArena a = new BumperArena();
        a.ground();
        a.rail();
        a.roof();
        a.boards();
        a.sign();
        a.bigCar();
        a.portal();
        a.queue();
        a.podium();
        a.stand();
        Connect.apply(a.o);
        return a.o;
    }

    /** True on the lawn south of the hall, from the first free column to the stand. */
    static boolean apron(int x, int z) {
        return z > Z2 && z <= SOUTH && x >= LAWN[z - Z2 - 1] && x <= STAND_X;
    }

    private static String mc(String id) { return "minecraft:" + id; }

    private static String concrete(int i) { return mc(CANDY[Math.floorMod(i, CANDY.length)] + "_concrete"); }

    private void clear(int x, int z, int top) {
        for (int y = 80; y <= top; y++) o.set(x, y, z, VoxelBuffer.AIR);
    }

    private void ground() {
        for (int x = X1; x <= X2; x++) for (int z = Z1; z <= Z2; z++) {
            clear(x, z, 94);
            boolean rim = x == X1 || x == X2 || z == Z1 || z == Z2;
            boolean lane = x == X1 + 1 || x == X2 - 1 || z == Z1 + 1 || z == Z2 - 1;
            double r = Math.hypot(x + 119.5, z + 265);
            String b = rim ? "purple_concrete" : lane ? (Math.floorDiv(x + z, 2) % 2 == 0 ? "yellow_concrete" : "orange_concrete")
                    // The planet in the middle: a purple ball with its gold ring.
                    : Math.abs((x + 119.5) * .35 + z + 265) < .8 && r < 7 ? "yellow_concrete" : r < 4.2 ? (z < -266 ? "magenta_concrete" : "purple_concrete")
                    : Math.floorMod(Math.floorDiv(x, 2) + Math.floorDiv(z, 2), 2) == 0 ? "light_blue_concrete" : "blue_concrete";
            o.set(x, 79, z, mc(b));
        }
        for (int z = Z2 + 1; z <= SOUTH; z++) for (int x = LAWN[z - Z2 - 1]; x <= STAND_X; x++) if (apron(x, z)) {
            clear(x, z, 90);
            o.set(x, 79, z, mc(Math.floorMod(x - z, 6) < 2 ? "pink_concrete" : Math.floorMod(x - z, 6) == 2 ? "yellow_concrete" : "smooth_quartz"));
        }
        for (int x = X2 + 1; x <= STAND_X; x++) for (int z = STAND_Z1; z <= Z2; z++) {
            clear(x, z, 92);
            o.set(x, 79, z, mc(Math.floorMod(z, 4) < 2 ? "pink_concrete" : "smooth_quartz"));
        }
    }

    /** Striped rubber, a neon tube on it, and posts up to the grid. */
    private void rail() {
        for (int x = X1; x <= X2; x++) for (int z : new int[]{Z1, Z2}) railAt(x, z, x - X1, "east", x == X1 || x == X2 || (x - X1) % 7 == 0);
        for (int z = Z1; z <= Z2; z++) for (int x : new int[]{X1, X2}) railAt(x, z, z - Z1, "south", z == Z1 || z == Z2 || (z - Z1) % 6 == 0);
    }

    private void railAt(int x, int z, int i, String along, boolean post) {
        o.set(x, 80, z, mc(i / 2 % 2 == 0 ? "red_concrete" : "white_concrete"));
        if (!post) {
            o.set(x, 81, z, mc("end_rod[facing=" + along + "]"));
            return;
        }
        for (int y = 81; y < GRID; y++) o.set(x, y, z, y == 82 ? mc("pearlescent_froglight") : concrete(i));
    }

    /** The grid the cars take their power from, its lights, a striped edge with bulbs and a candy column on each corner. */
    private void roof() {
        for (int x = X1 + 1; x < X2; x++) for (int z = Z1 + 1; z < Z2; z++) {
            boolean lamp = Math.floorMod(x - X1, 6) == 3 && Math.floorMod(z - Z1, 6) == 3;
            o.set(x, GRID, z, mc(lamp ? "sea_lantern" : "waxed_copper_grate"));
        }
        for (int x = X1; x <= X2; x++) for (int z = Z1; z <= Z2; z++) {
            if (x != X1 && x != X2 && z != Z1 && z != Z2) continue;
            int i = x == X1 || x == X2 ? z - Z1 : x - X1;
            for (int y = GRID; y <= GRID + 1; y++) o.set(x, y, z, mc(i / 2 % 2 == 0 ? "magenta_concrete" : "yellow_concrete"));
            o.set(x, GRID + 2, z, i % 3 == 0 ? mc("ochre_froglight") : mc("purple_concrete"));
        }
        for (int[] c : new int[][]{{X1, Z1}, {X2, Z1}, {X1, Z2}, {X2, Z2}}) {
            for (int y = GRID + 2; y <= 92; y++) o.set(c[0], y, c[1], y % 2 == 0 ? mc("white_concrete") : mc("red_concrete"));
            o.set(c[0], 93, c[1], mc("ochre_froglight"));
        }
    }

    /** Two panels in the rail. The ranking is written on them by NibiruEvents. */
    private void boards() {
        box(o, -126, 81, Z1, -113, 84, Z1, "blue_concrete");
        box(o, X1, 81, -271, X1, 84, -259, "blue_concrete");
        for (int x : new int[]{-127, -112}) box(o, x, 80, Z1, x, 84, Z1, "yellow_concrete");
        for (int z : new int[]{-272, -258}) box(o, X1, 80, z, X1, 84, z, "yellow_concrete");
    }

    /** BUSCULADA over the long side, five blocks high, read from the south. */
    private void sign() {
        box(o, X1 + 1, 88, Z2, X2 - 1, 94, Z2, "purple_concrete");
        for (int x = X1 + 1; x < X2; x++) for (int y : new int[]{88, 94})
            o.set(x, y, Z2, Math.floorMod(x + y, 3) == 0 ? mc("pearlescent_froglight") : mc("magenta_concrete"));
        for (int x : new int[]{X1, X2}) box(o, x, 88, Z2, x, 94, Z2, "magenta_concrete");
        String[] ink = {"yellow_concrete", "white_concrete", "orange_concrete"};
        for (int l = 0; l < FONT.length; l++) for (int row = 0; row < 5; row++) for (int c = 0; c < 3; c++)
            if (FONT[l][row].charAt(c) == '1') o.set(X1 + l * 4 + c, 93 - row, Z2, mc(ink[l % 3]));
    }

    /** A bumper car the size of a van, leaning out over the west edge of the roof. */
    private void bigCar() {
        int y = GRID + 1;
        for (int x = -137; x <= -126; x++) for (int z = -269; z <= -261; z++) {
            boolean end = x == -137 || x == -126, side = z == -269 || z == -261;
            if (end && (z < -267 || z > -263) || side && (x < -135 || x > -128)) continue;
            o.set(x, y, z, mc(end || side ? "gray_concrete" : "red_concrete"));
            o.set(x, y + 1, z, mc(end || side ? "yellow_concrete" : "red_concrete"));
            if (!end && !side) o.set(x, y + 2, z, mc("red_concrete"));
        }
        for (int z : new int[]{-267, -263}) o.set(-136, y + 2, z, mc("ochre_froglight"));
        // Seat, dashboard with the wheel, backrest.
        box(o, -132, y + 2, -267, -129, y + 2, -263, "white_concrete");
        box(o, -134, y + 3, -267, -133, y + 3, -263, "red_concrete");
        box(o, -133, y + 4, -267, -133, y + 5, -263, "light_blue_stained_glass");
        box(o, -128, y + 3, -267, -127, y + 5, -263, "red_concrete");
        box(o, -129, y + 3, -266, -129, y + 5, -264, "white_concrete");
        // Mast with its little flag.
        for (int h = y + 6; h <= 94; h++) o.set(-127, h, -265, mc(h % 2 == 0 ? "yellow_concrete" : "orange_concrete"));
    }

    /** The way in, on the last strip of lawn before the paving. */
    private void portal() {
        for (int x : new int[]{-133, -123}) {
            for (int y = 80; y <= 87; y++) o.set(x, y, Z2 + 1, mc(y % 2 == 0 ? "yellow_concrete" : "magenta_concrete"));
            o.set(x, 88, Z2 + 1, mc("ochre_froglight"));
        }
        for (int x = -132; x <= -124; x++) {
            boolean bulb = Math.floorMod(x, 2) == 0;
            o.set(x, 84, Z2 + 1, mc(bulb ? "yellow_concrete" : "magenta_concrete"));
            o.set(x, 85, Z2 + 1, mc("purple_concrete"));
            o.set(x, 86, Z2 + 1, mc("purple_concrete"));
            o.set(x, 87, Z2 + 1, mc(bulb ? "ochre_froglight" : "magenta_concrete"));
        }
        // Green means you can get in here.
        for (int x = -130; x <= -126; x++) {
            o.set(x, 80, Z2, mc("lime_concrete"));
            o.set(x, 79, Z2 + 1, mc(x == -128 ? "sea_lantern" : "lime_concrete"));
        }
    }

    /** Two lanes: in on the west end, around the last post, and up to the portal. A strip of flowers along the hall. */
    private void queue() {
        for (int x = -121; x <= -111; x++) {
            o.set(x, 80, Z2 + 1, mc(Math.floorMod(x, 3) == 0 ? "flowering_azalea" : "azalea"));
        }
        for (int x = -121; x <= -113; x++) post(x, -250, x == -121 || x == -117 || x == -113);
        for (int x = -120; x <= -110; x++) post(x, -248, x % 5 == 0);
        for (int z = -251; z <= -249; z++) post(-110, z, false);
    }

    private void post(int x, int z, boolean lamp) {
        o.set(x, 80, z, mc("cherry_fence"));
        if (lamp) o.set(x, 81, z, mc("lantern"));
    }

    /** Three steps in front of a golden wall; the crowd stands on the quartz south of it. */
    private void podium() {
        for (int x = -109; x <= -101; x++) for (int y = 80; y <= 84; y++)
            o.set(x, y, Z2 + 1, mc(x == -109 || x == -101 || y == 84 ? (Math.floorMod(x + y, 2) == 0 ? "ochre_froglight" : "orange_concrete")
                    : Math.abs(x + 105) + Math.abs(y - 82) < 2 ? "yellow_concrete" : "purple_concrete"));
        box(o, -108, 80, -251, -107, 80, -250, "light_gray_concrete");
        box(o, -106, 80, -251, -104, 81, -250, "yellow_concrete");
        box(o, -103, 80, -251, -102, 80, -250, "copper_block");
        box(o, -108, 81, -251, -107, 81, -250, "smooth_quartz_slab[type=bottom]");
    }

    /** Five rows of seats that look west over the rail, under a striped awning held from behind. */
    private void stand() {
        for (int z = STAND_Z1; z <= STAND_Z2; z++) {
            for (int row = 0; row < 5; row++) {
                int x = -99 + row;
                if (row > 0) box(o, x, 80, z, x, 79 + row, z, "pink_concrete");
                String colour = Math.floorMod(z, 6) < 2 ? "bamboo" : Math.floorMod(z, 6) < 4 ? "cherry" : "warped";
                o.set(x, 80 + row, z, mc(colour + "_stairs[facing=east]"));
            }
            box(o, STAND_X, 80, z, STAND_X, 86, z, Math.floorMod(z, 4) < 2 ? "magenta_concrete" : "yellow_concrete");
            for (int x = -100; x <= STAND_X; x++)
                o.set(x, 88 + (x + 100) / 3, z, mc(Math.floorMod(z, 4) < 2 ? "pink_wool" : "white_wool"));
        }
        for (int z : new int[]{STAND_Z1, -263, STAND_Z2}) box(o, STAND_X, 87, z, STAND_X, 89, z, "yellow_concrete");
        for (int z = STAND_Z1 + 2; z < STAND_Z2; z += 5) o.set(-97, 88, z, mc("sea_lantern"));
    }
}
