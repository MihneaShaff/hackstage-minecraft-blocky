package ro.nibiru.events.venue;

import java.util.List;

/**
 * The trampoline park of Hype Play (zone E), over ey's {@code Fun.trampolines} slime pads (x 90..109, z 34..48), moved 3 blocks west so the burger counter keeps its queue.
 * Six round trampolines in two rows (BetterModel {@code tramp_<colour>}) stand on an invisible barrier bed one block
 * high, a glowing ring ({@code tramp_ring_<colour>}) floats over each one, higher from trampoline to trampoline. The floor
 * is a soft-play checker with safety mats round every bed, a padded low wall with two entrances and lit corner posts.
 * Pure data like {@link BerariaPlan}; {@link Trampolines} does the bouncing. Docs: docs/TRAMPOLINES.md.
 */
final class TrampolinePlan {
    /** The park, wall included. Nothing outside x X1..X2, z Z1..Z2 is edited. */
    static final int X1 = 84, X2 = 109, Z1 = 33, Z2 = 52;
    /** The east wall stands one block in: x 109 stays a walkway for the burger counter (MarketPlan, x 110..112). */
    static final int EAST_WALL = 108;
    /** Entrances in the north and south walls. */
    static final int GATE_X1 = 94, GATE_X2 = 98;
    /** Players stand on the beds at this height; the mat of the models is drawn there. */
    static final int MAT_Y = 81;
    /** A trampoline: centre column, colour of its model and ring, ring height above the mat. */
    record Bed(int x, int z, String colour, double ring) {
        double cx() { return x + .5; }
        double cz() { return z + .5; }
        double ringY() { return MAT_Y + ring; }
    }
    /** In order of difficulty: each ring needs one bounce level more (see {@link Trampolines#POWER}). */
    static final List<Bed> BEDS = List.of(
            new Bed(89, 39, "pink", 3.6), new Bed(96, 39, "cyan", 5), new Bed(103, 39, "gold", 6.4),
            new Bed(103, 47, "lime", 8), new Bed(96, 47, "orange", 9.8), new Bed(89, 47, "purple", 11.6));

    private final VenuePlan p;

    TrampolinePlan(VenuePlan plan) { p = plan; }

    /** Barrier cells of a bed: 5 x 5 without the corners. */
    static boolean bedCell(Bed b, int x, int z) {
        int dx = Math.abs(x - b.x()), dz = Math.abs(z - b.z());
        return dx <= 2 && dz <= 2 && !(dx == 2 && dz == 2);
    }

    void build() {
        // ey's pads and frames are flat at y 79; nothing of the site stands higher inside the park.
        p.box(X1, 80, Z1, X2, 84, Z2, "air");
        floor();
        wall();
        for (Bed b : BEDS) bed(b);
        p.pieces.add(new VenuePlan.Piece("tramp_sign", 91.5, 80, 34.4, 0));
    }

    private void floor() {
        for (int x = X1; x <= X2; x++)
            for (int z = Z1; z <= Z2; z++) {
                boolean edge = x == X1 || x == EAST_WALL || z == Z1 || z == Z2;
                double near = 99;
                for (Bed b : BEDS) near = Math.min(near, Math.hypot(x + .5 - b.cx(), z + .5 - b.cz()));
                String block = x > EAST_WALL ? "smooth_stone" : edge ? "polished_blackstone"
                        : near <= 2.6 ? "blue_concrete"
                        : near <= 3.7 ? "cyan_concrete"
                        : (Math.floorDiv(x, 2) + Math.floorDiv(z, 2)) % 2 == 0 ? "light_blue_concrete" : "white_concrete";
                p.put(x, 79, z, block);
            }
    }

    private void wall() {
        for (int x = X1; x <= EAST_WALL; x++)
            for (int z : new int[]{Z1, Z2})
                if (x < GATE_X1 || x > GATE_X2) p.put(x, 80, z, "cyan_wool");
        for (int z = Z1 + 1; z < Z2; z++)
            for (int x : new int[]{X1, EAST_WALL}) p.put(x, 80, z, "cyan_wool");
        for (int[] c : new int[][]{{X1, Z1}, {EAST_WALL, Z1}, {X1, Z2}, {EAST_WALL, Z2}, {GATE_X1 - 1, Z1}, {GATE_X2 + 1, Z1},
                {GATE_X1 - 1, Z2}, {GATE_X2 + 1, Z2}}) {
            p.box(c[0], 80, c[1], c[0], 81, c[1], "quartz_pillar");
            p.put(c[0], 82, c[1], "sea_lantern");
        }
    }

    private void bed(Bed b) {
        for (int x = b.x() - 2; x <= b.x() + 2; x++)
            for (int z = b.z() - 2; z <= b.z() + 2; z++)
                if (bedCell(b, x, z)) p.put(x, 80, z, "barrier");
        for (int[] d : new int[][]{{3, 0}, {-3, 0}, {0, 3}, {0, -3}})
            p.put(b.x() + d[0], 80, b.z() + d[1], "smooth_quartz_slab[type=bottom]");
        p.put(b.x(), 84, b.z(), "light[level=15]");
        p.pieces.add(new VenuePlan.Piece("tramp_" + b.colour(), b.cx(), 80, b.cz(), 0));
        // The ring model's tube is centred 1.5 px above its origin.
        p.pieces.add(new VenuePlan.Piece("tramp_ring_" + b.colour(), b.cx(), b.ringY() - 1.5 / 16, b.cz(), 0));
    }
}
