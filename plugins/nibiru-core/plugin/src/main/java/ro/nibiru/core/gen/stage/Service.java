package ro.nibiru.core.gen.stage;

import ro.nibiru.core.gen.tex.Palettes;

import static ro.nibiru.core.gen.stage.Complex.*;

/** Truck court, pass office and artist compound. Buildings are addressed from their door centre. */
final class Service {
    private final Complex a;

    Service(Complex arena) {
        a = arena;
    }

    void build() {
        a.fill(-73, -1, 150, 4, -1, 175, Palettes.INLAY);
        a.box(-72, 0, 122, -72, 1, 174, RAIL);
        a.box(-72, 0, 122, -53, 1, 122, RAIL);
        a.box(-72, 0, 174, 4, 1, 174, RAIL);
        a.box(-56, 1, 122, -55, 1, 122, "air");
        a.gate(-56, 122, "south");
        a.gate(-55, 122, "south");
        for (int x : new int[]{-57, -54}) a.box(x, 0, 122, x, 3, 122, DARK);
        a.box(-57, 3, 122, -54, 3, 122, GOLD);
        a.label(-55.5, 3.2, 121.4, "CONTROL · ECHIPĂ", 1.4f, 180);
        a.box(-57, 0, 125, -57, 0, 127, TIMBER);
        a.set(-57, 1, 125, "lantern[hanging=false]");
        cabin(-65, 132, 1, 5, 7, TEAL, "ACREDITĂRI");
        cabin(-65, 138, -1, 5, 8, TEAL, "PRODUCȚIE");
        cabin(-64, 162, -1, 6, 9, "orange_concrete", "DEPOZIT");
        for (int x : new int[]{-68, -60})
            for (int z = 164; z <= 169; z += 2)
                a.box(x, 0, z, x, 1, z, "barrel[facing=north]");
        for (int x : new int[]{-68, -63, -58}) {
            a.box(x - 1, 0, 151, x + 1, 2, 155, DARK);
            a.box(x - 1, 1, 151, x + 1, 1, 151, "furnace[facing=north]");
            a.box(x - 1, 2, 151, x + 1, 2, 155, "yellow_terracotta");
            a.box(x, 3, 154, x, 4, 154, "polished_blackstone_wall");
            a.set(x, 1, 155, "redstone_lamp[lit=false]");
            a.box(x - 1, -1, 156, x + 1, -1, 156, "yellow_concrete");
        }
        a.label(-63, 2.2, 150.4, "CURENT · DIMMERE", 1.5f, 180);
        for (int x = -52; x <= 52; x++) {
            a.set(x, -1, 148, x % 8 == 0 ? GOLD : "yellow_terracotta");
            if (x % 8 == 0) a.set(x, -1, 147, WHITE);
        }
        for (int x : new int[]{-53, -30, -15, 2, 28, 48}) a.lamp(x, 149, 4);
        dock();
        cabin(-11, 164, -1, 7, 8, "orange_concrete", "CANTINA · ECHIPĂ");
        a.box(-17, 0, 169, -5, 0, 169, "barrel[facing=up]");
        a.box(-16, 1, 169, -14, 1, 169, "smoker[facing=north]");
        terrace(-20, 152, "orange_wool");
        village();
    }

