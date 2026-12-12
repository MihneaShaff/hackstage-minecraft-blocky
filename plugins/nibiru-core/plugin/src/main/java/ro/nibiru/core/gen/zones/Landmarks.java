package ro.nibiru.core.gen.zones;

import ro.nibiru.core.gen.site.Draw;
import ro.nibiru.core.gen.site.Mural;
import ro.nibiru.core.gen.site.Out;
import ro.nibiru.core.gen.site.Prop;
import ro.nibiru.core.gen.site.Site;
import ro.nibiru.core.gen.site.VoxelBuffer;
import ro.nibiru.core.gen.tex.Mix;
import ro.nibiru.core.gen.tex.Noise;
import ro.nibiru.core.gen.tex.Palettes;

import java.awt.image.BufferedImage;

import static ro.nibiru.core.gen.site.Draw.GROUND;
import static ro.nibiru.core.gen.zones.Kit.Y;

/** Planets museum (G), big top, entrances + astronaut, parody-logo billboards, domes (I/V), amphitheatre (D), Central Stage (B), wreck. */
public final class Landmarks {

    private Landmarks() {
    }

    public static void build(Site s) {
        s.object("planets");
        planets(s);
        s.reserveDisc(-258, 132, 32);
        s.reserveDisc(74, -44, 23);
        s.reserveDisc(86, 14, 20);
        s.reserveDisc(192, -184, 36);
        s.reserveDisc(-306, -270, 6);
        s.reserve(-322, -262, -314, -230);
        s.reserve(200, 162, 228, 170);
        s.object("bigTop");
        bigTop(s, -258, 132, 22);
        s.object("entrance");
        entrance(s, -318, -246, true);
        s.object("south entrance");
        entrance(s, 214, 166, false);
        s.object("arrival walks");
        approach(s,-318,-246,true);
        approach(s,214,166,false);
        s.object("astronaut");
        astronaut(s, -306, -270);
        s.object("billboard");
        billboard(s, 150, -272);
        s.object("watermelon");
        watermelon(s, 284, -40);
        s.object("spaceTheatre");
        spaceTheatre(s, 74, -44);
        s.object("amphitheatre");
        amphitheatre(s, 86, 14);
        s.object("centralStage");
        centralStage(s, 192, -184, 37);
        s.object("lido");
        beach(s);
        s.object("wreck");
        wreck(s, 322, 140, 42);
        s.object("building -326");
        Kit.modern(s.out, -326, -114, -290, -80, 1, Palettes.PURPLE);          // medical point
        s.prop(Prop.text(-308, Y + 6.5, -79.4, "<bold><red>✚</red> <white>PRIM AJUTOR</white></bold>", 2.5f, 0, "FIXED"));
        s.object("building 210");
        Kit.modern(s.out, 210, -142, 248, -112, 1, Palettes.CYAN);              // supermarket
        s.prop(Prop.text(229, Y + 6.5, -111.4, "<bold><white>MARKET</white></bold>", 3f, 0, "FIXED"));
        s.object("building 172");
        Kit.dome(s.out, 172, 140, 11, Mix.of("glass", 70, "light_blue_stained_glass", 30), true); // geodesic glass dome
    }

    // ------------------------------------------------------------------ planets (G)

