package ro.nibiru.events.venue;

import java.util.List;

/**
 * The Beraria (zone C) beer garden overlay, in absolute site coordinates that match ey's
 * {@code FoodCourt.beerGarden}: deck x -286..-228, z -176..-114 (inlay border included), the reed-roof hall north of
 * z -179 with its barrel counter (left untouched). The overlay clears ey's grid of picnic tables and parasols inside the
 * border and lays out three bars facing south, a small acoustic stage facing east with a dance floor, tidy picnic tables
 * (players sit with a right click), hay-bale lounges for seated guests, high tables, lanterns, hedges and a lit entrance
 * arch on the east edge. Pure data like {@link BackstagePlan}. Docs: docs/BERARIA.md.
 */
final class BerariaPlan {
    /** ey's garden deck, border included. Nothing outside x X1..X2, z Z1..Z2 is edited. */
    static final int X1 = -286, X2 = -228, Z1 = -176, Z2 = -114;
    /** The bars: id (as in beraria.yml) and the centre column of the seven-wide counter at z {@link #COUNTER_Z}. */
    record Bar(String id, int x, String title) {}
    static final List<Bar> BARS = List.of(new Bar("halba", -262, "Bar Halba"),
            new Bar("limonada", -248, "Limonaderie"), new Bar("fresh", -234, "Fresh si ceai rece"));
    static final int COUNTER_Z = -172, BACK_Z = -175;
    /** The stage riser: x -284..-279, z -151..-139, standing level y 81, facing east (yaw -90). */
    static final int RISER_X1 = -284, RISER_X2 = -279, RISER_Z1 = -151, RISER_Z2 = -139;
    /** The dance floor in front of it. */
    static final int DANCE_X1 = -278, DANCE_X2 = -270;
    /** Entrance arch on the east border, open between z -148 and -142. */
    static final int ARCH_X = -228, ARCH_Z1 = -149, ARCH_Z2 = -141;
    /** Picnic tables (centre of the three-long top, along x) and hay-bale lounges (centre stump). */
    static final List<int[]> PICNICS = List.of(
            new int[]{-260, -160}, new int[]{-254, -160}, new int[]{-242, -160}, new int[]{-236, -160},
            new int[]{-260, -153}, new int[]{-254, -153}, new int[]{-242, -153}, new int[]{-236, -153},
            new int[]{-261, -137}, new int[]{-253, -137}, new int[]{-245, -137}, new int[]{-237, -137},
            new int[]{-261, -123}, new int[]{-253, -123}, new int[]{-245, -123}, new int[]{-237, -123},
            new int[]{-272, -158}, new int[]{-272, -131},
            new int[]{-266, -160}, new int[]{-266, -153}, new int[]{-230, -160}, new int[]{-230, -153},
            new int[]{-261, -117}, new int[]{-253, -117}, new int[]{-245, -117}, new int[]{-237, -117});
    static final List<int[]> LOUNGES = List.of(
            new int[]{-281, -170}, new int[]{-274, -166}, new int[]{-281, -160},
            new int[]{-281, -130}, new int[]{-274, -124}, new int[]{-281, -119},
            new int[]{-257, -130}, new int[]{-249, -130}, new int[]{-241, -130}, new int[]{-233, -130});
    static final List<int[]> HIGH_TABLES = List.of(new int[]{-256, -167}, new int[]{-254, -167},
            new int[]{-242, -167}, new int[]{-240, -167}, new int[]{-268, -164}, new int[]{-230, -164});

    private final VenuePlan p;

    BerariaPlan(VenuePlan plan) { p = plan; }

    void build() {
        // ey's 99 picnic tables and parasols stand on y 80..84 inside the border; nothing else of the site does.
        p.box(X1 + 1, 80, Z1 + 1, X2 - 1, 84, Z2 - 1, "air");
        aisles();
        stage();
        bars();
        for (int[] t : PICNICS) picnic(t[0], t[1]);
        for (int[] t : LOUNGES) lounge(t[0], t[1]);
        for (int[] t : HIGH_TABLES) high(t[0], t[1]);
        greenery();
        arch();
    }

    // ------------------------------------------------------------------ floor

