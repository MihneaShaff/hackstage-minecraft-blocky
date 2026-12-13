package ro.nibiru.core.gen.resort.shop;

import ro.nibiru.core.gen.Canvas;

/** The shop and its forecourt. All design coordinates below are absolute, north is the street. */
public final class Shop {
    private static final String CREAM = "smooth_quartz", PINK = "pink_concrete", BERRY = "magenta_concrete",
            PLUM = "purple_concrete", SKY = "light_blue_concrete", SUN = "yellow_concrete",
            PEARL = "pearlescent_froglight", HONEY = "ochre_froglight", GLOW = "sea_lantern",
            GLASS = "light_blue_stained_glass", GOLD = "gold_block", LIME = "verdant_froglight";
    private final Canvas blocks = new Canvas();

    public static Canvas build() {
        Shop shop = new Shop();
        shop.floors();
        shop.envelope();
        shop.promenade();
        shop.gallery();
        shop.furnish();
        shop.prizes();
        shop.lighting();
        return shop.blocks;
    }

    private void box(int x, int y, int z, int endX, int top, int endZ, String id) {
        blocks.box(137-x, y-80, 247-z, 137-endX, top-80, 247-endZ, "minecraft:" + id);
    }

    private void put(int x, int y, int z, String id) {
        box(x, y, z, x, y, z, id);
    }

    private void floors() {
        box(114,77,236,160,78,296,"smooth_sandstone");
        for (int x = 114; x <= 160; x++) for (int z = 236; z <= 296; z++) {
            int dx = Math.abs(x-137);
            double r = Math.hypot(dx, z-247);
            String paving = (x/4+z/4)%2 == 0 ? "cut_sandstone" : "smooth_sandstone";
            if (r < 10) paving = r < 6 ? CREAM : r < 7 ? SUN : r < 9 ? PINK : BERRY;
            if (dx <= 2 && z < 247) paving = dx == 2 ? PEARL : "cherry_planks";
            if (dx < 20 && z > 247 && z < 293) {
                double wheel = Math.hypot(dx, z-287);
                double wave = Math.sin((z-250)*.23)*2;
                paving = dx < 3 ? CREAM : dx == 3 ? PEARL : dx < 6 ? PINK
                        : dx < 9+wave ? "cherry_planks" : dx < 10+wave ? CREAM : "birch_planks";
                for (int cx : new int[]{124,150}) for (int cz : new int[]{257,279}) {
                    double d = Math.hypot(x-cx,z-cz);
                    if (d < 5) paving = d < 4 ? (cx == 124 ? PINK : SKY) : CREAM;
                }
                if (wheel < 11) paving = wheel < 4 ? SUN : wheel < 5 ? HONEY : wheel < 8 ? "bamboo_mosaic"
                        : wheel < 9 ? GOLD : wheel < 10 ? PLUM : BERRY;
                if (dx > 6 || z <= 253 || z >= 286) {
                    String colour = (x < 137 ? z < 271 : z >= 271) ? SKY : PINK;
                    put(x,86,z, dx == 7 || z == 253 || z == 286 ? PEARL :
                            dx < 10 ? CREAM : ((z/4 + x/4)%2 == 0 ? "pale_oak_planks" : colour));
                }
            }
            put(x,79,z,paving);
        }
    }

