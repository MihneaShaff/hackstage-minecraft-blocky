package ro.nibiru.core.gen.zones;

import java.awt.image.BufferedImage;

import ro.nibiru.core.gen.site.Draw;
import ro.nibiru.core.gen.site.Mural;
import ro.nibiru.core.gen.site.Out;
import ro.nibiru.core.gen.site.Prop;
import ro.nibiru.core.gen.site.Site;
import ro.nibiru.core.gen.tex.Mix;
import ro.nibiru.core.gen.tex.Noise;
import ro.nibiru.core.gen.tex.Palettes;

import java.util.ArrayDeque;
import java.util.Random;

import static ro.nibiru.core.gen.site.Draw.GROUND;
import static ro.nibiru.core.gen.zones.Kit.Y;

/**
 * The minigame / experience side of the site:
 * amusement park (F + Ferris wheel H), Hype Play (E) with playable minigame arenas, sports courts (O, P),
 * roller rink (Q) and the two ziplines (J).
 */
public final class Fun {

    private Fun() {
    }

    public static void build(Site s) {
        s.object("ferrisWheel");
        ferrisWheel(s, -160, -236);
        // The boarding apron stays outside the wheel model footprint.
        Draw.ring(s.out,-160,GROUND,-236,21,22,Palettes.INLAY);
        Draw.ring(s.out,-160,GROUND,-236,22,23,Draw.m("minecraft:cut_sandstone"));
        for (int x : new int[]{-171,-149}) {
            Kit.lamp(s.out,x,-217,true);
            Draw.box(s.out,x-2,GROUND,-218,x+2,GROUND,-216,"minecraft:cut_sandstone");
        }
        s.object("carousel");
        carousel(s, -204, -214);
        s.object("dropTower");
        dropTower(s, -226, -240);
        s.object("bumperCars");
        bumperCars(s, -186, -204);
        s.object("coaster");
        coaster(s, -205, -258);
        s.object("swingRide");
        swingRide(s, -128, -226);
        s.reserve(-240, -275, -125, -195);
        Kit.totem(s, -232, -205, "LUNAPARK", "zona F", 90);

        s.object("hypePlay");
        hypePlay(s);
        s.object("sports");
        sports(s);
        s.object("rollerRink");
        rollerRink(s, -269, -72);
        s.reserveDisc(-269, -72, 20);
        s.reserve(-114, -140, -56, -110);
        s.object("zipline");
        zipline(s, -143, -84, 16, -80, -24, 6);
        s.object("east zipline");
        zipline(s, 124, -186, 18, 210, -80, 6);
    }

    // ------------------------------------------------------------------ amusement park

    /** 40 m Ferris wheel in the X–Y plane: twin rims, spokes, 20 gondolas, A-frame legs, lit rim. */
    static void ferrisWheel(Site s, int cx, int cz) {
        Out o = s.out;
        int r = 19, hubY = Y + 22;
        Mix rim = Mix.of("white_concrete", 70, "iron_block", 30).clump(0.2, 2);
        for (int side : new int[]{-1, 1}) {
            int z = cz + side;
            for (double a = 0; a < Math.PI * 2; a += 0.5 / r) {
                int x = cx + (int) Math.round(Math.cos(a) * r), y = hubY + (int) Math.round(Math.sin(a) * r);
                o.set(x, y, z, rim);
            }
            for (int k = 0; k < 20; k++) {
                double a = k * Math.PI * 2 / 20;
                Draw.line(o, cx, hubY, z, cx + (int) Math.round(Math.cos(a) * r), hubY + (int) Math.round(Math.sin(a) * r), z, Draw.m("minecraft:iron_bars"));
                // Rim lights.
                o.set(cx + (int) Math.round(Math.cos(a + 0.157) * r), hubY + (int) Math.round(Math.sin(a + 0.157) * r), z, "minecraft:pearlescent_froglight[axis=y]");
            }
            // A-frame legs to the ground.
            Draw.line(o, cx, hubY, cz + side * 2, cx - 12, Y, cz + side * 6, Draw.m("minecraft:light_gray_concrete"));
            Draw.line(o, cx, hubY, cz + side * 2, cx + 12, Y, cz + side * 6, Draw.m("minecraft:light_gray_concrete"));
        }
        for (int z = cz - 2; z <= cz + 2; z++) o.set(cx, hubY, z, "minecraft:polished_deepslate");
        // Gondolas hang below the axle points between the rims.
        String[] cabins = {"magenta", "purple", "cyan", "yellow", "pink"};
        for (int k = 0; k < 20; k++) {
            double a = k * Math.PI * 2 / 20;
            int gx = cx + (int) Math.round(Math.cos(a) * r), gy = hubY + (int) Math.round(Math.sin(a) * r);
            String c = cabins[k % cabins.length];
            o.set(gx, gy, cz, "minecraft:iron_chain[axis=y]");
            o.set(gx, gy - 1, cz, "minecraft:" + c + "_stained_glass");
            o.set(gx, gy - 2, cz, "minecraft:" + c + "_concrete");
        }
        // Boarding station.
        Draw.box(o, cx - 5, GROUND, cz - 4, cx + 5, GROUND, cz + 4, Palettes.STAGE_DECK);
        Draw.box(o, cx - 3, Y, cz - 3, cx + 3, Y, cz - 3, "minecraft:iron_bars");
        s.prop(Prop.text(cx + 0.5, hubY + r + 3, cz + 0.5, "<bold><gradient:#ff4fd8:#43e0ff>ROATA PANORAMICĂ</gradient></bold>", 3f, 0, "VERTICAL"));
    }

