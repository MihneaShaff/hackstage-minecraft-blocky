package ro.nibiru.events.rides;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.configuration.file.YamlConfiguration;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ro.nibiru.events.rides.RideSwap.Cell;

/** The ride models: how they are turned, and the blocks they replace. */
class RideModelsTest {
    private static final Path REPO = Path.of("../../..");

    private static void near(double x, double y, double z, Vector3f got, String what) {
        assertEquals(0, new Vector3f((float) x, (float) y, (float) z).distance(got), 1e-3, what + " " + got);
    }

    // ------------------------------------------------------------------ poses

    @Test
    void modelsFaceTheirYaw() {
        var front = new Vector3f(0, 0, -1);
        near(0, 0, -1, Pose.facing(180).apply(front), "north");
        near(0, 0, 1, Pose.facing(0).apply(front), "south");
        near(1, 0, 0, Pose.facing(-90).apply(front), "east");
        near(-1, 0, 0, Pose.facing(90).apply(front), "west");
    }

    @Test
    void theDisplayShowsTheAuthoredModel() {
        // What the client does: transformation, then the half turn of display items; BetterModel's pivot has x and z negated.
        for (var pose : new Pose[]{Pose.REST, Pose.facing(37), Pose.onRail(-120, 41)}) {
            var t = pose.transformation(new Vector3f(-.5f, 1.75f, -2), 4);
            var shown = new Matrix4f().translate(t.getTranslation()).rotate(t.getLeftRotation()).scale(t.getScale())
                    .rotate(t.getRightRotation()).rotateY((float) Math.PI);
            // A corner 3 blocks right, 1 up, 2 back of the pivot sits in the item at a quarter of that.
            var corner = shown.transformPosition(new Vector3f(3, 1, 2).div(4));
            near(pose.apply(new Vector3f(3.5f, 2.75f, 4)), corner);
        }
    }

    private static void near(Vector3f want, Vector3f got) {
        near(want.x, want.y, want.z, got, "corner");
    }

