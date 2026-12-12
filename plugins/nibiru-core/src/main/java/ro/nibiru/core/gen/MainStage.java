package ro.nibiru.core.gen;

/**
 * Beach, Please! main stage — block-out from references/nibiru-render/DESCRIPTION.md (render video, setup day).
 *
 * Local axes (see {@link Canvas}): origin = standing level under the centre of the stage lip.
 * x = audience-right (inland / west), d = towards the audience and the Ferris wheel (north), h = up.
 * The stage front faces north; audience-left is the sea side (east).
 *
 * Envelope ≈ 96 wide × 24 deep × 28 high, plus apron, B-stage, FOH, delay towers, barriers, lawn, side decks and
 * service yard. Numbers are estimates (±20–50%); tune them here and regenerate.
 */
public final class MainStage {

    public static final String NAME = "nibiru-mainstage";

    // Truss portals per wing (Astra table): centre |x|, top height, crossbar span.
    private static final int[] PORTAL_C = {10, 15, 20, 26, 32, 37, 42};
    private static final int[] PORTAL_TOP = {24, 22, 28, 26, 20, 23, 18};
    private static final int[] PORTAL_SPAN = {14, 11, 14, 13, 10, 12, 11};

    private static final int HALF_W = 48;      // stage half-width
    private static final int BACK = -24;       // back wall plane
    private static final int DECK = 4;         // top block of the stage floor (performers stand on h=5)

    private static final String BLACK = "minecraft:black_concrete";
    private static final String DARK = "minecraft:polished_deepslate";
    private static final String GREEN = "minecraft:green_concrete";
    private static final String EMERALD = "minecraft:dark_prismarine";
    private static final String MINT = "minecraft:prismarine";
    private static final String SILVER = "minecraft:iron_block";
    private static final String LGRAY = "minecraft:light_gray_concrete";
    private static final String GRAY = "minecraft:gray_concrete";
    private static final String BARS = "minecraft:iron_bars";
    private static final String MESH = "minecraft:iron_trapdoor[half=top]";
    private static final String RED = "minecraft:red_concrete";
    private static final String BLUE = "minecraft:blue_concrete";
    private static final String WHITE = "minecraft:white_concrete";
    private static final String YELLOW = "minecraft:yellow_concrete";
    private static final String APRON = "minecraft:gray_concrete_powder";
    private static final String GRASS = "minecraft:grass_block";
    private static final String PAVE = "minecraft:smooth_stone";
    private static final String TENT = "minecraft:white_wool";

    private MainStage() {
    }

    public static Canvas build() {
        return build(false);
    }

    /**
     * @param site true when the stage is placed inside the full site (Arena A): the site supplies the ground,
     *             and the far-flank decks, the outermost delay tower and the seaward barrier are left out so the
     *             stage fits between the arena's palm walls.
     */
    public static Canvas build(boolean site) {
        Canvas c = new Canvas();
        if (!site) ground(c);
        base(c);
        centre(c);
        for (int side : new int[]{-1, 1}) {
            for (int i = 0; i < PORTAL_C.length; i++) portal(c, side, i);
            screens(c, side);
            speakers(c, side);
        }
        thrustAndBStage(c);
        foh(c);
        for (int x : site ? new int[]{18, -18, 53, -53} : new int[]{18, -18, 53, -53, -85}) delayTower(c, x, 46);
        barriers(c, site);
        if (!site) decks(c);
        serviceYard(c);
        return c;
    }

    // ---------------------------------------------------------------- ground

