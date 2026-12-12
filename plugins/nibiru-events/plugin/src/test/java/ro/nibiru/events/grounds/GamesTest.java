package ro.nibiru.events.grounds;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class GamesTest {
    @Test
    void mazeTimesReadLikeAStopwatch() {
        assertEquals("0:00.0", Maze.clock(0));
        assertEquals("0:07.4", Maze.clock(7_480));
        assertEquals("1:02.3", Maze.clock(62_345));
        assertEquals("12:00.0", Maze.clock(720_000));
    }

    @Test
    void rewardsStayInsideTheUsualRanges() {
        assertTrue(Chess.WIN_HUMAN > Chess.WIN_NPC && Chess.WIN_NPC > Chess.DRAW && Chess.DRAW > Chess.LOSS);
        assertTrue(Chess.LOBBY_MS <= 10_000, "the NPC steps in within about ten seconds");
        assertEquals(3, Chess.PAID_PER_DAY);
        assertEquals(3, Maze.PAID_PER_DAY);
    }
}
