package ro.nibiru.core.gen.resort.skate;

import ro.nibiru.core.gen.Canvas;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/** Absolute world coordinates. Canvas reverses both horizontal axes at WorldEdit export. */
public final class SkatePark {
    private static final String PINK = "pink_concrete", TEAL = "cyan_concrete", BLUE = "light_blue_concrete",
            GOLD = "yellow_concrete", INK = "blue_concrete", VIOLET = "purple_concrete", HOT = "magenta_concrete",
            WHITE = "white_concrete", STEEL = "polished_deepslate", GLOW = "pearlescent_froglight";
    private final Canvas out = new Canvas();

    public static Canvas build() {
        var park = new SkatePark();
        park.plaza();
        park.transitions();
        park.decks();
        park.architecture();
        return park.out;
    }

    private static boolean inside(int x, int z) {
        return x >= 99 && x <= 181 && z >= 128 && z <= 224 && (x <= 144 || z >= 156);
    }

    private void box(int x, int y, int z, int x2, int y2, int z2, String block) {
        if (!inside(x,z) || !inside(x2,z2) || x>x2 || y>y2 || z>z2)
            throw new IllegalArgumentException("Outside skate site or inverted box at " + x + "," + y + "," + z);
        out.box(-x,y,-z,-x2,y2,-z2,"minecraft:" + block);
    }

    private void set(int x, int y, int z, String block) {
        box(x,y,z,x,y,z,block);
    }

    private void plaza() {
        // Keep the north-east garden, lemonade counter, glass dome and the streets around the site.
        // Cut the green belt, including its little path lamps, without clearing the whole bounding box.
        box(99,80,152,144,94,189,"air");
        box(145,80,156,181,94,199,"air");
        box(99,78,128,144,78,224,TEAL);
        box(145,78,156,181,78,224,TEAL);
        for (int x=99;x<=181;x++) for (int z=128;z<=224;z++) {
            if (!inside(x,z)) continue;
            int edge = Math.min(Math.min(x-99,181-x),Math.min(z-128,224-z));
            if (z<156) edge=Math.min(edge,144-x);
            if (x>144) edge=Math.min(edge,z-156);
            String base = x<114 ? PINK : x<144 && z<180 ? BLUE : z<175 ? TEAL : x<138 ? BLUE : PINK;
            // Ribbon, dashed lanes and a sunburst across the street plaza.
            if (edge==0) base=INK;
            if (edge==1) base=(x+z)%8<4 ? WHITE : GOLD;
            if ((x==119 || x==141 || x==158 || x==172) && z>179 && z%6<4) base=WHITE;
            if (x>140 && x<173 && z>=208 && z<=214) {
                double d=Math.hypot(x-154,z-215);
                if (d<=5) base=GOLD;
                else if (d<=6 || d>=10 && d<11) base=WHITE;
                else if (d<10) base=HOT;
            }
            if (z>=159 && z<172 && x>154 && x<171 && Math.abs(x-163)+Math.abs(z-165)<5)
                base=Math.abs(x-163)+Math.abs(z-165)==4 ? WHITE : GOLD;
            if (x%11==0 && z%11==0) base="sea_lantern";
            set(x,79,z,base);
        }
        box(114,76,130,141,79,177,"air");
        box(114,74,130,141,74,177,TEAL);
        for (int x=114;x<142;x++) for (int z=130;z<178;z++) {
            double ring = Math.hypot(x-127.5,z-140.5);
            double bend = Math.abs(x-127.5-5*Math.cos((z-151)*Math.PI/14));
            String finish = ring<3 ? GOLD : ring<4 || z>145 && bend<.75 ? WHITE : ring<5 ? HOT : TEAL;
            if (x%8==0 && z%9==0) finish="sea_lantern";
            set(x,75,z,finish);
        }
    }