    private void envelope() {
        // Tall glass bays and fins behind a projecting, stepped ribbon at both floor lines.
        for (int sign : new int[]{-1,1}) {
            int x = 137+sign*20;
            box(x,80,247,x,93,293,GLASS);
            for (int z = 247; z <= 292; z+=5) {
                box(x,80,z,x,93,z,CREAM);
                box(x+sign,80,z,x+sign,93,z,(z%2 == 1) ? PINK : SKY);
                box(x+sign,82,z+1,x+sign,84,z+1,PEARL);
                box(x+sign,89,z+1,x+sign,91,z+1,GLOW);
            }
            for (int y : new int[]{80,86,93}) {
                box(x-sign,y,247,x+sign, y,293,CREAM);
                box(x+2*sign,y,247,x+2*sign,y,293,y == 86 ? BERRY : "smooth_quartz_slab");
            }
        }
        for (int x = 117; x <= 157; x++) {
            int d = Math.abs(x-137);
            box(x,80,293,x,93,293,d%5==0 ? CREAM : GLASS);
            if (d%5 == 0) box(x,80,294,x,93,294,PINK);
            box(x,80,247,x,93,247,d%5==0 && d>5 ? CREAM : GLASS);
            if (d>5 && d%5==0) box(x,80,246,x,93,246,d==15 ? SKY : PINK);
            for (int y : new int[]{86,93}) {
                box(x,y,245,x,y,248,CREAM);
                box(x,y,292,x,y,295,CREAM);
                put(x,y,245,d<=10 ? PLUM : PINK);
                put(x,y,295,SKY);
            }
            if (d > 4) {
                box(x,80,246,x,80,250,CREAM);
                put(x,80,248,PEARL);
                put(x,80,249,d%4==0 ? GOLD : PINK);
            } else {
                box(x,80,246,x,85,247,"air");
            }
            // Oversized portal, with rounded corners and a luminous inner reveal.
            int rise = d <= 3 ? 5 : d == 4 ? 4 : d == 5 ? 2 : 0;
            if (d <= 6) {
                box(x,80+rise,244,x,86,247,BERRY);
                box(x,80+rise,243,x,85,243,PINK);
                box(x,80+rise,242,x,80+rise,246,PEARL);
                if (d == 5) box(x,80,243,x,82,246,PEARL);
            }
            if (d <= 11) box(x,87,246,x,90,247,PLUM);
            if (d > 10) {
                int lip = 93 + (d<13 || d>18 ? 0 : d<14 || d>17 ? 1 : 2);
                box(x,93,245,x,lip,249,d>15 ? SKY : PINK);
                put(x,lip,244,CREAM);
            }
        }
        // Glazed roof lantern over a racetrack of pendant lamps.
        for (int x=116; x<=158; x++) for (int z=246; z<=294; z++) {
            double r = Math.hypot(x-137, (z-270)*.58);
            put(x,94,z,r<8 ? "cyan_stained_glass" : r<9 ? GLOW : r<11 ? SKY : CREAM);
            if (r>=11 && r<12) put(x,93,z,BERRY);
            if (r>=9 && r<10) put(x,95,z,PINK);
            if (r<8 && z%6==0) put(x,95,z,"smooth_quartz_slab");
        }
        for (int i=0; i<12; i++) {
            double a = i*Math.PI/6;
            int x = 137+(int)Math.round(5*Math.sin(a)), z=270+(int)Math.round(12*Math.cos(a));
            int y = 90-i%3;
            box(x,y+1,z,x,93,z,"end_rod[facing=down]");
            box(x-1,y,z,x+1,y,z,i%2==0 ? PINK : SKY);
            box(x,y,z-1,x,y,z+1,i%2==0 ? BERRY : PLUM);
            box(x,y-1,z,x,y,z,PEARL);
        }
    }

    private void promenade() {
        for (int s : new int[]{-1,1}) {
            int cx = 137+s*15;
            for (int i=-5; i<=5; i++) for (int k=-2; k<=2; k++) {
                double r = Math.hypot(i,k*2);
                if (r>5.5) continue;
                put(cx+i,80,240+k,r>4 ? "smooth_quartz_slab" : "moss_block");
                if (r<=4) put(cx+i,81,240+k,Math.abs(i)==2 ? "pink_tulip" : "flowering_azalea");
            }
            box(cx,81,240,cx,85,240,"stripped_cherry_log");
            for (int i=-3;i<=3;i++) for (int k=-3;k<=3;k++) {
                double r = Math.hypot(i,k);
                if (r>3.5) continue;
                box(cx+i,85+(int)(r/2),240+k,cx+i,88-(int)(r/2),240+k,"cherry_leaves[persistent=true]");
                if (r==2) put(cx+i,84,240+k,PEARL);
            }
            int x=137+s*9;
            box(x-2,80,240,x+2,80,240,PLUM);
            box(x,81,240,x,85,240,GOLD);
            box(x-2,85,240,x+2,85,240,HONEY);
            for (int z=251;z<=291;z+=10) {
                int px=137+s*22;
                box(px,80,z,px,80,z+3,"cherry_slab");
                box(px,81,z,px,81,z+3,"azalea_leaves[persistent=true]");
                put(px,81,z+1,LIME);
            }
        }
    }

