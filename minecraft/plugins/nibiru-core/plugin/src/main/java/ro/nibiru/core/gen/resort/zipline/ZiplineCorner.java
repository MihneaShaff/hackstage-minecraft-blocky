package ro.nibiru.core.gen.resort.zipline;

import ro.nibiru.core.gen.Canvas;
import ro.nibiru.core.gen.site.*;
import ro.nibiru.core.gen.tex.*;

import static ro.nibiru.core.gen.site.Draw.*;

/**
 * The games corner with the zipline tower (X 164..230, Z 236..296) and the landing deck on the beach, in world
 * coordinates: paste at 0 0 0. What the plugins need to know is in {@code layouts/zipline.json}. docs/ZIPLINES.md.
 */
public final class ZiplineCorner {
    public static final String NAME = "nebuniru-zipline";
    static final int X1 = 164, Z1 = 236, X2 = 230, Z2 = 296;
    /** The water lift in the middle of the tower, and the height players stand at on the launch deck. */
    static final int TX = 207, TZ = 254, TOP = 104;
    /** Middle of the launch deck and of the landing deck: the two ends of the line in ziplines.yml. */
    static final int START_Z = 262, END_Z = 400, END_Y = 88;

    private static final String[] RAINBOW = {"red", "orange", "yellow", "lime", "light_blue", "purple", "magenta", "pink"};
    private static final String[] STEPS = {"mangrove", "acacia", "bamboo", "prismarine", "warped", "purpur", "crimson", "cherry"};
    private static final Mix CREAM = Mix.of("smooth_sandstone", 60, "cut_sandstone", 25, "birch_planks", 15).clump(.8, 4);

    private final VoxelBuffer o = new VoxelBuffer();

    private ZiplineCorner() {}

    public static Canvas build() {
        Canvas c = new Canvas();
        VoxelBuffer b = blocks();
        b.forEach((x, y, z, id) -> c.set(-x, y, -z, b.palette().get(id)));
        return c;
    }

    static VoxelBuffer blocks() {
        ZiplineCorner c = new ZiplineCorner();
        c.ground();
        c.gardens();
        c.tower();
        c.launchDeck();
        c.roof();
        c.gallery();
        c.striker();
        c.landing();
        Connect.apply(c.o);
        return c.o;
    }

    private static String mc(String id) { return "minecraft:" + id; }

    private static String concrete(int i) { return RAINBOW[Math.floorMod(i, 8)] + "_concrete"; }

    /** Beach promenade waves over cream stone, and a sunburst around the foot of the tower. */
    private void ground() {
        box(o, X1, 76, Z1, X2, 78, Z2, "cut_sandstone");
        for (int x = X1; x <= X2; x++) for (int z = Z1; z <= Z2; z++) {
            double r = Math.hypot(x - TX, z - TZ);
            int wave = Math.floorMod((int) Math.round(z + 3 * Math.sin(x / 5.0)), 14);
            if (r < 15.5) {
                int ray = (int) Math.floor((Math.atan2(z - TZ, x - TX) + Math.PI) / Math.PI * 8);
                o.set(x, 79, z, r > 14.4 ? mc("sea_lantern") : r > 13.4 ? mc("white_concrete")
                        : Math.floorMod(ray, 2) == 0 ? mc(concrete(ray / 2)) : mc("smooth_quartz"));
            } else if (wave < 2) o.set(x, 79, z, mc(x < 198 ? "pink_concrete" : "light_blue_concrete"));
            else if (wave == 2) o.set(x, 79, z, mc("yellow_concrete"));
            else o.set(x, 79, z, CREAM);
        }
    }