    @Test
    void coasterCarsLieOnTheRailAndKeepTheirSeatsUpright() {
        var track = new CoasterTrack(26, 11, 2, 3.5, 15, 3, .02, 4);
        for (double d = 0; d < track.length(); d += .5) {
            var p = track.point(d);
            var pose = Pose.onRail(p.yaw(), p.pitch());
            double yaw = Math.toRadians(p.yaw()), pitch = Math.toRadians(p.pitch());
            near(0, 1, 0, pose.apply(new Vector3f(0, 1, 0)), "up at " + d);
            near(-Math.cos(yaw), 0, -Math.sin(yaw), pose.apply(new Vector3f(1, 0, 0)), "right at " + d);
            near(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch),
                    pose.apply(new Vector3f(0, 0, -1)), "along the rail at " + d);
        }
    }

    @Test
    void swingSeatsHangWhereTheRidersSit() {
        double chain = Math.sqrt(53);
        for (double phi : new double[]{Math.asin(2 / chain), .7})
            for (double a = 0; a < 6.2; a += .5) {
                var pose = Pose.of(new org.joml.Quaternionf().rotationY((float) (Math.PI - a)).rotateZ((float) -phi));
                var seat = pose.apply(new Vector3f(0, (float) -chain, 0));
                double out = chain * Math.sin(phi);
                near(Math.cos(a) * out, -chain * Math.cos(phi), Math.sin(a) * out, seat, "seat");
                // The open front of the chair looks along the turn.
                near(-Math.sin(a), 0, Math.cos(a), pose.apply(new Vector3f(0, 0, -1)), "front");
            }
    }

    @Test
    void anEmptyRideSlowsDownFromItsSpeed() {
        for (double t : new double[]{.5, 3, 20, 41, 44.9}) {
            double next = RideMath.spinDownFrom(t, 45, 5);
            assertTrue(next >= t && next >= 40 && next < 45, "from " + t + " to " + next);
            assertEquals(RideMath.spinSpeed(t, 45, 5, .5), RideMath.spinSpeed(next, 45, 5, .5), 1e-9);
        }
    }

    // ------------------------------------------------------------------ blocks

    private static final class World implements RideSwap.Grid {
        final Map<Cell, String> blocks = new HashMap<>();

        @Override public String get(Cell cell) { return blocks.getOrDefault(cell, RideSwap.AIR); }

        @Override public void set(Cell cell, String state) {
            if (state.equals(RideSwap.AIR)) blocks.remove(cell);
            else blocks.put(cell, state);
        }
    }

    @Test
    void swapTouchesOnlyTheRideAndRestoreBringsItBack(@TempDir Path dir) throws IOException {
        var world = new World();
        Cell bars = new Cell(1, 80, 1), wool = new Cell(2, 80, 1), changed = new Cell(3, 80, 1), paving = new Cell(1, 79, 1);
        world.set(bars, "minecraft:iron_bars[east=true]");
        world.set(wool, "minecraft:pink_wool");
        world.set(changed, "minecraft:oak_planks");
        world.set(paving, "minecraft:stone");
        var before = Map.copyOf(world.blocks);
        var list = RideSwap.read(java.util.List.of("# ride", "1 80 1 minecraft:iron_bars", "2 80 1 minecraft:pink_wool",
                "3 80 1 minecraft:pink_wool", "4 80 1 minecraft:pink_wool"));
        var swap = new RideSwap(list, dir.resolve("world/wheel.txt"));
        assertFalse(swap.done());
        assertEquals(2, swap.swap(world));
        assertTrue(swap.done());
        assertEquals(Map.of(changed, "minecraft:oak_planks", paving, "minecraft:stone"), world.blocks);
        assertEquals(0, swap.swap(world), "already done");
        // The server lost the cleared chunk in a crash: the blocks are back, and swapping again finishes the job.
        world.set(wool, "minecraft:pink_wool");
        assertEquals(1, swap.swap(world));
        assertEquals(new RideSwap.Restored(2, 0), swap.restore(world));
        assertEquals(before, world.blocks, "exact live states are back");
        assertFalse(swap.done());
    }

    @Test
    void restoreNeverOverwritesSomethingNew(@TempDir Path dir) throws IOException {
        var world = new World();
        Cell a = new Cell(0, 80, 0), b = new Cell(1, 80, 0);
        world.set(a, "minecraft:pink_wool");
        world.set(b, "minecraft:pink_wool");
        var swap = new RideSwap(Map.of(a, "minecraft:pink_wool", b, "minecraft:pink_wool"), dir.resolve("x.txt"));
        assertEquals(2, swap.swap(world));
        world.set(b, "minecraft:gold_block");
        assertEquals(new RideSwap.Restored(1, 1), swap.restore(world));
        assertEquals("minecraft:gold_block", world.get(b));
    }

    @Test
    void nothingIsSavedWhenTheRideIsNotThere(@TempDir Path dir) throws IOException {
        var swap = new RideSwap(Map.of(new Cell(0, 80, 0), "minecraft:pink_wool"), dir.resolve("x.txt"));
        assertEquals(0, swap.swap(new World()));
        assertFalse(swap.done());
    }

    // ------------------------------------------------------------------ shipped files

    @Test
    void everyRideHasASiteAndASwapListAboveThePaving() throws IOException {
        var zones = YamlConfiguration.loadConfiguration(new java.io.File("src/main/resources/zones.yml"));
        for (String id : RidesService.IDS) {
            var site = RideSite.ALL.get(id);
            var anchor = zones.getConfigurationSection("anchors.ride_" + id);
            assertEquals(anchor.getDouble("x"), site.x(), id);
            assertEquals(80, anchor.getDouble("y"), id);
            assertEquals(anchor.getDouble("z"), site.z(), id);
            assertTrue(Files.exists(REPO.resolve("models/rides/rides_arch_" + id + ".bbmodel")), id);
            for (var cell : RideSwap.read(Files.readAllLines(REPO.resolve("models/rides/swaps/" + id + ".txt"))).keySet()) {
                assertTrue(cell.y() >= 80, id + " " + cell);
                assertTrue(Math.hypot(cell.x() + .5 - site.x(), cell.z() + .5 - site.z()) < 34, id + " " + cell);
            }
        }
    }
}
