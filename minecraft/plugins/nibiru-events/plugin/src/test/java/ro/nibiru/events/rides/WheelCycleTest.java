package ro.nibiru.events.rides;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import ro.nibiru.events.rides.WheelCycle.Phase;
import ro.nibiru.events.rides.WheelCycle.Settings;
import ro.nibiru.events.rides.WheelCycle.Spot;

/** The Ferris wheel's round: 30 s in the zone, loading, two turns without a stop. Server ticks are played by hand. */
class WheelCycleTest {
    private static final Settings DEFAULTS = new Settings(20, 2, 30, 75, 2, 4, .7, 1.5, 1.5);
    private static final double TICK = .05;

    /** Plays the server: who stands in the zone, who sits where, and the wheel's speed the whole time. */
    private static final class Park implements WheelCycle.Crew<String> {
        final WheelCycle<String> wheel = new WheelCycle<>(DEFAULTS, this);
        final Map<String, Spot<String>> zone = new LinkedHashMap<>();
        final Map<String, Integer> seated = new LinkedHashMap<>();
        final Map<String, Double> seatedAt = new LinkedHashMap<>(), rode = new LinkedHashMap<>();
        final List<String> full = new ArrayList<>(), refused = new ArrayList<>();
        final Set<String> places = new HashSet<>();
        double now;

        @Override
        public boolean seat(String who, int gondola, int place) {
            if (refused.contains(who)) return false;
            assertEquals(Math.rint(wheel.position()), wheel.position(), 1e-9, "seated while the wheel stands still");
            assertEquals(gondola, new RideMath.Wheel(20).bottom(Math.round(wheel.position())), "in the gondola at the bottom");
            assertTrue(place < 2);
            assertTrue(places.add(gondola + "/" + place), "a free place: " + gondola + "/" + place);
            zone.remove(who);
            seated.put(who, gondola);
            seatedAt.put(who, wheel.position());
            return true;
        }

        @Override
        public void done(String who) {
            rode.put(who, wheel.position() - seatedAt.get(who));
        }

        @Override
        public void full(List<String> left) {
            full.addAll(left);
        }

        void enter(String who, double x) {
            zone.put(who, new Spot<>(who, x, 0));
        }

        void tick() {
            double before = wheel.position();
            wheel.tick(TICK, new ArrayList<>(zone.values()));
            now += TICK;
            double moved = wheel.position() - before;
            assertTrue(moved >= -1e-9, "never backwards at " + now);
            assertTrue(moved < .06, "no jump at " + now + ": " + moved);
            if (wheel.phase() == Phase.CRUISE) places.clear();
        }

        void play(double seconds) {
            for (int i = 0; i < Math.round(seconds / TICK); i++) tick();
        }

        /** Until a phase starts; returns the seconds it took. */
        double until(Phase phase, double limit) {
            double start = now;
            while (wheel.phase() != phase) {
                tick();
                assertTrue(now - start < limit, phase + " did not come in " + limit + " s, still " + wheel.phase());
            }
            return now - start;
        }
    }

    @Test
    void anEmptyWheelTurnsWithoutEverStopping() {
        var park = new Park();
        for (int i = 0; i < 6000; i++) {
            double before = park.wheel.position();
            park.tick();
            assertEquals(20 / 75.0 * TICK, park.wheel.position() - before, 1e-9);
        }
        assertEquals(Phase.CRUISE, park.wheel.phase());
        assertEquals(80, park.wheel.position(), 1e-6);
    }

    @Test
    void onePlayerWaitsThirtySecondsAndRidesTwoTurns() {
        var park = new Park();
        park.play(10);
        park.enter("ana", 0);
        park.tick();
        assertEquals(30, park.wheel.untilBoarding(), .06);
        park.play(12);
        assertEquals(18, park.wheel.untilBoarding(), .06);
        assertEquals(18, park.until(Phase.BRAKE, 40), .1);
        assertTrue(park.until(Phase.LOAD, 10) < 7, "a soft stop, but not a long one");
        assertTrue(park.seated.containsKey("ana"));
        double still = park.until(Phase.RUN, 5);
        assertEquals(.7, still, .1);
        double ride = park.until(Phase.CRUISE, 200);
        assertEquals(152, ride, .2, "two turns of 75 s and half the ramp");
        assertEquals(40, park.rode.get("ana"), .02, "off exactly at the bottom");
    }