    /** Carousel: round deck, centre column, striped cone canopy, "horses" on poles. */
    static void carousel(Site s, int cx, int cz) {
        Out o = s.out;
        int r = 8;
        Draw.disc(o, cx, GROUND, cz, r + 1, Palettes.INLAY);
        Draw.disc(o, cx, Y, cz, r, Mix.of("pale_oak_planks", 60, "birch_planks", 40));
        Draw.box(o, cx, Y + 1, cz, cx, Y + 11, cz, "minecraft:gold_block");
        String[] horses = {"white_wool", "pink_wool", "light_blue_wool", "yellow_wool"};
        for (int k = 0; k < 12; k++) {
            double a = k * Math.PI * 2 / 12;
            int x = cx + (int) Math.round(Math.cos(a) * (r - 2)), z = cz + (int) Math.round(Math.sin(a) * (r - 2));
            Draw.box(o,x,Y+1,z,x,Y+7,z,"minecraft:end_rod[facing=up]");
            int level = Y+2+k%2;
            String horse = "minecraft:" + horses[k%horses.length];
            o.set(x,level,z,horse);
            int[] d = Kit.dir(Kit.facingOf(-Math.sin(a),Math.cos(a)));
            o.set(x+d[0],level,z+d[1],horse);
            o.set(x+d[0],level+1,z+d[1],horse);
            o.set(x,level+1,z,"minecraft:spruce_slab");
        }
        for (int dx = -r - 1; dx <= r + 1; dx++)
            for (int dz = -r - 1; dz <= r + 1; dz++) {
                double d = Math.hypot(dx, dz);
                if (d > r + 1.2) continue;
                int y = Y + 6 + (int) Math.round((r + 1 - d) * 0.55);
                boolean stripe = Math.floorMod((int) Math.floor((Math.atan2(dz, dx) + Math.PI) / (Math.PI * 2) * 16), 2) == 0;
                o.set(cx + dx, y, cz + dz, stripe ? "minecraft:magenta_wool" : "minecraft:white_wool");
                if (d > r-.3) {
                    o.set(cx+dx,Y+5,cz+dz,(dx+dz)%3==0 ? "minecraft:ochre_froglight" : "minecraft:red_concrete");
                    o.set(cx+dx,Y+6,cz+dz,"minecraft:yellow_terracotta");
                }
            }
        Draw.ring(o,cx,Y+4,cz,1,2,Draw.m("minecraft:ochre_froglight"));
        Draw.ring(o,cx,Y+5,cz,1,3,Draw.m("minecraft:red_concrete"));
        Draw.disc(o,cx,Y+10,cz,2,Draw.m("minecraft:yellow_concrete"));
        Draw.box(o,cx-2,Y,cz+9,cx+2,Y,cz+9,"minecraft:birch_slab");
        o.set(cx, Y + 12, cz, "minecraft:pearlescent_froglight[axis=y]");
        Draw.box(o,cx+1,Y+12,cz,cx+3,Y+12,cz,"minecraft:magenta_wool");
        s.prop(Prop.text(cx+.5,Y+5.1,cz+10.1,"<gold><bold>CARUSEL</bold></gold>",2,0,"FIXED"));
    }

    /** Drop tower: 2×2 lattice mast 40 m high, seat ring halfway, beacon on top. */
    static void dropTower(Site s, int cx, int cz) {
        Out o = s.out;
        int top = Y + 40;
        Draw.disc(o, cx, GROUND, cz, 6, Palettes.STAGE_DECK);
        for (int dx = 0; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++) Draw.box(o, cx + dx, Y, cz + dz, cx + dx, top, cz + dz, "minecraft:iron_bars");
        for (int y = Y + 4; y < top; y += 5) Draw.box(o, cx, y, cz, cx + 1, y, cz + 1, "minecraft:iron_block");
        Draw.ring(o, cx + 0.5, Y + 18, cz + 0.5, 1.6, 3.2, Draw.m("minecraft:magenta_concrete"));
        for (int side : new int[]{-1,1}) for (int dx = -1; dx <= 2; dx++) {
            int z = cz + (side < 0 ? -2 : 3);
            o.set(cx+dx,Y+18,z,"minecraft:magenta_concrete");
            o.set(cx+dx,Y+19,z,"minecraft:blackstone_stairs[facing=" + (side < 0 ? "south" : "north") + "]");
            o.set(cx+dx,Y+17,z,"minecraft:pearlescent_froglight");
        }
        Draw.ring(o,cx,GROUND,cz,5,6,Draw.m("minecraft:magenta_concrete"));
        Draw.box(o, cx - 1, top + 1, cz - 1, cx + 2, top + 1, cz + 2, "minecraft:polished_deepslate");
        o.set(cx, top + 2, cz, "minecraft:pearlescent_froglight[axis=y]");
        o.set(cx + 1, top + 2, cz + 1, "minecraft:pearlescent_froglight[axis=y]");
    }

    /** Bumper-car hall: open steel roof over a black floor with coloured cars. */
    static void bumperCars(Site s, int cx, int cz) {
        Out o = s.out;
        int hx = 8, hz = 6;
        Draw.box(o, cx - hx, GROUND, cz - hz, cx + hx, GROUND, cz + hz, "minecraft:polished_blackstone");
        for (int x = cx - hx; x <= cx + hx; x += 4) for (int z : new int[]{cz - hz, cz + hz}) Draw.box(o, x, Y, z, x, Y + 4, z, "minecraft:iron_bars");
        Draw.box(o, cx - hx, Y + 5, cz - hz, cx + hx, Y + 5, cz + hz, "minecraft:iron_bars");
        Draw.walls(o, cx - hx - 1, Y + 6, cz - hz - 1, cx + hx + 1, Y + 6, cz + hz + 1, Palettes.PINK);
        Draw.walls(o, cx - hx, Y, cz - hz, cx + hx, Y, cz + hz, Draw.m("minecraft:yellow_concrete"));
        String[] cars = {"red", "blue", "lime", "orange", "magenta", "cyan"};
        Draw.box(o,cx-2,Y,cz+hz,cx+2,Y+4,cz+hz,"minecraft:air");
        Draw.box(o,cx-2,Y,cz-hz,cx+2,Y+4,cz-hz,"minecraft:air");
        Draw.walls(o,cx-hx-1,Y+5,cz-hz-1,cx+hx+1,Y+5,cz+hz+1,Draw.m("minecraft:polished_deepslate"));
        for (int x = cx-hx; x <= cx+hx; x+=4) {
            Draw.box(o,x,Y+5,cz-hz,x,Y+5,cz+hz,"minecraft:iron_block");
            for (int z = cz-hz; z<=cz+hz; z+=3) o.set(x,Y+5,z,"minecraft:sea_lantern");
        }
        s.prop(Prop.text(cx+.5,Y+5.4,cz+hz+2.1,"<bold><yellow>BUF BUF</yellow></bold>",2,0,"FIXED"));
        for (int i = 0; i < 8; i++) {
            int x = cx - 6 + (i%4)*4, z = cz + (i<4 ? -1 : 1)*(2+i%2);
            o.set(x, Y, z, "minecraft:" + cars[i % cars.length] + "_concrete");
            o.set(x + 1, Y, z, "minecraft:" + cars[i % cars.length] + "_concrete");
            o.set(x+1,Y+1,z,"minecraft:blackstone_stairs[facing=east]");
            o.set(x,Y+1,z,"minecraft:light_blue_stained_glass");
            Draw.box(o,x+1,Y+2,z,x+1,Y+4,z,"minecraft:iron_chain[axis=y]");
        }
    }

