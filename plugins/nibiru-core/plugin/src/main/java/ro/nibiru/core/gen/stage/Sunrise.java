package ro.nibiru.core.gen.stage;

import ro.nibiru.core.gen.tex.Palettes;

import static ro.nibiru.core.gen.stage.Complex.*;

/** The horizon arch, folding sails and performance surfaces. All dimensions in metres. */
final class Sunrise {
    private final Complex a;

    Sunrise(Complex arena) {
        a = arena;
    }

    void build() {
        a.fill(-49, 0, 128, 49, 3, 146, Palettes.STAGE_FASCIA);
        a.fill(-49, 4, 128, 49, 4, 146, Palettes.STAGE_DECK);
        a.box(-49, 3, 128, 49, 3, 128, "dark_prismarine");
        for (int x = -48; x <= 48; x += 4) {
            a.set(x, 3, 128, x % 8 == 0 ? COLD : TEAL);
            a.set(x, 4, 128, "polished_blackstone");
        }
        runway();
        rig();
        corona();
        screen(0, 143, 9, 12, 12);
        for (int s : SIDES) wing(s);
        booth();
        // Nine launch plinths along the rear service aisle.
        for (int x = -52; x <= 52; x += 13) {
            a.box(x, 0, 147, x, 5, 147, DARK);
            a.set(x, 6, 147, STEEL);
        }
    }

    private void runway() {
        for (int z = 113; z < 128; z++) {
            int h = 2 + (z >= 118 ? 1 : 0) + (z >= 124 ? 1 : 0);
            a.box(-3, 0, z, 3, h - 1, z, INK);
            a.box(-3, h, z, 3, h, z, z == 118 || z == 124 ?
                    "polished_deepslate_stairs[facing=south,half=bottom]" : DARK);
            for (int s : SIDES) {
                a.set(3 * s, h, z, z % 4 == 0 ? PEARL : PINK);
                a.set(3 * s, 0, z, "dark_prismarine");
            }
        }
        for (int z = 102; z <= 113; z++) {
            for (int x = -8; x <= 8; x++) {
                double d = Math.hypot(x, (z - 107.5) * 1.25);
                if (d > 8.5) continue;
                a.box(x, 0, z, x, 1, z, d > 7 && x % 3 == 0 ? STEEL : INK);
                a.set(x, 2, z, d > 7.3 ? (x % 4 == 0 ? PEARL : PINK)
                        : d > 4 && d < 5 ? TEAL : DARK);
            }
        }
        for (int s : SIDES) {
            a.stairs(9 * s, 12 * s, 123, 0, 5, 1);
            // Grill stacks behind the optional subwoofer models.
            for (int x = 14; x <= 47; x += 4) {
                a.box((x - 1) * s, 0, 127, (x + 1) * s, 1, 127, "black_wool");
                a.box((x - 1) * s, 2, 127, (x + 1) * s, 2, 127, SLAB);
                a.set(x * s, 1, 127, "chiseled_polished_blackstone");
            }
        }
    }

    private void rig() {
        for (int s : SIDES) {
            for (int z : new int[]{132, 143}) a.mast(17 * s - (s < 0 ? 1 : 0), z, 5, 24);
        }
        // Open grid below the roof, with forward lighting bridge and two walkways above.
        for (int z = 132; z <= 144; z += 4) {
            a.box(-18, 22, z, 18, 22, z, DARK);
            a.box(-18, 23, z, 18, 23, z, RAIL);
            for (int x = -16; x <= 16; x += 4)
                a.set(x, 22, z, x % 8 == 0 ? PEARL : STEEL);
        }
        a.box(-18, 24, 129, 18, 24, 145, DARK);
        a.box(-17, 23, 129, 17, 23, 129, RAIL);
        a.box(-17, 22, 129, 17, 22, 129, STEEL);
        for (int x = -16; x <= 16; x += 4) {
            a.box(x, 22, 129, x, 22, 145, DARK);
            a.set(x, 23, 129, COLD);
            a.set(x, 22, 130, PEARL);
        }
        for (int s : SIDES) {
            // Access from the deck up the south face. A raised curb guards the remaining edge.
            int x = 16 * s;
            a.box(x, 5, 144, x, 24, 144, DARK);
            a.box(x, 5, 145, x, 24, 145, "ladder[facing=south]");
            a.box(-14, 25, 145, 14, 25, 145, RAIL);
            a.box(18 * s, 25, 130, 18 * s, 25, 145, RAIL);
            // Flown stacks with separate pick points for the model row.
            int px = s * 15;
            a.box(px - 1, 21, 130, px + 1, 21, 133, DARK);
            a.box(px, 20, 130, px, 20, 130, "iron_chain[axis=y]");
            a.box(px - 1, 19, 130, px + 1, 19, 131, DARK);
            for (int h = 11; h <= 18; h++) {
                a.box(px - 1, h, 132, px + 1, h, 132, INK);
                a.set(px, h, 132, h % 2 == 0 ? "polished_blackstone" : "black_wool");
            }
            a.box(px, 19, 132, px, 20, 132, "iron_chain[axis=y]");
        }
        // Upstage floor lights are on an elevated shelf to clear the DJ and booth.
        a.box(-14, 10, 140, 14, 10, 140, DARK);
        for (int x = -12; x <= 12; x += 3)
            a.set(x, 10, 140, x % 6 == 0 ? "purple_stained_glass" : PEARL);
        for (int s : SIDES) a.box(14 * s, 5, 140, 14 * s, 9, 140, RAIL);
    }

