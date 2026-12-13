package ro.nibiru.events.rides;

import static org.junit.jupiter.api.Assertions.*;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class BusculadaTest {
    private static final Instant START = Instant.parse("2027-07-01T18:00:00Z");

    private static Instant at(double seconds) {
        return START.plusMillis((long) (seconds * 1000));
    }

    // ------------------------------------------------------------------ scoring

    @Test
    void fasterAndFromTheSideIsWorthMore() {
        assertEquals(0, Smash.car(1.9, 90), "a nudge is free");
        assertTrue(Smash.car(8, 0) > Smash.car(4, 0));
        assertTrue(Smash.car(8, 90) > Smash.car(8, 0));
        assertEquals(Smash.car(8, 0), Smash.car(8, 180));
        assertEquals(Smash.car(8, 90), Smash.car(8, -90));
        assertEquals(14, Smash.car(8, 0));
        assertEquals(20, Smash.car(8, 90));
    }

    @Test
    void onlyTheOneWhoRamsScores() {
        assertTrue(Smash.rammed(6, 0));
        assertFalse(Smash.rammed(0, 6));
        assertTrue(Smash.rammed(6, 6), "head-on: both");
        assertFalse(Smash.rammed(2.5, 8));
    }

    @Test
    void touristsAndTheGoldenOne() {
        assertEquals(0, Smash.tourist(1, true));
        assertEquals(18, Smash.tourist(8, false));
        assertEquals(54, Smash.tourist(8, true));
    }

    @Test
    void theBankIsCapped() {
        assertEquals(0, Smash.bank(0, 1, 80, 15), "no score, no podium bonus");
        assertEquals(5, Smash.bank(79, 1, 80, 15));
        assertEquals(7, Smash.bank(400, 3, 80, 15));
        assertEquals(5, Smash.bank(400, 6, 80, 15));
        assertEquals(15, Smash.bank(100_000, 1, 80, 15));
    }

    @Test
    void theComboGrowsAndDies() {
        var combo = new Smash.Combo();
        assertEquals(1, combo.alive(0));
        for (int i = 1; i <= 8; i++) assertEquals(Math.min(i, Smash.Combo.MOST), combo.hit(i * 2));
        assertEquals(5, combo.alive(18));
        assertEquals(1, combo.alive(16 + Smash.Combo.WINDOW + .1));
        assertEquals(1, combo.hit(30));
        combo.hit(31);
        combo.reset();
        assertEquals(1, combo.hit(31.5));
    }

    @Test
    void theBoostNeedsAFullCharge() {
        var boost = new Smash.Boost();
        assertTrue(boost.press());
        assertEquals(Smash.Boost.POWER, boost.power());
        assertFalse(boost.press());
        double t = 0;
        for (; boost.on(); t += .05) boost.step(.05);
        assertEquals(Smash.Boost.LASTS, t, .051);
        assertEquals(1, boost.power());
        for (; boost.charge() < 1; t += .05) {
            assertFalse(boost.press(), "half charged");
            boost.step(.05);
        }
        assertEquals(Smash.Boost.LASTS + Smash.Boost.CHARGE, t, .11);
        assertTrue(boost.press());
    }

    // ------------------------------------------------------------------ the round

    @Test
    void aRoundFromTheQueueToThePodium() {
        var round = new SmashRound(12, 90, 10);
        assertFalse(round.update(at(0), 0, 8));
        assertTrue(round.open());
        assertTrue(round.update(at(1), 1, 8));
        assertEquals(SmashRound.Phase.LOBBY, round.phase());
        assertTrue(round.open());
        assertFalse(round.update(at(12.9), 2, 8));
        assertTrue(round.update(at(13), 2, 8));
        assertEquals(SmashRound.Phase.COUNTDOWN, round.phase());
        assertFalse(round.open());
        assertEquals(103, round.wait(at(13)), 1e-6);
        assertTrue(round.update(at(16), 2, 8));
        assertEquals(SmashRound.Phase.PLAY, round.phase());
        assertEquals(30, round.left(at(76)), 1e-6);
        assertEquals(40, round.wait(at(76)), 1e-6);
        assertTrue(round.update(at(106), 2, 8));
        assertEquals(SmashRound.Phase.PODIUM, round.phase());
        assertFalse(round.update(at(110), 0, 8), "everybody is out of the cars by now");
        assertTrue(round.update(at(116), 0, 8));
        assertEquals(SmashRound.Phase.IDLE, round.phase());
    }

    @Test
    void aFullFloorStartsAtOnceAndAnEmptyOneStops() {
        var round = new SmashRound(12, 90, 10);
        round.update(at(0), 8, 8);
        assertTrue(round.update(at(.05), 8, 8));
        assertEquals(SmashRound.Phase.COUNTDOWN, round.phase());
        round.update(at(4), 8, 8);
        assertEquals(SmashRound.Phase.PLAY, round.phase());
        assertTrue(round.update(at(20), 0, 8));
        assertEquals(SmashRound.Phase.IDLE, round.phase());
    }

    // ------------------------------------------------------------------ driving

    @Test
    void theKeysPointLikeWalking() {
        assertNull(Busculada.heading(false, false, false, false));
        assertNull(Busculada.heading(true, true, false, false));
        assertEquals(0, Busculada.heading(true, false, false, false), 1e-9);
        assertEquals(90, Busculada.heading(false, false, false, true), 1e-9);
        assertEquals(-45, Busculada.heading(true, false, true, false), 1e-9);
        assertEquals(180, Busculada.heading(false, true, false, false), 1e-9);
    }

    @Test
    void theBoostIsFasterAndTheOilSpins() {
        var physics = new BumperPhysics(-200, -200, 200, 200, Set.of(), 8.5);
        var car = new BumperPhysics.Car(0, 0, 0, false);
        for (int i = 0; i < 60; i++) physics.drive(car, 1, 0, .05);
        assertEquals(8.5, car.speed, 1e-9);
        car.power = Smash.Boost.POWER;
        for (int i = 0; i < 22; i++) physics.drive(car, 1, 0, .05);
        assertTrue(car.speed > 12);
        car.power = 1;
        double before = car.speed;
        physics.drive(car, 1, 0, .05);
        assertTrue(car.speed < before && car.speed > before - 1, "rolls out, no brake");
        car.slip = 1;
        double yaw = car.yaw;
        physics.drive(car, 1, 0, .05);
        assertNotEquals(yaw, car.yaw);
        for (int i = 0; i < 25; i++) physics.drive(car, 1, 0, .05);
        assertEquals(0, car.slip);
    }

    @Test
    void theSpringBumperShovesHarder() {
        double plain = shove(1), spring = shove(2.1);
        assertTrue(spring > plain * 1.8, plain + " " + spring);
    }

    private static double shove(double push) {
        var physics = new BumperPhysics(-50, -50, 50, 50, Set.of(), 8);
        var a = new BumperPhysics.Car(0, 0, 0, false);
        var b = new BumperPhysics.Car(0, 1.5, 0, true);
        a.speed = 8;
        a.push = push;
        var bumps = physics.step(List.of(a, b), .05);
        assertEquals(1, bumps.size());
        assertSame(a, bumps.getFirst().a());
        assertTrue(bumps.getFirst().byA() > 7 && bumps.getFirst().byB() <= .01);
        assertEquals(1, bumps.getFirst().nz(), 1e-9);
        return b.knockZ;
    }

    // ------------------------------------------------------------------ the tourists

    @Test
    void aTouristFliesInAnArcAndWalksOn() {
        var random = new Random(7);
        for (int round = 0; round < 200; round++) {
            var t = new Tourist(-17, -11.5, 17, 11.5, random.nextDouble(-16, 16), random.nextDouble(-11, 11));
            for (int i = 0; i < 40; i++) t.step(.05, random);
            assertEquals(Tourist.State.WALK, t.state());
            assertTrue(t.launch(random.nextDouble(-15, 15), random.nextDouble(-15, 15), 0));
            assertFalse(t.launch(9, 0, 0), "nobody is hit twice in the air");
            double top = 0, time = 0;
            int touches = 0;
            while (t.state() != Tourist.State.WALK) {
                if (t.step(.05, random)) touches++;
                time += .05;
                top = Math.max(top, t.y);
                assertTrue(t.y >= 0 && Math.abs(t.x) <= 17 && Math.abs(t.z) <= 11.5, "stays on the floor");
                assertTrue(time < 6, "always gets up");
            }
            assertEquals(2, touches);
            assertTrue(top > .9 && top <= Tourist.TOP + .01, "top " + top);
            assertEquals(0, t.y);
        }
    }

    // ------------------------------------------------------------------ the files in the jar

    @Test
    void theShippedFilesAgree() throws Exception {
        var loader = getClass().getClassLoader();
        var layout = RideLayout.read(loader.getResourceAsStream("layouts/lunapark.json"));
        for (String p : List.of("centre", "entrance", "attendant", "title", "exit", "podium.1", "podium.2", "podium.3", "board.north", "board.west"))
            assertEquals(4, layout.points().get("busculada." + p).length, p);
        double[] floor = layout.box("busculada.floor"), centre = layout.points().get("busculada.centre");
        assertTrue(floor[3] - floor[0] >= 30 && floor[5] - floor[2] >= 20, "bigger than the old ride");
        assertTrue(centre[0] > floor[0] && centre[0] < floor[3] + 1 && centre[2] > floor[2] && centre[2] < floor[5] + 1);
        try (var file = new InputStreamReader(Objects.requireNonNull(loader.getResourceAsStream("busculada.yml")), StandardCharsets.UTF_8)) {
            var yml = YamlConfiguration.loadConfiguration(file);
            assertEquals(90, yml.getInt("round"));
            assertEquals(8, yml.getInt("cars"));
            assertTrue(yml.getStringList("npc").size() >= yml.getInt("cars"));
            for (String name : yml.getStringList("npc")) assertTrue(name.chars().allMatch(c -> c < 128), name);
            assertTrue(yml.getInt("points.per-day") > 0 && yml.getInt("points.max") <= 15 && yml.getInt("points.score-per-point") > 0);
        }
        assertEquals(RidesService.IDS.size() + 1, RidesService.ALL.size());
    }
}
