package ro.nibiru.core.gen.zones;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import ro.nibiru.core.gen.site.Site;

/** Run individual zone builders without Bukkit. Preserve paving, the arena hall and rink. */
public class SwapLists {
    interface Builder { void build(Site site, int x, int z); }

    static void export(String name, Builder build, int cx, int cz) throws Exception {
        Site site = new Site(null);
        build.build(site, cx, cz);
        var b = site.out;
        var lines = new ArrayList<String>();
        for (int y = 80; y <= b.maxY(); ++y)
            for (int x = b.minX(); x <= b.maxX(); ++x) {
                for (int z = b.minZ(); z <= b.maxZ(); ++z)
                    if (b.isEmpty(x,y,z) || name.equals("rink")) continue;
                    if (name.equals("bumper") && (y > 81 || Math.abs(x-cx) > 8 || Math.abs(z-cz) > 5)) continue;
                    lines.add(x + " " + y + " " + z + " " + b.get(x,y,z));
                }
        if (lines.isEmpty()) lines.add("# No blocks. Keep the floor, lamps and barrier.");
        Files.write(Path.of("swaps", name + ".txt"), lines);
    }

    public static void main(String[] args) throws Exception {
        export("wheel", Fun::ferrisWheel, -160, -236);
        export("coaster", Fun::coaster, -205, -258);
        export("carousel", Fun::carousel, -204, -214);
        export("swing", Fun::swingRide, -128, -226);
        export("drop", Fun::dropTower, -226, -240);
        export("bumper", Fun::bumperCars, -186, -204);
        export("rink", Fun::rollerRink, -269, -72);
    }
}
