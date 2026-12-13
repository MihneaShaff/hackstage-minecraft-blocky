package ro.nibiru.core.gen.resort.lunapark;

import static org.junit.jupiter.api.Assertions.*;
import static ro.nibiru.core.gen.resort.lunapark.BumperArena.*;

import org.junit.jupiter.api.Test;
import ro.nibiru.core.gen.site.VoxelBuffer;

class LunaparkTest {
    private final VoxelBuffer arena = BumperArena.blocks();
    private final VoxelBuffer striker = HighStriker.blocks();

    @Test
    void theArenaStaysOnTheLawn() {
        arena.forEach((x, y, z, id) -> {
            boolean hall = x >= X1 && x <= X2 && z >= Z1 && z <= Z2;
            boolean stand = x > X2 && x <= STAND_X && z >= STAND_Z1 && z <= Z2;
            assertTrue(hall || stand || apron(x, z), () -> "outside at " + x + " " + y + " " + z);
            assertTrue(y >= 79 && y <= 94, () -> "height " + y);
            // The first paved column of the old paths, row by row (world copy of 2026-12-13).
            if (z > Z2) assertTrue(x >= LAWN[z - Z2 - 1], () -> "on the path at " + x + " " + z);
            // The birch: leaves on X -101..-95, Z -282..-274.
            assertFalse(x >= -101 && z <= -274, () -> "in the birch at " + x + " " + y + " " + z);
        });
    }

    @Test
    void carsHaveAFlatFloorARailAndTheGridAbove() {
        for (int x = X1 + 1; x < X2; x++) for (int z = Z1 + 1; z < Z2; z++) {
            assertFalse(arena.isEmpty(x, 79, z));
            for (int y = 80; y < GRID; y++) assertTrue(arena.isEmpty(x, y, z), "in the way at " + x + " " + y + " " + z);
            assertFalse(arena.isEmpty(x, GRID, z));
        }
        for (int x = X1; x <= X2; x++) for (int z : new int[]{Z1, Z2}) for (int y = 80; y <= 81; y++) assertFalse(arena.isEmpty(x, y, z));
        for (int z = Z1; z <= Z2; z++) for (int x : new int[]{X1, X2}) for (int y = 80; y <= 81; y++) assertFalse(arena.isEmpty(x, y, z));
        assertEquals(34, X2 - X1 - 1);
        assertEquals(23, Z2 - Z1 - 1);
    }

    private void walk(int x, int z) {
        assertFalse(arena.isEmpty(x, 79, z), "no floor at " + x + " " + z);
        for (int y = 80; y <= 81; y++) assertTrue(arena.isEmpty(x, y, z), "blocked at " + x + " " + y + " " + z + " " + arena.get(x, y, z));
    }

    @Test
    void theQueueLeadsToThePortalAndTheExitToTheStand() {
        for (int x = -122; x <= -111; x++) walk(x, -249);
        walk(-111, -250);
        for (int x = -129; x <= -111; x++) walk(x, -251);
        for (int x = -130; x <= -126; x++) walk(x, -252);
        for (int x = -109; x <= STAND_X; x++) for (int z = -249; z <= SOUTH; z++) if (z != -248 || x > -110) walk(x, z);
        for (int z = STAND_Z1; z <= -245; z++) for (int x = -100; x >= -101; x--) if (x != -101 || z != -252) walk(x, z);
        // Five rows you can climb: each seat has two blocks of air over it.
        for (int z = STAND_Z1; z <= STAND_Z2; z++) for (int row = 0; row < 5; row++)
            for (int h = 1; h <= 2; h++) assertTrue(arena.isEmpty(-99 + row, 80 + row + h, z), "seat " + row + " at " + z);
    }

    @Test
    void thePodiumHasThreeHeights() {
        assertEquals("minecraft:yellow_concrete", arena.get(-105, 81, -250));
        assertTrue(arena.isEmpty(-105, 82, -250));
        assertTrue(arena.get(-107, 81, -250).startsWith("minecraft:smooth_quartz_slab"));
        assertEquals("minecraft:copper_block", arena.get(-102, 80, -250));
        assertTrue(arena.isEmpty(-102, 81, -250));
    }

    @Test
    void theHammerOnlyAddsBlocksAboveThePaving() {
        striker.forEach((x, y, z, id) -> {
            assertTrue(x >= HighStriker.X1 && x <= HighStriker.X2 && z >= HighStriker.Z1 && z <= HighStriker.Z2 && y >= 80, () -> x + " " + y + " " + z);
            // The one cleared cell is the keeper's, so an older carpet there goes away.
            boolean keeper = x == HighStriker.KEEPER_X && y == 80 && z == HighStriker.KEEPER_Z;
            assertEquals(keeper, VoxelBuffer.AIR.equals(striker.palette().get(id)), () -> x + " " + y + " " + z);
        });
        assertEquals(VoxelBuffer.AIR, striker.get(HighStriker.KEEPER_X, 80, HighStriker.KEEPER_Z));
        // The puck runs in front of the scale, from the pad to the bell.
        for (int y = 81; y < HighStriker.ARM; y++) assertTrue(striker.isEmpty(HighStriker.FACE - 1, y, HighStriker.MID));
        assertEquals("minecraft:target", striker.get(-234, 80, HighStriker.MID));
        assertEquals("minecraft:blue_concrete", striker.get(HighStriker.FACE, 82, -220));
        assertEquals("minecraft:gold_block", striker.get(HighStriker.FACE - 1, HighStriker.ARM, HighStriker.MID));
    }
}