    private static void planets(Site s) {
        Out o = s.out;
        Object[][] list = {
                // x, z, r, bands...
                {-248, -6, 15, new String[]{"orange_terracotta", "orange_concrete", "yellow_terracotta", "white_terracotta", "brown_terracotta", "orange_concrete"}},
                {-146, -21, 12, new String[]{"magenta_concrete", "pink_concrete", "pink_terracotta", "magenta_terracotta"}},
                {-161, -48, 9, new String[]{"red_terracotta", "red_sandstone", "orange_terracotta", "red_terracotta"}},
                {-128, -54, 7, new String[]{"yellow_concrete", "yellow_terracotta", "sandstone", "yellow_concrete"}},
                {-185, -24, 7, new String[]{"light_blue_terracotta", "cyan_terracotta", "light_blue_concrete", "white_terracotta"}},
                {-110, -12, 11, new String[]{"brown_terracotta", "yellow_terracotta", "orange_terracotta", "white_terracotta", "brown_concrete"}},
                {-152, 18, 10, new String[]{"blue_concrete", "blue_terracotta", "light_blue_concrete", "purple_terracotta"}},
                {-113, 36, 8, new String[]{"blue_terracotta", "blue_concrete", "cyan_terracotta"}},
                {-200, 63, 14, new String[]{"red_concrete", "red_terracotta", "brown_terracotta", "red_nether_bricks", "red_concrete"}},
                {-269, 54, 11, new String[]{"yellow_terracotta", "white_terracotta", "orange_terracotta", "smooth_sandstone"}},
        };
        long seed = 100;
        String[] names = {"Miezul Zilei","Rozmarte","Rugină","Lămâia","Valul Rece",
                "Cozonac","Afina","Oceanu’ Mic","Ardeiul","Saturnel"};
        int index = 0;
        for (Object[] p : list) {
            int x = (int) p[0], z = (int) p[1], r = (int) p[2];
            String[] bands = (String[]) p[3];
            s.object("planet " + index);
            double cy = Y + r + 3;
            Draw.disc(o, x, GROUND, z, r * 0.55 + 2, Palettes.PLAZA);
            Draw.ring(o, x, GROUND, z, r * 0.55 + 1, r * 0.55 + 2, Palettes.INLAY);
            Draw.disc(o,x,Y,z,3.5,Palettes.STAGE_DECK);
            Draw.disc(o,x,Y+1,z,2.5,Draw.m("minecraft:pearlescent_froglight"));
            Draw.disc(o,x,Y+2,z,3.5,Draw.m("minecraft:polished_blackstone"));
            Draw.disc(o,x,Y+3,z,3,Draw.m("minecraft:polished_deepslate"));
            Draw.ring(o,x,GROUND,z,4.4,5.3,Draw.m("minecraft:cyan_concrete"));
            s.prop(Prop.text(x+.5,Y+.6,z+4.1,"<aqua>✦ " + (++index) + " <white>" + names[index-1],1.7f,0,"FIXED"));
            s.reserveDisc(x, z, r + 2);
            Kit.planet(o, x, cy, z, r, seed++, bands);
            o.set(x + (int) (r * 0.55) + 1, Y, z, "minecraft:pearlescent_froglight[axis=y]");
        }
        // Saturn's ring (tilted annulus) around the last planet.
        int sx = -269, sz = 54, sr = 11;
        double scy = Y + sr + 3, tilt = Math.toRadians(22);
        for (int dx = -21; dx <= 21; dx++)
            for (int dz = -21; dz <= 21; dz++) {
                double d = Math.hypot(dx, dz);
                if (d < 14 || d > 20) continue;
                int dy = (int) Math.round(dz * Math.tan(tilt));
                String b = d < 16 ? "minecraft:yellow_terracotta" : d < 18 ? "minecraft:white_terracotta" : "minecraft:light_gray_terracotta";
                o.set(sx + dx, (int) Math.round(scy) + dy, sz + dz, b);
            }
        for (int side : new int[]{-1,1})
            Draw.box(o,sx+side*10,(int)scy,sz-1,sx+side*15,(int)scy,sz+1,"minecraft:cut_sandstone");
        // Curved pixel shades on the large planet, with recessed glass lenses.
        s.object("planet 0");
        for (int dx = -13; dx <= 13; dx++) for (int dy = -2; dy <= 4; dy++) {
            int u = Math.abs(dx);
            if (dy < 3 && (u < 2 || u > 11 || dy == -2 && (u < 4 || u > 9))) continue;
            int face = -6 + (int)Math.ceil(Math.sqrt(225-dx*dx-dy*dy));
            boolean lens = u >= 4 && u < 10 && dy >= 0 && dy <= 2;
            Draw.box(o,-248+dx,Y+18+dy,face-1,-248+dx,Y+18+dy,face+1,
                    lens ? (u == 8 && dy == 2 ? "minecraft:sea_lantern" : "minecraft:gray_stained_glass") : "minecraft:black_concrete");
        }
        s.object("planets");
        Kit.totem(s, -205, -70, "PLANETS MUSEUM", "zona G", 0);
    }

