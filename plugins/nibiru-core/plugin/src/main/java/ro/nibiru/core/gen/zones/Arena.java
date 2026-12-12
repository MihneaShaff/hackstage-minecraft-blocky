package ro.nibiru.core.gen.zones;

import ro.nibiru.core.gen.site.Draw;
import ro.nibiru.core.gen.site.Site;
import ro.nibiru.core.gen.site.VoxelBuffer;
import ro.nibiru.core.gen.stage.Complex;

import static ro.nibiru.core.gen.zones.Kit.Y;

public final class Arena {
    public static final int OX = -17, OZ = 128;

    private Arena() {}

    public static void build(Site site) {
        // Site paste is sparse. Clear the previous arena's upper works, including the old FOH and palms.
        Draw.box(site.out, -90, Y, 42, 56, Y + 17, 160, VoxelBuffer.AIR);
        Draw.box(site.out, -76, Y, 161, 42, Y + 6, 169, VoxelBuffer.AIR);
        Draw.box(site.out, -65, Y + 18, OZ, 31, Y + 28, 152, VoxelBuffer.AIR);
        generate(site);
    }

    public static void generate(Site site) {
        site.reserve(-90, 40, 56, 175);
        new Complex(site).build();
    }
}
