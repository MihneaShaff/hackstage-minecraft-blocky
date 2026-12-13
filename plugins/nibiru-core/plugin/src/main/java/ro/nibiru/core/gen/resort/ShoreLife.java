package ro.nibiru.core.gen.resort;

import ro.nibiru.core.gen.site.*;
import ro.nibiru.core.gen.tex.Noise;
import ro.nibiru.core.gen.tex.Palettes;

import static ro.nibiru.core.gen.site.Draw.*;

/** Local u follows the beach, v points out to sea. Everything here is outside the live rectangle. */
final class ShoreLife {
    private static final String[] COLOURS = {"pink", "light_blue", "yellow", "magenta", "orange", "cyan"};
    private record Strand(int x, int z, int dx, int dz, int length) {
        int x(int u, int v) { return x + u*dz + v*dx; }
        int z(int u, int v) { return z - u*dx + v*dz; }
        int along(int a, int b) { return (a-x)*dz - (b-z)*dx; }
    }
    private static final Strand[] STRANDS = {
            new Strand(235, -285, 0, -1, 572), new Strand(-343, -280, -1, 0, 504),
            new Strand(-339, 230, 0, 1, 186), new Strand(-97, 372, 0, 1, 322),
            new Strand(230, 366, 1, 0, 113), new Strand(-100, 247, -1, 0, 113)
    };

    static boolean dune(int x, int z) {
        for (Strand s : STRANDS) {
            int v = (x - s.x)*s.dx + (z - s.z)*s.dz;
            int u = s.along(x, z);
            if (v >= 15 && v <= 33 && u >= 0 && u <= s.length) {
                int offset = u % 96;
                if (offset >= 5 && offset <= 29 || offset >= 47 && offset <= 56) return false;
            }
        }
        return true;
    }

    private final Strand s;
    private final VoxelBuffer world;
    private final Out o;

    private ShoreLife(VoxelBuffer world, Strand s) {
        this.world = world;
        this.s = s;
        o = (u, y, v, state) -> world.set(s.x(u, v), y, s.z(u, v), state);
    }

    static void build(VoxelBuffer out) {
        for (int i = 0; i < STRANDS.length; i++) new ShoreLife(out, STRANDS[i]).dress(i);
    }

    private boolean sand(int u, int v) {
        String b = world.get(s.x(u, v), 79, s.z(u, v));
        return b != null && b.contains("sand") && world.isEmpty(s.x(u, v), 80, s.z(u, v));
    }

    /** The zipline lands here (X 200..214, Z 373..414): only sand and boardwalk. reach = how far the object spreads. */
    private boolean landing(int u, int v, int reach) {
        int x = s.x(u, v), z = s.z(u, v);
        return x >= 200-reach && x <= 214+reach && z >= 373-reach && z <= 414+reach;
    }

    private void dress(int side) {
        for (int u = 6; u < s.length; u += 13) {
            if (landing(u, 7, 0)) continue;
            box(o, u, 80, 7, u, 82, 7, "bamboo_fence");
            o.set(u, 83, 7, "minecraft:ochre_froglight");
            o.set(u, 84, 7, "minecraft:warped_slab");
        }
        for (int u = 12; u < s.length - 7; u += 23) {
            int v = 4 + (int)(Noise.hash(117, u, side)*2);
            palm(u, v, 10 + u % 5, 65);
            if (u % 3 != 0) palm(u+5, v-1, 8 + u % 3, 110);
        }
        for (int start = 0; start + 30 < s.length; start += 96) {
            int n = start / 96 + side;
            String c = COLOURS[n % 6];
            if (landing(start+17, 22, 8)) { /* beach landing of the zipline */ }
            else if (n % 2 == 0) bar(start+17, c);
            else guard(start+17);
            if (start + 64 < s.length && side < 4) {
                if (start % 192 == 0) pier(start+51, side == 3 && start == 0);
                else rocks(start+50, 61);
                boat(start+31, 90 + n%3*9, c);
            }
            if (start + 90 < s.length) {
                palm(start+65, 16, 11, 45);
                palm(start+72, 15, 14, 120);
                if (side < 4) rocks(start+81, 57);
            }
            for (int i = 0; i < 7; i++) {
                int u = start + 6 + 13*i;
                if (u >= s.length-5 || i == 3 || i == 4) continue;
                int v = 36 + (int)(Noise.hash(23, n, u)*6);
                if (!sand(u-4,v+4) || !sand(u+4,v+4) || !sand(u,v)) continue;
                if (landing(u, v, 4)) continue;
                if ((i+n)%5 == 0) castle(u, v);
                else parasol(u, v, COLOURS[(i+n)%6]);
            }
        }
    }

    /** The west gate (Z -245) is seen from the pier: no palms on its axis. */
    private boolean gateView(int u, int v) {
        int x = s.x(u, v), z = s.z(u, v);
        return x < -330 && z >= -258 && z <= -234;
    }