    private void dock() {
        a.box(-49, 0, 151, -29, 1, 155, DARK);
        a.box(-49, 1, 151, -29, 1, 151, "yellow_terracotta");
        a.stairs(-41, -37, 149, 0, 2, 1);
        for (int x : new int[]{-45, -33}) {
            for (int s : SIDES) {
                a.box(x + s * 3, -1, 156, x + s * 3, -1, 170, WHITE);
                a.box(x + s * 3, 2, 152, x + s * 3, 7, 152, STEEL);
                a.set(x + s * 3, 6, 153, GOLD);
            }
            a.box(x - 3, 7, 151, x + 3, 7, 156, "waxed_cut_copper");
            a.box(x - 2, 6, 152, x + 2, 6, 152, TEAL);
            a.label(x, 6.1, 152.6, x == -45 ? "RAMPĂ 01" : "RAMPĂ 02", 1.4f, 0);
        }
        a.stairs(-35, -31, 157, 0, 2, -1);
        // Open-backed box truck at bay one. Walk into the load bed from the dock.
        a.box(-47, 1, 156, -43, 1, 167, DARK);
        a.box(-47, 2, 156, -43, 5, 164, "white_concrete");
        a.box(-46, 2, 156, -44, 4, 163, "air");
        a.box(-47, 2, 165, -43, 4, 167, TEAL);
        a.box(-47, 3, 166, -43, 3, 167, "tinted_glass");
        for (int x : new int[]{-47, -43}) {
            for (int z : new int[]{157, 159, 166}) a.set(x, 0, z, INK);
            a.box(x, 3, 156, x, 3, 163, BLUE);
            a.set(x, 2, 167, COLD);
        }
        a.box(-46, 2, 162, -45, 2, 163, "barrel[facing=north]");
        a.box(-48, 0, 174, -30, 1, 174, "air");
        for (int x = -48; x <= -30; x += 3) a.set(x, -1, 174, "yellow_concrete");
    }

    // Direction is the outward Z normal. Keep the centre line free all the way to the rear seat.
    private void cabin(int x, int z, int dir, int w, int depth, String trim, String name) {
        int rear = z - depth * dir;
        String face = dir == 1 ? "south" : "north";
        a.fill(x - w, -1, z, x + w, -1, rear, Palettes.DECK);
        a.rail(x - w, 0, z, x + w, rear, WHITE);
        for (int h = 1; h <= 2; h++) {
            a.rail(x - w, h, z, x + w, rear, PANE);
            for (int i : new int[]{-1, 1}) {
                a.set(x + i, h, z, WHITE);
                a.set(x + i * w, h, z - dir * (depth / 2), TIMBER);
            }
        }
        for (int s : SIDES) {
            for (int row : new int[]{z, rear}) a.box(x + w * s, 0, row, x + w * s, 3, row, TIMBER);
            int post = x + s * (w - 1);
            a.box(post, 0, z + dir, post, 3, z + dir, "spruce_fence");
            a.set(post - s, 2, z + dir, "lantern[hanging=true]");
            a.set(post, 0, z - dir, "barrel[facing=up]");
            a.set(post, 1, z - dir, "potted_azalea_bush");
        }
        a.rail(x - w, 3, z, x + w, rear, trim);
        a.box(x - w - 1, 4, z + dir, x + w + 1, 4, rear - dir, "smooth_quartz_slab[type=bottom]");
        a.box(x - w, 3, z + dir, x + w, 3, z + dir, trim);
        a.box(x - w + 1, 4, z - dir, x + w - 1, 4, rear + dir, "birch_planks");
        a.box(x - 1, 4, z - 2 * dir, x + 1, 4, rear + 2 * dir, "light_blue_stained_glass");
        a.set(x, 3, z - dir * 3, GOLD);
        // Hedge beds at the eaves and deep timber fins break up the repeating cabin fronts.
        for (int s : SIDES) {
            int edge = x + w * s;
            a.box(edge, 4, z, edge, 4, rear, TIMBER);
            a.box(edge, 5, z, edge, 5, z - 2 * dir, HEDGE);
            a.set(edge - s, 5, z, "flowering_azalea_leaves[persistent=true]");
            a.set(edge, 3, z + dir, HEDGE);
            a.set(edge, 2, z + dir, "flowering_azalea_leaves[persistent=true]");
            a.box(x + s, 0, z + dir, x + 2 * s, 0, z + dir, "spruce_trapdoor[half=top,facing=" + face + "]");
            a.set(x + s * 2, 1, z + dir, "potted_azalea_bush");
        }
        for (int h = 0; h <= 1; h++) a.set(x, h, z, "birch_door[facing=" + face + ",half="
                + (h == 0 ? "lower" : "upper") + ",hinge=left,open=false]");
        a.box(x - 1, 0, rear + dir, x + 1, 0, rear + dir,
                "cherry_stairs[half=bottom,facing=" + (dir == 1 ? "north" : "south") + "]");
        a.box(x - 1, 0, z - dir * 3, x + 1, 0, z - dir * 3, "cyan_carpet");
        a.box(x - w + 1, 0, z - dir * 2, x - w + 1, 0, z - dir * 4, "spruce_slab[type=top]");
        a.set(x - w + 1, 1, z - dir * 3, "lantern[hanging=false]");
        a.set(x - w + 2, 0, z - dir * 3, "spruce_stairs[half=bottom,facing=east]");
        a.box(x + w - 1, 0, rear + dir, x + w - 1, 1, rear + dir, "bookshelf");
        a.label(x, 3.22, z + 1.57 * dir, name, 1.35f, dir == 1 ? 0 : 180);
    }