    // ------------------------------------------------------------------ Hype Play (E)

    static void hypePlay(Site s) {
        Out o = s.out;
        s.reserve(58, 30, 154, 156);
        // Hall: long pink-and-white two-storey block (map: pink building east side of E).
        Kit.modern(o, 116, 56, 142, 104, 2, Palettes.PINK);
        s.prop(Prop.text(129.5, Y + 7.6, 52.95, "<bold><gradient:#ff4fd8:#ffe14f>HYPE PLAY</gradient></bold>", 6f, 180, "FIXED"));
        // Games face a three-wide through aisle. Upstairs the same rails
        // continue as a quieter lounge, reached by the west stair.
        for (int x : new int[]{120,138}) for (int z = 68; z <= 96; z+=4) {
            int side = x < 129 ? 1 : -1;
            Draw.box(o,x,Y,z-1,x,Y+2,z+1,"minecraft:polished_blackstone");
            Draw.box(o,x+side,Y,z-1,x+side,Y,z+1,"minecraft:purple_concrete");
            o.set(x,Y+1,z,"minecraft:sea_lantern");
            o.set(x+side,Y+1,z,z%8 == 0 ? "minecraft:cyan_stained_glass" : "minecraft:magenta_stained_glass");
            o.set(x,Y+2,z,"minecraft:pearlescent_froglight");
            if (z%8 == 0) Kit.picnicTable(o,x+side*4,z,false);
        }
        for (int z = 64; z < 100; z+=7) {
            Draw.box(o,134,Y+4,z,136,Y+4,z,"minecraft:cherry_stairs[facing=south]");
            Draw.box(o,134,Y+4,z-2,136,Y+4,z-2,"minecraft:smooth_quartz_slab[type=top]");
            o.set(135,Y+3,z-1,"minecraft:pearlescent_froglight");
        }
        for (int x : new int[]{119,123,135,139}) {
            Draw.box(o,x,Y,54,x,Y+8,54,"minecraft:purple_concrete");
            Draw.box(o,x,Y+2,53,x,Y+6,53,"minecraft:pearlescent_froglight");
        }
        Draw.box(o,124,Y+7,53,134,Y+9,53,"minecraft:purple_concrete");
        Draw.box(o,124,Y+7,54,134,Y+7,55,"minecraft:magenta_concrete");
        // Arcade dome.
        Kit.dome(o, 72, 46, 10, Mix.of("pink_concrete", 50, "magenta_concrete", 30, "pink_terracotta", 20).clump(0.5, 3), true);
        o.set(72, Y + 11, 46, "minecraft:pearlescent_froglight[axis=y]");
        s.prop(Prop.text(72.5, Y + 14, 46.5, "<bold><light_purple>ARCADE</light_purple></bold>", 2.5f, 0, "VERTICAL"));
        s.object("trampolines");
        trampolines(s, 92, 36);
        s.object("silentDisco");
        silentDisco(s, 78, 82);
        s.object("chess");
        chess(s, 94, 72);
        s.object("maze");
        maze(s, 60, 100);
        s.object("selfieWall");
        selfieWall(s, 104, 118);
        s.object("skateBowl");
        skateBowl(s, 128, 140);
        // Hype-coloured checker plazas tying the zone together (map: magenta/white checker fields).
        for (int x = 100; x <= 112; x++) for (int z = 92; z <= 106; z++) o.set(x, GROUND, z, ((x / 2 + z / 2) % 2 == 0) ? "minecraft:magenta_concrete" : "minecraft:white_concrete");
        Kit.totem(s, 98, 30, "HYPE PLAY", "minigames · zona E", 0);
    }

    /** Trampoline park: 3×4 slime pads in coloured frames over a soft pit. */
    static void trampolines(Site s, int x0, int z0) {
        Out o = s.out;
        String[] frames = {"magenta", "cyan", "yellow", "lime"};
        for (int i = 0; i < 4; i++)
            for (int j = 0; j < 3; j++) {
                int x = x0 + i * 5, z = z0 + j * 5;
                Draw.box(o, x - 2, GROUND, z - 2, x + 2, GROUND, z + 2, Draw.m("minecraft:" + frames[(i + j) % 4] + "_concrete"));
                Draw.box(o, x - 1, GROUND, z - 1, x + 1, GROUND, z + 1, "minecraft:slime_block");
            }
        for (int x : new int[]{x0-3,x0+18}) {
            Draw.box(o,x,Y,z0-2,x,Y+1,z0+12,"minecraft:light_blue_stained_glass_pane");
            for (int z = z0-2; z<=z0+12; z+=7) {
                Draw.box(o,x,Y,z,x,Y+2,z,"minecraft:purple_concrete");
                o.set(x,Y+3,z,"minecraft:verdant_froglight");
            }
        }
        s.prop(Prop.text(x0 + 7.5, Y + 4, z0 - 3, "<bold><green>TRAMPOLINE</green></bold>", 2.2f, 0, "VERTICAL"));
    }

