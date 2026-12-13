package ro.nibiru.core.gen.resort;

import org.junit.jupiter.api.Test;
import ro.nibiru.core.gen.site.Terrain;
import ro.nibiru.core.gen.site.VoxelBuffer;

import static org.junit.jupiter.api.Assertions.*;

class CoastTest {
    @Test void contract() {
        VoxelBuffer out = Coast.build();
        out.forEach((x,y,z,id) -> {
            if (Terrain.inside(x,z)) {
                boolean promenade = x>=188 && x<=200 && z>=130;
                boolean street = x>=-100 && x<=186 && z>=191 && (x<95 || x>185 || z>=229);
                if (y<80 || !promenade && !street) fail("Live footprint " + x+" "+y+" "+z);
            }
            if (Coast.plot(x,z) && (y>79 || y==79 && !out.get(x,y,z).equals("minecraft:grass_block")))
                fail("Plot " + x+" "+y+" "+z);
        });
        for (int z=Coast.NORTH; z<=Coast.SOUTH; z++) {
            for (int x=Coast.WEST; x<=Coast.EAST; x++) {
                if (Terrain.inside(x,z)) continue;
                if (out.isEmpty(x,78,z)) fail("hole "+x+" "+z);
                if (Coast.plot(x,z)) assertEquals("minecraft:grass_block",out.get(x,79,z));
                if (out.get(x,78,z).equals("minecraft:water")) {
                    int y=77;
                    while ("minecraft:water".equals(out.get(x,y,z))) y--;
                    if (out.isEmpty(x,y,z)) fail("bottomless "+x+" "+z);
                }
            }
        }
        for (int x=200; x<=214; x++) for (int z=373; z<=414; z++) {
            assertFalse(out.isEmpty(x,79,z));
            for (int y=80; y<=110; y++) assertTrue(out.isEmpty(x,y,z), "zipline landing "+x+" "+y+" "+z);
        }
        for (int x=-352; x<-343; x++) for (int z=-247; z<=-239; z++) for (int y=85; y<=100; y++)
            assertTrue(out.isEmpty(x,y,z), "west gate view "+x+" "+y+" "+z);
        for (int z=130; z<=235; z++) for (int y=80; y<=82; y++)
            assertTrue(out.isEmpty(195,y,z));
        for (int x=-100; x<=200; x++) {
            assertFalse(out.isEmpty(x,79,233));
            assertTrue(out.isEmpty(x,80,233));
        }
        assertTrue(Coast.WEST <= -343-82-336 && Coast.EAST >= 306+336);
        assertTrue(Coast.NORTH <= -285-82-336 && Coast.SOUTH >= 372+82+336);
    }
}
