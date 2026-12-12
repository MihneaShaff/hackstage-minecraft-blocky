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

    public static Site build(File mapPng) throws IOException {
        long t0 = System.currentTimeMillis();
        Site s = new Site(new SiteMap(mapPng));
        Terrain terrain = new Terrain(s.map);
        terrain.paint(s.out);
        Arena.build(s);
        FoodCourt.build(s);
        Fun.build(s);
        Landmarks.build(s);
        Greenery.build(s, terrain);
        s.out.set(0, Draw.GROUND + 1, 0, "minecraft:bedrock"); // the world anchor stays at 0 80 0
        System.out.println("[nibiru] site: " + s.out.count() + " blocks, " + s.out.palette().size() + " states, "
                + s.props.size() + " props in " + (System.currentTimeMillis() - t0) + " ms");
        return s;
    }
}
