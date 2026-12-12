package ro.nibiru.core.gen.site;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ConnectTest {
    private final VoxelBuffer v = new VoxelBuffer();

    private void set(int x, int y, int z, String id) {
        v.set(x, y, z, "minecraft:" + id);
    }

    private void expect(int x, int y, int z, String... values) {
        String actual = v.get(x, y, z);
        for (String value : values) assertTrue(actual.contains(value), actual + " lacks " + value);
    }

    @Test void barsPanesAndDirectionalSupport() {
        set(-16, 0, 0, "iron_bars[waterlogged=true,east=false]");
        set(-17, 0, 0, "cyan_stained_glass_pane");
        set(-15, 0, 0, "oak_stairs[facing=west]");
        set(-16, 0, -1, "oak_slab");
        set(-16, 0, 1, "glass");
        set(-18, 0, 0, "melon");
        set(-17, 0, 1, "oak_leaves");
        set(-17, 0, -1, "iron_trapdoor[open=true,facing=north]");
        Connect.apply(v);
        expect(-16, 0, 0, "north=false", "east=true", "south=true", "west=true", "waterlogged=true");
        expect(-17, 0, 0, "north=true", "east=true", "west=false", "south=false");
        var states = java.util.List.copyOf(v.palette());
        Connect.apply(v);
        assertEquals(states, v.palette());
    }

    @Test void gateJoinsAcrossItsFacingOnly() {
        set(0, 0, 0, "oak_fence_gate[facing=north,open=true]");
        set(1, 0, 0, "brick_wall");
        set(-1, 0, 0, "spruce_fence");
        set(-2, 0, 0, "nether_brick_fence");
        set(-1, 0, -1, "oak_fence");
        set(0, 0, -1, "oak_fence");
        set(-1, 0, 1, "iron_bars");
        Connect.apply(v);
        expect(0, 0, 0, "in_wall=true", "open=true");
        expect(1, 0, 0, "west=low");
        expect(-1, 0, 0, "east=true", "west=false", "north=true", "south=false");
        expect(0, 0, -1, "south=false");
    }

    @Test void wallArmsSampleTheAboveBlockAcrossSectionBoundaries() {
        for (int x = -1; x <= 1; x++) for (int y = 15; y <= 16; y++) set(x, y, 0, "brick_wall");
        set(0, 17, 0, "stone_slab[type=top]");
        set(1, 17, 0, "stone_slab");
        set(-2, 16, 0, "glass_pane");
        set(-1, 17, 0, "torch");
        Connect.apply(v);
        expect(0, 16, 0, "east=low", "west=low", "up=false");
        expect(0, 15, 0, "east=tall", "west=tall", "up=false");
        expect(1, 16, 0, "west=tall", "up=true");
        expect(-1, 16, 0, "west=low", "east=low", "up=true");
        expect(-1, 15, 0, "up=true");
        expect(-2, 16, 0, "east=true");
    }

    @Test void innerOuterAndBlockedCorners() {
        set(0, 0, 0, "oak_stairs");
        set(0, 0, -1, "birch_stairs[facing=west]");
        set(0, 0, 1, "stone_stairs[facing=east]");
        Connect.apply(v);
        expect(0, 0, 0, "shape=outer_left");
        set(1, 0, 0, "oak_stairs");
        Connect.apply(v);
        expect(0, 0, 0, "shape=straight"); // eastern guard blocks both turns
        set(0, 0, -1, "air");
        set(1, 0, 0, "air");
        Connect.apply(v);
        expect(0, 0, 0, "shape=inner_right");
        set(0, 0, 1, "stone_stairs[facing=east,half=top]");
        Connect.apply(v);
        expect(0, 0, 0, "shape=straight");
    }

    @Test void unambiguousRunsRespectExplicitAxes() {
        set(0, 0, 0, "iron_chain");
        set(1, 0, 0, "iron_chain[axis=y]");
        set(3, 0, 0, "end_rod");
        set(3, 0, 1, "end_rod[facing=north]");
        Connect.apply(v);
        expect(0, 0, 0, "axis=x");
        expect(1, 0, 0, "axis=y");
        expect(3, 0, 0, "facing=south");
        expect(3, 0, 1, "facing=north");
    }
}