    @Test
    void theRunHasNoStopUntilTheLastRiderIsOff() {
        var park = new Park();
        for (int i = 0; i < 7; i++) park.enter("p" + i, i * 3);
        park.until(Phase.RUN, 60);
        park.play(4.1);
        while (park.wheel.phase() == Phase.RUN) {
            double before = park.wheel.position();
            park.tick();
            assertEquals(20 / 75.0 * TICK, park.wheel.position() - before, 1e-9, "full speed at " + park.now);
        }
        assertEquals(7, park.rode.size());
        for (double steps : park.rode.values()) assertEquals(40, steps, .02, "everybody gets two turns");
        assertEquals(List.copyOf(park.seated.keySet()), List.copyOf(park.rode.keySet()), "first on, first off");
    }

    @Test
    void leavingTheZoneCancelsAndAnEmptyZoneResetsTheCounter() {
        var park = new Park();
        park.enter("ana", 0);
        park.play(20);
        park.enter("bob", 5);
        park.play(5);
        park.zone.remove("ana");
        park.tick();
        assertEquals(5, park.wheel.untilBoarding(), .11, "the counter goes on for the others");
        park.zone.clear();
        park.tick();
        assertEquals(0, park.wheel.waiting());
        park.enter("cam", 0);
        park.tick();
        assertEquals(30, park.wheel.untilBoarding(), .06, "a new first player, a new counter");
    }

    @Test
    void loadingTakesAboutTwoSecondsPerGondola() {
        var park = new Park();
        for (int i = 0; i < 20; i++) park.enter("p" + i, i * 3);
        park.until(Phase.LOAD, 60);
        assertEquals(20 * .7 + 19 * 1.5, park.until(Phase.RUN, 60), 2.5);
        assertEquals(20, new TreeSet<>(park.seated.values()).size(), "a gondola each");
    }

    @Test
    void moreThanFortyPlayersTheRestIsFirstNextTime() {
        var park = new Park();
        for (int i = 0; i < 47; i++) {
            park.enter("p" + i, i * 3);
            park.tick();
        }
        park.until(Phase.RUN, 120);
        assertEquals(40, park.seated.size());
        assertEquals(List.of("p40", "p41", "p42", "p43", "p44", "p45", "p46"), park.full);
        assertEquals(7, park.wheel.waiting());
        for (int i = 0; i < 40; i++) park.enter("late" + i, 1000 + i * 3);
        double told = park.wheel.untilBoarding();
        assertEquals(told, park.until(Phase.BRAKE, 300), .2, "the time they were told is the time they waited");
        park.until(Phase.RUN, 120);
        for (int i = 40; i < 47; i++) assertTrue(park.seated.containsKey("p" + i), "p" + i + " rides now");
        assertEquals(80, park.seated.size());
    }

    @Test
    void theTimeToldDuringLoadingAndRunningIsTrue() {
        var park = new Park();
        for (int i = 0; i < 5; i++) park.enter("p" + i, i * 3);
        park.until(Phase.BRAKE, 60);
        park.play(1);
        park.enter("late", 100);
        park.tick();
        double told = park.wheel.untilBoarding(), at = park.now;
        assertFalse(park.wheel.called("late"));
        park.until(Phase.RUN, 60);
        assertEquals(told - (park.now - at), park.wheel.untilBoarding(), .5);
        assertFalse(park.seated.containsKey("late"));
        park.until(Phase.CRUISE, 200);
        assertEquals(WheelCycle.NOTICE, park.wheel.untilBoarding(), .06, "no jump when the run ends");
        park.until(Phase.BRAKE, 10);
        assertEquals(told, park.now - at, .5);
    }