    /** Skate bowl: stepped concrete bowl with coping. */
    static void skateBowl(Site s, int cx, int cz) {
        Out o = s.out;
        int r = 9;
        for (int dx = -r - 4; dx <= r + 4; dx++)
            for (int dz = -r - 1; dz <= r + 1; dz++) {
                double d = Math.hypot(dx * 0.8, dz);
                int x = cx + dx, z = cz + dz;
                if (d > r + 0.8) continue;
                if (d > r) { o.set(x, GROUND, z, "minecraft:polished_andesite"); continue; }
                int depth = (int) Math.round(Math.min(3, (r - d) * 0.6));
                Draw.box(o,x,GROUND-4,z,x,GROUND-depth,z,"minecraft:stone");
                for (int y = GROUND - depth + 1; y <= GROUND; y++) o.set(x, y, z, "minecraft:air");
                o.set(x, GROUND - depth, z, d < 1.5 ? "minecraft:pearlescent_froglight" : d < 3 ? "minecraft:cyan_concrete" : d > 7 ? "minecraft:polished_andesite" : "minecraft:smooth_stone");
            }
        for (int side : new int[]{-1,1}) {
            int x = cx+14*side;
            Draw.box(o,x,Y,cz-4,x,Y,cz+4,"minecraft:polished_blackstone_slab");
            for (int z : new int[]{cz-6,cz+6}) Kit.lamp(o,x,z,false);
        }
        s.prop(Prop.text(cx + 0.5, Y + 3, cz + 0.5, "<bold><gray>SKATE</gray></bold>", 2.2f, 0, "VERTICAL"));
    }

    /** A closed, cardinal rail circuit. All bends are level. Both hills have
     * an uninterrupted supporting spine and at most one metre of rise per metre. */
    static void coaster(Site s, int cx, int cz) {
        Out o = s.out;
        int rx = 26, rz = 11;
        for (int side : new int[]{-1,1}) {
            int z = cz + side*rz;
            int[] grade = new int[2*rx+1];
            for (int i = 0; i < grade.length; i++) {
                double t = Math.max(0,Math.min(1,(i-3)/46.0));
                double wave = Math.sin(t*Math.PI*(side > 0 ? 1 : 2));
                grade[i] = (int)Math.round(wave*wave*(side > 0 ? 14 : 7));
            }
            for (int i = 1; i < grade.length-1; i++) {
                int x = cx-rx+i, y = Y+1+grade[i];
                String shape = grade[i+1] > grade[i] ? "ascending_east"
                        : grade[i-1] > grade[i] ? "ascending_west" : "east_west";
                track(o,x,y,z,shape,i%5 == 1);
            }
            int x = cx+side*rx;
            for (int dz = -rz; dz <= rz; dz++) {
                String shape = Math.abs(dz) == rz ? (dz < 0 ? "south_" : "north_") + (side < 0 ? "east" : "west") : "north_south";
                track(o,x,Y+1,cz+dz,shape,dz%4 == 0);
            }
        }
        // Open platform alongside the track with a sheltered queue and steps.
        int station = cx+rx;
        Kit.pavilion(o,station-3,cz-5,station+3,cz+5,5,false);
        for (int side : new int[]{-1,1}) {
            Draw.box(o,station+side,Y,cz-4,station+side*2,Y+1,cz+4,"minecraft:stripped_spruce_wood");
            Draw.box(o,station+side*3,Y,cz-2,station+side*3,Y,cz+2,"minecraft:spruce_stairs[facing=" + (side < 0 ? "east" : "west") + "]");
            for (int dz : new int[]{-3,3}) o.set(station+side*2,Y+4,cz+dz,"minecraft:ochre_froglight");
        }
        for (int dz = -3; dz <= 3; dz+=2) {
            s.prop(Prop.block(station+.5,Y+2.48,cz+dz+.5,"minecraft:yellow_concrete",1.3f,.6f,1.9f,0,0,0,false,2));
            s.prop(Prop.block(station+.5,Y+3,cz+dz+.5,"minecraft:red_concrete",1.1f,.5f,.5f,0,0,0,false,2));
        }
        s.prop(Prop.text(cx+.5,Y+19,cz+.5,"<bold><gradient:#ff4f4f:#ffe14f>ROLLER COASTER</gradient></bold>",3f,0,"VERTICAL"));
    }

    private static void track(Out o, int x, int y, int z, String shape, boolean bent) {
        o.set(x,y,z,"minecraft:red_concrete");
        o.set(x,y+1,z,"minecraft:rail[shape=" + shape + "]");
        o.set(x,y-1,z,"minecraft:red_terracotta");
        if (!bent) return;
        for (int dz : new int[]{-1,1}) {
            for (int h = Y; h < y; h++)
                o.set(x,h,z+dz,h == Y ? "minecraft:polished_deepslate" : "minecraft:iron_block");
            o.set(x,y,z+dz,"minecraft:ochre_froglight");
        }
        for (int h = Y+2; h < y; h+=3) o.set(x,h,z,"minecraft:iron_bars");
    }

    /** Chair swing ride: central mast, rotating top with chains and seats. */
    static void swingRide(Site s, int cx, int cz) {
        Out o = s.out;
        Draw.disc(o, cx, GROUND, cz, 9, Palettes.INLAY);
        Draw.box(o, cx, Y, cz, cx, Y + 14, cz, "minecraft:iron_block");
        Draw.disc(o,cx,Y+14,cz,6.6,Draw.m("minecraft:magenta_concrete"));
        Draw.ring(o,cx,Y+14,cz,5,6.6,Draw.m("minecraft:ochre_froglight"));
        Draw.disc(o,cx,Y+15,cz,4,Draw.m("minecraft:yellow_concrete"));
        Draw.disc(o, cx, Y + 15, cz, 2, Draw.m("minecraft:pearlescent_froglight[axis=y]"));
        for (int k = 0; k < 12; k++) {
            double a = k * Math.PI / 6;
            int x = cx + (int) Math.round(Math.cos(a) * 6), z = cz + (int) Math.round(Math.sin(a) * 6);
            Draw.box(o,x,Y+6,z,x,Y+13,z,"minecraft:iron_chain[axis=y]");
            o.set(x, Y + 5, z, k % 2 == 0 ? "minecraft:cyan_concrete" : "minecraft:yellow_concrete");
        }
    }