    private static void ground(Canvas c) {
        // Lawn from the service yard to the wheel side; 191 × 226.
        c.box(-95, -1, -45, 95, -1, 180, GRASS);
        // Hardstanding under the stage and service yard.
        c.box(-60, -1, -45, 60, -1, 0, APRON);
        // Apron in front of the stage: ~95 wide at the lip, narrowing to ~40 at the FOH.
        for (int d = 0; d <= 42; d++) {
            int hw = 47 - d * (47 - 20) / 42;
            c.box(-hw, -1, d, hw, -1, d, APRON);
        }
        // Paths: FOH → roundel → wheel side, with two forks. Pale paving, 7 wide.
        c.band(0, 51, 5, 70, -1, 7, PAVE);
        c.band(5, 70, 0, 180, -1, 7, PAVE);
        c.band(5, 70, -60, 180, -1, 7, PAVE);
        c.band(5, 70, 70, 180, -1, 7, PAVE);
        // Roundel Ø33 with dark Ø10 inset, slightly inland of centre.
        c.disc(5, 70, -1, 16.5, PAVE);
        c.disc(5, 70, -1, 5, GRAY);
        // Thin yellow run from the B-stage towards FOH.
        c.box(0, -1, 23, 0, -1, 41, YELLOW);
    }

    // ---------------------------------------------------------------- stage body

    private static void base(Canvas c) {
        c.box(-HALF_W, 0, BACK, HALF_W, DECK, 0, BLACK);
        // Back wall (dark), full width, up to the lowest wing top.
        c.box(-HALF_W, DECK + 1, BACK, HALF_W, 18, BACK, BLACK);

        for (int x = -HALF_W; x <= HALF_W; x++) {
            int ax = Math.abs(x);
            if (ax <= 9) continue; // centre deck has a plain dark front
            // Shallow projecting facets on the wing fronts (sawtooth 0..2).
            int m = ax % 12;
            int front = (m < 6 ? m : 12 - m) / 3;
            for (int d = 0; d <= front; d++) {
                for (int h = 0; h <= DECK + 1; h++) c.set(x, h, d, skin(x, h));
            }
        }
        // Centre deck front: dark, 18 wide, deck at h=4–5.
        c.box(-9, 0, 0, 9, DECK, 0, BLACK);
        // Dark service openings at ground level on the wings.
        for (int ax : new int[]{16, 30, 44}) {
            for (int side : new int[]{-1, 1}) {
                int x0 = side * ax;
                for (int dx = -1; dx <= 1; dx++) for (int h = 0; h <= 2; h++) {
                    int x = x0 + dx;
                    int m = Math.abs(x) % 12;
                    int front = (m < 6 ? m : 12 - m) / 3;
                    c.set(x, h, front, BLACK);
                }
            }
        }
        // Silver V badges with red tips every 12 blocks along each wing.
        for (int ax = 14; ax <= 44; ax += 12) {
            for (int side : new int[]{-1, 1}) {
                int cx = side * ax;
                int m = Math.abs(cx) % 12;
                int front = (m < 6 ? m : 12 - m) / 3;
                c.set(cx - 2, 4, front, SILVER);
                c.set(cx + 2, 4, front, SILVER);
                c.set(cx - 1, 3, front, SILVER);
                c.set(cx + 1, 3, front, SILVER);
                c.set(cx, 2, front, RED);
            }
        }
    }

    /** Green skirt with emerald band, black curls and mint strokes (deterministic pattern). */
    private static String skin(int x, int h) {
        if (h == DECK + 1) return EMERALD;
        if (h == 1) return EMERALD;
        int n = Math.floorMod(x * 7 + h * 3, 11);
        if (n == 0) return BLACK;
        if (n == 5 && h >= 2) return MINT;
        return GREEN;
    }

    private static void centre(Canvas c) {
        // 16-wide portal kept open (only the recessed screen and canopy).
        // Recessed dark gridded rectangle 13 × 10, bottom at h=5.
        for (int x = -6; x <= 6; x++)
            for (int h = DECK + 1; h <= DECK + 10; h++)
                c.set(x, h, -8, (Math.floorMod(x, 3) == 0 || h % 3 == 0) ? GRAY : BLACK);
        // Short dark canopy above the screen.
        c.box(-8, 16, -10, 8, 17, -1, BLACK);
        // Inverted triangular wedge on top of the canopy, wide edge up (9 wide × 5 high).
        for (int row = 0; row < 5; row++) {
            int hw = row; // widths 1,3,5,7,9
            c.box(-hw, 18 + row, -2, hw, 18 + row, -1, BLACK);
        }
        // Pale fan-like diagonals on the back wall behind the canopy.
        for (int tx : new int[]{-8, -4, 0, 4, 8}) c.line(0, 6, BACK + 1, tx, 21, BACK + 1, LGRAY);
        c.box(-8, 19, BACK, 8, 21, BACK, BLACK);
        // Vertical red strip left of the inner screen (audience-left).
        c.box(-24, 6, -1, -24, 20, -1, RED);
    }