    /** Pink-and-white big top: cylinder wall, conical striped roof, flag, guy ropes to anchor posts. */
    private static void bigTop(Site s, int cx, int cz, int r) {
        Out o = s.out;
        int wallH = 5, apex = Y + wallH + 12;
        Draw.disc(o, cx, GROUND, cz, r, Palettes.DECK);
        for (int dx = -r - 2; dx <= r + 2; dx++)
            for (int dz = -r - 2; dz <= r + 2; dz++) {
                double d = Math.hypot(dx, dz);
                double ang = Math.atan2(dz, dx);
                boolean stripe = Math.floorMod((int) Math.floor((ang + Math.PI) / (Math.PI * 2) * 24), 2) == 0;
                String c = stripe ? "minecraft:pink_wool" : "minecraft:white_wool";
                int x = cx + dx, z = cz + dz;
                if (d > r - 0.6 && d <= r + 0.4) {
                    boolean door = dz > 0 && Math.abs(dx) <= 2;
                    for (int y = Y; y < Y + wallH; y++) if (!door || y > Y + 2) o.set(x, y, z, c);
                }
                if (d <= r + 2) {
                    int y = apex - (int) Math.round(d * 12.0 / (r + 2));
                    o.set(x,y,z,c);
                    if (d > r+.6) o.set(x,y-1,z,stripe ? "minecraft:magenta_wool" : "minecraft:ochre_froglight");
                    if (d > r-8 && d < r-2 && Math.abs(dx)>3 && Math.abs(dz)>2) {
                        int level = (int)((d-r+8)/2);
                        Draw.box(o,x,Y,z,x,Y+level,z,"minecraft:spruce_planks");
                        o.set(x,Y+level,z,"minecraft:cherry_stairs[facing=" + Kit.facingOf(dx,dz) + "]");
                    }
                }
            }
        Draw.disc(o,cx,GROUND,cz,10,Draw.m("minecraft:smooth_sandstone"));
        Draw.ring(o,cx,GROUND,cz,9,10,Draw.m("minecraft:red_terracotta"));
        Draw.ring(o,cx,Y+9,cz,5,6.3,Draw.m("minecraft:ochre_froglight"));
        for (int sign : new int[]{-1,1}) {
            Draw.box(o,cx+sign*6,Y+9,cz,cx+sign*6,Y+14,cz,"minecraft:iron_chain[axis=y]");
            Draw.box(o,cx,Y+9,cz+sign*6,cx,Y+14,cz+sign*6,"minecraft:iron_chain[axis=y]");
        }
        Draw.box(o, cx, Y, cz, cx, apex + 3, cz, "minecraft:stripped_birch_log[axis=y]");
        o.set(cx, apex + 4, cz, "minecraft:magenta_wool");
        o.set(cx + 1, apex + 4, cz, "minecraft:magenta_wool");
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4 + Math.PI / 8;
            int ax = cx + (int) Math.round(Math.cos(a) * (r + 9)), az = cz + (int) Math.round(Math.sin(a) * (r + 9));
            o.set(ax, Y, az, "minecraft:stripped_spruce_log[axis=y]");
            double dx = cx + Math.cos(a)*(r+1) - ax, dz = cz + Math.sin(a)*(r+1) - az;
            double length = Math.sqrt(dx*dx+dz*dz+wallH*wallH);
            s.prop(Prop.beam(ax+.5,Y+.8,az+.5,"minecraft:dark_oak_planks",.1f,(float)length,
                    (float)Math.toDegrees(Math.atan2(dx,dz)),(float)Math.toDegrees(Math.acos(wallH/length)),0,false,2));
        }
        s.prop(Prop.text(cx + 0.5, apex + 7, cz + 0.5, "<bold><gradient:#ff4fd8:#ffffff>BIG TOP</gradient></bold>", 3f, 0, "VERTICAL"));
    }

    // ------------------------------------------------------------------ entrances + astronaut + letters

    private static final String ARCH = "<bold><gradient:#ff4fd8:#a05cff>NEBUNIRU</gradient></bold>\n<white>ORAȘUL FESTIVAL</white>";

    /** "NEBUNIRU / ORAȘUL FESTIVAL" arch: two stepped pylons with glow edges and a lintel, 27 wide × 15 high. */
    private static void entrance(Site s, int x, int z, boolean spansZ) {
        Out o = s.out;
        int half = 13, top = Y + 14;
        for (int side : new int[]{-1, 1}) {
            for (int a = half - 3; a <= half; a++)
                for (int b = -2; b <= 2; b++) {
                    int px = spansZ ? x + b : x + side * a, pz = spansZ ? z + side * a : z + b;
                    for (int y = Y; y <= top; y++) {
                        boolean edge = (a == half - 3 || a == half) && (Math.abs(b) == 2);
                        o.set(px, y, pz, edge ? "minecraft:pearlescent_froglight[axis=y]" : y < Y + 2 ? "minecraft:polished_tuff" : Palettes.WHITE_FACADE.pick(px, y, pz));
                    }
                }
        }
        for (int a = -half; a <= half; a++)
            for (int b = -2; b <= 2; b++)
                for (int y = top - 3; y <= top; y++) {
                    int px = spansZ ? x + b : x + a, pz = spansZ ? z + a : z + b;
                    o.set(px, y, pz, y == top - 3 ? "minecraft:magenta_concrete" : Math.abs(b) == 2 ? "minecraft:black_concrete" : "minecraft:smooth_quartz");
                }
        float yaw = spansZ ? 90 : 180;
        double tx = x + 0.5 + (spansZ ? 2.6 : 0), tz = z + 0.5 + (spansZ ? 0 : 2.6);
        s.prop(Prop.text(tx, top - 2.6, tz, ARCH, 5f, spansZ ? -90 : 0, "FIXED"));
        s.prop(Prop.text(x + 0.5 - (spansZ ? 2.6 : 0), top - 2.6, z + 0.5 - (spansZ ? 0 : 2.6),
                ARCH, 5f, yaw, "FIXED"));
    }

    /** Two paved arrival carpets, leaving the full centre span for the gateway models. */
    private static void approach(Site s, int cx, int cz, boolean west) {
        Out o = s.out;
        for (int u = -12; u <= 12; u++) for (int v = -14; v <= 19; v++) {
            int x = cx+(west ? v : u), z = cz+(west ? u : -v);
            int lateral = Math.abs(u);
            String material = lateral >= 10 ? "polished_tuff" : lateral == 9 ? "magenta_concrete"
                    : lateral == 8 ? (v%4 == 0 ? "pearlescent_froglight" : "smooth_quartz")
                    : (Math.floorMod(v-lateral,9)==0 ? "polished_diorite" : "smooth_stone");
            o.set(x,GROUND,z,"minecraft:"+material);
            if (lateral == 11 && Math.abs(v)>=7 && Math.abs(v)<=14) {
                o.set(x,Y,z,"minecraft:cut_sandstone");
                o.set(x,Y+1,z,Math.abs(v)%3 == 0 ? "minecraft:flowering_azalea_leaves[persistent=true]" : "minecraft:azalea_leaves[persistent=true]");
            }
            if (lateral == 10 && Math.abs(v)==16) Kit.lamp(o,x,z,false);
        }
    }

    /** 13 m voxel astronaut holding a pink planet overhead (the render's mascot). */
    private static void astronaut(Site s, int cx, int cz) {
        Out o = s.out;
        Draw.band(o,cx,cz+3,cx,-256,GROUND,4,Palettes.PLAZA);
        Draw.disc(o,cx,GROUND,cz,9,Palettes.PLAZA);
        Draw.ring(o,cx,GROUND,cz,7,8,Draw.m("minecraft:purple_concrete"));
        Draw.ring(o,cx,GROUND,cz,5,6,Draw.m("minecraft:pearlescent_froglight"));
        Draw.ring(o,cx,Y,cz,3,4.6,Draw.m("minecraft:polished_blackstone_slab"));
        Mix suit = Mix.of("white_concrete", 70, "calcite", 20, "light_gray_concrete", 10).clump(0.4, 2);
        Draw.box(o, cx - 4, GROUND, cz - 4, cx + 4, GROUND, cz + 4, Palettes.STAGE_DECK);
        Draw.box(o, cx - 3, Y, cz - 3, cx + 3, Y, cz + 3, "minecraft:polished_blackstone");
        int b = Y + 1;
        // Boots, legs.
        Draw.box(o, cx - 2, b, cz - 1, cx - 1, b, cz + 1, "minecraft:gray_concrete");
        Draw.box(o, cx + 1, b, cz - 1, cx + 2, b, cz + 1, "minecraft:gray_concrete");
        Draw.box(o, cx - 2, b + 1, cz - 1, cx - 1, b + 4, cz, suit);
        Draw.box(o, cx + 1, b + 1, cz - 1, cx + 2, b + 4, cz, suit);
        // Torso with chest panel and backpack.
        Draw.box(o, cx - 2, b + 5, cz - 1, cx + 2, b + 8, cz + 1, suit);
        o.set(cx, b + 7, cz + 2, "minecraft:magenta_concrete");
        o.set(cx - 1, b + 6, cz + 2, "minecraft:cyan_concrete");
        o.set(cx + 1, b + 6, cz + 2, "minecraft:light_blue_concrete");
        Draw.box(o, cx - 2, b + 5, cz - 2, cx + 2, b + 8, cz - 2, "minecraft:light_gray_concrete");
        // Arms: left down, right raised holding the planet.
        Draw.box(o, cx - 3, b + 4, cz, cx - 3, b + 8, cz, suit);
        Draw.box(o, cx + 3, b + 8, cz, cx + 3, b + 12, cz, suit);
        // Helmet with gold-rimmed dark visor (facing south).
        Draw.sphere(o, cx, b + 10.5, cz, 2.6, 2.6, suit);
        Draw.box(o, cx - 1, b + 10, cz + 2, cx + 1, b + 11, cz + 3, "minecraft:black_stained_glass");
        o.set(cx - 2, b + 10, cz + 2, "minecraft:gold_block");
        o.set(cx + 2, b + 10, cz + 2, "minecraft:gold_block");
        Draw.box(o,cx-1,b+9,cz+2,cx+1,b+9,cz+2,"minecraft:gold_block");
        Draw.box(o,cx-1,b+12,cz+2,cx+1,b+12,cz+2,"minecraft:gold_block");
        Draw.box(o,cx-1,b+10,cz+1,cx+1,b+11,cz+1,"minecraft:black_concrete");
        o.set(cx-1,b+11,cz+2,"minecraft:sea_lantern");
        for (int side : new int[]{-1,1}) {
            Draw.box(o,cx+side,b+2,cz,cx+side*2,b+2,cz,"minecraft:light_blue_concrete");
            Draw.box(o,cx+side*2,b+5,cz-3,cx+side*2,b+8,cz-3,"minecraft:iron_block");
            o.set(cx+side*2,b+4,cz-3,"minecraft:sea_lantern");
            o.set(cx+side*3,b+7,cz,"minecraft:magenta_concrete");
            Draw.box(o,cx+side*3,b+5,cz,cx+side*3,b+6,cz,"minecraft:smooth_quartz");
        }
        Kit.planet(o, cx + 4, b + 15.5, cz, 3.2, 999, "magenta_concrete", "pink_concrete", "pink_glazed_terracotta", "magenta_concrete");
        s.prop(Prop.text(cx + 0.5, b + 21, cz + 0.5, "<bold><gradient:#ff4fd8:#a05cff>DARE TO DREAM</gradient></bold>", 3f, 0, "VERTICAL"));
    }

    /**
     * "NEBUNIRU" parody billboard on the north meadow: the 199 x 46 pixel mural (bouncing wordmark + planet mascot in
     * sunglasses) raised on steel legs, facing south over the site, with a lit plinth.
     */
    private static void billboard(Site s, int cx, int z) {
        Out o = s.out;
        BufferedImage img = Mural.load("nebuniru");
        int w = img.getWidth(), x0 = cx - w / 2, y0 = Y + 5;
        s.reserve(x0 - 3, z - 5, x0 + w + 3, z + 4);
        for (int c = 4; c < w - 2; c += 15) {
            int x = x0 + c, top = y0 + img.getHeight() - 8;
            Draw.box(o, x, Y, z - 2, x + 1, top, z - 2, Palettes.STEEL_DARK);
            Draw.box(o, x, GROUND, z - 3, x + 1, GROUND, z - 1, "minecraft:polished_blackstone");
            Draw.box(o,x-1,Y,z-3,x+2,Y+1,z-1,"minecraft:polished_tuff");
            Draw.box(o,x,Y+2,z-3,x+1,Y+4,z-3,"minecraft:iron_bars");
            o.set(x,Y+2,z-1,"minecraft:pearlescent_froglight");
        }
        for (int h : new int[]{y0+5,y0+22})
            Draw.box(o,x0+2,h,z-2,x0+w-3,h+1,z-2,"minecraft:deepslate_tiles");
        Draw.box(o,x0,GROUND,z+3,x0+w-1,GROUND,z+5,"minecraft:cut_sandstone");
        Mural.place(o, img, x0, y0, z, "south", "minecraft:white_concrete");
        for (int x = x0; x < x0 + w; x++) {
            o.set(x, GROUND, z + 1, "minecraft:polished_blackstone");
            o.set(x, GROUND, z + 2, x % 4 == 0 ? "minecraft:pearlescent_froglight[axis=y]" : "minecraft:polished_blackstone");
        }
        s.prop(Prop.text(cx + 0.5, y0 - 2.2, z + 1.2, "<white>cel mai nebun loc de pe litoral</white>", 3f, 0, "FIXED"));
    }

    /**
     * "PLAJĂ, TE ROG!" watermelon-slice logo (a parody of the festival's green triangle) standing on the beach on
     * timber stilts, facing west so it reads from the whole site.
     */
    private static void watermelon(Site s, int x, int cz) {
        Out o = s.out;
        BufferedImage img = Mural.load("plaja");
        int w = img.getWidth(), z0 = cz - w / 2, y0 = Y + 6;
        s.reserve(x - 4, z0 - 2, x + 5, z0 + w + 2);
        // Stilts under the tip and the two upper corners' quarter points.
        for (int c : new int[]{w / 2 - 1, w / 2 + 1, w / 4, 3 * w / 4}) {
            int top = y0 + Math.max(0, Mural.lowestOpaqueRow(img, c)) + 2;
            Draw.box(o, x + 2, GROUND - 2, z0 + c, x + 2, top, z0 + c, "minecraft:stripped_spruce_log[axis=y]");
        }
        for (int c : new int[]{w/4,3*w/4}) {
            Draw.box(o,x-2,GROUND,z0+c-2,x+4,GROUND,z0+c+2,"minecraft:spruce_planks");
            for (int side : new int[]{-1,1}) {
                o.set(x-1,Y,z0+c+side,"minecraft:barrel");
                o.set(x-1,Y+1,z0+c+side,"minecraft:lantern");
            }
        }
        Draw.box(o, x + 2, y0 + img.getHeight() - 3, z0 + 4, x + 2, y0 + img.getHeight() - 3, z0 + w - 5, "minecraft:stripped_spruce_log[axis=z]");
        Mural.place(o, img, x, y0, z0, "west", "minecraft:green_concrete");
    }

    // ------------------------------------------------------------------ domes, amphitheatre

    /** Space Theatre (I) + Piațeta (V): silver ribbed dome on a radial plaza. */
    private static void spaceTheatre(Site s, int cx, int cz) {
        Out o = s.out;
        for (int dx = -22; dx <= 22; dx++)
            for (int dz = -22; dz <= 22; dz++) {
                double d = Math.hypot(dx, dz);
                if (d > 22) continue;
                double a = Math.atan2(dz, dx);
                boolean ray = Math.abs(Math.sin(a * 8)) < 0.08 + 1.0 / (d + 1);
                o.set(cx + dx, GROUND, cz + dz, ray ? Palettes.INLAY.pick(cx + dx, GROUND, cz + dz) : Palettes.PLAZA.pick(cx + dx, GROUND, cz + dz));
            }
        Kit.dome(o, cx, cz, 13, Mix.of("iron_block", 35, "light_gray_concrete", 30, "white_concrete", 20, "polished_diorite", 15).clump(0.5, 3), true);
        // Star field above the audience and an illuminated circular projection screen.
        Draw.disc(o,cx,GROUND,cz,4,Draw.m("minecraft:purple_stained_glass"));
        Draw.disc(o,cx,GROUND-1,cz,4,Draw.m("minecraft:pearlescent_froglight"));
        for (int dx = -7; dx <= 7; dx++) for (int h = 1; h <= 8; h++) {
            double distance = Math.hypot(dx,h-4);
            String tint = distance < 3 ? "magenta" : Math.abs(h-4-.35*dx)<.7 ? "yellow" : "purple";
            o.set(cx+dx,Y+h,cz-8,"minecraft:sea_lantern");
            o.set(cx+dx,Y+h,cz-7,"minecraft:" + tint + "_stained_glass");
            o.set(cx+dx,Y+h,cz-9,"minecraft:polished_deepslate");
        }
        for (int x = -6; x <= 6; x+=3) for (int z = -4; z <= 5; z+=3) {
            int height = (int)Math.round(Math.sqrt(169-x*x-z*z));
            o.set(cx+x,Y+height-1,cz+z,"minecraft:pearlescent_froglight");
        }
        s.prop(Prop.text(cx + 0.5, Y + 17, cz + 0.5, "<bold><gradient:#43e0ff:#a05cff>SPACE THEATRE</gradient></bold>", 3f, 0, "VERTICAL"));
    }

    /** The Fool (D): half-ring of seating tiers around a round stage, opening south. */
    private static void amphitheatre(Site s, int cx, int cz) {
        Out o = s.out;
        Draw.disc(o, cx, GROUND, cz, 6, Palettes.STAGE_DECK);
        Draw.disc(o, cx, Y, cz, 5, Draw.m("minecraft:polished_blackstone"));
        for (int dx = -19; dx <= 19; dx++)
            for (int dz = -19; dz <= 2; dz++) {
                double d = Math.hypot(dx, dz);
                if (d < 8 || d > 19) continue;
                int tier = (int) ((d - 8) / 2);
                int x = cx + dx, z = cz + dz;
                for (int y = Y; y < Y + tier; y++) o.set(x, y, z, tier % 2 == 0 ? Palettes.PINK.pick(x, y, z) : "minecraft:smooth_quartz");
                o.set(x, Y + tier, z, "minecraft:smooth_quartz_stairs[facing=" + Kit.facingOf(dx, dz) + "]");
            }
        for (int side : new int[]{-1,1}) {
            int x = cx+side*6;
            Draw.box(o,x,Y,cz+4,x,Y+6,cz+5,"minecraft:stripped_dark_oak_wood");
            Draw.box(o,x,Y+2,cz+4,x,Y+5,cz+4,"minecraft:ochre_froglight");
        }
        Draw.box(o,cx-6,Y+6,cz+4,cx+6,Y+6,cz+5,"minecraft:dark_oak_planks");
        Draw.box(o,cx-5,Y+1,cz+5,cx+5,Y+5,cz+5,"minecraft:purple_wool");
        for (int x = -5; x <= 5; x+=2) Draw.box(o,cx+x,Y+1,cz+4,cx+x,Y+5,cz+4,"minecraft:magenta_wool");
        Draw.ring(o,cx,GROUND,cz,6,7,Draw.m("minecraft:ochre_froglight"));
        s.prop(Prop.text(cx + 0.5, Y + 4, cz + 0.5, "<bold><yellow>THE FOOL</yellow></bold>\n<white>comedy</white>", 2.5f, 0, "VERTICAL"));
    }

    // ------------------------------------------------------------------ Central Stage (B)

    /** Diagonal festival stage near the sea: dark deck, pink truss arch, LED wall, line arrays, rotated to the map. */
    private static void centralStage(Site s, int cx, int cz, double angle) {
        VoxelBuffer l = new VoxelBuffer();
        // A continuous folded shell survives the diagonal resampling. Thin
        // diagonal bars in the source space would turn into detached posts.
        Draw.box(l,-31,GROUND,-4,31,GROUND,17,Palettes.STAGE_DECK);
        Draw.box(l,-27,Y,0,27,Y+1,15,Palettes.STAGE_DECK);
        Draw.box(l,-27,Y,-1,27,Y+1,-1,Palettes.STAGE_FASCIA);
        Draw.box(l,-25,Y+1,-2,25,Y+1,-2,"minecraft:magenta_concrete");
        Draw.box(l,-25,Y,-2,25,Y,-2,"minecraft:polished_deepslate");
        for (int side : new int[]{-1,1}) {
            Draw.box(l,side*27,Y,-4,side*20,Y,-3,"minecraft:smooth_stone");
            Draw.box(l,side*29,Y,0,side*32,Y+5,15,Palettes.STEEL_DARK);
            for (int i = 0; i < 3; i++) {
                int x = side*(19+i*4), h = 18-i*3;
                Draw.box(l,x-2,Y+2,5,x+2,Y+h,10,"minecraft:polished_deepslate");
                Draw.box(l,x-1,Y+3,4,x+1,Y+h-1,5,"minecraft:pearlescent_froglight");
                Draw.box(l,x-1,Y+3,3,x+1,Y+h-1,3,i==1 ? "minecraft:cyan_stained_glass" : "minecraft:magenta_stained_glass");
                for (int y = Y+5; y < Y+h; y+=4)
                    Draw.box(l,x-1,y,3,x+1,y,4,"minecraft:black_concrete");
            }
            // Stacked cabinets tied into the side towers by a steel yoke.
            int x = side*21;
            Draw.box(l,x-2,Y+14,0,x+2,Y+15,6,"minecraft:polished_deepslate");
            for (int y = Y+6; y <= Y+13; y++) {
                Draw.box(l,x-1,y,0,x+1,y,2,"minecraft:black_concrete");
                Draw.box(l,x-1,y,-1,x+1,y,-1,y%3==0 ? "minecraft:gray_concrete" : "minecraft:waxed_oxidized_copper_grate");
            }
        }
        // Three nested luminous arches. The soffit tracks the roof down to
        // the abutments and the screen has a dark surround on every side.
        for (int x = -31; x <= 31; x++) {
            double u = Math.abs(x)/31.0;
            int y = Y + 26 - (int)Math.round(20*u*u);
            Draw.box(l,x,y-2,0,x,y,15,Palettes.STEEL_DARK);
            for (int z : new int[]{0,7,14}) {
                Draw.box(l,x,y-1,z-1,x,y+1,z,"minecraft:purple_concrete");
                Draw.box(l,x,y,z-1,x,y,z,"minecraft:magenta_concrete");
                if (x%5 == 0) Draw.box(l,x,y-1,z-1,x,y,z,"minecraft:pearlescent_froglight");
            }
            if (Math.abs(x)%6 == 0) Draw.box(l,x,y-3,1,x,y-3,13,"minecraft:sea_lantern");
        }
        Draw.box(l,-17,Y+2,12,17,Y+18,15,"minecraft:black_concrete");
        for (int x = -15; x <= 15; x++) for (int h = -7; h <= 7; h++) {
            double r = Math.hypot(x,h);
            boolean orbit = Math.abs(h - .24*x) < 1.05 && Math.abs(x)<11;
            boolean wave = Math.abs(x)>8 && Math.abs(h) < 2+Math.cos(x*1.6)*2;
            if (r > 6 && !orbit && !wave) continue;
            int y = Y + 10 + h;
            Draw.box(l,x,y,11,x,y,12,"minecraft:sea_lantern");
            String tint = orbit ? "yellow" : wave ? "cyan" : h>1 ? "pink" : h>-3 ? "magenta" : "purple";
            l.set(x,y,10,"minecraft:" + tint + "_stained_glass");
        }
        Draw.box(l,-6,Y+2,3,6,Y+3,5,"minecraft:polished_blackstone");
        Draw.box(l,-5,Y+2,2,5,Y+2,2,"minecraft:pearlescent_froglight");
        // Local -Z is the audience. Face the southwest arrival at (165,-150).
        Draw.stamp(s.out,l,cx,cz,angle+180);
        s.prop(Prop.text(cx + 0.5, Y + 30, cz + 0.5, "<bold><gradient:#ff4fd8:#43e0ff>CENTRAL STAGE</gradient></bold>", 4f, 0, "VERTICAL"));
    }

    /** Low reed shelters and two swim piers, with the long sightline from the beach stop left clear. */
    private static void beach(Site s) {
        Out o = s.out;
        for (int z : new int[]{-161,38}) {
            s.reserve(250,z-15,313,z+15);
            for (int x = 251; x <= 311; x++) {
                int width = x > 303 ? 5 : 2;
                for (int side : new int[]{-1,1}) {
                    int edge = z + side*width;
                    Draw.box(o,x,GROUND,z,x,GROUND,edge,(x/4)%3 == 0 ? "minecraft:birch_planks" : "minecraft:oak_planks");
                    o.set(x,GROUND,edge,"minecraft:stripped_spruce_log[axis=x]");
                    if (x >= 283 && (x-283)%4 == 0) {
                        Draw.box(o,x,GROUND-10,edge,x,Y,edge,"minecraft:stripped_spruce_log");
                        o.set(x,GROUND-1,edge,"minecraft:mud_bricks");
                        o.set(x,Y+1,edge,"minecraft:lantern");
                    } else if (x > 283 && x < 303) o.set(x,Y,edge,"minecraft:spruce_fence");
                }
            }
            for (int side : new int[]{-1,1}) {
                int pz = z + side*10;
                Kit.pavilion(o,262,pz-4,274,pz+4,3,true);
                Kit.bench(o,264,pz,"east",3);
                Kit.bench(o,272,pz,"west",3);
                o.set(268,Y+2,pz,"minecraft:ochre_froglight");
                for (int x = 279; x <= 285; x += 3) {
                    o.set(x,Y,pz,"minecraft:birch_stairs[facing=west]");
                    Draw.box(o,x+1,Y,pz,x+2,Y,pz,"minecraft:birch_slab");
                    o.set(x,Y,pz+1,"minecraft:cyan_wool");
                }
            }
            Draw.box(o,311,GROUND-4,z,311,GROUND,z,"minecraft:stripped_spruce_log");
            for (int y = GROUND-4; y <= GROUND; y++)
                o.set(312,y,z,"minecraft:ladder[facing=east,waterlogged=" + (y < GROUND) + "]");
            s.prop(Prop.text(305.5,Y+3,z+.5,"<bold><aqua>PONTON</aqua> <white>" + (z<0 ? "NORD" : "SUD"),2,0,"VERTICAL"));
        }
    }

    // ------------------------------------------------------------------ wreck

    /** Rusty shipwreck off the beach (Costinești's landmark), broken amidships and listing, partly submerged. */
    private static void wreck(Site s, int cx, int cz, double angle) {
        VoxelBuffer l = new VoxelBuffer();
        Mix rust = Mix.of("brown_terracotta", 30, "red_terracotta", 15, "exposed_copper", 15, "weathered_copper", 15,
                "oxidized_copper", 10, "packed_mud", 15).clump(0.97, 5);
        int len = 56, beam = 6, bottom = GROUND - 6, deck = GROUND + 3;
        for (int x = -len / 2; x <= len / 2; x++) {
            if (Math.abs(x - 4) <= 1) continue; // broken in two
            double t = Math.abs(x) / (len / 2.0);
            double w = beam * Math.sqrt(Math.max(0, 1 - Math.pow(t, 4))) * (x > 0 ? 1 - 0.35 * t : 1);
            for (int z = -beam; z <= beam; z++) {
                if (Math.abs(z) > w) continue;
                int list = (int) Math.round(z * 0.35); // listing to one side
                int keel = bottom + (int) Math.round(Math.abs(z) / Math.max(1, w) * 3);
                for (int y = keel; y <= deck + list; y++) {
                    boolean shell = Math.abs(z) >= w - 1 || y == keel || y == deck + list;
                    boolean split = Math.abs(x-4)<6 && Noise.fbm(55,x+z,y,3)>.66;
                    if (shell && !split) {
                        String plank = y == deck+list ? "minecraft:dark_oak_planks"
                                : y == GROUND-1 ? "minecraft:waxed_oxidized_copper" : rust.pick(x,y,z);
                        l.set(x,y,z,plank);
                    }
                    else if (!shell) l.set(x, y, z, y <= GROUND - 1 ? "minecraft:water" : "minecraft:air");
                }
            }
        }
        // Bridge, glazed wheelhouse and salt-streaked funnel. The two
        // halves share the same list, with exposed frames at the fracture.
        Draw.box(l,-15,deck-1,-3,-5,deck+1,3,rust);
        Draw.walls(l,-15,deck+2,-3,-5,deck+5,3,rust);
        Draw.box(l,-16,deck+6,-4,-4,deck+6,4,"minecraft:waxed_weathered_cut_copper");
        for (int side : new int[]{-1,1}) {
            for (int x = -13; x <= -7; x+=2) {
                l.set(x,deck+4,side*3,"minecraft:light_blue_stained_glass");
                l.set(x,deck+4,side*2,"minecraft:ochre_froglight");
            }
            Draw.box(l,-10,deck+2,side*3,-9,deck+3,side*3,"minecraft:air");
        }
        Draw.box(l,-12,deck+7,-1,-10,deck+11,1,"minecraft:red_terracotta");
        Draw.box(l,-12,deck+10,-1,-10,deck+10,1,"minecraft:white_terracotta");
        Draw.box(l,-12,deck+12,-1,-10,deck+12,1,"minecraft:black_terracotta");
        for (int x : new int[]{-21,16}) {
            Draw.box(l,x,deck-1,0,x+1,deck+13,1,"minecraft:stripped_dark_oak_wood");
            Draw.box(l,x,deck+9,-4,x+1,deck+9,4,"minecraft:stripped_spruce_wood");
            Draw.box(l,x,deck+13,0,x+1,deck+13,1,"minecraft:ochre_froglight");
        }
        for (int x : new int[]{0,2,6,8}) {
            Draw.box(l,x,deck-2,-4,x,deck+2,-4,"minecraft:waxed_exposed_copper");
            Draw.box(l,x,deck+1,4,x,deck+4,4,"minecraft:waxed_weathered_copper");
        }
        Draw.box(l,10,deck+1,0,13,deck+2,2,"minecraft:barrel");
        Draw.box(l,19,deck,-2,21,deck+1,0,"minecraft:dark_oak_planks");
        Draw.stamp(s.out, l, cx, cz, angle);
    }
}
