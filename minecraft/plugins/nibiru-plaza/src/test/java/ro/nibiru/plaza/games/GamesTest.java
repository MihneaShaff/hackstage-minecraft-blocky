package ro.nibiru.plaza.games;

import org.junit.jupiter.api.Test;
import ro.nibiru.plaza.FakeCourt;
import ro.nibiru.plaza.Play;
import ro.nibiru.plaza.Runner;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The rules of the ten games, played by tests on a court that only remembers. */
class GamesTest {

    // ---- Bulbuc ------------------------------------------------------------------------------------------------------

    /** The bubble that pops next, from what is on the court: the glass block over the meeting point. */
    private static FakeCourt.Thing bubble(Play p) {
        return p.court.live("light_blue_stained_glass").getFirst();
    }

    @Test
    void bubblesPopOnlyForAJumpAtTheRightMoment() {
        Play p = new Play(new Bubbles(), 2, 1);
        p.at(0, 0, 0).at(1, 0, 0).until(1.7);
        FakeCourt.Thing b = bubble(p);
        p.at(0, b.u, b.v).at(1, b.u + 0.5, b.v).until(3.15);
        p.at(0, b.u, 0.8, b.v); // in the air, right on the beat
        p.at(1, b.u + 0.5, 0, b.v); // standing under it
        p.tick();
        assertEquals(2, p.r(0).score, "perfect");
        assertEquals(0, p.r(1).score);
        assertTrue(p.court.sparks.contains(ro.nibiru.plaza.Court.Spark.BUBBLE));
    }

    @Test
    void aBubbleNobodyPopsIsAMiss() {
        Play p = new Play(new Bubbles(), 1, 2);
        p.at(0, 4, 4).until(4);
        assertEquals(List.of(false), p.game.marks());
        assertTrue(p.court.heard.contains("thud"));
    }

    @Test
    void moreRunnersMoreBubbles() {
        Play p = new Play(new Bubbles(), 6, 3);
        p.until(1.7);
        assertEquals(3, p.court.live("light_blue_stained_glass").size());
    }

    // ---- Transilvampira --------------------------------------------------------------------------------------------

    private static void step(Play p, int runner, int pad) {
        p.at(runner, Vault.padU(pad), Vault.padV(pad)).tick();
        p.at(runner, 0, 0).tick();
    }

    @Test
    void theVaultOpensForTheRightOrderOnly() {
        Vault v = new Vault();
        Play p = new Play(v, 2, 4);
        p.at(0, 0, 0).at(1, 0, 0);
        while (!v.open) p.tick();
        List<Integer> code = List.copyOf(v.wanted());
        for (int pad : code) step(p, 0, pad);
        assertEquals(4, p.r(0).score, "first to open");
        step(p, 1, (code.getFirst() + 1) % 4);
        assertEquals(0, p.r(1).score);
        for (int pad : code) step(p, 1, pad);
        assertEquals(3, p.r(1).score);
        p.tick();
        assertEquals(List.of(true), v.marks());
    }

    @Test
    void aWrongPadStartsFromTheBeginning() {
        Vault v = new Vault();
        Play p = new Play(v, 1, 5);
        p.at(0, 0, 0);
        while (!v.open) p.tick();
        List<Integer> code = List.copyOf(v.wanted());
        step(p, 0, code.get(0));
        int wrong = 0;
        while (wrong == code.get(1) || wrong == code.get(0)) wrong++;
        step(p, 0, wrong);
        assertTrue(p.said.getLast().contains("De la capat"));
        for (int pad : code) step(p, 0, pad);
        assertEquals(4, p.r(0).score);
    }

    @Test
    void theFangsTurnTheThirdCodeAround() {
        Vault v = new Vault();
        Play p = new Play(v, 1, 6);
        p.at(0, 0, 0);
        for (int turn = 0; turn < 2; turn++) {
            while (!v.open) p.tick();
            for (int pad : List.copyOf(v.wanted())) step(p, 0, pad);
            while (v.open) p.tick();
        }
        while (!v.open) p.tick();
        assertTrue(v.backwards);
        assertEquals(v.code.reversed(), v.wanted());
        assertTrue(p.court.live().stream().anyMatch(t -> t.look.contains("COLTII") || t.look.contains("coada")));
    }