    private void palm(int u, int v, int height, int tilt) {
        if (!sand(u,v) || landing(u,v,6) || gateView(u,v)) return;
        // Trunks are drawn in world space so the cocoa retains its true facing.
        Trees.palm((x,y,z,b) -> {
            if (!Terrain.inside(x,z) && !Coast.plot(x,z)) world.set(x,y,z,b);
        }, s.x(u,v), s.z(u,v), height, tilt + Math.toDegrees(Math.atan2(-s.dx,s.dz)), u*97L+v);
    }

    private void parasol(int u, int v, String colour) {
        box(o,u,80,v,u,82,v,"bamboo_fence");
        for (int a=-2; a<=2; a++) for (int b=-2; b<=2; b++) {
            int r = Math.max(Math.abs(a),Math.abs(b));
            if (Math.abs(a*b)==4) continue;
            String fabric = Math.abs(a) == Math.abs(b) || a*b == 0 ? colour : "white";
            o.set(u+a, r==2 ? 83 : 84, v+b, "minecraft:"+fabric+"_wool");
        }
        o.set(u,83,v,"minecraft:ochre_froglight");
        o.set(u,85,v,"minecraft:bamboo_slab");
        for (int a : new int[]{-2,2}) {
            String cloth = a < 0 ? colour : "white";
            box(o,u+a,80,v,u+a+1,80,v+3,cloth+"_carpet");
            box(o,u+a,80,v+2,u+a+1,80,v+2,(a<0?"white":colour)+"_carpet");
            box(o,u+a,80,v-1,u+a+1,80,v-1,"birch_slab");
        }
    }

    private void castle(int u, int v) {
        walls(o,u-2,80,v-2,u+2,80,v+2,m("cut_sandstone"));
        for (int a : new int[]{-2,2}) for (int b : new int[]{-2,2}) {
            o.set(u+a,81,v+b,"minecraft:chiseled_sandstone");
            o.set(u+a,82,v+b,"minecraft:sandstone_wall");
        }
        box(o,u,80,v,u,82,v,"smooth_sandstone");
        box(o,u,83,v,u,85,v,"bamboo_fence");
        box(o,u+1,85,v,u+2,85,v,"pink_wool");
    }

    private void bar(int u, String c) {
        box(o,u-8,79,15,u+8,79,28,"bamboo_mosaic");
        for (int i : new int[]{-6,6}) for (int v : new int[]{18,26})
            box(o,u+i,80,v,u+i,85,v,"stripped_jungle_log");
        for (int i=-8; i<=8; i++) {
            for (int v=16; v<=28; v++) {
                int r = Math.min(8-Math.abs(i),6-Math.abs(v-22));
                o.set(u+i,85+r/2,v, r==0 ? "minecraft:bamboo_mosaic_slab"
                        : r==1 ? "minecraft:"+(i%3==0?"white":c)+"_wool" : "minecraft:hay_block");
            }
        }
        for (int i : new int[]{-5,0,5}) {
            box(o,u+i,85,17,u+i,85,17,"iron_chain");
            o.set(u+i,84,17,"minecraft:lantern[hanging=true]");
        }
        box(o,u-5,80,20,u+5,80,20,"cherry_planks");
        box(o,u-5,81,20,u+5,81,20,"smooth_quartz_slab");
        box(o,u-5,80,25,u+5,83,25,"warped_planks");
        for (int h : new int[]{81,83}) {
            box(o,u-4,h,24,u+4,h,24,"birch_slab[type=top]");
            for (int i=-4; i<=4; i+=2) o.set(u+i,h+1,24,"minecraft:"+COLOURS[(i+4)/2]+"_candle[candles=3]");
        }
        for (int i=-4; i<=4; i+=2) {
            o.set(u+i,80,18,"minecraft:"+c+"_wool");
            o.set(u+i,81,18,"minecraft:white_carpet");
        }
        for (int i : new int[]{-5,5}) o.set(u+i,81,21,"minecraft:ochre_froglight");
        // Giant citrus slice on the ridge, facing the boardwalk.
        for (int a=-4; a<=4; a++) for (int h=0; h<=4; h++) {
            double r = Math.hypot(a,h);
            if (r <= 4.4) o.set(u+a,89+h,22, r>3.5 ? "minecraft:lime_concrete"
                    : h==0 || Math.abs(a)==h || a==0 ? "minecraft:ochre_froglight" : "minecraft:orange_concrete");
        }
    }