    @Test
    void whenEverybodyGetsOffEarlyTheNextOnesStillHearFiveSeconds() {
        var park = new Park();
        park.enter("ana", 0);
        park.until(Phase.RUN, 60);
        park.enter("bob", 0);
        park.play(40);
        assertTrue(park.wheel.untilBoarding() > 100);
        park.wheel.left("ana");
        park.tick();
        assertEquals(Phase.CRUISE, park.wheel.phase());
        assertEquals(5, park.until(Phase.BRAKE, 10), .1);
    }

    @Test
    void whoWalksAwayOrQuitsDuringLoadingHoldsNobodyUp() {
        var park = new Park();
        for (int i = 0; i < 6; i++) park.enter("p" + i, i * 3);
        park.until(Phase.LOAD, 60);
        for (int i = 1; i < 5; i++) park.zone.remove("p" + i);
        double took = park.until(Phase.RUN, 60);
        assertEquals(Set.of("p0", "p5"), park.seated.keySet());
        assertEquals(.7 + 1.5 + .7, took, .2);
        assertEquals(1, Math.floorMod(park.seated.get("p5") - park.seated.get("p0"), 20), "in the next gondola");
    }

    @Test
    void ifNobodyIsLeftToLoadTheWheelJustGoesOn() {
        var park = new Park();
        park.enter("ana", 0);
        park.until(Phase.BRAKE, 60);
        park.zone.clear();
        park.until(Phase.CRUISE, 15);
        assertTrue(park.seated.isEmpty());
        park.play(10);
        assertEquals(1, park.wheel.speed(), 1e-6);
    }

    @Test
    void somebodyWhoCannotBeSeatedKeepsThePlaceInLine() {
        var park = new Park();
        park.refused.add("ana");
        park.enter("ana", 0);
        park.enter("bob", 9);
        park.until(Phase.RUN, 60);
        assertEquals(Set.of("bob"), park.seated.keySet());
        assertTrue(park.wheel.waits("ana"));
    }

    @Test
    void friendsShareAndStrangersGetTheirOwnGondola() {
        var line = List.of(new Spot<>("a", 0, 0), new Spot<>("b", 5, 0), new Spot<>("c", .8, 0), new Spot<>("d", 9, 0));
        assertEquals(List.of(List.of("a", "c"), List.of("b"), List.of("d")), WheelCycle.groups(line, 20, 2, 1.5));
        assertEquals(List.of(List.of("a"), List.of("b"), List.of("c"), List.of("d")), WheelCycle.groups(line, 20, 1, 1.5));
        // Three close together: the closest two share.
        var three = List.of(new Spot<>("a", 0, 0), new Spot<>("b", 1.2, 0), new Spot<>("c", 1.9, 0));
        assertEquals(List.of(List.of("a"), List.of("b", "c")), WheelCycle.groups(three, 20, 2, 1.5));
    }

    @Test
    void everybodyFitsWhenGondolasRunOut() {
        for (int n : new int[]{19, 20, 21, 30, 39, 40, 55}) for (double gap : new double[]{.3, 1.4, 3}) {
            List<Spot<String>> line = new ArrayList<>();
            for (int i = 0; i < n; i++) line.add(new Spot<>("p" + i, i * gap, 0));
            var groups = WheelCycle.groups(line, 20, 2, 1.5);
            assertTrue(groups.size() <= 20, n + " players in " + groups.size());
            var all = groups.stream().flatMap(List::stream).toList();
            assertEquals(Math.min(n, 40), new HashSet<>(all).size());
            assertEquals(all.size(), new HashSet<>(all).size());
            assertTrue(groups.stream().allMatch(g -> g.size() <= 2));
            for (int i = 0; i < Math.min(n, 40); i++) assertTrue(all.contains("p" + i), "first come, first served");
        }
        List<Spot<String>> crowd = new ArrayList<>();
        for (int i = 0; i < 11; i++) crowd.add(new Spot<>("p" + i, i * 5, 0));
        assertEquals(4, WheelCycle.groups(crowd, 4, 3, 1.5).size(), "three places per gondola");
    }

