package ro.nibiru.core.gen.resort.zipline;

import static org.junit.jupiter.api.Assertions.*;
import static ro.nibiru.core.gen.resort.zipline.ZiplineCorner.*;

import org.junit.jupiter.api.Test;
import ro.nibiru.core.gen.resort.brands.Brands;
import ro.nibiru.core.gen.site.VoxelBuffer;

class ZiplineCornerTest {
    private final VoxelBuffer b = ZiplineCorner.blocks();

    @Test
    void staysOnItsLand() {
        b.forEach((x, y, z, id) -> {
            boolean corner = x >= X1 && x <= X2 && z >= Z1 && z <= Z2;
            boolean beach = x >= 200 && x <= 214 && z >= 373 && z <= 414;
            assertTrue(corner || beach, () -> "outside at " + x + " " + y + " " + z);
        });
        for (int x = X1; x <= X2; x++) for (int z = Z1; z <= Z2; z++) assertFalse(b.isEmpty(x, 79, z));
    }

    /** Feet at {@code y}: solid below (or a stair), two blocks of air above. */
    private void walk(int x, int y, int z) {
        assertFalse(b.isEmpty(x, y-1, z), "no floor at " + x + " " + (y-1) + " " + z);
        for (int h = 0; h < 2; h++) assertTrue(b.isEmpty(x, y+h, z), "blocked at " + x + " " + (y+h) + " " + z + ": " + b.get(x, y+h, z));
    }

    @Test
    void theStairsReachTheDeck() {
        // Both lanes, three steps on each side, from the north-east corner.
        int y = 80;
        for (int side = 0; side < 8; side++) {
            int k = (side+1) % 4, dx = k == 0 ? 1 : k == 2 ? -1 : 0, dz = k == 1 ? 1 : k == 3 ? -1 : 0;
            for (int r = 2; r <= 3; r++) {
                for (int a = 2; a <= 3; a++) walk(TX + dz*r - dx*a, y, TZ - dx*r - dz*a);
                for (int i = -1; i <= 1; i++) {
                    walk(TX + dz*r + dx*i, y+i+2, TZ - dx*r + dz*i);
                    // Stepping up needs the ceiling open over the cell you leave as well.
                    assertTrue(b.isEmpty(TX + dz*r + dx*(i-1), y+i+2+1, TZ - dx*r + dz*(i-1)), "low ceiling on side " + side);
                }
            }
            y += 3;
        }
        assertEquals(TOP, y);
        for (int r = 2; r <= 3; r++) for (int a = 2; a <= 3; a++) walk(TX+a, TOP, TZ-r);
        for (int z = TZ-3; z <= START_Z+1; z++) walk(TX+3, TOP, z);
        for (int z = START_Z-2; z <= START_Z+1; z++) for (int x = TX-2; x <= TX+2; x++) walk(x, TOP, z);
    }

    @Test
    void theLiftIsOneColumnOfWaterWithADoor() {
        assertEquals("minecraft:soul_sand", b.get(TX, 79, TZ));
        for (int y = 80; y < TOP; y++) {
            assertTrue(b.get(TX, y, TZ).startsWith("minecraft:bubble_column"));
            for (int[] d : new int[][]{{1,0},{-1,0},{0,-1},{0,1}}) assertFalse(b.isEmpty(TX+d[0], y, TZ+d[1]), "leak at " + y);
        }
        for (int z = TZ+2; z <= TZ+6; z++) walk(TX, 80, z);
        // The column throws you a few blocks up before you steer to the deck.
        for (int y = TOP; y < TOP+7; y++) assertTrue(b.isEmpty(TX, y, TZ));
    }

    /** The harness is 2.1 under the cable and .7 to each side, the carriage half a block over it. */
    @Test
    void nothingTouchesTheRider() {
        var brands = new VoxelBuffer();
        Brands.build().forEach((x, h, d, id) -> brands.set(172-x, 80+h, 336-d, id));
        double y1 = TOP+2.75, y2 = END_Y+2.75, z1 = START_Z+.5, z2 = END_Z+.5;
        for (double z = z1+1; z <= z2-.6; z += .25) {
            double cable = y1 + (y2-y1)*(z-z1)/(z2-z1);
            for (int x = TX-1; x <= TX+1; x++) for (int y = (int) Math.floor(cable-2.1); y <= Math.floor(cable+.5); y++) {
                int bx = x, by = y, bz = (int) Math.floor(z);
                assertTrue(b.isEmpty(x, y, bz), () -> "tower or landing in the way at " + bx + " " + by + " " + bz + " " + b.get(bx, by, bz));
                assertTrue(brands.isEmpty(x, y, bz), () -> "brand plaza in the way at " + bx + " " + by + " " + bz);
            }
        }
    }

    @Test
    void theLandingLeadsDownToTheSand() {
        for (int s : new int[]{-1, 1}) for (int a = 4; a <= 6; a++) {
            walk(TX+a*s, END_Y, END_Z+3);
            for (int i = 0; i < 8; i++) walk(TX+a*s, END_Y-i, END_Z+2-i);
        }
        for (int x = TX-2; x <= TX+2; x++) for (int z = END_Z-2; z <= END_Z+2; z++)
            if (z != END_Z+1) walk(x, END_Y, z);
    }
}
