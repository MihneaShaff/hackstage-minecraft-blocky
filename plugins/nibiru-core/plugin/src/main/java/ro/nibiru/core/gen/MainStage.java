package ro.nibiru.core.gen;

import ro.nibiru.core.gen.site.Site;
import ro.nibiru.core.gen.zones.Arena;

import static ro.nibiru.core.gen.zones.Kit.Y;

/** Standalone north-facing schematic, using the same geometry as the site. */
public final class MainStage {
    public static final String NAME = "nibiru-mainstage";

    private MainStage() {}

    public static Canvas build() {
        return build(false);
    }

    public static Canvas build(boolean siteSuppliesFloor) {
        Site site = new Site(null);
        Arena.generate(site);
        Canvas canvas = new Canvas();
        site.out.forEach((x, y, z, id) -> {
            if (!siteSuppliesFloor || y >= Y)
                canvas.set(Arena.OX - x, y - Y, Arena.OZ - z, site.out.palette().get(id));
        });
        return canvas;
    }
}