    private void aisles() {
        // Main aisle from the arch to the dance floor, lit by lantern posts on both edges.
        for (int x = -268; x <= X2 - 1; x++)
            for (int z = -147; z <= -143; z++)
                p.put(x, 79, z, z == -147 || z == -143 ? "stripped_spruce_wood" : "spruce_planks");
        for (int x = -263; x <= -233; x += 6)
            for (int z : new int[]{-148, -142}) lamp(x, z);
        // Bar forecourt where the queues stand, and the walk down from the lemonade bar.
        for (int x = -267; x <= -229; x++)
            for (int z = -171; z <= -168; z++) p.put(x, 79, z, "packed_mud");
        for (int x = -250; x <= -246; x++)
            for (int z = -167; z <= -148; z++) p.put(x, 79, z, x == -250 || x == -246 ? "stripped_spruce_wood" : "spruce_planks");
    }

    // ------------------------------------------------------------------ stage

    private void stage() {
        // Riser one block high (performers stand at y 81) with a warm lit front edge.
        for (int x = RISER_X1; x <= RISER_X2; x++)
            for (int z = RISER_Z1; z <= RISER_Z2; z++)
                p.put(x, 80, z, x == RISER_X2 ? (Math.floorMod(z, 3) == 0 ? "ochre_froglight" : "stripped_spruce_wood")
                        : "spruce_planks");
        for (int x = -282; x <= -281; x++) {
            p.put(x, 80, RISER_Z1 - 1, "spruce_stairs[facing=south]");
            p.put(x, 80, RISER_Z2 + 1, "spruce_stairs[facing=north]");
        }
        // Back wall with three posts; the backdrop model (string-light curtain, sign, two spots) hangs in front of it.
        for (int z = RISER_Z1 - 1; z <= RISER_Z2 + 1; z++) {
            boolean post = z == RISER_Z1 - 1 || z == RISER_Z2 + 1 || z == -145;
            p.box(-285, 80, z, -285, 84, z, post ? "stripped_dark_oak_log" : "dark_oak_planks");
            p.put(-285, 85, z, post ? "ochre_froglight" : "dark_oak_slab");
        }
        // Invisible warm fill light over the band.
        for (int z : new int[]{-149, -145, -141}) p.put(-281, 83, z, "light[level=13]");
        p.pieces.add(new VenuePlan.Piece("beraria_backdrop", -283.95, 81, -144.5, -90));
        p.pieces.add(new VenuePlan.Piece("beraria_speaker", -278.9, 81, -150.4, -90));
        p.pieces.add(new VenuePlan.Piece("beraria_speaker", -278.9, 81, -138.6, -90));
        p.pieces.add(new VenuePlan.Piece("beraria_mic", -279.75, 81, -144.5, -90));
        p.pieces.add(new VenuePlan.Piece("beraria_mic", -280.6, 81, -147.6, -90));
        p.pieces.add(new VenuePlan.Piece("beraria_drums", -282.3, 81, -141.5, -90));
        // Dance floor: spruce and cherry squares with froglight studs, a dark rim, lantern posts on the front corners.
        for (int x = DANCE_X1; x <= DANCE_X2 + 1; x++)
            for (int z = RISER_Z1 - 1; z <= RISER_Z2 + 1; z++) {
                boolean rim = x == DANCE_X2 + 1 || z == RISER_Z1 - 1 || z == RISER_Z2 + 1;
                int u = Math.floorDiv(x - DANCE_X1, 3), v = Math.floorDiv(z - RISER_Z1, 3);
                boolean stud = !rim && Math.floorMod(x - DANCE_X1, 3) == 1 && Math.floorMod(z - RISER_Z1, 3) == 1 && (u + v) % 2 == 0;
                p.put(x, 79, z, rim ? "stripped_dark_oak_wood" : stud ? "ochre_froglight"
                        : (u + v) % 2 == 0 ? "cherry_planks" : "spruce_planks");
            }
        for (int z : new int[]{RISER_Z1 - 2, RISER_Z2 + 2}) {
            lamp(DANCE_X2 + 1, z);
            lamp(DANCE_X1, z);
        }
    }

    // ------------------------------------------------------------------ bars

