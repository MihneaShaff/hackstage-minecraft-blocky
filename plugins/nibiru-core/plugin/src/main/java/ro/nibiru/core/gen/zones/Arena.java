package ro.nibiru.core.gen.zones;

import ro.nibiru.core.gen.Canvas;
import ro.nibiru.core.gen.MainStage;
import ro.nibiru.core.gen.site.Draw;
import ro.nibiru.core.gen.site.Out;
import ro.nibiru.core.gen.site.Prop;
import ro.nibiru.core.gen.site.Site;
import ro.nibiru.core.gen.site.Trees;
import ro.nibiru.core.gen.tex.Mix;
import ro.nibiru.core.gen.tex.Palettes;

import static ro.nibiru.core.gen.site.Draw.GROUND;
import static ro.nibiru.core.gen.zones.Kit.Y;

/**
 * Arena (A) — the main stage (in-game branding is the parody "Plajă, te rog!") at the south of the site, facing north over a sand-coloured
 * plaza with the swirl logo, two palm roundels and VIP decks (positions read off the official map).
 */
public final class Arena {

    /** Stage paste origin: centre of the stage front lip. */
    public static final int OX = -17, OZ = 128;

    private Arena() {
    }

    public static void build(Site s) {
        Out o = s.out;
        s.reserve(-84, 42, 50, 175);
        floor(o);
        swirl(o, -14, 72);
        // Stage from the existing generator (local axes → world: X = OX - x, Y = 80 + h, Z = OZ - d).
        Canvas c = MainStage.build(true);
        c.forEach((x, h, d, id) -> o.set(OX - x, Y + h, OZ - d, id));
        // Palm roundels in the plaza and palm rows along both sides of the arena.
        for (int[] p : new int[][]{{-34, 56}, {-2, 56}}) {
            Draw.disc(o, p[0], GROUND, p[1], 7, Palettes.LAWN);
            Draw.ring(o, p[0], GROUND, p[1], 7, 8, Mix.solid("minecraft:smooth_quartz"));
            Draw.ring(o, p[0], Y, p[1], 7, 8, Mix.solid("minecraft:smooth_quartz_slab[type=bottom]"));
            for (int k = 0; k < 3; k++) {
                double a = k * Math.PI * 2 / 3 + p[0];
                Trees.palm(o, p[0] + (int) Math.round(Math.cos(a) * 3), p[1] + (int) Math.round(Math.sin(a) * 3),
                        10 + k * 2, Math.toDegrees(a), p[0] * 31L + k);
            }
        }
        for (int z = 62; z <= 150; z += 11) {
            Trees.palm(o, -86, z, 9 + (z % 3) * 2, 20, z);
            Trees.palm(o, 52, z + 5, 9 + (z % 4), 160, z + 7L);
        }
        vip(s, -88, 84, "east");
        vip(s, 42, 84, "west");
        Kit.totem(s, -14, 40, "ARENA", "Plajă, te rog! · zona A", 0);
        s.prop(Prop.text(-16.5, Y + 34, OZ - 6.5, "<bold><gradient:#5ea818:#ff4f6d:#ffffff>PLAJĂ, TE ROG!</gradient></bold>", 8f, 180, "FIXED"));
    }

    /** Warm sand-coloured festival floor across the arena bowl. */
    private static void floor(Out o) {
        Mix warm = Mix.of("smooth_sandstone", 45, "cut_sandstone", 25, "sandstone", 20, "birch_planks", 10).clump(0.6, 4);
        for (int x = -86; x <= 52; x++)
            for (int z = 42; z <= 160; z++) o.set(x, GROUND, z, warm);
    }

    /** Nibiru swirl: an Archimedean spiral inlay of pink/purple concrete, 2 wide, out to r≈28. */
    private static void swirl(Out o, int cx, int cz) {
        for (double t = 0; t < Math.PI * 2 * 3.2; t += 0.01) {
            double r = 2 + t * 1.3;
            int x = cx + (int) Math.round(Math.cos(t) * r), z = cz + (int) Math.round(Math.sin(t) * r);
            String b = r < 12 ? "minecraft:magenta_concrete" : r < 20 ? "minecraft:pink_concrete" : "minecraft:purple_concrete";
            o.set(x, GROUND, z, b);
            o.set(x + 1, GROUND, z, b);
            o.set(x, GROUND, z + 1, b);
        }
        Draw.disc(o, cx, GROUND, cz, 2, Mix.solid("minecraft:pearlescent_froglight[axis=y]"));
    }

    /** Two-storey VIP deck: dark plinth, timber upper deck with glass rail, purple fascia, bar counter. */
    private static void vip(Site s, int x0, int z0, String facing) {
        Out o = s.out;
        int w = 12, d = 22;
        Draw.box(o, x0, Y, z0, x0 + w, Y + 3, z0 + d, Palettes.STAGE_FASCIA);
        Draw.box(o, x0, Y + 4, z0, x0 + w, Y + 4, z0 + d, Palettes.DECK);
        Draw.walls(o, x0, Y + 5, z0, x0 + w, Y + 5, z0 + d, Mix.solid("minecraft:light_gray_stained_glass_pane"));
        Draw.walls(o, x0, Y + 3, z0, x0 + w, Y + 3, z0 + d, Palettes.PURPLE);
        int bar = facing.equals("east") ? x0 + 2 : x0 + w - 2;
        for (int z = z0 + 4; z <= z0 + d - 4; z++) o.set(bar, Y + 5, z, "minecraft:barrel[facing=up]");
        for (int y = Y; y <= Y + 4; y++) o.set(facing.equals("east") ? x0 - 1 : x0 + w + 1, y, z0 + d - 1, "minecraft:ladder[facing=" + Kit.opposite(facing) + "]");
        s.prop(Prop.text(x0 + w / 2.0 + 0.5, Y + 8, z0 + d / 2.0, "<bold><gold>VIP</gold></bold>", 3f, 0, "VERTICAL"));
    }
}