    private void gallery() {
        // Continuous guards on the central opening.
        for (int x : new int[]{130,144}) box(x,87,253,x,87,286,GLASS);
        for (int z : new int[]{253,286}) box(130,87,z,144,87,z,GLASS);
        for (int x : new int[]{130,144}) for (int z=254;z<286;z+=5) put(x,87,z,PEARL);

        // Four-wide escalator. Lighting strips and glass handrails rise with the treads.
        box(120,86,264,123,86,270,"air");
        for (int i=0;i<7;i++) {
            int y=80+i, z=264+i;
            if (i>0) box(120,80,z,123,y-1,z,PLUM);
            box(120,y,z,123,y,z,"smooth_quartz_stairs[facing=south,shape=straight]");
            for (int x : new int[]{119,124}) {
                box(x,80,z,x,y,z,BERRY);
                put(x,y,z,PEARL);
                put(x,y+1,z,"pink_stained_glass");
                put(x,87,z,GLASS);
            }
        }
        box(119,87,263,124,87,263,GLASS);

        // Two-wide flume, source recessed below the upper floor and dry catch gate at the toe.
        box(151,86,263,152,86,275,"air");
        for (int z=262; z<=275; z++) {
            int y=80+(z-262)/2;
            for (int x : new int[]{150,153}) {
                box(x,80,z,x,y,z,SKY);
                put(x,y,z,z%2==0 ? GLOW : "cyan_concrete");
                put(x,y+1,z,GLASS);
                put(x,87,z,GLASS);
            }
            box(151,y-1,z,152,y-1,z,"blue_ice");
            box(151,y,z,152,y,z,z==275 ? "water" : z==262 ?
                    "warped_fence_gate[facing=north,open=true]" : "water[level="+(z%2==0 ? 8 : 1)+"]");
            if (y<86 && z%2==1) box(151,y+1,z,152,y+1,z,"water[level=1]");
        }
        box(151,81,262,152,81,262,"warped_fence_gate[facing=north,open=true]");
        box(150,87,262,153,87,262,GLASS);
    }

    private void furnish() {
        // Queue with a return lane and a gap in each end.
        for (int x : new int[]{126,129,132}) {
            int z=x==129 ? 252 : 251;
            box(x,80,z,x,80,z+3,"cherry_fence[north=true,south=true]");
            for (int tip : new int[]{z,z+3}) {
                put(x,80,tip,GOLD);
                put(x,81,tip,"smooth_quartz_slab");
            }
        }
        box(126,80,256,130,80,256,"barrier");
        for (int x : new int[]{123,137,151}) capsule(x);
        for (int y : new int[]{80,87}) {
            for (int x : new int[]{127,147}) {
                int z = y==80 ? 271 : 267;
                sofa(x,y,z);
                if (y==80 && x==147) continue; // Walk-up space for the rail beside the flume.
                box(x-1,y,z-3,x+1,y,z-3,"cherry_slab");
                put(x,y,z-3,PEARL);
                put(x,y+1,z-3,"potted_azalea_bush");
            }
            for (int x : new int[]{119,155}) for (int z : new int[]{251,261,274,285}) {
                box(x,y,z,x,y,z,"cherry_planks");
                box(x,y+1,z,x,y+2,z,"flowering_azalea_leaves[persistent=true]");
                put(x,y+3,z,"azalea_leaves[persistent=true]");
            }
        }
        // Photo alcove, lit viewfinder corners around a coloured infinity wall.
        box(119,80,287,127,84,290,PLUM);
        box(120,80,287,126,83,289,"air");
        box(120,80,290,126,83,290,PINK);
        for (int x : new int[]{119,127}) box(x,80,286,x,84,286,PEARL);
        box(119,84,286,127,84,286,PEARL);
        box(120,79,284,126,79,289,PINK);
        put(123,79,287,HONEY);
        sofa(151,80,290);
        // Keep the doorway and all rack points open. Models have no built-in collision.
        for (int[] rack : new int[][]{{120,80,256},{155,80,256},{146,80,258},{127,80,264},
                {147,80,269},{124,80,278},{151,80,282},{120,87,255},{154,87,255},
                {127,87,261},{146,87,261},{120,87,279},{154,87,280},{128,87,279}}) {
            int x=rack[0], y=rack[1], z=rack[2];
            if (x==120 || x>=154) box(x,y,z-1,x,y,z+1,"barrier");
            else if (x==127 && y==80 || x==151 || x==146 && y==87) put(x,y,z,"barrier");
            else box(x-1,y,z,x+1,y,z,"barrier");
        }
    }