    private void bars() {
        for (Bar bar : BARS) {
            int x = bar.x();
            p.box(x - 3, 80, BACK_Z, x + 3, 82, BACK_Z, "stripped_spruce_wood");
            for (int side : new int[]{-3, 3}) p.box(x + side, 80, BACK_Z + 1, x + side, 81, COUNTER_Z - 1, "spruce_fence");
            p.box(x - 3, 80, COUNTER_Z, x + 3, 80, COUNTER_Z, "stripped_spruce_wood");
            p.box(x - 2, 79, BACK_Z + 1, x + 2, 79, COUNTER_Z - 1, "spruce_planks");
            for (int dx : new int[]{-2, 2})
                p.stops.add(new VenuePlan.Stop(new VenuePlan.Pos(x + dx, 81, COUNTER_Z),
                        bar.title() + " - click dreapta pentru meniu", null, true));
            p.pieces.add(new VenuePlan.Piece("beraria_bar_" + bar.id(), x + .5, 80, COUNTER_Z + 1, 0));
        }
    }

    // ------------------------------------------------------------------ tables

    /** Picnic table along x: slab top, stair benches north and south (every bench block is a seat), a parasol. */
    private void picnic(int x, int z) {
        for (int dx = -1; dx <= 1; dx++) {
            p.put(x + dx, 80, z, "spruce_slab[type=top]");
            seat(x + dx, z - 1, "spruce_stairs[facing=north]");
            seat(x + dx, z + 1, "spruce_stairs[facing=south]");
        }
        p.pieces.add(new VenuePlan.Piece("beraria_parasol", x + .5, 81, z + .5, 0));
    }

    private void seat(int x, int z, String stairs) {
        p.put(x, 80, z, stairs);
        p.stops.add(new VenuePlan.Stop(new VenuePlan.Pos(x, 80, z), "Loc de stat - click dreapta, SHIFT ca sa te ridici", null, false));
    }

    /** Stump table with four hay bales around it; the guests of beraria-guests sit on the bales. */
    private void lounge(int x, int z) {
        // A low stump table: its top stays level with the bales, so the parasol keeps clear of ey's festoon beads.
        p.put(x, 80, z, "stripped_spruce_log");
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) p.put(x + d[0], 80, z + d[1], "hay_block");
        p.pieces.add(new VenuePlan.Piece("beraria_parasol", x + .5, 81, z + .5, 45));
    }

    /** Standing table: a fence leg and a trapdoor top at bar height. */
    private void high(int x, int z) {
        p.put(x, 80, z, "spruce_fence");
        p.put(x, 81, z, "spruce_trapdoor[half=bottom]");
    }

    private void lamp(int x, int z) {
        p.box(x, 80, z, x, 81, z, "spruce_fence");
        p.put(x, 82, z, "lantern");
    }

    // ------------------------------------------------------------------ greenery and arch

    private void greenery() {
        // Low flowering hedge along the west, north-west and south borders, broken for the stage and the aisles.
        for (int z = Z1 + 1; z <= Z2 - 1; z++) {
            if (z >= RISER_Z1 - 2 && z <= RISER_Z2 + 2) continue;
            hedge(-285, z);
        }
        for (int x = -284; x <= X2 - 1; x++) {
            if (x >= -268 && x <= -266) continue;
            hedge(x, Z2 - 1);
        }
        // Planters on the aisle corners and beside the bars.
        for (int[] c : new int[][]{{-266, -150}, {-266, -140}, {-230, -150}, {-230, -140}, {-269, -173}, {-241, -173},
                {-255, -173}, {-229, -173}, {-264, -165}, {-232, -165}, {-249, -141}, {-249, -118}})
            planter(c[0], c[1]);
    }

    private void hedge(int x, int z) {
        p.put(x, 80, z, Math.floorMod(x * 7 + z * 3, 5) == 0 ? "flowering_azalea_leaves[persistent=true]" : "azalea_leaves[persistent=true]");
    }

    private void planter(int x, int z) {
        p.put(x, 79, z, "moss_block");
        p.put(x, 80, z, Math.floorMod(x + z, 2) == 0 ? "flowering_azalea" : "azalea");
    }

    private void arch() {
        for (int z : new int[]{ARCH_Z1, ARCH_Z2}) {
            p.box(ARCH_X, 80, z, ARCH_X, 85, z, "stripped_dark_oak_log");
            p.put(ARCH_X, 86, z, "ochre_froglight");
        }
        p.box(ARCH_X, 86, ARCH_Z1 + 1, ARCH_X, 86, ARCH_Z2 - 1, "dark_oak_planks");
        for (int z : new int[]{-147, -145, -143}) p.put(ARCH_X, 85, z, "lantern[hanging=true]");
        p.pieces.add(new VenuePlan.Piece("beraria_arch", ARCH_X + .5, 87, -144.5, -90));
    }
}