    private void transitions() {
        // The skin goes exactly from station i to station i+1. A full core block fits iff both ends clear it.
        try (var in = new BufferedReader(new InputStreamReader(Objects.requireNonNull(
                SkatePark.class.getResourceAsStream("/skate-profiles.tsv")), StandardCharsets.UTF_8))) {
            for (String line; (line=in.readLine())!=null;) {
                String[] t=line.split("\t");
                boolean alongX=t[1].equals("x");
                int first=Integer.parseInt(t[2]), across=Integer.parseInt(t[3]);
                int width=Integer.parseInt(t[4]), floor=Integer.parseInt(t[5]);
                for (int i=6;i<t.length-1;i++) {
                    int s=first+i-6;
                    int rise=(int)Math.floor(Math.min(Double.parseDouble(t[i]),Double.parseDouble(t[i+1])));
                    if (rise==0) continue;
                    for (int a=across;a<across+width;a++) {
                        int x=alongX?s:a, z=alongX?a:s;
                        box(x,floor,z,x,floor+rise-1,z,(a+across)%6==0 ? VIOLET : INK);
                    }
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void decks() {
        box(146,80,159,148,84,171,VIOLET);
        box(176,80,159,178,83,171,HOT);
        box(146,84,159,148,84,171,TEAL);
        box(176,83,159,178,83,171,TEAL);
        box(122,80,180,134,81,181,VIOLET);
        box(122,80,205,134,81,206,VIOLET);
        box(145,80,221,170,84,222,INK);
        box(145,84,221,170,84,222,GOLD);
        box(144,80,187,155,81,191,TEAL);
        for (int i=0;i<8;i++) {
            int z=192+i;
            if (i<4) box(147,80,z,152,80,z,VIOLET);
            setTread(147,81-i/4,z,152,i%4);
        }
        for (int[] p : new int[][]{{160,187},{163,200},{126,212}})
            box(p[0],80,p[1],p[0]+3,80,p[1]+6,"warped_slab[type=bottom]");
        // The two lips have 3 m vertical returns into the jump gap.
        for (int z : new int[]{183,188}) box(101,80,z,109,81,z,INK);
        box(101,80,216,109,92,221,INK);
        box(101,92,216,109,92,221,GOLD);
        for (int i=0;i<13;i++) {
            int z=205+i;
            if (i>0) box(110,80,z,112,79+i,z,VIOLET);
            box(110,80+i,z,112,80+i,z,"smooth_quartz_stairs[facing=south]");
        }
        box(110,80,218,112,92,221,TEAL);
    }

    private void setTread(int x, int y, int z, int last, int step) {
        if (step<2) box(x,y,z,last,y,z,"smooth_quartz");
        else box(x,y,z,last,y,z,"smooth_quartz_slab[type=bottom]");
    }

    private void architecture() {
        // Deck rails leave the east staircase open. Stacked chevrons on the back of the start tower.
        box(101,93,221,112,93,221,"iron_bars[east=true,west=true]");
        box(101,93,216,101,93,220,"iron_bars[north=true,south=true]");
        set(101,93,221,"iron_bars[north=true,east=true]");
        for (int x=101;x<=109;x++) for (int y=80;y<92;y++) {
            int band=(y+Math.abs(x-105))%6;
            set(x,y,221,switch (band) {
                case 0 -> WHITE;
                case 1,2 -> HOT;
                case 3 -> VIOLET;
                default -> INK;
            });
        }
        for (int x : new int[]{101,109}) {
            box(x,93,220,x,98,220,STEEL);
            box(x,96,219,x,97,219,GLOW);
        }
        box(101,98,220,109,98,220,VIOLET);
        box(102,97,220,108,97,220,INK);
        // North ends of the jump and landing need a solid return right up to each lip.
        box(101,80,184,109,82,184,TEAL);
        box(101,80,187,109,82,187,HOT);
        // Painted returns, platform steps and high-intensity mast lights.
        for (int x : new int[]{146,178}) for (int z=159;z<=171;z++)
            set(x,81,z,z%3==0 ? GOLD : WHITE);
        for (int i=0;i<5;i++) {
            box(146,80,176-i,148,80+i,176-i,TEAL);
            box(146,80+i,176-i,148,80+i,176-i,"smooth_quartz_stairs[facing=north]");
        }
        for (int[] p : new int[][]{{100,145},{100,173},{114,198},{120,222},{143,150},{143,175},
                {179,157},{180,175},{180,216},{138,219},{117,128}}) {
            int x=p[0],z=p[1];
            box(x,80,z,x,86,z,"polished_blackstone_wall[up=true]");
            int left=x==143 ? x : x-1;
            box(left,87,z,x+1,87,z,"sea_lantern");
            box(left,88,z,x+1,88,z,"warped_slab[type=bottom]");
            set(x,80,z,INK);
            set(x,81,z,GOLD);
        }
        // East stand. The centre aisle climbs in half steps. Three sailcloth panels dip to a common seam.
        for (int i=0;i<8;i++) {
            int x=174+i, y=80+i/2;
            box(x,80,181,x,y,207,INK);
            box(x,y,181,x,y,207,"birch_planks");
            if (i%2==1) {
                for (int z=181;z<=207;z++) if (Math.abs(z-194)>1)
                    set(x,y+1,z,(z/4)%2==0 ? "warped_stairs[facing=east]" : "cherry_stairs[facing=east]");
            }
        }
        for (int z : new int[]{181,190,199,207}) {
            box(181,84,z,181,91,z,STEEL);
            box(174,81,z,174,88,z,STEEL);
            set(174,87,z,GLOW);
            set(181,90,z,GLOW);
            box(174,89,z,181,89,z,"iron_chain[axis=x]");
        }
        for (int z=181;z<=207;z++) for (int x=174;x<=181;x++) {
            int t=(z-181)%9;
            int y=89+(x-174)/3-Math.min(t,9-t)/3;
            set(x,y,z,t==0 ? "white_wool" : z<190 || z>=199 ? "orange_wool" : "magenta_wool");
        }
        // Mural panels on the deck and the west fence, leaving an exit at each end.
        box(122,82,206,134,85,206,INK);
        box(122,86,206,134,86,206,TEAL);
        box(99,80,150,99,83,165,VIOLET);
        box(99,84,150,99,84,165,HOT);
        for (int z : new int[]{150,155,160,165}) set(99,84,z,GLOW);
        // Two-window board hut with recessed shelving and a striped cantilevered awning.
        box(100,79,132,109,79,139,"bamboo_mosaic");
        box(101,80,132,108,83,132,TEAL);
        for (int x : new int[]{101,108}) {
            box(x,80,133,x,82,137,"cyan_stained_glass");
            for (int z : new int[]{132,137}) box(x,80,z,x,84,z,"stripped_mangrove_log");
        }
        for (int x=102;x<=107;x++) {
            set(x,80,138,"cherry_planks");
            set(x,81,133,"warped_slab[type=bottom]");
            set(x,83,137,(x%2==0 ? "ochre_froglight" : "bamboo_mosaic"));
        }
        box(100,84,131,109,84,138,INK);
        box(101,85,132,108,85,137,TEAL);
        for (int x=100;x<=109;x++) {
            box(x,84,139,x,84,140,(x/2)%2==0 ? "pink_wool" : "yellow_wool");
            set(x,83,140,(x/2)%2==0 ? "cherry_slab[type=top]" : "bamboo_slab[type=top]");
        }
        box(102,85,138,107,86,138,VIOLET);
    }


    /** Offline geometry audit, including explicit air. No server or Bukkit needed. */
    public static void main(String[] args) throws IOException {
        try (var writer=new PrintWriter(args[0], StandardCharsets.UTF_8)) {
            build().forEach((x,y,z,id) -> writer.println(-x+" "+y+" "+-z+" "+id.substring(10)));
            if (writer.checkError()) throw new IOException("Incomplete skate block dump");
        }
    }
}
