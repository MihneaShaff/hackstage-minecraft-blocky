package ro.nibiru.events.venue;

import static org.junit.jupiter.api.Assertions.*;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import ro.nibiru.events.life.LifeSpec;
import ro.nibiru.events.venue.VenuePlan.Pos;

/** The trampoline park: bounds, beds under every mat, rings one bounce level apart, the bounce rules, the crew. */
class TrampolineTest {
    private static final VenuePlan PLAN = new VenuePlan("trampoline");
    private static final Set<String> FLOORS = Set.of("light_blue_concrete", "white_concrete", "cyan_concrete",
            "blue_concrete", "polished_blackstone", "smooth_stone");

    private static YamlConfiguration yaml(String name) throws Exception {
        var config = new YamlConfiguration();
        try (var in = TrampolineTest.class.getResourceAsStream("/" + name + ".yml")) {
            config.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return config;
    }

    private static String block(int x, int y, int z) {
        String b = PLAN.blocks.get(new Pos(x, y, z));
        return b == null ? (y >= 80 ? "air" : "unknown") : b.replaceFirst("\\[.*", "");
    }

    private static boolean standable(double x, double y, double z) {
        int by = (int) Math.floor(y);
        for (int bx = (int) Math.floor(x - .3); bx <= (int) Math.floor(x + .3); bx++)
            for (int bz = (int) Math.floor(z - .3); bz <= (int) Math.floor(z + .3); bz++)
                if (!FLOORS.contains(block(bx, by - 1, bz)) || !block(bx, by, bz).equals("air")
                        || !block(bx, by + 1, bz).equals("air")) return false;
        return true;
    }

    @Test void planStaysInsideThePark() {
        for (var e : PLAN.blocks.entrySet()) {
            Pos p = e.getKey();
            assertTrue(p.x() >= TrampolinePlan.X1 && p.x() <= TrampolinePlan.X2, p.toString());
            assertTrue(p.z() >= TrampolinePlan.Z1 && p.z() <= TrampolinePlan.Z2, p.toString());
            assertTrue(p.y() >= 79 && p.y() <= 84, p.toString());
        }
        // ey's HYPE PLAY totem (98, 30) and the arcade dome (x <= 82) stay outside.
        assertTrue(TrampolinePlan.Z1 > 30 && TrampolinePlan.X1 > 82);
        // Both entrances are open at walking height.
        for (int x = TrampolinePlan.GATE_X1; x <= TrampolinePlan.GATE_X2; x++)
            for (int z : new int[]{TrampolinePlan.Z1, TrampolinePlan.Z2}) assertEquals("air", block(x, 80, z));
        assertTrue(VenueService.NAMES.contains("trampoline"));
    }

    @Test void everyMatPointHasABedUnderIt() {
        assertEquals(6, TrampolinePlan.BEDS.size());
        for (int i = 0; i < TrampolinePlan.BEDS.size(); i++) {
            var b = TrampolinePlan.BEDS.get(i);
            long cells = PLAN.blocks.entrySet().stream().filter(e -> e.getValue().equals("barrier")
                    && Math.abs(e.getKey().x() - b.x()) <= 2 && Math.abs(e.getKey().z() - b.z()) <= 2).count();
            assertEquals(21, cells, b.colour());
            for (int a = 0; a < 360; a += 10)
                for (double r = 0; r <= Trampolines.MAT_R; r += .1) {
                    double x = b.cx() + r * Math.sin(Math.toRadians(a)), z = b.cz() + r * Math.cos(Math.toRadians(a));
                    assertEquals(i, Trampolines.bedAt(x, z));
                    assertEquals("barrier", block((int) Math.floor(x), 80, (int) Math.floor(z)), b.colour() + " " + x + " " + z);
                }
            // Steps on four sides, the ring straight over the mat, light over the bed.
            for (int[] d : new int[][]{{3, 0}, {-3, 0}, {0, 3}, {0, -3}})
                assertEquals("smooth_quartz_slab", block(b.x() + d[0], 80, b.z() + d[1]));
            assertTrue(PLAN.pieces.stream().anyMatch(p -> p.model().equals("tramp_ring_" + b.colour()) && p.x() == b.cx()
                    && Math.abs(p.y() - b.ringY()) < .1));
        }
        assertEquals(-1, Trampolines.bedAt(96.5, 43.5));
    }

    @Test void eachRingNeedsOneBounceLevelMore() {
        for (int i = 0; i < TrampolinePlan.BEDS.size(); i++) {
            double ring = TrampolinePlan.BEDS.get(i).ring();
            double reach = Trampolines.peak(Trampolines.POWER[i]) + Trampolines.CHEST;
            assertTrue(reach >= ring + .2, "level " + (i + 1) + " reaches ring " + i + ": " + reach);
            if (i > 0) {
                double below = Trampolines.peak(Trampolines.POWER[i - 1]) + Trampolines.CHEST;
                assertTrue(below < ring - .2, "level " + i + " already reaches ring " + i + ": " + below);
            }
        }
        // The highest ring keeps clear of the light over its bed (y 84) and of ey's text over the entrance.
        assertTrue(TrampolinePlan.BEDS.get(5).ringY() < 100);
    }

    @Test void bounceChainsAndRingsCountOnTheWayUp() {
        assertEquals(1, Trampolines.next(0, 0));
        assertEquals(2, Trampolines.next(1, 1500));
        assertEquals(6, Trampolines.next(6, 1000));
        assertEquals(1, Trampolines.next(5, Trampolines.CHAIN_MS + 1));
        var b = TrampolinePlan.BEDS.get(2);
        double feet = b.ringY() - Trampolines.CHEST;
        assertTrue(Trampolines.through(2, b.cx(), b.cz(), feet - .5, feet + .1));
        assertFalse(Trampolines.through(2, b.cx(), b.cz(), feet + .1, feet - .5), "falling through does not count");
        assertFalse(Trampolines.through(2, b.cx() + 1.5, b.cz(), feet - .5, feet + .1), "outside the ring");
        assertTrue(Trampolines.inPark(99.5, 43.5));
        assertFalse(Trampolines.inPark(98.5, 30.5));
    }

    @Test void modelsExist() {
        var models = new TreeSet<String>();
        PLAN.pieces.forEach(p -> models.add(p.model()));
        assertEquals(13, models.size());
        for (String model : models)
            assertTrue(Files.exists(Path.of("../../../models/trampoline/" + model + ".bbmodel")), "missing model " + model);
    }

    @Test void crewStandsOnTheFloor() throws Exception {
        var staff = yaml("venue-staff");
        var area = LifeSpec.area("trampoline-crew", staff.getConfigurationSection("trampoline-crew"));
        var a = yaml("zones").getConfigurationSection("anchors." + area.center());
        assertNotNull(a);
        double[] anchor = {a.getDouble("x"), a.getDouble("y"), a.getDouble("z"), a.getDouble("yaw")};
        assertArrayEquals(area.fallback(), anchor, 1e-9);
        for (var npc : area.npcs().values()) {
            // yaw 0: right is -x, forward is +z
            double x = anchor[0] - npc.offset()[0], z = anchor[2] + npc.offset()[2];
            assertTrue(standable(x, anchor[1] + npc.offset()[1], z), npc.id() + " at " + x + " " + z);
            for (double[] step : npc.path()) {
                double sx = anchor[0] - step[0], sz = anchor[2] + step[2];
                int n = (int) Math.ceil(Math.hypot(sx - x, sz - z) * 10);
                for (int k = 1; k <= n; k++)
                    assertTrue(standable(x + (sx - x) * k / n, anchor[1], z + (sz - z) * k / n), npc.id() + " route");
            }
        }
    }
}
