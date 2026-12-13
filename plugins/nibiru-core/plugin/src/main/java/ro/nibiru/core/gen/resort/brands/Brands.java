package ro.nibiru.core.gen.resort.brands;

import ro.nibiru.core.gen.Canvas;

/** Canvas origin (172,80,336). The two rows are rotated 180 degrees relative to one another. */
public final class Brands {
    private Brands() {}

    public static Canvas build() {
        Canvas c = new Canvas();
        square(c);
        new Pavilion(c, 0, "red", "cyan", "pink").build(Landmarks::bottle);
        new Pavilion(c, 1, "purple", "blue", "yellow").build(Landmarks::castle);
        new Pavilion(c, 2, "orange", "blue", "light_blue").build(Landmarks::depot);
        new Pavilion(c, 3, "lime", "green", "red").build(Landmarks::market);
        new Pavilion(c, 4, "pink", "purple", "yellow").build(Landmarks::phone);
        new Pavilion(c, 5, "light_blue", "blue", "lime").build(Landmarks::signal);
        new Pavilion(c, 6, "orange", "purple", "yellow").build(Landmarks::shoe);
        new Pavilion(c, 7, "lime", "cyan", "yellow").build(Landmarks::ride);
        new Pavilion(c, 8, "orange", "magenta", "yellow").build(Landmarks::sunscreen);
        new Pavilion(c, 9, "purple", "blue", "cyan").build(Landmarks::cinema);
        if (c.minX() < -58 || c.maxX() > 58 || c.minD() < -36 || c.maxD() > 36)
            throw new IllegalStateException("Brand plaza exceeds the land grant");
        return c;
    }

    private static void square(Canvas c) {
        c.box(-58,-3,-36,58,-2,36,"minecraft:cut_sandstone");
        for (int x=-58; x<=58; x++) for (int z=-36; z<=36; z++) {
            int u=Math.abs(x), v=Math.abs(z);
            double r=Math.hypot(u,v);
            String tile = ((x+z+72)/3%2==0) ? "smooth_sandstone" : "birch_planks";
            if (v<=11) {
                tile = (u+v)%9==0 ? "quartz_bricks" : "smooth_quartz";
                if (v==10 || v==11 || v==3 && (u/4)%2==0) tile="stripped_warped_hyphae";
                if (v==9 || v==4) tile="oxidized_copper";
                if (v==0 && u%4==0 || v==10 && u%6==0) tile="sea_lantern";
            }
            if (r<12) tile = switch ((int)r) {
                case 11, 6 -> "cyan_concrete";
                case 10, 4 -> "yellow_concrete";
                case 8, 7 -> (u+v)%3==0 ? "cherry_planks" : "pink_concrete";
                case 2, 5 -> "sea_lantern";
                default -> "smooth_quartz";
            };
            c.set(x,-1,z,"minecraft:"+tile);
        }

        // Raised rotating marquee over a fluted, illuminated plinth.
        c.disc(0,0,0,3.7,"minecraft:prismarine_bricks");
        c.disc(0,0,1,3.1,"minecraft:yellow_concrete");
        c.disc(0,0,1,2.5,"minecraft:sea_lantern");
        for (int h=2; h<11; h++) c.disc(0,0,h,h==4 || h==9 ? 2.5 : 1.5,
                h%3==0 ? "minecraft:sea_lantern" : "minecraft:magenta_concrete");
        c.disc(0,0,9,4.7,"minecraft:purple_concrete");
        c.disc(0,0,10,3.8,"minecraft:pink_concrete");
        c.disc(0,0,11,2.6,"minecraft:orange_concrete");
        c.disc(0,0,12,1.5,"minecraft:yellow_concrete");
        c.set(0,13,0,"minecraft:sea_lantern");
        for (int s : new int[]{-1,1}) {
            c.box(s*2,13,0,s*2,14,0,"minecraft:gold_block");
            c.set(s*2,15,0,"minecraft:ochre_froglight");
            for (int x : new int[]{-51,-28,28,51}) {
                int z=s*6;
                c.box(x,0,z,x,4,z,"minecraft:stripped_mangrove_log");
                for (int u=-3;u<=3;u++) for (int v=-3;v<=3;v++) {
                    int d=Math.abs(u)+Math.abs(v);
                    if (d>4) continue;
                    String colour=(Math.abs(u)>Math.abs(v)) ? (x*s>0 ? "cyan" : "orange") : "white";
                    c.set(x+u, d<2?5:4, z+v,"minecraft:"+colour+"_wool");
                }
                c.set(x,6,z,"minecraft:ochre_froglight");
                for (int side : new int[]{-1,1}) {
                    c.box(x-1,0,z+side*2,x+1,0,z+side*2,"minecraft:bamboo_slab[type=bottom]");
                    c.box(x-1,0,z+side*3,x+1,0,z+side*3,"minecraft:cherry_planks");
                    c.set(x+side*2,0,z,"minecraft:flowering_azalea_leaves[persistent=true]");
                }
            }
        }
        // The cap doubles as a cheap presence check for BetterModel after paste/undo.
        c.set(0,4,0,"minecraft:pearlescent_froglight");
    }
}