    private void sofa(int x, int y, int z) {
        box(x-2,y,z,x+2,y,z,"cherry_stairs[facing=south,shape=straight]");
        for (int dx : new int[]{-3,3}) put(x+dx,y,z,PLUM);
        box(x-2,y,z+1,x+2,y,z+1,PINK);
    }

    private void capsule(int x) {
        String shell = x==123 ? PINK : x==137 ? SKY : SUN;
        for (int dx=-4;dx<=4;dx++) {
            int h = Math.abs(dx)<3 ? 5 : Math.abs(dx)==3 ? 4 : 3;
            box(x+dx,87,292,x+dx,87+h,292,shell);
            box(x+dx,87+h,288,x+dx,87+h,292,CREAM);
            if (Math.abs(dx)>=3) box(x+dx,87,288,x+dx,86+h,291,shell);
            if (Math.abs(dx)==2) box(x+dx,87,288,x+dx,90,288,PEARL);
            if (Math.abs(dx)<=2) put(x+dx,91,288,PEARL);
            put(x+dx,86,289,HONEY);
        }
        box(x-1,87,292,x+1,90,292,GLOW);
        box(x-1,87,291,x+1,90,291,"cyan_stained_glass");
        for (int dx : new int[]{-2,2}) box(x+dx,87,291,x+dx,90,291,PLUM);
    }

    private void prizes() {
        // A gold proscenium with a deep violet backdrop, and illuminated wings.
        box(131,80,291,143,85,292,PLUM);
        for (int i=-6; i<=6; i++) {
            int x=137+i;
            if (Math.abs(i)>2) box(x,80,290,x,85,290,Math.abs(i)%2==0 ? GOLD : HONEY);
            if (Math.abs(i)==6) {
                box(x,80,286,x,85,289,SUN);
                box(x,80,285,x,85,285,HONEY);
            }
            put(x,86,288,HONEY);
        }
        box(131,85,285,143,85,285,GOLD);
        box(135,80,288,139,81,288,"barrier");
        for (int x : new int[]{131,143}) for (int z=278;z<=284;z+=3) {
            put(x,80,z,GOLD);
            put(x,81,z,HONEY);
        }
    }

    private void lighting() {
        for (int x=119;x<=155;x+=6) for (int z=250;z<=292;z+=6) {
            for (int y : new int[]{83,90}) {
                if (!blocks.has(137-x,y-80,247-z)) put(x,y,z,"light[level=15]");
            }
            if (Math.abs(x-137)>7 || z<253 || z>=286) {
                for (int y : new int[]{85,93}) {
                    if (!blocks.has(137-x,y-80,247-z)) put(x,y,z,PEARL);
                }
            }
        }
    }
}
