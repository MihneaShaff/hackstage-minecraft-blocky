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
    }

    /** Offline geometry audit, including explicit air. No server or Bukkit needed. */
    public static void main(String[] args) throws IOException {
        try (var writer=new PrintWriter(args[0], StandardCharsets.UTF_8)) {
            build().forEach((x,y,z,id) -> writer.println(-x+" "+y+" "+-z+" "+id.substring(10)));
            if (writer.checkError()) throw new IOException("Incomplete skate block dump");
        }
    }
}
