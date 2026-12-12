package ro.nibiru.core.gen.site;

import ro.nibiru.core.gen.zones.Arena;
import ro.nibiru.core.gen.zones.FoodCourt;
import ro.nibiru.core.gen.zones.Fun;
import ro.nibiru.core.gen.zones.Greenery;
import ro.nibiru.core.gen.zones.Landmarks;

import java.io.File;
import java.io.IOException;

/**
 * Builds the whole NIBIRU site into a {@link Site} buffer — pure Java, no server needed, so the exact same
 * output can be previewed locally ({@link Preview}) and pasted in-game ({@code /nibiru gen site paste}).
 * Order matters: ground → zones (overwrite ground) → greenery last (only where nothing is built).
 */
public final class SiteBuilder {

    private SiteBuilder() {
    }

    /**
     * The paste only writes cells the generator touches, so structures dropped from an earlier version would linger in
     * the world. Air them out here (zones built afterwards still overwrite these boxes).
     */
    private static void clearRemoved(Out o) {
        int y = Draw.GROUND + 1;
        Draw.box(o, 108, y, -274, 194, y + 16, -270, VoxelBuffer.AIR); // 0.3.1 "NIBIRU" glyph wall
        Draw.box(o, 100, y, 108, 162, y + 10, 130, VoxelBuffer.AIR);   // 0.3.1 parkour line
        Draw.box(o, 64, y, 68, 92, y + 6, 96, VoxelBuffer.AIR);        // 0.3.1 spleef arena + stands
    }

    public static Site build(File mapPng) throws IOException {
        return build(new SiteMap(mapPng), null);
    }

    static Site build(SiteMap map, VoxelBuffer.Observer observer) {
        long t0 = System.currentTimeMillis();
        Site s = new Site(map);
        Terrain terrain = new Terrain(s.map);
        terrain.paint(s.out);
        clearRemoved(s.out);
        s.out.observer = observer;
        s.object("arena");
        Arena.build(s);
        FoodCourt.build(s);
        Fun.build(s);
        Landmarks.build(s);
        s.object("greenery");
        Greenery.build(s, terrain);
        s.out.set(0, Draw.GROUND + 1, 0, "minecraft:bedrock"); // the world anchor stays at 0 80 0
        s.out.observer = null;
        terrain.plant(s.out);
        Connect.apply(s.out);
        System.out.println("[nibiru] site: " + s.out.count() + " blocks, " + s.out.palette().size() + " states, "
                + s.props.size() + " props in " + (System.currentTimeMillis() - t0) + " ms");
        return s;
    }
}