    // ---------------------------------------------------------------- wings

    private static void portal(Canvas c, int side, int i) {
        int centre = PORTAL_C[i], top = PORTAL_TOP[i], span = PORTAL_SPAN[i];
        int a = centre - span / 2, b = centre + span / 2;
        int x1 = side * a, x2 = side * b;
        int front = (i % 2 == 0) ? -2 : -5; // alternate front / recessed planes
        String lamp = side < 0 ? RED : BLUE;

        for (int plane : new int[]{front, BACK + 1}) {
            // Posts (2 thick in x).
            for (int px : new int[]{x1, x1 + side, x2 - side, x2}) c.box(px, DECK + 1, plane, px, top - 2, plane, DARK);
            // Header 2 high × 2 deep.
            c.box(x1, top - 1, plane - 1, x2, top, plane, GRAY);
        }
        // Front header face: patterned silver, green ends, pale inverted V at the midpoint.
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
            boolean end = x == x1 || x == x2;
            c.set(x, top, front, end ? GREEN : (Math.floorMod(x, 2) == 0 ? SILVER : LGRAY));
            c.set(x, top - 1, front, end ? GREEN : (Math.floorMod(x, 2) == 0 ? LGRAY : SILVER));
        }
        int mid = side * centre;
        c.set(mid - 1, top, front, WHITE);
        c.set(mid + 1, top, front, WHITE);
        c.set(mid, top - 1, front, WHITE);
        // Pin lights at the joints and a short row under the header.
        c.set(x1, top - 2, front, RED);
        c.set(x2, top - 2, front, RED);
        for (int x = Math.min(x1, x2) + 2; x <= Math.max(x1, x2) - 2; x += 2) c.set(x, top - 2, front, lamp);
        // Mesh roof bridging front header to the back frame.
        c.box(x1, top, BACK + 1, x2, top, front - 2, MESH);
        // Grey lattice on the outermost portal's outer side.
        if (i == PORTAL_C.length - 1) {
            for (int d = BACK + 1; d <= front; d++) for (int h = DECK + 1; h <= top - 2; h++) c.set(x2, h, d, BARS);
        }
    }

    private static int headerTop(int x) {
        int ax = Math.abs(x), best = 20;
        boolean found = false;
        for (int i = 0; i < PORTAL_C.length; i++) {
            if (ax >= PORTAL_C[i] - PORTAL_SPAN[i] / 2 && ax <= PORTAL_C[i] + PORTAL_SPAN[i] / 2) {
                best = found ? Math.max(best, PORTAL_TOP[i]) : PORTAL_TOP[i];
                found = true;
            }
        }
        return best;
    }

    private static void screens(Canvas c, int side) {
        screen(c, side * 20, 6, 9, 10);  // inner pair: 6 × 10, bottom at 9
        screen(c, side * 36, 5, 8, 7);   // outer pair: 5 × 7, bottom at 8
    }

    private static void screen(Canvas c, int cx, int width, int bottom, int height) {
        int x1 = cx - width / 2, x2 = x1 + width - 1;
        c.box(x1 - 1, bottom - 1, -1, x2 + 1, bottom + height, -1, GRAY);   // frame
        c.box(x1, bottom, -1, x2, bottom + height - 1, -1, BLACK);         // dark panel
    }

    private static void speakers(Canvas c, int side) {
        for (int ax : new int[]{11, 28, 46}) {
            int x = side * ax;
            int top = headerTop(x) - 3, bottom = top - 8;
            c.box(x, bottom + 2, -1, x, top, -1, BLACK);
            c.box(x, bottom, 0, x, bottom + 1, 0, BLACK); // slight forward curve at the bottom
            for (int h = top + 1; h <= headerTop(x) - 2; h++) c.set(x, h, -1, "minecraft:iron_chain");
        }
    }

    // ---------------------------------------------------------------- front of stage

    private static void thrustAndBStage(Canvas c) {
        // Striped runway 5 wide sloping down from the lip.
        for (int d = 1; d <= 12; d++) {
            int top = Math.max(1, DECK - (d - 1) / 4);
            for (int x = -2; x <= 2; x++) {
                c.box(x, 0, d, x, top - 1, d, BLACK);
                c.set(x, top, d, (d % 2 == 0) ? YELLOW : BLACK);
            }
        }
        // Satellite deck 11 × 9 with clipped corners at d≈18, h=1 on silver legs.
        for (int x = -5; x <= 5; x++) {
            for (int d = 14; d <= 22; d++) {
                int ax = Math.abs(x), dd = Math.min(d - 14, 22 - d);
                if (ax + (2 - Math.min(dd, 2)) > 5) continue; // clipped corners
                boolean rim = ax == 5 || dd == 0 || ax + (2 - Math.min(dd, 2)) == 5;
                c.set(x, 1, d, rim ? YELLOW : BLACK);
            }
        }
        for (int x : new int[]{-4, 0, 4}) for (int d : new int[]{15, 18, 21}) c.set(x, 0, d, BARS);
    }

    private static void foh(Canvas c) {
        // Front of house: 19 × 9 × 6 open scaffold, railed deck, stair on audience-right.
        int x1 = -9, x2 = 9, d1 = 42, d2 = 50;
        for (int x = x1; x <= x2; x += 3) for (int d : new int[]{d1, d2}) c.box(x, 0, d, x, 4, d, BARS);
        for (int d = d1; d <= d2; d += 4) for (int x : new int[]{x1, x2}) c.box(x, 0, d, x, 4, d, BARS);
        c.box(x1, 5, d1, x2, 5, d2, PAVE);
        for (int x = x1; x <= x2; x++) { c.set(x, 6, d1, BARS); c.set(x, 6, d2, BARS); }
        for (int d = d1; d <= d2; d++) { c.set(x1, 6, d, BARS); if (d < 44 || d > 46) c.set(x2, 6, d, BARS); }
        // Stair up the audience-right side, rising towards the stage (= south); top step meets the deck at d=45.
        for (int i = 0; i <= 5; i++) for (int x = 10; x <= 11; x++) c.set(x, i, d2 - i, "minecraft:stone_brick_stairs[facing=south]");
        // Broad black rectangle on the wheel-facing side.
        c.box(-3, 1, d2 + 1, 3, 4, d2 + 1, BLACK);
    }

    private static void delayTower(Canvas c, int x, int d) {
        c.box(x - 3, -1, d - 3, x + 3, -1, d + 3, GRAY);
        for (int cx : new int[]{x - 3, x + 3}) for (int cd : new int[]{d - 3, d + 3}) c.set(cx, 0, cd, BLACK); // ballast
        for (int ox : new int[]{-1, 1}) for (int od : new int[]{-1, 1}) c.box(x + ox, 0, d + od, x + ox, 12, d + od, BARS);
        for (int h = 3; h <= 12; h += 3) {
            for (int ox = -1; ox <= 1; ox++) { c.set(x + ox, h, d - 1, BARS); c.set(x + ox, h, d + 1, BARS); }
            c.set(x - 1, h, d, BARS); c.set(x + 1, h, d, BARS);
        }
        // Triangular crown.
        c.box(x - 1, 13, d, x + 1, 13, d, SILVER);
        c.set(x, 14, d, SILVER);
        // Side arms with lamps, hanging black array facing the stage (towards -d).
        for (int ox : new int[]{-3, -2, 2, 3}) c.set(x + ox, 11, d, BARS);
        c.set(x - 3, 10, d, "minecraft:end_rod");
        c.set(x + 3, 10, d, "minecraft:end_rod");
        c.box(x, 6, d - 2, x, 10, d - 2, BLACK);
        c.set(x, 11, d - 2, "minecraft:iron_chain");
    }

    private static void barriers(Canvas c, boolean site) {
        for (int side : new int[]{-1, 1}) {
            barrierRun(c, side * 48, 3, side * 23, 46);
            barrierRun(c, side * 23, 46, side * 60, 62);
            barrierRun(c, side * 8, 13, side * 8, 24);
        }
        if (!site) barrierRun(c, -60, 62, -95, 62); // transverse run across the seaward lawn
    }

    private static void barrierRun(Canvas c, int x1, int d1, int x2, int d2) {
        int steps = Math.max(Math.abs(x2 - x1), Math.abs(d2 - d1));
        for (int i = 0; i <= steps; i++) {
            if (i % 15 >= 13) continue; // access breaks
            double t = steps == 0 ? 0 : (double) i / steps;
            c.set((int) Math.round(x1 + (x2 - x1) * t), 0, (int) Math.round(d1 + (d2 - d1) * t), BARS);
        }
    }

    // ---------------------------------------------------------------- flanks

    private static void decks(Canvas c) {
        // Inland (audience-right) stepped viewing deck: 19 × 86, rising to 6, flat upper deck.
        for (int x = 70; x <= 88; x++) {
            int top = Math.min(6, (x - 70) / 3);
            for (int d = 5; d <= 90; d++) c.box(x, 0, d, x, top, d, BLACK);
        }
        for (int d = 5; d <= 90; d++) { c.set(70, 1, d, BARS); c.set(88, 7, d, BARS); }
        for (int d = 5; d <= 90; d += 12) for (int x = 71; x <= 87; x++) c.set(x, Math.min(6, (x - 70) / 3) + 1, d, BARS);

        // Seaward (audience-left) wing: white windowed boxes on a cyan/purple plinth, 13 × 39 × 7.
        for (int x = -82; x <= -70; x++)
            for (int d = 5; d <= 43; d++) {
                for (int h = 0; h <= 2; h++) c.set(x, h, d, Math.floorMod(x + d + h, 4) < 2 ? "minecraft:cyan_terracotta" : "minecraft:purple_terracotta");
                boolean wall = x == -82 || x == -70 || d == 5 || d == 43;
                for (int h = 3; h <= 7; h++) {
                    if (!wall && h < 7) continue;
                    boolean window = x == -70 && h >= 4 && h <= 6 && d % 2 == 0;
                    c.set(x, h, d, window ? "minecraft:glass" : WHITE);
                }
            }
        // Two low burgundy platforms beside it.
        c.box(-80, 0, 47, -70, 1, 60, "minecraft:red_nether_bricks");
        c.box(-80, 0, 63, -70, 1, 77, "minecraft:red_nether_bricks");
    }

    private static void serviceYard(Canvas c) {
        for (int cx : new int[]{-42, -22, 22, 42}) marquee(c, cx, -36, 14, 10);
        for (int cx : new int[]{-56, 56}) marquee(c, cx, -30, 5, 5);
    }

    /** White peaked marquee, ridge along x. */
    private static void marquee(Canvas c, int cx, int cd, int width, int depth) {
        int x1 = cx - width / 2, x2 = x1 + width - 1, d1 = cd - depth / 2, d2 = d1 + depth - 1;
        for (int x = x1; x <= x2; x++) for (int d = d1; d <= d2; d++) {
            boolean wall = x == x1 || x == x2 || d == d1 || d == d2;
            if (wall) c.box(x, 0, d, x, 3, d, TENT);
            int fromEdge = Math.min(d - d1, d2 - d);
            c.set(x, 4 + fromEdge / 2, d, TENT);
        }
    }
}