    @Test
    void padsAreWhereTheyAreDrawn() {
        for (int i = 0; i < 4; i++) assertEquals(i, Vault.padAt(Vault.padU(i), Vault.padV(i)));
        assertEquals(-1, Vault.padAt(0, 0));
    }

    // ---- eMagie -----------------------------------------------------------------------------------------------------

    @Test
    void aParcelInTheLaneOfItsColourScores() {
        Sorting s = new Sorting();
        Play p = new Play(s, 1, 7);
        p.at(0, 0, 0);
        Sorting.Parcel parcel = s.make(1, false);
        p.at(0, parcel.u, Sorting.BELT).tick();
        assertSame(p.r(0), parcel.by);
        p.at(0, Sorting.laneU(2), Sorting.LANE).tick();
        assertEquals(0, p.r(0).score, "wrong lane");
        assertTrue(p.said.getLast().contains("Nu aici"));
        p.at(0, Sorting.laneU(1), Sorting.LANE).tick();
        assertEquals(2, p.r(0).score);
        assertFalse(s.parcels.contains(parcel));
    }

    @Test
    void glassBreaksWhenYouRun() {
        Sorting s = new Sorting();
        Play p = new Play(s, 1, 8);
        p.at(0, 0, 0);
        Sorting.Parcel glass = s.make(0, true);
        p.at(0, glass.u, Sorting.BELT).tick();
        double u = glass.u;
        for (int i = 0; i < 12; i++) p.at(0, u += 0.3, Sorting.BELT).tick(); // 6 blocks a second
        assertFalse(s.parcels.contains(glass));
        assertTrue(p.court.heard.contains("block.glass.break"));
        assertEquals(0, p.r(0).score);
    }

    @Test
    void glassCarriedAtAWalkIsWorthMore() {
        Sorting s = new Sorting();
        Play p = new Play(s, 1, 9);
        p.at(0, 0, 0);
        Sorting.Parcel glass = s.make(2, true);
        p.at(0, glass.u, Sorting.BELT).tick();
        double u = glass.u, v = Sorting.BELT;
        while (v > Sorting.LANE) {
            // 4 blocks a second, sideways first
            if (Math.abs(Sorting.laneU(2) - u) > 0.2) u += Math.signum(Sorting.laneU(2) - u) * 0.2;
            else v -= 0.2;
            p.at(0, u, v).tick();
        }
        assertEquals(3, p.r(0).score);
    }

    // ---- Ladita -----------------------------------------------------------------------------------------------------

    private static void aim(Runner r, double du, double dy, double dv) {
        r.yaw = Math.toDegrees(Math.atan2(du, dv));
        r.pitch = -Math.toDegrees(Math.atan2(dy, Math.hypot(du, dv)));
    }

    @Test
    void theAskedFruitInTheCrateScores() {
        Market m = new Market();
        Play p = new Play(m, 1, 10);
        p.at(0, 0, 0).tick();
        p.click(0);
        assertTrue(p.said.getLast().contains("Intai ia"));
        Market.Fruit f = m.wanted;
        p.at(0, f.u, f.v).tick();
        p.at(0, Market.crateU(p.now() + 0.33), 0).tick();
        aim(p.r(0), 0, 0, 1);
        p.click(0);
        assertEquals(1, m.flying.size());
        for (int i = 0; i < 20; i++) p.tick();
        assertTrue(m.flying.isEmpty());
        assertEquals(2, p.r(0).score);
    }

    @Test
    void theWrongFruitShakesTheCrate() {
        Market m = new Market();
        Play p = new Play(m, 1, 11);
        p.at(0, 0, 0).tick();
        Market.Fruit other = Market.Fruit.values()[(m.wanted.ordinal() + 1) % 4];
        p.at(0, other.u, other.v).tick();
        p.at(0, Market.crateU(p.now() + 0.33), 0).tick();
        aim(p.r(0), 0, 0, 1);
        p.click(0);
        for (int i = 0; i < 20; i++) p.tick();
        assertEquals(0, p.r(0).score);
        assertTrue(p.said.getLast().contains("Nu asta"));
    }