    @Test
    void anEmergencyStopFreezesEverythingAndGoesOnFromThere() {
        var park = new Park();
        park.enter("ana", 0);
        park.until(Phase.RUN, 60);
        park.play(30);
        park.enter("bob", 0);
        park.tick();
        park.wheel.halt(true);
        park.play(2);
        double position = park.wheel.position(), left = park.wheel.untilBoarding();
        park.play(60);
        assertEquals(position, park.wheel.position(), 1e-9);
        assertEquals(left, park.wheel.untilBoarding(), 1e-9);
        assertEquals(0, park.wheel.speed(), 1e-9);
        assertFalse(park.rode.containsKey("ana"));
        park.wheel.halt(false);
        park.until(Phase.CRUISE, 200);
        assertEquals(40, park.rode.get("ana"), .02);
    }

    @Test
    void theOperatorCanBoardAtOnceButNotDuringARun() {
        var park = new Park();
        assertFalse(park.wheel.startNow(), "nobody waits");
        park.play(6);
        park.enter("ana", 0);
        park.tick();
        assertTrue(park.wheel.startNow());
        park.until(Phase.BRAKE, .2);
        assertFalse(park.wheel.startNow());
        park.until(Phase.RUN, 20);
        park.enter("bob", 0);
        park.tick();
        assertFalse(park.wheel.startNow(), "a run is never interrupted");
    }

    @Test
    void closingEmptiesTheWheelWhereverItIs() {
        for (Phase phase : new Phase[]{Phase.BRAKE, Phase.LOAD, Phase.RUN}) {
            var park = new Park();
            for (int i = 0; i < 4; i++) park.enter("p" + i, i * 3);
            park.until(phase, 60);
            park.play(phase == Phase.LOAD ? 1.5 : .5);
            double position = park.wheel.position();
            park.zone.clear();
            park.wheel.reset();
            assertEquals(position, park.wheel.position(), 1e-9, "no jump");
            assertEquals(Phase.CRUISE, park.wheel.phase());
            assertTrue(park.wheel.riders().isEmpty());
            park.places.clear();
            park.play(10);
            park.enter("new", 0);
            park.tick();
            assertEquals(30, park.wheel.untilBoarding(), .06);
            park.until(Phase.RUN, 60);
            assertTrue(park.seated.containsKey("new"));
        }
    }

    @Test
    void theStationSaysWhatHappens() {
        var park = new Park();
        assertEquals(WheelStation.Light.OPEN, WheelStation.Light.of(park.wheel, true));
        assertEquals(WheelStation.Light.CLOSED, WheelStation.Light.of(park.wheel, false));
        assertEquals("URCA", WheelStation.Sign.of(park.wheel, true, 30).big());
        park.enter("ana", 0);
        park.tick();
        assertEquals(WheelStation.Light.BOARDING, WheelStation.Light.of(park.wheel, true));
        assertEquals(new WheelStation.Sign("30", "1 asteapta"), WheelStation.Sign.of(park.wheel, true, 30));
        park.until(Phase.RUN, 60);
        assertEquals(WheelStation.Light.RUNNING, WheelStation.Light.of(park.wheel, true));
        assertEquals("2:37", WheelStation.Sign.of(park.wheel, true, 30).big());
        park.wheel.halt(true);
        assertEquals(WheelStation.Light.STOPPED, WheelStation.Light.of(park.wheel, true));
        assertEquals("1:05", WheelStation.clock(64.2));
        assertEquals("1:00", WheelStation.clock(59.5));
        assertEquals("0", WheelStation.clock(0));
        assertTrue(WheelStation.Light.BOARDING.lit(100));
        assertFalse(WheelStation.Light.BOARDING.lit(700));
    }
}