    /** Giant chess board, 16×16 (2×2 tiles), with block pieces in the starting position. */
    static void chess(Site s, int x0, int z0) {
        Out o = s.out;
        Draw.walls(o, x0 - 1, GROUND, z0 - 1, x0 + 16, GROUND, z0 + 16, Draw.m("minecraft:polished_tuff"));
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++)
                o.set(x0 + x, GROUND, z0 + z, ((x / 2 + z / 2) % 2 == 0) ? "minecraft:white_concrete" : "minecraft:black_concrete");
        for (int x : new int[]{x0-2,x0+17}) {
            for (int z : new int[]{z0-2,z0+17}) {
                o.set(x,Y,z,"minecraft:polished_blackstone");
                o.set(x,Y+1,z,"minecraft:sea_lantern");
                o.set(x,Y+2,z,"minecraft:polished_blackstone_slab");
            }
            for (int z = z0; z < z0+16; z++) o.set(x,GROUND,z,"minecraft:cut_sandstone");
        }
        String[] back = {"R", "N", "B", "Q", "K", "B", "N", "R"};
        for (int file = 0; file < 8; file++) {
            piece(o, x0 + file * 2, z0, back[file], true);
            piece(o, x0 + file * 2, z0 + 2, "P", true);
            piece(o, x0 + file * 2, z0 + 12, "P", false);
            piece(o, x0 + file * 2, z0 + 14, back[file], false);
        }
        s.prop(Prop.text(x0 + 8, Y + 6, z0 - 2, "<bold><white>ȘAH GIGANT</white></bold>", 2f, 0, "VERTICAL"));
    }

    private static void piece(Out o, int x, int z, String kind, boolean white) {
        String body = white ? "minecraft:quartz_block" : "minecraft:polished_blackstone";
        String top = white ? "minecraft:smooth_quartz_slab[type=bottom]" : "minecraft:polished_blackstone_slab[type=bottom]";
        int h = switch (kind) { case "P" -> 1; case "R", "N", "B" -> 2; default -> 3; };
        for (int y = 0; y < h; y++) o.set(x, Y + y, z, body);
        String crown = switch (kind) {
            case "K" -> "minecraft:gold_block";
            case "Q" -> "minecraft:amethyst_block";
            case "N" -> white ? "minecraft:quartz_stairs[facing=north]" : "minecraft:polished_blackstone_stairs[facing=south]";
            case "R" -> white ? "minecraft:quartz_bricks" : "minecraft:polished_blackstone_bricks";
            case "B" -> white ? "minecraft:end_rod[facing=up]" : "minecraft:lightning_rod[facing=up]";
            default -> top;
        };
        o.set(x, Y + h, z, crown);
    }

    /**
     * Silent disco: a round light-up dance floor (stained glass over froglights), a DJ booth, speaker stacks and a
     * headphone stand. Nobody hears anything, everybody dances.
     */
    static void silentDisco(Site s, int cx, int cz) {
        Out o = s.out;
        int r = 10;
        String[] glass = {"magenta", "light_blue", "lime", "yellow", "purple", "pink"};
        String[] glow = {"pearlescent_froglight", "verdant_froglight", "ochre_froglight"};
        for (int dx = -r - 2; dx <= r + 2; dx++)
            for (int dz = -r - 2; dz <= r + 2; dz++) {
                double d = Math.hypot(dx, dz);
                int x = cx + dx, z = cz + dz;
                if (d <= r) {
                    int tile = Math.floorMod(Math.floorDiv(dx, 2) + Math.floorDiv(dz, 2), glass.length);
                    o.set(x, GROUND - 1, z, "minecraft:" + glow[Math.floorMod(Math.floorDiv(dx, 2) * 7 + Math.floorDiv(dz, 2) * 3, 3)] + "[axis=y]");
                    o.set(x, GROUND, z, "minecraft:" + glass[tile] + "_stained_glass");
                } else if (d <= r + 1) {
                    o.set(x, GROUND, z, "minecraft:polished_blackstone");
                    o.set(x, Y, z, "minecraft:smooth_quartz_slab[type=bottom]");
                } else if (d <= r + 2) {
                    o.set(x, GROUND, z, Palettes.PAVING);
                }
            }
        // Stage at the far end of the arrival sightline.
        for (int dx = -2; dx <= 2; dx++) o.set(cx+dx,Y,cz-r-1,"minecraft:air");
        for (int side : new int[]{-1,1}) {
            int x = cx+side*5;
            Draw.box(o,x,Y,cz+r+3,x,Y+6,cz+r+4,"minecraft:polished_blackstone");
            Draw.box(o,x,Y+1,cz+r+2,x,Y+5,cz+r+2,"minecraft:pearlescent_froglight");
        }
        Draw.box(o,cx-5,Y+6,cz+r+2,cx+5,Y+6,cz+r+4,"minecraft:polished_blackstone");
        for (int dx = -4; dx <= 4; dx++) {
            int height = 2+Math.floorMod(dx*dx+dx,4);
            Draw.box(o,cx+dx,Y,cz+r+4,cx+dx,Y+5,cz+r+4,"minecraft:black_concrete");
            Draw.box(o,cx+dx,Y+2,cz+r+4,cx+dx,Y+height,cz+r+4,"minecraft:sea_lantern");
            Draw.box(o,cx+dx,Y+2,cz+r+3,cx+dx,Y+height,cz+r+3,dx%2==0 ? "minecraft:magenta_stained_glass" : "minecraft:cyan_stained_glass");
        }
        // DJ booth
        Draw.box(o, cx - 3, Y, cz + r + 3, cx + 3, Y, cz + r + 1, "minecraft:black_concrete");
        Draw.box(o, cx - 3, Y + 1, cz + r + 1, cx + 3, Y + 1, cz + r + 1, "minecraft:magenta_stained_glass_pane[east=true,west=true]");
        o.set(cx - 1, Y + 1, cz + r + 2, "minecraft:jukebox");
        o.set(cx + 1, Y + 1, cz + r + 2, "minecraft:note_block");
        o.set(cx, Y + 1, cz + r + 2, "minecraft:sea_lantern");
        // Speaker stacks at the four diagonals.
        for (int[] q : new int[][]{{1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
            int x = cx + q[0] * (r + 1), z = cz + q[1] * (r + 1);
            Draw.box(o, x, Y, z, x, Y + 3, z, "minecraft:black_concrete");
            o.set(x, Y + 1, z, "minecraft:note_block");
            o.set(x, Y + 3, z, "minecraft:note_block");
            o.set(x, Y + 4, z, "minecraft:magenta_carpet");
        }
        // Headphone stand (the gag): a rack of "headphones" (heads) next to the entrance.
        Draw.box(o, cx + r + 3, Y, cz - 2, cx + r + 3, Y + 1, cz + 2, "minecraft:polished_blackstone_wall");
        for (int k = -2; k <= 2; k++) o.set(cx + r + 3, Y + 2, cz + k, k % 2 == 0 ? "minecraft:wither_skeleton_skull" : "minecraft:skeleton_skull");
        Kit.stringLights(s, cx - r, cz - r, cx + r, cz + r, 7, Kit.FESTIVAL_BULBS);
        Kit.stringLights(s, cx + r, cz - r, cx - r, cz + r, 7, Kit.FESTIVAL_BULBS);
        s.prop(Prop.text(cx + 0.5, Y + 9, cz + 0.5, "<bold><gradient:#ff4fd8:#43e0ff>SILENT DISCO</gradient></bold>\n<gray>pune-ți căștile</gray>", 3f, 0, "VERTICAL"));
    }

    /** Selfie wall: the planet mascot mural on a pink frame, a lit photo spot and a little queue rail. */
    static void selfieWall(Site s, int x0, int z) {
        Out o = s.out;
        BufferedImage img = Mural.load("mascot");
        int w = img.getWidth(), h = img.getHeight();
        // Facing north: the viewer stands at smaller z; column 0 is at the east end.
        Draw.box(o, x0 - 1, Y, z, x0 + w, Y + h + 1, z, "minecraft:white_concrete");       // backdrop
        for (int x = x0 - 2; x <= x0 + w + 1; x++) { o.set(x, Y, z, "minecraft:pink_concrete"); o.set(x, Y + h + 2, z, "minecraft:pink_concrete"); }
        for (int y = Y; y <= Y + h + 2; y++) { o.set(x0 - 2, y, z, "minecraft:pink_concrete"); o.set(x0 + w + 1, y, z, "minecraft:pink_concrete"); }
        Mural.place(o, img, x0 + w - 1, Y + 1, z - 1, "north", null);
        for (int x = x0 - 2; x <= x0 + w + 1; x++) o.set(x, Y + h + 3, z, x % 3 == 0 ? "minecraft:pearlescent_froglight[axis=y]" : "minecraft:magenta_concrete");
        for (int x = x0 + w / 2 - 4; x <= x0 + w / 2 + 4; x++)
            for (int zz = z - 8; zz <= z - 4; zz++) o.set(x, GROUND, zz, (x + zz) % 2 == 0 ? "minecraft:magenta_concrete" : "minecraft:white_concrete");
        for (int zz = z - 11; zz <= z - 9; zz++) o.set(x0 + w / 2 + 6, Y, zz, "minecraft:iron_bars");
        s.prop(Prop.text(x0 + w / 2.0, Y + h + 6, z - 1.5, "<bold><gradient:#ff4fd8:#ffe14f>SELFIE CU NEBUNIRU</gradient></bold>", 3f, 180, "FIXED"));
    }

    /** Hedge maze (randomised depth-first, deterministic), 2-high azalea hedges, lit centre goal. */
    static void maze(Site s, int x0, int z0) {
        Out o = s.out;
        int cells = 9, size = cells * 2 + 1;
        boolean[][] open = new boolean[size][size];
        Random rnd = new Random(2027);
        ArrayDeque<int[]> stack = new ArrayDeque<>();
        open[1][1] = true;
        stack.push(new int[]{1, 1});
        int[][] dirs = {{2, 0}, {-2, 0}, {0, 2}, {0, -2}};
        while (!stack.isEmpty()) {
            int[] c = stack.peek();
            java.util.List<int[]> nb = new java.util.ArrayList<>();
            for (int[] d : dirs) {
                int nx = c[0] + d[0], nz = c[1] + d[1];
                if (nx > 0 && nz > 0 && nx < size - 1 && nz < size - 1 && !open[nx][nz]) nb.add(new int[]{nx, nz, d[0] / 2, d[1] / 2});
            }
            if (nb.isEmpty()) { stack.pop(); continue; }
            int[] n = nb.get(rnd.nextInt(nb.size()));
            open[c[0] + n[2]][c[1] + n[3]] = true;
            open[n[0]][n[1]] = true;
            stack.push(new int[]{n[0], n[1]});
        }
        open[0][1] = true;                  // entrance (west)
        open[size - 1][size - 2] = true;    // exit (east)
        Mix hedge = Mix.of("azalea_leaves[persistent=true]", 60, "oak_leaves[persistent=true]", 25, "flowering_azalea_leaves[persistent=true]", 15).clump(0.5, 2);
        for (int i = 0; i < size; i++)
            for (int j = 0; j < size; j++) {
                int x = x0 + i * 2, z = z0 + j * 2;
                for (int ox = 0; ox < 2; ox++)
                    for (int oz = 0; oz < 2; oz++) {
                        o.set(x + ox, GROUND, z + oz, open[i][j] ? "minecraft:gravel" : "minecraft:moss_block");
                        if (!open[i][j]) { o.set(x + ox, Y, z + oz, hedge); o.set(x + ox, Y + 1, z + oz, hedge); }
                    }
            }
        Draw.box(o,x0-4,GROUND,z0,x0-1,GROUND,z0+4,"minecraft:cut_sandstone");
        for (int side : new int[]{0,1}) {
            int ex = x0+side*(size*2-1), ez = z0+2+side*(size-3)*2;
            for (int z : new int[]{ez-1,ez+2}) Draw.box(o,ex,Y,z,ex,Y+2,z,"minecraft:stripped_oak_log");
            Draw.box(o,ex,Y+3,ez-1,ex,Y+3,ez+2,"minecraft:flowering_azalea_leaves[persistent=true]");
            for (int z = ez; z <= ez+1; z++) o.set(ex,Y+3,z,"minecraft:ochre_froglight");
        }
        for (int i = 1; i < size; i+=4) for (int j = 1; j < size; j+=4)
            o.set(x0+i*2,GROUND,z0+j*2,"minecraft:ochre_froglight");
        int mid = x0 + size, midz = z0 + size;
        o.set(mid, Y, midz, "minecraft:pearlescent_froglight[axis=y]");
        s.prop(Prop.text(x0 + size, Y + 5, z0 - 1, "<bold><green>LABIRINT</green></bold>", 2.5f, 0, "VERTICAL"));
    }

    // ------------------------------------------------------------------ sports

    static void sports(Site s) {
        Out o = s.out;
        // Basketball (O): 24×14, orange with white lines, hoops at both ends.
        int bx1 = -110, bx2 = -87, bz1 = -134, bz2 = -121;
        for (int x = bx1; x <= bx2; x++)
            for (int z = bz1; z <= bz2; z++) {
                boolean line = x == bx1 || x == bx2 || z == bz1 || z == bz2 || x == (bx1 + bx2) / 2
                        || Math.abs(Math.hypot(x - (bx1 + bx2) / 2.0, z - (bz1 + bz2) / 2.0) - 2.5) < 0.5;
                o.set(x, GROUND, z, line ? "minecraft:white_concrete" :
                        (x < bx1+5 || x > bx2-5) && Math.abs(z+127.5)<3 ? "minecraft:red_terracotta" : "minecraft:orange_terracotta");
            }
        for (int x : new int[]{bx1 - 1, bx2 + 1}) {
            int z = (bz1 + bz2) / 2, dir = x < bx1 ? 1 : -1;
            Draw.box(o, x, Y, z, x, Y + 3, z, "minecraft:polished_blackstone_wall");
            o.set(x, Y + 3, z, "minecraft:white_concrete");
            Draw.box(o,x+dir,Y+3,z-1,x+dir,Y+4,z+1,"minecraft:white_stained_glass");
            o.set(x+dir,Y+2,z,"minecraft:orange_concrete");
            // Four thin lengths form an open hoop with an actual centre.
            double rim = x+2*dir+.5;
            for (double offset : new double[]{-.36,.36}) {
                s.prop(Prop.block(rim+offset,Y+2.9,z+.5,"minecraft:orange_concrete",.07f,.09f,.78f,0,0,0,false,1));
                s.prop(Prop.block(rim,Y+2.9,z+.5+offset,"minecraft:orange_concrete",.78f,.09f,.07f,0,0,0,false,1));
            }
        }
        Draw.walls(o, bx1 - 2, Y, bz1 - 2, bx2 + 2, Y + 2, bz2 + 2, Draw.m("minecraft:iron_bars"));
        for (int z : new int[]{bz1-2,bz2+2}) {
            Draw.box(o,-99,Y,z,-97,Y+2,z,"minecraft:air");
            for (int x : new int[]{-112,-106,-100,-96,-91,-85}) {
                Draw.box(o,x,Y,z,x,Y+2,z,"minecraft:cyan_concrete");
                o.set(x,Y+3,z,"minecraft:sea_lantern");
            }
            Draw.box(o,-99,Y+3,z,-97,Y+3,z,"minecraft:dark_prismarine");
        }
        Kit.bench(o,-107,bz2+4,"north",4);
        Kit.bench(o,-91,bz2+4,"north",4);
        // Padel (P): two 20×10 blue courts with glass ends and mesh sides.
        for (int c = 0; c < 2; c++) {
            int x1 = -80, x2 = -61, z1 = -136 + c * 12, z2 = z1 + 9;
            for (int x = x1; x <= x2; x++)
                for (int z = z1; z <= z2; z++) {
                    boolean line = x == x1 + 4 || x == x2 - 4 || (z == (z1 + z2) / 2 && x > x1 + 4 && x < x2 - 4);
                    o.set(x, GROUND, z, line ? "minecraft:white_concrete" : "minecraft:blue_concrete");
                }
            // Glass back walls (ends + first 3 m of the sides), mesh along the rest of the sides.
            for (int y = Y; y <= Y + 2; y++) {
                for (int z = z1 - 1; z <= z2 + 1; z++) { o.set(x1 - 1, y, z, "minecraft:glass_pane"); o.set(x2 + 1, y, z, "minecraft:glass_pane"); }
                for (int x = x1; x <= x2; x++) {
                    boolean glass = x - x1 < 3 || x2 - x < 3;
                    String side = glass ? "minecraft:glass_pane" : y < Y + 2 ? "minecraft:iron_bars" : "minecraft:air";
                    o.set(x, y, z1 - 1, side);
                    o.set(x, y, z2 + 1, side);
                }
            }
            for (int z : new int[]{z1-1,z2+1}) {
                for (int x : new int[]{-75,-66}) {
                    Draw.box(o,x,Y,z,x+1,Y+1,z,"minecraft:air");
                    Draw.box(o,x,Y+2,z,x+1,Y+2,z,"minecraft:cyan_concrete");
                }
                for (int x : new int[]{x1-1,-76,-73,-67,-64,x2+1}) {
                    Draw.box(o,x,Y,z,x,Y+2,z,"minecraft:dark_prismarine");
                    o.set(x,Y+3,z,"minecraft:sea_lantern");
                }
            }
            int mx = (x1 + x2) / 2;
            for (int z = z1; z <= z2; z++) o.set(mx, Y, z, "minecraft:white_stained_glass_pane");
        }
        Kit.totem(s, -104, -140, "SPORT", "baschet · padel", 0);
    }

    /** Roller rink (Q): smooth orange oval track around a light infield, barrier with posts, light poles. */
    static void rollerRink(Site s, int cx, int cz) {
        Out o = s.out;
        int r = 15;
        for (int dx = -r - 1; dx <= r + 1; dx++)
            for (int dz = -r - 1; dz <= r + 1; dz++) {
                double d = Math.hypot(dx, dz);
                int x = cx + dx, z = cz + dz;
                if (d <= r - 6) o.set(x, GROUND, z, (Math.floorMod(dx + dz, 6) < 3) ? "minecraft:white_concrete" : "minecraft:light_gray_concrete");
                else if (d <= r) o.set(x, GROUND, z, d > r - 1 || d < r - 5 ? "minecraft:white_concrete" : "minecraft:orange_concrete");
                else if (d <= r + 1.45) {
                    o.set(x,GROUND,z,"minecraft:polished_tuff");
                    if (Math.abs(dx) < 2) continue;
                    boolean post = Math.abs(dx)%5 == 2 && Math.abs(dz)>9 || Math.abs(dz)%5 == 2 && Math.abs(dx)>12;
                    o.set(x,Y,z,post ? "minecraft:magenta_concrete" : "minecraft:white_concrete");
                    o.set(x,Y+1,z,post ? "minecraft:pearlescent_froglight" : "minecraft:white_stained_glass");
                }
            }
        Draw.disc(o,cx,GROUND,cz,7,Draw.m("minecraft:purple_concrete"));
        Draw.ring(o,cx,GROUND,cz,4.7,5.7,Draw.m("minecraft:pink_concrete"));
        for (int i = -7; i <= 7; i++) {
            o.set(cx+i,GROUND,cz+i/3,"minecraft:white_concrete");
            o.set(cx+i,GROUND,cz+i/3+1,"minecraft:pearlescent_froglight");
        }
        for (int side : new int[]{-1,1}) {
            int z = cz+side*16;
            for (int x : new int[]{cx-2,cx+2}) Draw.box(o,x,Y,z,x,Y+3,z,"minecraft:magenta_concrete");
            Draw.box(o,cx-2,Y+4,z,cx+2,Y+4,z,"minecraft:smooth_quartz");
            o.set(cx,Y+4,z,"minecraft:pearlescent_froglight");
        }
        for (int k = 0; k < 6; k++) {
            double a = k * Math.PI / 3;
            int x = cx + (int) Math.round(Math.cos(a) * (r + 3)), z = cz + (int) Math.round(Math.sin(a) * (r + 3));
            Kit.lamp(o, x, z, false);
        }
        s.prop(Prop.text(cx + 0.5, Y + 7, cz + 0.5, "<bold><gradient:#ff9a3d:#ff4fd8>ROLLER RINK</gradient></bold>", 3f, 0, "VERTICAL"));
    }

    /** Zipline: launch tower (scaffold + deck + roof), landing deck, cable as a thin display beam. */
    static void zipline(Site s, int x1, int z1, int h1, int x2, int z2, int h2) {
        Out o = s.out;
        tower(o, x1, z1, h1);
        tower(o, x2, z2, h2);
        double dx = x2 - x1, dz = z2 - z1, dy = (h2 - h1);
        double len = Math.sqrt(dx * dx + dz * dz + dy * dy);
        float yaw = (float) Math.toDegrees(Math.atan2(dx, dz));              // Y-rotation applied after the X tilt
        float pitch = (float) Math.toDegrees(Math.acos(dy / len));
        s.prop(new Prop(Prop.Kind.BLOCK, x1 + 0.5, Y + h1 + 2.5, z1 + 0.5, "minecraft:gray_concrete",
                0.08f, (float) len, 0.08f, yaw, pitch, 0, -0.04f, 0f, -0.04f, false, 3f, "FIXED"));
        s.prop(Prop.text(x1 + 0.5, Y + h1 + 6, z1 + 0.5, "<bold><yellow>ZIPLINE</yellow></bold>", 2.5f, 0, "VERTICAL"));
    }

    private static void tower(Out o, int x, int z, int h) {
        int deck = Y+h;
        Draw.disc(o,x,GROUND,z,4,Palettes.DECK);
        for (int dx : new int[]{-2,2}) for (int dz : new int[]{-2,2}) {
            Draw.box(o,x+dx,Y,z+dz,x+dx,deck+3,z+dz,"minecraft:stripped_spruce_log");
            o.set(x+dx,Y,z+dz,"minecraft:polished_tuff");
            o.set(x+dx,deck+3,z+dz,"minecraft:ochre_froglight");
        }
        for (int y = Y+3; y < deck; y+=4)
            Draw.walls(o,x-2,y,z-2,x+2,y,z+2,Draw.m("minecraft:stripped_dark_oak_wood"));
        Draw.box(o,x-2,deck,z-2,x+2,deck,z+2,Palettes.DECK);
        Draw.walls(o,x-2,deck+1,z-2,x+2,deck+1,z+2,Draw.m("minecraft:spruce_fence"));
        Draw.box(o,x,Y,z-2,x,deck,z-2,"minecraft:stripped_spruce_log");
        Draw.box(o,x,Y,z-3,x,deck,z-3,"minecraft:ladder[facing=north]");
        o.set(x,deck+1,z-2,"minecraft:air");
        Draw.box(o,x,deck+3,z,x,deck+4,z,"minecraft:iron_block");
        o.set(x,deck+2,z,"minecraft:waxed_copper_grate");
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            int r = Math.max(Math.abs(dx),Math.abs(dz));
            o.set(x+dx,deck+4,z+dz,r == 3 ? "minecraft:spruce_slab[type=top]" : "minecraft:magenta_concrete");
            if (r <= 1) o.set(x+dx,deck+5,z+dz,"minecraft:cherry_slab");
        }
    }
}