    private void terrace(int x, int z, String stripe) {
        a.fill(x, -1, z, x + 16, -1, z + 7, Palettes.DECK);
        for (int dx : new int[]{0, 8, 16}) {
            for (int dz : new int[]{0, 7}) a.box(x + dx, 0, z + dz, x + dx, 4, z + dz, TIMBER);
            a.box(x + dx, 4, z, x + dx, 4, z + 7, TIMBER);
            a.set(x + dx, 3, z + 3, "lantern[hanging=true]");
        }
        for (int i = 0; i <= 16; i++) a.box(x + i, 5, z, x + i, 5, z + 7, i % 4 < 2 ? stripe : "white_wool");
        for (int dx : new int[]{4, 12}) {
            a.box(x + dx - 2, 0, z + 3, x + dx + 2, 0, z + 3, "spruce_slab[type=top]");
            for (int s : SIDES) a.box(x + dx - 2, 0, z + 3 + s, x + dx + 2, 0, z + 3 + s,
                    "birch_stairs[facing=" + (s == 1 ? "south" : "north") + ",half=bottom]");
            a.set(x + dx, 1, z + 3, "cake[bites=0]");
        }
    }

    private void village() {
        a.fill(5, -1, 150, 72, -1, 174, Palettes.LAWN);
        a.fill(54, -1, 124, 72, -1, 150, Palettes.LAWN);
        a.fill(6, -1, 159, 71, -1, 165, Palettes.PAVING);
        a.fill(8, -1, 150, 15, -1, 158, Palettes.PAVING);
        a.fill(49, -1, 151, 53, -1, 165, Palettes.PAVING);
        a.fill(54, -1, 146, 70, -1, 150, Palettes.DECK);
        a.fill(70, -1, 137, 71, -1, 160, Palettes.DECK);
        for (int h = 0; h <= 1; h++) {
            a.rail(5, h, 150, 72, 174, "spruce_fence");
            a.rail(54, h, 124, 72, 150, "spruce_fence");
            a.box(55, h, 150, 71, h, 150, "air");
        }
        // Single access point from the crew corridor. Two leaves under a staffed pass canopy.
        for (int x : new int[]{11, 12}) {
            a.set(x, 1, 150, "air");
            a.gate(x, 150, "north");
        }
        for (int x : new int[]{10, 13}) {
            a.box(x, 0, 150, x, 3, 150, TIMBER);
            a.set(x, 2, 150, GOLD);
        }
        a.box(9, 3, 150, 14, 3, 151, PLUM);
        a.label(11.5, 3.2, 149.4, "SATUL ARTIȘTILOR", 1.5f, 180);
        a.box(13, 0, 152, 15, 0, 152, "barrel[facing=up]");
        a.set(14, 1, 152, "lantern[hanging=false]");
        // Marked cart and guest parking alongside the gate.
        for (int x : new int[]{6, 9, 13, 16}) a.box(x, -1, 154, x, -1, 158, WHITE);
        for (int x : new int[]{7, 14}) a.box(x, -1, 154, x + 1, -1, 154, TEAL);

        for (int i = 0; i < 3; i++) {
            int x = 22 + 11 * i;
            cabin(x, 158, 1, 4, 6, i % 2 == 0 ? TEAL : PLUM, "CABINA 0" + (i + 1));
            cabin(x, 166, -1, 4, 6, i % 2 == 0 ? PINK : TEAL, "CABINA 0" + (i + 4));
            a.box(x - 1, -1, 160, x + 1, -1, 164, "cherry_planks");
        }
        for (int x : new int[]{17, 28, 39, 50}) {
            a.box(x - 1, 0, 162, x + 1, 0, 162, HEDGE);
            a.set(x - 1, 1, 162, "flowering_azalea_leaves[persistent=true]");
            a.box(x, 0, 162, x, 4, 162, TIMBER);
            if (x != 50) {
                a.box(x, 5, 162, x + 11, 5, 162, "iron_chain[axis=x]");
                for (int dx : new int[]{2, 5, 8}) a.set(x + dx, 4, 162, "lantern[hanging=true]");
            }
        }
        cabin(11, 166, -1, 4, 6, "lime_terracotta", "SALON VERDE");
        cabin(56, 166, -1, 4, 6, PLUM, "MACHIAJ");
        cabin(66, 166, -1, 4, 6, TEAL, "GARDEROBĂ");
        a.box(57, 0, 171, 59, 0, 171, WHITE);
        a.box(57, 1, 172, 59, 2, 172, "light_gray_stained_glass");
        a.box(68, 0, 170, 69, 2, 170, "spruce_planks");
        a.box(68, 1, 169, 69, 1, 169, "spruce_trapdoor[open=true,half=bottom,facing=north]");
        terrace(54, 152, "cyan_wool");
        a.label(62, 4.5, 159.55, "POFTĂ DE ENCORE", 1.6f, 0);
        // Interview backdrop looks east across the paved spur to the terrace.
        for (int z = 151; z <= 158; z++)
            for (int h = 0; h <= 3; h++) a.set(49, h, z, (z + h) % 2 == 0 ? PLUM : PINK);
        a.label(49.55, 2.2, 154.5, "NEBUNIRU", 1.7f, -90);
        villa();
    }