    @Test
    void aThrowIntoTheFloorMisses() {
        Market m = new Market();
        Play p = new Play(m, 1, 12);
        p.at(0, 0, 0).tick();
        p.at(0, m.wanted.u, m.wanted.v).tick().at(0, 0, 0).tick();
        aim(p.r(0), 0, -1, 0.2);
        p.click(0);
        for (int i = 0; i < 20; i++) p.tick();
        assertTrue(p.said.getLast().contains("Langa lada"));
    }

    // ---- OPA! -------------------------------------------------------------------------------------------------------

    @Test
    void stillInTheFrameIsAGoodPhotoMovingIsNot() {
        Photo ph = new Photo();
        Play p = new Play(ph, 3, 13);
        p.at(0, 0, 0).at(1, 0, 0).at(2, 0, 0);
        while (ph.flash == 0) p.tick();
        p.at(0, ph.u, ph.v).at(1, ph.u + 0.3, ph.v).at(2, ph.u + ph.half + 1.2, Math.clamp(ph.v, -3.5, 3.5));
        while (p.now() < ph.flash + 0.3) p.until(p.now() + 0.05);
        double u = ph.u + 0.3;
        while (p.now() < ph.flash + Photo.HOLD + 0.1) {
            u += 0.05; // one a second, walking slowly
            p.at(1, u, ph.v).at(0, ph.u, ph.v).tick();
        }
        assertEquals(3, p.r(0).score);
        assertEquals(0, p.r(1).score);
        assertEquals(0, p.r(2).score);
        assertEquals(List.of(true), ph.marks());
    }

    @Test
    void posesAreReadFromTheBody() {
        Runner r = new Runner(java.util.UUID.randomUUID(), "x");
        r.sneaking = true;
        assertTrue(Photo.Pose.DOWN.fits(r));
        r.pitch = -60;
        assertTrue(Photo.Pose.UP.fits(r));
        r.yaw = 170;
        assertTrue(Photo.Pose.BACK.fits(r));
        r.yaw = 10;
        assertFalse(Photo.Pose.BACK.fits(r));
    }

    // ---- AloLO ------------------------------------------------------------------------------------------------------

    @Test
    void surfingThePulseCarriesTheSignalToTheEnd() {
        Signal s = new Signal();
        Play p = new Play(s, 1, 14);
        p.at(0, 0, 0);
        while (s.route.isEmpty()) p.tick();
        List<Signal.Tile> route = s.route;
        while (!route.getLast().hit && p.now() < 20) {
            Signal.Tile next = route.stream().filter(t -> !t.hit).findFirst().orElseThrow();
            p.at(0, next.u, next.v).tick();
        }
        assertTrue(route.stream().allMatch(t -> t.hit));
        assertEquals(Signal.TILES + 3, p.r(0).score);
        assertEquals(List.of(true), s.marks());
    }

    @Test
    void anEmptyTileLosesTheSignal() {
        Signal s = new Signal();
        Play p = new Play(s, 1, 15);
        p.at(0, 0, 4.4);
        while (s.marks().isEmpty()) p.until(p.now() + 0.05);
        assertEquals(List.of(false), s.marks());
        assertEquals(0, p.r(0).score);
    }

    // ---- Talpici ----------------------------------------------------------------------------------------------------

    @Test
    void theLaceCrossesLikeOnAShoe() {
        for (int i = 0; i < Laces.EYES - 1; i++) {
            assertNotEquals(Laces.eyeU(i), Laces.eyeU(i + 1), "every step crosses the shoe");
            assertTrue(Math.abs(Laces.eyeV(i) - Laces.eyeV(i + 1)) < 2, "and goes one row at most");
        }
        Set<String> eyes = new HashSet<>();
        for (int i = 0; i < Laces.EYES; i++) eyes.add(Laces.eyeU(i) + "," + Laces.eyeV(i));
        assertEquals(Laces.EYES, eyes.size(), "every eyelet once");
    }

    @Test
    void aWholeLaceScoresEveryEyeletAndTheKnot() {
        Laces l = new Laces();
        Play p = new Play(l, 1, 16);
        p.at(0, 0, 0).tick();
        p.at(0, Laces.eyeU(3), Laces.eyeV(3)).tick();
        assertEquals(0, p.r(0).score, "out of order counts nothing");
        for (int i = 0; i < Laces.EYES; i++) p.at(0, Laces.eyeU(i), Laces.eyeV(i)).tick();
        assertEquals(Laces.EYES + 5, p.r(0).score);
        assertEquals(List.of(true), l.marks());
        assertEquals(1, p.court.live().stream().filter(t -> t.kind.equals("block") && t.y > 2).count(), "a knot over the court");
    }