    private void guard(int u) {
        for (int a : new int[]{-3,3}) for (int b : new int[]{18,24})
            box(o,u+a,80,b,u+a,88,b,"stripped_birch_log");
        box(o,u-4,83,17,u+4,83,26,"birch_planks");
        walls(o,u-4,84,17,u+4,84,26,m("birch_fence"));
        box(o,u-3,84,18,u+3,85,18,"red_concrete");
        box(o,u-3,86,18,u+3,87,18,"white_concrete");
        box(o,u-1,86,18,u+1,86,18,"red_concrete");
        box(o,u,85,18,u,87,18,"red_concrete");
        box(o,u-4,88,17,u+4,88,26,"red_concrete");
        box(o,u-3,89,18,u+3,89,25,"smooth_quartz_slab");
        box(o,u+3,89,24,u+3,93,24,"birch_fence");
        box(o,u+4,92,24,u+6,93,24,"yellow_wool");
        o.set(u,87,22,"minecraft:lantern[hanging=true]");
        // Stair from the side with a flush opening in the balcony rail.
        for (int i=0; i<4; i++)
            box(o,u-8+i,80+i,20,u-8+i,80+i,22,"birch_stairs[facing="+facing(1,0)+"]");
        box(o,u-4,84,20,u-4,84,22,VoxelBuffer.AIR);
    }

    private String facing(int u, int v) {
        int x = u*s.dz+v*s.dx, z = -u*s.dx+v*s.dz;
        return x>0?"east":x<0?"west":z>0?"south":"north";
    }

    private void pier(int u, boolean light) {
        int end = 86;
        for (int v=12; v<=end+6; v++) {
            int width = v>=end-6 ? 7 : 3;
            for (int i=-width; i<=width; i++) {
                o.set(u+i,79,v,Math.abs(i)==width?"minecraft:stripped_spruce_wood"
                        : v%6==0?"minecraft:bamboo_mosaic":"minecraft:birch_planks");
                if (Math.abs(i)!=width || v<38) continue;
                if (v%6==0 || v==end+6) {
                    box(o,u+i,72,v,u+i,80,v,"stripped_spruce_log");
                    o.set(u+i,81,v,"minecraft:lantern");
                } else o.set(u+i,80,v,"minecraft:spruce_fence");
            }
        }
        if (light) lighthouse(u,end);
        else {
            for (int a : new int[]{-4,4}) {
                box(o,u+a,80,end-2,u+a,80,end+2,"bamboo_stairs[facing="+facing(a,0)+"]");
                box(o,u+a,80,end+4,u+a,84,end+4,"stripped_jungle_log");
                o.set(u+a,85,end+4,"minecraft:ochre_froglight");
            }
            for (int a=-3; a<=3; a++)
                o.set(u+a,85,end+4,"minecraft:"+(a%2==0?"magenta":"yellow")+"_wool");
        }
    }

    private void lighthouse(int u, int v) {
        disc(o,u,78,v,6,m("polished_tuff"));
        for (int h=0; h<27; h++) {
            int radius = 5-h/10;
            ring(o,u,80+h,v,radius-1,radius,m((h/5)%2==0?"smooth_quartz":"red_concrete"));
            if (h%5==2) o.set(u+radius,80+h,v,"minecraft:light_blue_stained_glass");
        }
        box(o,u-1,80,v-5,u+1,83,v-4,VoxelBuffer.AIR);
        disc(o,u,107,v,5,m("dark_prismarine"));
        ring(o,u,108,v,4,5,m("iron_bars"));
        cylinder(o,u,108,v,2,112,1,m("yellow_stained_glass"));
        box(o,u,108,v,u,112,v,"ochre_froglight");
        disc(o,u,113,v,4,m("dark_prismarine"));
        for (int i=0; i<3; i++) disc(o,u,114+i,v,3-i,m("warped_planks"));
        box(o,u,117,v,u,119,v,"iron_bars");
        o.set(u,120,v,"minecraft:sea_lantern");
        box(o,u,80,v+2,u,106,v+2,"stripped_spruce_log");
        box(o,u,80,v+1,u,107,v+1,"ladder[facing="+facing(0,-1)+"]");
        box(o,u,108,v+1,u,109,v+2,VoxelBuffer.AIR);
    }

    private void rocks(int u, int v) {
        for (int i=0; i<8; i++) {
            int a = (int)(Noise.hash(57,u,i)*16)-8, b = (int)(Noise.hash(31,u,i)*11)-5;
            double radius = 5 - Math.abs(a)*.38;
            for (int h=-6; h<=radius; h++)
                disc(o,u+a,78+h,v+b,radius-Math.max(0,h)*.8,Palettes.STONE);
        }
    }

    private void boat(int u, int v, String c) {
        for (int a=-7; a<=7; a++) {
            int w = Math.abs(a)>5?0:Math.abs(a)>3?1:2;
            box(o,u+a,78,v-w,u+a,78,v+w,"spruce_planks");
            for (int b : new int[]{-w,w}) o.set(u+a,79,v+b,"minecraft:"+c+"_concrete");
        }
        box(o,u,79,v,u,93,v,"stripped_oak_log");
        for (int h=0; h<11; h++) {
            box(o,u+1,81+h,v,u+6-h/2,81+h,v,h==2||h==3?c+"_wool":"white_wool");
            if (h<8) box(o,u-5+h/2,81+h,v,u-1,81+h,v,h==2?"yellow_wool":"white_wool");
        }
        box(o,u-2,93,v,u-1,93,v,c+"_wool");
    }
}