    private void villa() {
        cabin(63, 134, 1, 7, 8, "warped_planks", "VILA · BIS");
        a.box(56, 5, 126, 70, 5, 127, HEDGE);
        a.box(58, 5, 127, 68, 5, 127, "flowering_azalea_leaves[persistent=true]");
        for (int x : new int[]{57, 69}) {
            a.box(x, 0, 138, x, 4, 138, TIMBER);
            a.box(x, 4, 135, x, 4, 138, TIMBER);
            a.set(x, 3, 138, "lantern[hanging=true]");
        }
        for (int x = 56; x <= 70; x += 2) a.box(x, 5, 134, x, 5, 138, "birch_slab[type=bottom]");
        a.box(56, 4, 138, 70, 4, 138, TIMBER);
        a.box(65, 0, 129, 68, 0, 129, "cherry_stairs[half=bottom,facing=north]");
        a.box(66, 0, 131, 67, 0, 131, "smooth_quartz_slab[type=bottom]");
        a.box(55, -1, 135, 71, -1, 146, "birch_planks");
        a.box(58, -1, 138, 68, -1, 145, WHITE);
        a.box(59, -2, 139, 67, -2, 144, "light_blue_concrete");
        a.box(59, -1, 139, 67, -1, 144, "water[level=0]");
        for (int x : new int[]{60, 66}) {
            for (int z : new int[]{140, 143}) a.set(x, -2, z, COLD);
            a.box(x, 0, 147, x + 1, 0, 147, "cherry_slab[type=bottom]");
            a.box(x, 0, 148, x + 1, 0, 148, "cherry_stairs[facing=south,half=bottom]");
        }
        House.palm(a, 58, 146, 9);
        House.palm(a, 65, 137, 10);
        for (int z : new int[]{131, 141, 148, 162}) a.lamp(71, z, 3);
    }
}
