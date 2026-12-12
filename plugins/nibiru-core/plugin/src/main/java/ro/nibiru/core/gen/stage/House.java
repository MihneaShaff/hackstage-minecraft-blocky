package ro.nibiru.core.gen.stage;

import ro.nibiru.core.gen.site.Draw;
import ro.nibiru.core.gen.tex.Mix;
import ro.nibiru.core.gen.tex.Palettes;

import static ro.nibiru.core.gen.stage.Complex.*;

/** Public floor, access routes, control room and audience facilities. */
final class House {
    private final Complex a;

    House(Complex arena) {
        a = arena;
    }

    void build() {
        Mix sand = Mix.of("smooth_sandstone", 55, "cut_sandstone", 30, "sandstone", 15).clump(.93, 6);
        a.fill(-73, -1, 40, 73, -1, 175, sand);
        a.fill(-73, -1, 121, 73, -1, 175, Palettes.PAVING_WORN);
        for (int z = 89; z <= 120; z++) {
            int w = 17 + z - 89;
            a.fill(-w, -1, z, w, -1, z, Palettes.INLAY);
        }
        // Three open spiral arms lead around the crew fence.
        for (int i = 0; i < 3; i++)
            for (double t = 0; t < 3.65; t += .014) {
                double angle = t + 2 * Math.PI * i / 3;
                double r = 14 + 6 * t;
                int x = (int) Math.round(Math.cos(angle) * r);
                int z = 78 + (int) Math.round(Math.sin(angle) * r);
                a.box(x, -1, z, x + 1, -1, z + 1, t < 1 ? PLUM : t < 2.4 ? PINK : "pink_concrete");
            }
        for (int s : SIDES) {
            a.fill(s * 48, -1, 40, s * 53, -1, 120, Palettes.PAVING);
            for (int z = 44; z <= 120; z += 8) a.set(48 * s, -1, z, GOLD);
            island(19 * s, 53, 6);
            island(64 * s, 57, 7);
            island(64 * s, 112, 6);
            vip(s);
            delay(s * 24, 84);
            delay(s * 45, 64);
            a.box(7 * s, 0, 40, 7 * s, 5, 40, DARK);
            a.box(7 * s, 5, 40, 10 * s, 6, 40, PLUM);
            a.set(7 * s, 4, 40, PEARL);
            a.label(8.5 * s, 5.2, 39.45, "ARENA A", 1.55f, 180);
        }
        accessible();
        barriers();
        foh();
    }

    private void island(int x, int z, int r) {
        Draw.disc(a.out, x, -1, z, r, Palettes.LAWN);
        Draw.ring(a.out, x, 0, z, r - 1, r, Mix.solid("smooth_quartz_slab[type=bottom]"));
        for (int s : SIDES) {
            a.box(x + s, 0, z - 1, x + 2 * s, 0, z + 1, HEDGE);
            a.set(x + 2 * s, 1, z + 1, "flowering_azalea_leaves[persistent=true]");
            a.set(x + s * (r - 1), 0, z, GOLD);
        }
        palm(a, x - 1, z, 11);
        palm(a, x + 3, z - 2, 8);
    }

    static void palm(Complex a, int x, int z, int height) {
        int lean = x < 0 ? -1 : 1;
        a.box(x, 0, z, x, height / 2, z, "jungle_wood");
        x += lean;
        a.box(x, height / 2, z, x, height, z, "stripped_jungle_wood");
        a.set(x, height - 1, z, GOLD);
        for (int i = 0; i < 8; i++) {
            int dx = (int) Math.round(Math.cos(Math.PI * i / 4));
            int dz = (int) Math.round(Math.sin(Math.PI * i / 4));
            int px = x, pz = z, py = height;
            for (int j = 1; j <= (i % 2 == 0 ? 5 : 3); j++) {
                int h = height + (j < 3 ? 1 : 3 - j);
                String leaf = j < 3 ? "jungle_leaves[persistent=true]" : "oak_leaves[persistent=true]";
                a.box(px, py, pz, px + dx, h, pz, leaf);
                a.set(px + dx, h, pz + dz, leaf);
                px += dx;
                pz += dz;
                py = h;
            }
        }
    }

