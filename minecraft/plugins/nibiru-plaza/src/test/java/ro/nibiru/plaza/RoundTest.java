package ro.nibiru.plaza;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RoundTest {

    /** Ten seconds; a click is a point. */
    static final class Clicks extends Game {
        int started;

        @Override
        public int length() {
            return 10;
        }

        @Override
        protected void start() {
            started++;
            court.panel(0, 0, 1, 1, "stone");
        }

        @Override
        protected void tick() {
        }

        @Override
        protected void click(Runner who) {
            gain(who, 1, "");
        }

        @Override
        public double progress() {
            return 0;
        }

        @Override
        public int par(int team) {
            return 5;
        }

        @Override
        protected String hint(Runner who) {
            return "click";
        }
    }

    static final class Log implements Round.Out {
        final List<String> lines = new ArrayList<>();
        List<Runner> ranking = List.of();

        public void lobby(int seconds, Collection<UUID> in) {
            lines.add("lobby " + seconds + " " + in.size());
        }

        public void full(UUID who) {
            lines.add("full");
        }

        public void started(Game game, List<Runner> runners) {
            lines.add("start " + runners.size());
        }

        public void bar(Runner who, int score, double left, String hint) {
        }

        public void left(Runner who) {
            lines.add("left " + who.name);
        }

        public void ended(Game game, List<Runner> ranking, double seconds) {
            this.ranking = ranking;
            lines.add("end");
        }

        public void idle() {
            lines.add("idle");
        }
    }

    /** Most tests let the court start a round, which is quicker to drive; the host rule has its own tests. */
    final Round.Rules rules = new Round.Rules(8, 7, 8, 0.8, 4, true);
    final FakeCourt court = new FakeCourt();
    final Log log = new Log();
    final Clicks clicks = new Clicks();
    final Round round = new Round(rules, () -> clicks, court, log, new Random(1));
    final Instant zero = Instant.parse("2026-12-13T12:00:00Z");

    static UUID id(int i) {
        return UUID.nameUUIDFromBytes(("p" + i).getBytes());
    }

    static Runner.Seen on(int i, double u, double v) {
        return new Runner.Seen(id(i), "P" + i, u, 0, v, 0, 0, false);
    }

    Instant at(double seconds) {
        return zero.plusMillis(Math.round(seconds * 1000));
    }

    /** Ticks every 50 ms from {@code from} to {@code to} with the same people. */
    void run(double from, double to, List<Runner.Seen> near) {
        for (double t = from; t <= to + 1e-9; t += 0.05) round.tick(at(t), near);
    }

    @Test
    void walkingThroughStartsNothingStandingDoes() {
        run(0, 0.5, List.of(on(0, 0, 0)));
        run(0.55, 1, List.of());
        assertEquals(Round.Phase.IDLE, round.phase());
        run(2, 2.9, List.of(on(0, 0, 0)));
        assertEquals(Round.Phase.LOBBY, round.phase());
        assertEquals("lobby 8 1", log.lines.getFirst());
    }

    @Test
    void lobbyCountsDownThenEverybodyOnTheCourtPlays() {
        List<Runner.Seen> two = List.of(on(0, 0, 0), on(1, 2, 2), on(2, 9, 9)); // the third only watches
        run(0, 1, two);
        run(1.05, 9.2, two);
        assertEquals(Round.Phase.PLAY, round.phase());
        assertEquals(2, round.runners().size());
        assertTrue(log.lines.contains("start 2"));
        assertTrue(log.lines.containsAll(List.of("lobby 3 2", "lobby 2 2", "lobby 1 2")));
        assertEquals(1, clicks.started);
    }

    @Test
    void nineOnTheCourtEightPlay() {
        List<Runner.Seen> nine = new ArrayList<>();
        for (int i = 0; i < 9; i++) nine.add(on(i, -4 + i, 0));
        run(0, 9.5, nine);
        assertEquals(8, round.runners().size());
        assertTrue(log.lines.contains("full"));
    }

    @Test
    void lobbyEmptiesWhenEverybodyLeaves() {
        run(0, 2, List.of(on(0, 0, 0)));
        run(2.05, 2.2, List.of());
        assertEquals(Round.Phase.IDLE, round.phase());
        assertTrue(log.lines.contains("idle"));
    }

    @Test
    void clicksScoreOnceEvenIfTheyArriveTwice() {
        run(0, 9.5, List.of(on(0, 0, 0)));
        round.click(id(0), at(9.6));
        round.click(id(0), at(9.61));
        round.click(id(0), at(10.2));
        assertEquals(2, round.runners().getFirst().score);
        round.click(id(5), at(10.5)); // not playing
    }

    @Test
    void awayForLongerThanAllowedIsOut() {
        List<Runner.Seen> two = List.of(on(0, 0, 0), on(1, 1, 1));
        run(0, 9.5, two);
        run(9.55, 12, List.of(on(0, 0, 0), on(1, 7, 7))); // 2.5 s off the court
        assertEquals(2, round.runners().size());
        run(12.05, 14.5, List.of(on(0, 0, 0), on(1, 7, 7)));
        assertEquals(1, round.runners().size());
        assertTrue(log.lines.contains("left P1"));
        run(14.55, 19.5, List.of());
        assertEquals(Round.Phase.IDLE, round.phase(), "nobody left: the round stops");
        assertTrue(court.live().isEmpty());
    }

    @Test
    void theRoundEndsByTheClockNotByTicks() {
        run(0, 9.5, List.of(on(0, 0, 0)));
        round.click(id(0), at(9.6));
        round.tick(at(25), List.of(on(0, 0, 0))); // the server froze for 15 seconds
        assertEquals(Round.Phase.RESULT, round.phase());
        assertEquals(1, log.ranking.getFirst().score);
        assertTrue(court.live().isEmpty(), "the court is clean during the results");
    }

    @Test
    void afterTheResultsTheNextRoundStartsForWhoStayedAndPlayed() {
        List<Runner.Seen> one = List.of(on(0, 0, 0));
        run(0, 9.5, one);
        round.click(id(0), at(9.6));
        run(9.55, 19.6, one);
        run(19.65, 26.8, one);
        assertEquals(Round.Phase.LOBBY, round.phase());
    }

    @Test
    void somebodyWhoDidNothingMustStepOffFirst() {
        List<Runner.Seen> one = List.of(on(0, 0, 0));
        run(0, 19.6, one);
        run(19.65, 30, one);
        assertEquals(Round.Phase.IDLE, round.phase());
        run(30.05, 30.5, List.of());
        run(30.55, 31.5, one);
        assertEquals(Round.Phase.LOBBY, round.phase());
    }

    @Test
    void theHostLetsPeopleJoinButNotDuringARound() {
        assertTrue(round.join(id(0), at(0)));
        assertEquals(Round.Phase.LOBBY, round.phase());
        run(0, 9, List.of(on(0, 3, -6))); // clicked from the counter, never stepped on
        assertEquals(Round.Phase.PLAY, round.phase());
        assertFalse(round.join(id(1), at(9.1)));
    }

    @Test
    void withTheHostRuleOnlyTheHostOpensARound() {
        Round host = new Round(new Round.Rules(8, 7, 8, 0.8, 4, false), () -> clicks, court, log, new Random(1));
        List<Runner.Seen> two = List.of(on(0, 0, 0), on(1, 2, 2));
        for (double t = 0; t <= 5; t += 0.05) host.tick(at(t), two);
        assertEquals(Round.Phase.IDLE, host.phase(), "standing on the court opens nothing");
        assertTrue(host.join(id(0), at(5)));
        for (double t = 5; t <= 13.5; t += 0.05) host.tick(at(t), two);
        assertEquals(Round.Phase.PLAY, host.phase());
        assertEquals(2, host.runners().size(), "who stepped on during the countdown plays too");
        host.click(id(1), at(14));
        for (double t = 13.55; t <= 31; t += 0.05) host.tick(at(t), two);
        assertEquals(Round.Phase.IDLE, host.phase(), "the next round starts at the host again");
    }

    @Test
    void stopCleansUpAndDoesNotRestartAtOnce() {
        List<Runner.Seen> one = List.of(on(0, 0, 0));
        run(0, 9.5, one);
        round.stop();
        assertTrue(court.live().isEmpty());
        run(9.55, 12, one);
        assertEquals(Round.Phase.IDLE, round.phase());
    }

    @Test
    void quittingInTheMiddleDropsTheRunner() {
        run(0, 9.5, List.of(on(0, 0, 0), on(1, 1, 1)));
        round.quit(id(1));
        assertEquals(1, round.runners().size());
    }

    @Test
    void runnerSpeedComesFromTheirSteps() {
        Runner r = new Runner(id(0), "P0");
        for (int i = 0; i <= 10; i++) r.see(new Runner.Seen(r.id, r.name, i * 0.25, 0, 0, 0, 0, false), i * 0.05);
        assertEquals(5, r.speed, 0.01);
        assertEquals(2.5, r.travelled, 1e-9);
        assertEquals(-170, Runner.wrap(190), 1e-9);
    }

    @Test
    void payGivesAtLeastOneAndTheBonusOnlyAtTheBigEnding() {
        Pay pay = new Pay(8, 2, 2);
        assertEquals(0, pay.worth(0, 15, 1));
        assertEquals(1, pay.worth(1, 15, 0));
        assertEquals(4, pay.worth(7, 14, 0.5));
        assertEquals(10, pay.worth(40, 14, 1));
        assertEquals(10, pay.most());
    }

    @Test
    void framesTurnBothRowsTheSameWay() {
        Frame north = new Frame(126.5, 80, 312.5, 180), south = new Frame(126.5, 80, 360.5, 0);
        // Facing the screen, right is east in the north row and west in the south row; the screen is ahead.
        assertEquals(127.5, north.worldX(1, 0), 1e-9);
        assertEquals(311.5, north.worldZ(0, 1), 1e-9);
        assertEquals(125.5, south.worldX(1, 0), 1e-9);
        assertEquals(361.5, south.worldZ(0, 1), 1e-9);
        assertEquals(2, north.u(north.worldX(2, 3), north.worldZ(2, 3)), 1e-9);
        assertEquals(3, south.v(south.worldX(2, 3), south.worldZ(2, 3)), 1e-9);
        assertEquals(90, north.turn(-90), 1e-9);
    }

    @Test
    void notesStayInTheScale() {
        assertEquals(0.5f, Scale.pitch(0), 1e-6);
        assertEquals(1f, Scale.pitch(5), 1e-6);
        assertEquals(2f, Scale.pitch(10), 1e-6);
        assertTrue(Scale.pitch(14) <= 2f);
    }
}