    @Test
    void eachRunnerSeesOnlyTheirOwnNextEyelet() {
        Laces l = new Laces();
        Play p = new Play(l, 2, 17);
        p.at(0, 0, 0).at(1, 0, 0).tick();
        assertEquals(2, p.court.live().stream().filter(t -> t.only != null).map(t -> t.only).distinct().count());
    }

    // ---- VinAcu -----------------------------------------------------------------------------------------------------

    @Test
    void aFareDeliveredToItsStopScores() {
        Taxi t = new Taxi();
        Play p = new Play(t, 1, 18);
        t.cars.forEach(c -> c.speed = 0);
        t.cars.forEach(c -> c.u = 4.8);
        p.at(0, 0, -1).tick();
        Taxi.Fare f = t.fare(0);
        p.at(0, f.u, Taxi.KERB).tick();
        assertSame(p.r(0), f.by);
        p.at(0, Taxi.stopU(1), Taxi.STOP).tick();
        assertTrue(p.said.getLast().contains("Nu aici"));
        p.at(0, Taxi.stopU(0), Taxi.STOP).tick();
        assertEquals(2, p.r(0).score);
    }

    @Test
    void aCarKnocksTheFareOff() {
        Taxi t = new Taxi();
        Play p = new Play(t, 1, 19);
        Taxi.Car car = t.cars.getFirst();
        car.speed = 0;
        p.at(0, 0, -1).tick();
        Taxi.Fare f = t.fare(1);
        p.at(0, f.u, Taxi.KERB).tick();
        p.at(0, car.u, Taxi.LANES[car.lane]).tick();
        assertFalse(t.fares.contains(f));
        assertTrue(p.court.heard.contains("push P0"));
        p.at(0, car.u, Taxi.LANES[car.lane]).tick();
        assertEquals(1, p.court.heard.stream().filter(s -> s.equals("push P0")).count(), "a moment to get up");
    }

    @Test
    void jumpingOverACarIsAllowed() {
        Taxi t = new Taxi();
        Play p = new Play(t, 1, 20);
        Taxi.Car car = t.cars.getFirst();
        Runner r = p.r(0);
        p.at(0, car.u, 1.0, Taxi.LANES[car.lane]);
        assertFalse(Taxi.hits(car, r));
        p.at(0, car.u, 0, Taxi.LANES[car.lane]);
        assertTrue(Taxi.hits(car, r));
    }

    // ---- Puf --------------------------------------------------------------------------------------------------------

    @Test
    void wetAndInTheShadeIsSafeDryIsFried() {
        Shade s = new Shade();
        Play p = new Play(s, 2, 21);
        p.at(0, 0, 0).at(1, 0, 0);
        while (s.parasols.isEmpty()) p.tick();
        Shade.Parasol a = s.parasols.getFirst();
        p.at(0, 0, Shade.SEA).tick();
        p.at(0, a.u, a.v).tick();
        p.at(1, s.parasols.getLast().u, s.parasols.getLast().v).tick(); // never went into the sea
        assertTrue(s.safe(p.r(0)));
        assertFalse(s.safe(p.r(1)));
        p.until(s.burn + 0.1);
        assertEquals(3, p.r(0).score, "first in the sea and saved");
        assertEquals(0, p.r(1).score);
    }

    @Test
    void aParasolHoldsOneAndTheLastHoldsTwo() {
        assertEquals(1, Shade.parasols(1, false));
        assertEquals(3, Shade.parasols(4, false));
        assertEquals(6, Shade.parasols(8, false));
        assertEquals(1, Shade.parasols(5, true));
        Shade s = new Shade();
        Play p = new Play(s, 3, 22);
        p.at(0, 0, 0).at(1, 0, 0).at(2, 0, 0);
        while (s.parasols.isEmpty()) p.tick();
        Shade.Parasol a = s.parasols.getFirst();
        for (int i = 0; i < 3; i++) p.at(i, 0, Shade.SEA);
        p.tick();
        for (int i = 0; i < 3; i++) p.at(i, a.u, a.v);
        p.tick();
        assertEquals(1, a.under.size());
    }