    private void gardens() {
        planter(166, 238, 171, 242, 1);
        planter(222, 238, 228, 243, 4);
        planter(224, 262, 228, 270, 6);
        planter(221, 288, 228, 294, 2);
        planter(202, 288, 209, 293, 5);
        planter(166, 258, 170, 263, 7);
        planter(189, 270, 194, 275, 3);
        arch(194, Z1 + 1, true);
        arch(194, Z2 - 1, true);
        arch(X1 + 1, 270, false);
        for (int[] p : new int[][]{{186,239},{202,239},{216,246},{198,262},{168,250},{196,282},{186,294},{214,280},{169,280},{218,256}})
            lamp(p[0], p[1]);
        // Benches with a parasol, looking at the games and at the tower.
        for (int[] p : new int[][]{{192,256},{215,276},{199,276}}) {
            box(o, p[0]-1, 80, p[1]+1, p[0]+1, 80, p[1]+1, "cherry_stairs[facing=south]");
            box(o, p[0]-1, 80, p[1]-1, p[0]+1, 80, p[1]-1, "cherry_stairs[facing=north]");
            box(o, p[0], 80, p[1], p[0], 82, p[1], "stripped_birch_log");
            for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) if (Math.abs(a*b) < 4)
                o.set(p[0]+a, Math.max(Math.abs(a), Math.abs(b)) == 2 ? 83 : 84, p[1]+b,
                        mc(a == 0 || b == 0 ? "white_wool" : RAINBOW[Math.floorMod(p[0], 8)] + "_wool"));
            o.set(p[0], 83, p[1], mc("ochre_froglight"));
        }
    }

    private void planter(int x1, int z1, int x2, int z2, int colour) {
        box(o, x1, 80, z1, x2, 80, z2, "grass_block");
        walls(o, x1, 80, z1, x2, 80, z2, m(mc(concrete(colour))));
        String[] flowers = {"flowering_azalea", "pink_tulip", "orange_tulip", "allium", "fern", "cornflower"};
        for (int x = x1+1; x < x2; x++) for (int z = z1+1; z < z2; z++)
            if (Noise.hash(71, x, z) < .55) o.set(x, 81, z, mc(flowers[(int) (Noise.hash(72, x, z) * flowers.length)]));
        Trees.palm((x, y, z, b) -> { if (x >= X1 && x <= X2 && z >= Z1 && z <= Z2) o.set(x, y, z, b); },
                (x1+x2)/2, (z1+z2)/2, 8 + colour % 3, colour*47, colour);
    }

    /** Rainbow to walk through, three colours thick. */
    private void arch(int x, int z, boolean alongX) {
        for (int a = -7; a <= 7; a++) for (int h = 0; h <= 7; h++) {
            double r = Math.hypot(a, h);
            if (r < 4.5 || r > 7.5) continue;
            String c = mc(r < 5.5 ? "yellow_concrete" : r < 6.5 ? "pink_concrete" : "light_blue_concrete");
            o.set(alongX ? x+a : x, 80+h, alongX ? z : z+a, c);
        }
    }

    private void lamp(int x, int z) {
        o.set(x, 80, z, mc("pink_concrete"));
        box(o, x, 81, z, x, 83, z, "bamboo_fence");
        o.set(x, 84, z, mc("ochre_froglight"));
        o.set(x, 85, z, mc("cherry_slab"));
    }

    /** A glass water lift, and a rainbow ramp of stairs twice around it. */
    private void tower() {
        for (int y = 80; y < TOP; y++) {
            walls(o, TX-1, y, TZ-1, TX+1, y, TZ+1, m(mc(RAINBOW[(y-80)/3] + "_stained_glass")));
            o.set(TX, y, TZ, mc("bubble_column[drag=false]"));
        }
        o.set(TX, 79, TZ, mc("soul_sand"));
        for (int y = 80; y <= 81; y++) o.set(TX, y, TZ+1, mc("cherry_fence_gate[facing=south,open=true]"));
        // Clockwise seen from above, three steps on each side and a landing on each corner, from the north-east.
        int y = 80;
        for (int side = 0; side < 8; side++) {
            int k = (side + 1) % 4, dx = k == 0 ? 1 : k == 2 ? -1 : 0, dz = k == 1 ? 1 : k == 3 ? -1 : 0;
            int ox = dz, oz = -dx;   // away from the lift
            String step = STEPS[side] + "_stairs[facing=" + (dx > 0 ? "east" : dx < 0 ? "west" : dz > 0 ? "south" : "north") + "]";
            if (side > 0) for (int a = 2; a <= 3; a++) for (int r = 2; r <= 3; r++)
                o.set(TX + ox*r - dx*a, y-1, TZ + oz*r - dz*a, mc(concrete(side)));
            for (int i = -4; i <= 1; i++) {
                int stand = i < -1 ? y : y + i + 2;
                if (i >= -1) for (int r = 2; r <= 3; r++) o.set(TX + ox*r + dx*i, stand-1, TZ + oz*r + dz*i, mc(step));
                if (side == 0 && i < -1) continue;
                ribbon(TX + ox*4 + dx*i, stand, TZ + oz*4 + dz*i, side);
                if (i < -2) ribbon(TX + ox*(-i) - dx*4, stand, TZ + oz*(-i) - dz*4, side);
            }
            y += 3;
        }
        // Candy columns under the corners of the deck.
        for (int[] c : new int[][]{{TX-6, TZ-6, 0}, {TX+5, TZ-6, 2}, {TX-6, TZ+9, 4}, {TX+5, TZ+9, 6}})
            for (int h = 80; h < TOP-1; h++) for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++)
                o.set(c[0]+a, h, c[1]+b, mc(Math.floorMod(h + a + b, 6) < 3 ? concrete(c[2]) : "white_concrete"));
    }

    private void ribbon(int x, int stand, int z, int side) {
        o.set(x, stand-1, z, mc(concrete(side)));
        o.set(x, stand, z, mc(RAINBOW[side] + "_stained_glass"));
    }

    private void launchDeck() {
        int y = TOP-1;
        for (int x = TX-6; x <= TX+6; x++) for (int z = TZ-6; z <= TZ+10; z++) {
            if (x == TX && z == TZ) continue;
            // The stairs come up here: the last three steps and the landing before them.
            if (z <= TZ-2 && z >= TZ-3 && x >= TX-3 && x <= TX+1) continue;
            boolean rim = x == TX-6 || x == TX+6 || z == TZ-6 || z == TZ+10;
            boolean shaft = Math.abs(x-TX) <= 1 && Math.abs(z-TZ) <= 1;
            boolean pad = Math.abs(x-TX) <= 2 && Math.abs(z-START_Z) <= 2;
            int ring = Math.max(Math.abs(x-TX), Math.abs(z-START_Z));
            o.set(x, y, z, mc(rim ? concrete(x + z) : shaft ? "sea_lantern" : pad ? (ring == 2 ? "yellow_concrete" : ring == 1
                    ? "magenta_concrete" : "sea_lantern") : (x + z) % 2 == 0 ? "birch_planks" : "cherry_planks"));
            boolean gate = z == TZ+10 && Math.abs(x-TX) <= 1;
            if (rim && !gate) o.set(x, y+1, z, mc(RAINBOW[Math.floorMod(x + z, 8)] + "_stained_glass"));
        }
        // Rail around the stair opening, open at the top step.
        for (int x = TX-4; x <= TX+1; x++) for (int z : new int[]{TZ-4, TZ-1})
            if (z != TZ-1 || x < TX-1) o.set(x, TOP, z, mc("white_stained_glass"));
        for (int z = TZ-3; z <= TZ-2; z++) o.set(TX-4, TOP, z, mc("white_stained_glass"));
        board(TX-8, TZ-5, false, "purple");
        gantry(TOP, START_Z, 4);
        // A jump from the open end is allowed: there is a pool under it.
        box(o, TX-4, 77, TZ+11, TX+4, 79, TZ+20, "light_blue_concrete");
        box(o, TX-3, 78, TZ+12, TX+3, 79, TZ+19, "water");
        walls(o, TX-4, 79, TZ+11, TX+4, 79, TZ+20, m(mc("yellow_concrete")));
    }

    /** The frame that carries an end of the cable, 2.75 over the deck. */
    private void gantry(int y, int z, int half) {
        for (int s : new int[]{-half, half}) {
            box(o, TX+s, y, z, TX+s, y+3, z, "magenta_concrete");
            o.set(TX+s, y+4, z, mc("ochre_froglight"));
        }
        box(o, TX-half+1, y+3, z, TX+half-1, y+3, z, "yellow_concrete");
        o.set(TX, y+4, z, mc("pearlescent_froglight"));
    }

    private void roof() {
        for (int[] p : new int[][]{{-5,-5}, {5,-5}, {-5,5}, {5,5}})
            box(o, TX+p[0], TOP, TZ+p[1], TX+p[0], TOP+7, TZ+p[1], "stripped_cherry_log");
        for (int i = 0; i <= 8; i++) for (int a = -9; a <= 9; a++) for (int b = -9; b <= 9; b++) {
            double r = Math.hypot(a, b);
            if (r > 8.6-i || r < 7.2-i) continue;
            int ray = (int) Math.floor((Math.atan2(b, a) + Math.PI) / Math.PI * 8 + .5);
            o.set(TX+a, TOP+7+i, TZ+b, mc(ray % 2 == 0 ? RAINBOW[ray/2 % 8] + "_wool" : "white_wool"));
        }
        box(o, TX, TOP+15, TZ, TX, TOP+19, TZ, "stripped_birch_log");
        o.set(TX, TOP+20, TZ, mc("ochre_froglight"));
        box(o, TX+1, TOP+18, TZ, TX+4, TOP+19, TZ, "magenta_wool");
        box(o, TX+1, TOP+18, TZ, TX+2, TOP+18, TZ, "yellow_wool");
    }

    /** Board for the rules; the words are put on it by NibiruEvents. {@code x} is its left block as you read it. */
    private void board(int x, int z, boolean south, String colour) {
        int d = south ? 1 : -1;
        box(o, x, 80, z, x+4*d, 84, z, colour + "_concrete");
        box(o, x+d, 81, z, x+3*d, 83, z, "blue_concrete");
        for (int i : new int[]{0, 4}) o.set(x+i*d, 84, z, mc("ochre_froglight"));
    }

    /** Balloon gallery: a striped booth, open to the south over its counter. */
    private void gallery() {
        int x1 = 171, x2 = 185, z1 = 243, z2 = 251;
        for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++)
            o.set(x, 79, z, mc((x + z) % 2 == 0 ? "white_concrete" : "light_blue_concrete"));
        for (int x = x1; x <= x2; x++) box(o, x, 80, z1, x, 86, z1, x % 4 < 2 ? "light_blue_concrete" : "blue_concrete");
        for (int z = z1+1; z <= z2; z++) for (int x : new int[]{x1, x2})
            if (z <= z1+3 || z == z2) box(o, x, 80, z, x, 86, z, "magenta_concrete");
            else {
                o.set(x, 80, z, mc("magenta_concrete"));
                o.set(x, 86, z, mc("magenta_concrete"));
            }
        box(o, x1+1, 80, z2, x2-1, 80, z2, "cherry_planks");
        for (int x = x1-1; x <= x2+1; x++) for (int z = z1-1; z <= z2+2; z++) {
            String cloth = Math.floorMod(x - x1 + 1, 4) < 2 ? "pink_wool" : "white_wool";
            o.set(x, z > z2 ? 86 : 87, z, mc(cloth));
            if (z == z2+2 && Math.floorMod(x - x1 + 1, 4) < 2) o.set(x, 85, z, mc(cloth));
        }
        for (int x = x1+2; x < x2; x += 5) o.set(x, 87, z1+3, mc("sea_lantern"));
        // Three balloons on the roof: the booth is found from afar.
        int[][] big = {{172, 93, 0}, {178, 96, 2}, {184, 93, 4}};
        for (int[] b : big) {
            box(o, b[0], 88, 247, b[0], b[1]-3, 247, "bamboo_fence");
            sphere(o, b[0], b[1], 247, 3, 0, m(mc(concrete(b[2]))));
            o.set(b[0]-1, b[1]+1, 250, mc("white_concrete"));
        }
        board(187, 251, true, "pink");
    }

    /** High striker: you hit the pad at the foot, the light runs up the scale to the bell. Looks north. */
    private void striker() {
        int x = 178, z = 285;
        for (int a = -5; a <= 5; a++) for (int b = -7; b <= 3; b++) {
            double r = Math.hypot(a, b + 2);
            if (r < 5.4) o.set(x+a, 79, z+b, mc(r > 4.4 ? "red_concrete" : r > 3.4 ? "white_concrete" : "yellow_concrete"));
        }
        String[] scale = {"lime", "lime", "lime", "yellow", "yellow", "yellow", "orange", "orange", "orange", "red", "red", "red", "magenta"};
        for (int h = 0; h < 17; h++) {
            String c = h < 3 ? "blue_concrete" : h == 16 ? "gold_block" : scale[Math.min(12, h-3)] + "_concrete";
            o.set(x, 80+h, z, mc(c));
            for (int s : new int[]{-1, 1}) {
                o.set(x+s, 80+h, z, mc("white_concrete"));
                o.set(x+2*s, 80+h, z, mc(h % 3 == 1 ? "ochre_froglight" : "red_concrete"));
            }
            box(o, x-1, 80+h, z+1, x+1, 80+h, z+1, "red_concrete");
        }
        // Star with the bell in front of it.
        for (int a = -5; a <= 5; a++) for (int b = -5; b <= 5; b++) {
            double r = Math.hypot(a, b), t = Math.atan2(a, b);
            double edge = 3.1 + 1.9 * Math.cos(5 * t);
            if (r <= edge) o.set(x+a, 100+b, z+1, mc(r < 1.5 ? "ochre_froglight" : r < edge-1 ? "yellow_concrete" : "orange_concrete"));
        }
        o.set(x, 97, z, mc("gold_block"));
        o.set(x, 96, z-1, mc("bell[attachment=ceiling,facing=north]"));
        o.set(x, 97, z-1, mc("gold_block"));
        for (int s : new int[]{-1, 1}) box(o, x+3*s, 80, z, x+3*s, 82, z, "orange_concrete");
        o.set(x, 79, z-3, mc("sea_lantern"));
        o.set(x, 80, z-3, mc("target"));
        board(173, 284, false, "orange");
    }

    /** Deck on the beach, 8 up, with stairs down both sides and shade under it. */
    private void landing() {
        int y = END_Y-1;
        for (int x = TX-3; x <= TX+3; x++) for (int z = END_Z-6; z <= END_Z+4; z++) {
            double r = Math.hypot(x-TX, z-END_Z);
            o.set(x, y, z, mc(r < .6 ? "sea_lantern" : r < 1.6 ? "red_concrete" : r < 2.6 ? "white_concrete" : r < 3.7 ? "red_concrete"
                    : (x + z) % 2 == 0 ? "birch_planks" : "cherry_planks"));
        }
        for (int s : new int[]{-1, 1}) {
            for (int z = END_Z-6; z <= END_Z+2; z++) o.set(TX+3*s, y+1, z, mc(RAINBOW[Math.floorMod(z, 8)] + "_stained_glass"));
            for (int a = 4; a <= 6; a++) {
                box(o, TX+a*s, y, END_Z+3, TX+a*s, y, END_Z+4, "cherry_planks");
                for (int i = 0; i < 8; i++) o.set(TX+a*s, y-i, END_Z+2-i, mc(STEPS[i] + "_stairs[facing=south]"));
            }
            for (int i = 0; i < 8; i++) ribbon(TX+7*s, y+1-i, END_Z+2-i, i);
            for (int z = END_Z+3; z <= END_Z+4; z++) o.set(TX+7*s, y+1, z, mc("pink_stained_glass"));
            for (int z = END_Z+3; z <= END_Z+4; z++) o.set(TX+7*s, y, z, mc("pink_concrete"));
            for (int[] p : new int[][]{{3, END_Z-6}, {3, END_Z+4}, {6, END_Z+4}}) for (int h = 79; h < y; h++)
                o.set(TX+p[0]*s, h, p[1], mc(h % 4 < 2 ? concrete(p[0] + s) : "white_concrete"));
        }
        for (int x = TX-7; x <= TX+7; x++) {
            o.set(x, y, END_Z+5, mc(concrete(x)));
            o.set(x, y+1, END_Z+5, mc(Math.abs(x-TX) <= 3 ? "white_wool" : RAINBOW[Math.floorMod(x, 8)] + "_stained_glass"));
            if (Math.abs(x-TX) <= 3) o.set(x, y+2, END_Z+5, mc((x-TX) % 2 == 0 ? "red_wool" : "white_wool"));
        }
        // The frame stands behind the arms of a rider who has stopped.
        gantry(END_Y, END_Z+1, 3);
        for (int x = TX-1; x <= TX+1; x++) o.set(x, 80, END_Z-2, mc("bamboo_stairs[facing=south]"));
        for (int x : new int[]{TX-2, TX+2}) o.set(x, y-1, END_Z, mc("lantern[hanging=true]"));
    }
}
