package ro.nibiru.core.gen.stage;

import ro.nibiru.core.gen.site.Draw;
import ro.nibiru.core.gen.site.Out;
import ro.nibiru.core.gen.site.Prop;
import ro.nibiru.core.gen.site.Site;
import ro.nibiru.core.gen.tex.Mix;

import static ro.nibiru.core.gen.zones.Arena.OX;
import static ro.nibiru.core.gen.zones.Kit.Y;

/** Construction grid: X east of centreline, H above grade, Z unchanged from the site. */
public final class Complex {
    final Site site;
    final Out out;
    static final int[] SIDES = {-1, 1};
    static final String DARK = "polished_deepslate", INK = "black_concrete", STEEL = "iron_block",
            RAIL = "iron_bars", COLD = "sea_lantern", PEARL = "pearlescent_froglight",
            GOLD = "ochre_froglight", PINK = "magenta_concrete", BLUE = "light_blue_concrete",
            TEAL = "cyan_concrete", PLUM = "purple_concrete", WHITE = "smooth_quartz",
            TIMBER = "stripped_spruce_wood", PANE = "light_blue_stained_glass_pane",
            SLAB = "polished_deepslate_slab[type=top]", HEDGE = "azalea_leaves[persistent=true]";

    public Complex(Site site) {
        this.site = site;
        out = (x, h, z, id) -> site.out.set(OX + x, Y + h, z, id);
    }

    public void build() {
        new House(this).build();
        new Sunrise(this).build();
        new Service(this).build();
    }

    void set(int x, int h, int z, String block) {
        out.set(x, h, z, "minecraft:" + block);
    }

    void box(int x, int h, int z, int x2, int h2, int z2, String block) {
        Draw.box(out, x, h, z, x2, h2, z2, "minecraft:" + block);
    }

    void fill(int x, int h, int z, int x2, int h2, int z2, Mix mix) {
        Draw.box(out, x, h, z, x2, h2, z2, mix);
    }

    void rail(int x, int h, int z, int x2, int z2, String block) {
        Draw.walls(out, x, h, z, x2, h, z2, Mix.solid(block));
    }

    void label(double x, double h, double z, String text, float scale, int yaw) {
        site.prop(Prop.text(OX + x + .5, Y + h, z + .5, "<bold>" + text + "</bold>", scale, yaw, "FIXED"));
    }

    void gate(int x, int z, String face) {
        set(x, 0, z, "dark_oak_fence_gate[facing=" + face + ",open=false]");
    }

    void stairs(int x, int x2, int z, int base, int rise, int dir) {
        for (int i = 0; i < rise; i++) {
            int row = z + dir * i;
            if (i > 0) box(x, base, row, x2, base + i - 1, row, DARK);
            box(x, base + i, row, x2, base + i, row,
                    "polished_deepslate_stairs[half=bottom,facing=" + (dir > 0 ? "south" : "north") + "]");
        }
    }

    void mast(int x, int z, int bottom, int top) {
        for (int h = bottom; h <= top; h++)
            box(x, h, z, x + 1, h, z + 1, h == top || (h - bottom) % 5 == 0 ? STEEL : RAIL);
    }

    void lamp(int x, int z, int height) {
        box(x, 0, z, x, height - 1, z, "polished_blackstone_wall");
        set(x, height, z, GOLD);
        set(x, height + 1, z, "polished_blackstone_slab[type=bottom]");
    }
}