    private void barriers() {
        for (int s : SIDES) {
            a.box(11 * s, 0, 120, 53 * s, 0, 120, RAIL);
            a.box(11 * s, 0, 98, 11 * s, 0, 120, RAIL);
            a.box(53 * s, 0, 120, 53 * s, 0, 146, RAIL);
            for (int x : new int[]{16, 40, 50}) {
                a.gate(s * x, 120, "south");
                for (int d : SIDES) a.set(s * x + d, 0, 120, GOLD);
            }
            a.gate(11 * s, 109, "east");
            for (int x = 14; x <= 50; x += 6) a.set(s * x, -1, 119, PEARL);
            // Secondary crowd crush barrier with a pair of escape lanes at each end.
            a.box(17 * s, 0, 97, 39 * s, 0, 97, RAIL);
            for (int x : new int[]{21, 33}) a.gate(x * s, 97, "north");
            for (int x : new int[]{17, 39}) a.set(x * s, 0, 97, DARK);
        }
        a.box(-11, 0, 98, 11, 0, 98, RAIL);
        for (int x : new int[]{-6, 6}) a.gate(x, 98, "south");
    }

    private void foh() {
        a.rail(-12, 0, 68, 12, 89, RAIL);
        a.gate(0, 68, "south");
        a.gate(12, 81, "east");
        a.box(-8, 0, 75, 8, 2, 85, DARK);
        a.fill(-8, 2, 75, 8, 2, 85, Palettes.STAGE_DECK);
        a.rail(-8, 3, 75, 8, 85, PANE);
        a.stairs(-2, 2, 72, 0, 3, 1);
        a.box(-2, 3, 75, 2, 3, 75, "air");
        for (int s : SIDES) {
            for (int z : new int[]{75, 85}) {
                a.box(s * 8, 0, z, s * 8, 7, z, STEEL);
                a.set(s * 8, 6, z, COLD);
            }
            // Fixed console spine behind each detailed model, with the operators to the north.
            for (int x = 2; x <= 5; x++) {
                a.set(s * x, 3, 83, x == 2 ? "note_block" : INK);
                a.set(s * x, 4, 83, s < 0 ? "daylight_detector" : "light_weighted_pressure_plate");
            }
            a.label(s * 3.5, 3.25, 82.4, s < 0 ? "<aqua>LUMINI" : "<gold>SUNET", 1, 180);
            a.box(s * 7, 3, 77, s * 7, 4, 80, INK);
            for (int z : new int[]{77, 79}) a.set(s * 7, 4, z, "observer[facing=north]");
            a.box(s * 8, 3, 78, s * 8, 7, 78, DARK);
            a.box(s * 8, 0, 78, s * 8, 2, 78, DARK);
            a.box(s * 9, 0, 78, s * 9, 7, 78, "ladder[facing=" + (s > 0 ? "east" : "west") + "]");
        }
        a.box(-8, 7, 75, 8, 7, 85, DARK);
        a.box(-8, 7, 75, 8, 7, 75, PLUM);
        a.box(-8, 7, 85, 8, 7, 85, TEAL);
        a.rail(-8, 8, 75, 8, 85, RAIL);
        for (int s : SIDES) {
            a.set(s * 8, 8, 78, "air");
            a.box(3 * s, 8, 85, 6 * s, 8, 85, DARK);
            a.set(5 * s, 7, 80, GOLD);
            a.box(6 * s, 6, 75, 7 * s, 6, 75, PINK);
        }
        // The weather hood wraps the two sides. Leave the entire stage-facing bay open.
        for (int s : SIDES) {
            a.box(s * 8, 4, 79, s * 8, 5, 82, "cyan_stained_glass");
            a.box(s * 8, 6, 79, s * 8, 6, 84, TEAL);
            a.box(s * 8, 1, 75, s * 3, 1, 75, PLUM);
            a.box(s * 7, 3, 75, s * 4, 5, 75, "purple_stained_glass");
            a.box(s * 3, 3, 75, s * 3, 6, 75, DARK);
            a.set(3 * s, 5, 75, PEARL);
            for (int i = 0; i < 3; i++) {
                a.box(3 * s, 0, 72 + i, 3 * s, i, 72 + i, i == 0 ? PEARL : DARK);
                a.set(3 * s, i + 1, 72 + i, RAIL);
            }
            a.box(8 * s, 8, 80, 8 * s, 10, 80, "polished_blackstone_wall");
            a.set(8 * s, 11, 80, "end_rod[facing=up]");
        }
        a.label(0, 6.1, 74.4, "<gradient:#56ffff:#ff6bea>FOH  /  ECHIPĂ</gradient>", 2.25f, 180);
        a.label(0, 1.5, 67.45, "ACCES TEHNIC", 1.1f, 180);
        // Flush armoured cable crossing to the underside of B-stage.
        a.box(-1, -1, 86, 1, -1, 102, "black_concrete");
        for (int z = 86; z <= 101; z++) {
            if (z == 89 || z == 98) continue;
            a.set(0, 0, z, "black_carpet");
            for (int s : SIDES) a.set(s, 0, z, "yellow_carpet");
        }
    }

