package ro.nibiru.events.venue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import ro.nibiru.events.world.BiomePainterTestAccess;

class ArenaFloorTest {

    @Test
    void repavesOnlyTheGroundLayerAndOnlyOverSand() {
        var plan = new VenuePlan("arena");
        assertFalse(plan.blocks.isEmpty());
        assertEquals(plan.blocks.keySet(), plan.onlyOver);
        assertTrue(plan.blocks.keySet().stream().allMatch(p -> p.y() == 79));
        assertTrue(plan.pieces.isEmpty() && plan.stops.isEmpty());
        // Delay tower footprints belong to the stage overlay.
        assertFalse(plan.blocks.containsKey(new VenuePlan.Pos(-70, 79, 82)));
        assertFalse(plan.blocks.containsKey(new VenuePlan.Pos(36, 79, 80)));
        // Clear of the backstage compound (Z 160..176).
        assertTrue(plan.blocks.keySet().stream().allMatch(p -> p.z() <= 159));
    }

    @Test
    void sandMixIsReplacedEverythingElseKept() {
        for (var s : new String[]{"minecraft:sand", "minecraft:smooth_sandstone", "minecraft:cut_sandstone",
                "minecraft:sandstone", "minecraft:birch_planks"}) assertTrue(VenuePlan.sandy(s), s);
        for (var s : new String[]{"minecraft:magenta_concrete", "minecraft:pink_concrete", "minecraft:grass_block[snowy=false]",
                "minecraft:smooth_quartz", "minecraft:pearlescent_froglight[axis=y]", "minecraft:red_sandstone"})
            assertFalse(VenuePlan.sandy(s), s);
    }

    @Test
    void biomeAreaCoversTheSite() {
        assertTrue(BiomePainterTestAccess.covers(-343, -285) && BiomePainterTestAccess.covers(420, 230));
    }
}