    // ---- IncaUnu ----------------------------------------------------------------------------------------------------

    @Test
    void everyFilmStripHasExactlyOneRightAnswer() {
        Random random = new Random(23);
        for (int i = 0; i < 2000; i++) {
            Reel.Cut cut = Reel.cut(i % 8, random);
            assertEquals(3, cut.choices().stream().distinct().count());
            assertTrue(cut.choices().contains(cut.answer()));
            int fits = 0;
            for (int choice : cut.choices()) if (periodic(cut.strip(), cut.gap(), choice)) fits++;
            assertTrue(cut.gap() >= 2);
            assertEquals(1, fits, cut.toString());
        }
    }

    /** True when the strip with this picture in the gap repeats with a period of 2 to 4, like every pattern. */
    private static boolean periodic(List<Integer> strip, int gap, int choice) {
        for (int period = 2; period <= 4; period++) {
            boolean ok = true;
            for (int i = period; i < strip.size(); i++) {
                int a = i == gap ? choice : strip.get(i), b = i - period == gap ? choice : strip.get(i - period);
                ok &= a == b;
            }
            if (ok) return true;
        }
        return false;
    }

    @Test
    void standingOnTheMissingPictureScores() {
        Reel reel = new Reel();
        Play p = new Play(reel, 2, 24);
        p.at(0, 0, 0).at(1, 0, 0);
        while (reel.cut == null || p.court.live().stream().noneMatch(t -> t.kind.equals("panel"))) p.tick();
        int right = reel.cut.choices().indexOf(reel.cut.answer()), wrong = (right + 1) % 3;
        double v = Reel.choiceV(0);
        p.at(0, Reel.choiceU(right), v).at(1, Reel.choiceU(wrong), v);
        p.until(p.now() + 3.5);
        assertEquals(3, p.r(0).score, "first and right");
        assertEquals(0, p.r(1).score);
        assertEquals(List.of(true), reel.marks());
    }

    // ---- all of them ------------------------------------------------------------------------------------------------

    @Test
    void everyGameRunsAFullRoundAndCleansUpWhatPeopleCarried() {
        for (var make : List.<java.util.function.Supplier<ro.nibiru.plaza.Game>>of(Bubbles::new, Vault::new, Sorting::new, Market::new,
                Photo::new, Signal::new, Laces::new, Taxi::new, Shade::new, Reel::new)) {
            for (int people : new int[]{1, 4, 8}) {
                ro.nibiru.plaza.Game g = make.get();
                Play p = new Play(g, people, people);
                Random random = new Random(people);
                while (p.now() < g.length()) {
                    for (int i = 0; i < people; i++) {
                        Runner r = p.r(i);
                        p.at(i, Math.clamp(r.u + random.nextGaussian() * 0.3, -4.4, 4.4), Math.clamp(r.v + random.nextGaussian() * 0.3, -4.4, 4.4));
                        if (random.nextInt(40) == 0) p.click(i);
                    }
                    p.tick();
                }
                assertTrue(g.progress() >= 0 && g.progress() <= 1, g.getClass().getSimpleName());
                assertTrue(g.par(people) > 0);
                assertTrue(g.length() >= 40 && g.length() <= 55, "rounds of 40 to 55 seconds");
                for (int i = 0; i < people; i++) assertFalse(hint(g, p.r(i)).isBlank());
                assertTrue(p.court.live().size() < 120, g.getClass().getSimpleName() + " leaves " + p.court.live().size() + " things");
                for (FakeCourt.Thing t : p.court.live())
                    assertTrue(Math.abs(t.u) <= 5 && Math.abs(t.v) <= 5 && t.y <= 5, g.getClass().getSimpleName() + " outside the court: " + t.look);
            }
        }
    }

    private static String hint(ro.nibiru.plaza.Game g, Runner r) {
        try {
            var m = ro.nibiru.plaza.Game.class.getDeclaredMethod("hint", Runner.class);
            m.setAccessible(true);
            return (String) m.invoke(g, r);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}