    private void screen(int x, int z, int bottom, int half, int height) {
        a.box(x - half - 1, 5, z, x + half + 1, bottom + height, z + 1, DARK);
        a.box(x - half, bottom, z, x + half, bottom + height - 1, z, INK);
        a.box(x - half, bottom - 1, z - 1, x + half, bottom - 1, z - 1, DARK);
        for (int s : SIDES) {
            int edge = x + s * (half + 1);
            a.box(edge, bottom - 1, z - 1, edge, bottom + height, z - 1, TEAL);
            for (int h = bottom; h < bottom + height; h += 4) a.set(edge, h, z - 1, COLD);
        }
        // A pixel-art eclipse on the dark fallback wall. The optional LED skin sits one metre forward.
        for (int i = -half; i <= half; i++) {
            for (int j = 0; j < height; j++) {
                double v = j - height * .5;
                double r = Math.hypot(i, v);
                int y = bottom + j;
                if (r < 4.65 && r > 3.35)
                    a.set(x + i, y, z, v < -1 ? PLUM : v < 1 ? PINK : v < 3 ? "pink_concrete" : PEARL);
                if (Math.abs(v - i * .30 + 1) < .6 && Math.abs(i) < 10)
                    a.set(x + i, y, z, Math.abs(i) == 5 ? COLD : BLUE);
                if (Math.abs(i) > 5 && Math.floorMod(i * 19 + j * 7, 37) == 0)
                    a.set(x + i, y, z, "purple_terracotta");
                if (i % 6 == 0 || j == 0 || j == height - 1)
                    a.set(x + i, y, z + 1, (j == 0 || j == height - 1) && i % 6 == 0 ? STEEL : INK);
                else if (Math.abs(i + j) % 6 == 0)
                    a.set(x + i, y, z + 1, "polished_basalt[axis=y]");
            }
            if (i % 4 == 0) a.set(x + i, bottom - 1, z - 1, i % 8 == 0 ? PEARL : TEAL);
        }
    }

    private void corona() {
        // A split sun, two concentric arches and a crown of tapered rays behind the mascot.
        for (int x = -16; x <= 16; x++) {
            for (int h = 25; h <= 46; h++) {
                double r = Math.hypot(x, h - 30);
                if (r <= 10.5) {
                    String colour = h >= 38 ? "yellow_concrete" : h >= 35 ? "orange_concrete"
                            : h >= 32 ? "red_concrete" : h >= 29 ? "pink_concrete" : PINK;
                    a.box(x, h, 136, x, h, 137, h < 34 && h % 2 == 0 ? PLUM : colour);
                    if (r > 9.35) a.set(x, h, 135, h % 3 == 0 ? GOLD : "pink_concrete");
                } else if (r >= 11.6 && r < 14.5) {
                    a.box(x, h, 134, x, h, 136, PLUM);
                    a.set(x, h, 133, r < 13 ? PINK : r < 14 ? "pink_concrete" : PEARL);
                } else if (r >= 15 && r < 16.6) {
                    a.box(x, h, 138, x, h, 139, r < 15.5 ? COLD : TEAL);
                }
            }
        }
        for (int x = -15; x <= 15; x += 3) {
            int h = 30 + (int) Math.round(Math.sqrt(225 - x * x));
            a.box(x, h - 2, 135, x, h, 138, DARK);
            int rise = x % 2 == 0 ? 4 : 2;
            a.box(x, h, 137, x, h + rise, 137, BLUE);
            a.set(x, h + rise + 1, 137, COLD);
        }
        a.box(-10, 25, 131, 10, 30, 132, INK);
        a.box(-10, 30, 131, 10, 30, 131, PLUM);
        a.box(-6, 30, 128, 6, 30, 135, DARK);
        a.label(0, 27, 130.45, "<gradient:#47ecff:#ff62b9>NEBUNIRU</gradient>", 6, 180);
        a.label(0, 21.95, 128.43, "PLAJĂ, TE ROG!", 3.4f, 180);
    }