    private void delay(int x, int z) {
        a.box(x - 2, 0, z - 2, x + 2, 0, z + 2, DARK);
        a.mast(x, z, 1, 13);
        a.box(x - 1, 13, z - 3, x + 2, 13, z + 2, DARK);
        a.box(x, 9, z - 1, x + 1, 12, z - 1, INK);
        a.box(x, 14, z, x + 1, 14, z + 1, TEAL);
        a.set(x, 15, z, PEARL);
        for (int s : SIDES) a.set(x + s * 2, 0, z, COLD);
    }

    private void accessible() {
        // Four half-height transitions. No jumping, gate or ladder required.
        a.box(33, 0, 77, 42, 1, 87, DARK);
        a.rail(33, 2, 77, 42, 87, PANE);
        a.box(35, 2, 77, 39, 2, 77, "air");
        for (int i = 0; i < 4; i++) {
            int z = 65 + i * 3;
            if (i >= 2) a.box(35, 0, z, 39, 0, z + 2, DARK);
            a.box(35, i / 2, z, 39, i / 2, z + 2, i % 2 == 0 ? "smooth_quartz_slab[type=bottom]" : WHITE);
            for (int x : new int[]{34, 40}) a.box(x, 0, z, x, i / 2 + 1, z + 2, RAIL);
        }
        a.box(33, 1, 77, 33, 1, 87, TEAL);
        a.label(37, 2.2, 64.4, "ACCES LIBER · ADA", 1.45f, 180);
    }

    private void vip(int s) {
        int x = s * 62;
        a.box(x - 7, 0, 78, x + 7, 3, 102, DARK);
        a.fill(x - 7, 3, 78, x + 7, 3, 102, Palettes.DECK);
        a.rail(x - 7, 4, 78, x + 7, 102, PANE);
        a.stairs(x - 2, x + 2, 74, 0, 4, 1);
        a.box(x - 2, 4, 78, x + 2, 4, 78, "air");
        for (int z = 78; z <= 102; z += 4) {
            a.box(x - s * 7, 0, z, x - s * 7, 2, z, PLUM);
            a.set(x - s * 7, 2, z, PEARL);
        }
        for (int z : new int[]{81, 88, 95}) {
            for (int i : new int[]{-3, 6}) a.box(x + i * s, 4, z, x + i * s, 9, z, TIMBER);
            a.box(x - 4, 9, z, x + 4, 9, z, "stripped_spruce_log[axis=x]");
            a.set(x, 8, z, "lantern[hanging=true]");
        }
        for (int z = 80; z <= 96; z++) {
            a.box(x - 4 * s, 10, z, x + 7 * s, 10, z, z % 3 == 0 ? PINK : "white_wool");
            if (z % 3 == 0) a.set(x - 4 * s, 9, z, "pink_wool");
        }
        a.box(x + 3 * s, 4, 83, x + 3 * s, 4, 93, "barrel[facing=up]");
        a.box(x - 4, 4, 98, x + 4, 4, 98, "cherry_stairs[facing=north,half=bottom]");
        a.label(x, 8, 79.4, "<gold>VIP · LA ÎNĂLȚIME", 2, 180);
    }
}