    private void wing(int s) {
        screen(30 * s, 134, 7, 5, 14);
        // Tall inner sail, then two smaller echoes outside the IMAG frame.
        sail(s, 18, 7, 35, 131);
        sail(s, 36, 7, 29, 132);
        sail(s, 43, 6, 22, 133);
        a.box(22 * s, 21, 134, 40 * s, 22, 136, DARK);
        for (int x = 24; x <= 36; x++)
            a.box(x * s, 22, 133, x * s, 22 + (x - 24) / 3, 135,
                    x % 3 == 0 ? TEAL : "dark_prismarine");
        // Wing fixtures on projecting steel shelves, clear of the fins.
        for (int x : new int[]{20, 28, 36, 44}) {
            a.box(x * s, 5, 131, x * s, 7, 132, DARK);
            a.box(x * s, 7, 130, x * s, 7, 132, STEEL);
            a.set(x * s, 6, 131, PEARL);
        }
        for (int x : new int[]{25, 37, 47}) {
            a.mast(x * s, 141, 5, 17);
            a.box(x * s, 17, 135, x * s, 17, 142, DARK);
        }
        a.box(20 * s, 17, 141, 48 * s, 17, 142, DARK);
        a.box(20 * s, 18, 142, 48 * s, 18, 142, RAIL);
        for (int x : new int[]{27, 40, 46}) {
            a.box(x * s - 1, 16, 141, x * s + 1, 16, 141, PLUM);
            a.set(x * s, 15, 141, GOLD);
        }
        // Fly gallery behind the IMAG. A second ladder serves each side.
        a.box(20 * s, 17, 140, 48 * s, 17, 140, SLAB);
        for (int x : new int[]{27, 40, 46}) a.box(x * s - 1, 17, 140, x * s + 1, 17, 140, DARK);
        a.box(20 * s, 18, 140, 48 * s, 18, 140, RAIL);
        a.box(42 * s, 5, 142, 42 * s, 17, 142, DARK);
        a.box(42 * s, 5, 143, 42 * s, 17, 143, "ladder[facing=south]");
        a.set(42 * s, 18, 142, "air");
        // Paired stage doors at deck level, accessed from protected rear stairs.
        a.box(19 * s, 5, 145, 49 * s, 9, 146, "black_wool");
        a.box(20 * s, 5, 145, 22 * s, 8, 146, "air");
        a.box(20 * s, 0, 142, 22 * s, 4, 146, "air");
        a.stairs(20 * s, 22 * s, 146, 0, 5, -1);
        for (int x : new int[]{19, 23}) {
            a.box(x * s, 5, 142, x * s, 5, 145, RAIL);
            a.set(x * s, 6, 146, GOLD);
        }
        a.label(21 * s, 8, 146.56, s < 0 ? "CULISE · VEST" : "CULISE · EST", 1.25f, 0);
        a.box(32 * s, 9, 146, 48 * s, 9, 146, PLUM);
        a.box(49 * s, 5, 130, 49 * s, 5, 144, RAIL);
        for (int x = 25; x <= 49; x += 4) {
            a.box(x * s, 5, 146, x * s, 8, 146, DARK);
            a.set(x * s, 8, 146, x % 8 == 1 ? GOLD : STEEL);
            a.set(x * s, 9, 146, TEAL);
        }
    }

    private void sail(int s, int start, int w, int top, int z) {
        for (int h = 5; h <= top; h++) {
            double t = (h - 5.0) / (top - 5);
            int left = (int) (w * t * t * .88);
            int depth = (int) (3 * t);
            for (int i = left; i < w; i++) {
                int x = s * (start + i);
                int face = z + depth + i / 3;
                a.box(x, h, face, x, h, z + 6, i == w - 1 ? TEAL : INK);
                String skin = i == left ? (h % 4 == 0 ? COLD : BLUE) :
                        i == w - 1 ? "dark_prismarine" : i == left + 1 ? PLUM :
                                (h + i * 2) % 10 < 3 ? "pink_concrete" : PINK;
                a.set(x, h, face, skin);
                if (i == left || i == w - 1)
                    a.set(x, h, face - 1, i == left ? (h % 4 == 0 ? PEARL : "cyan_stained_glass") : STEEL);
            }
            a.set(s * (start + w - 1), h, z + 6, h % 5 == 0 ? STEEL : DARK);
        }
    }

    private void booth() {
        a.box(-6, 5, 133, 6, 6, 138, INK);
        a.box(-6, 6, 133, 6, 6, 133, TEAL);
        for (int x = -6; x <= 6; x += 3) a.set(x, 6, 133, PEARL);
        a.stairs(-2, 2, 131, 5, 2, 1);
        for (int s : SIDES) {
            a.stairs(3 * s, 5 * s, 140, 5, 2, -1);
            a.box(7 * s, 4, 136, 21 * s, 4, 136, "yellow_terracotta");
            a.box(19 * s, 4, 136, 19 * s, 4, 141, "yellow_terracotta");
            a.set(5 * s, 7, 136, "note_block");
        }
        a.box(-3, 7, 136, 3, 7, 136, "polished_blackstone");
        for (int x = -3; x <= 3; x++)
            a.set(x, 8, 136, x % 3 == 0 ? "daylight_detector" : "heavy_weighted_pressure_plate");
        a.label(0, 5.3, 132.4, "<aqua>NEBUNIRU</aqua>", 1.6f, 180);
    }
}
