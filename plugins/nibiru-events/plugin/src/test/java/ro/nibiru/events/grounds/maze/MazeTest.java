package ro.nibiru.events.grounds.maze;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MazeTest {
    private static final Path FUN = Path.of("../../nibiru-core/plugin/src/main/java/ro/nibiru/core/gen/zones/Fun.java");

    @Test
    void eysGeneratorStillUsesTheConstantsWeCopied() throws Exception {
        String source = Files.readString(FUN);
        String maze = source.substring(source.indexOf("static void maze("), source.indexOf("static void sports("));
        for (String pin : List.of("int cells = 9, size = cells * 2 + 1;", "new Random(2027);", "open[1][1] = true;",
                "int[][] dirs = {{2, 0}, {-2, 0}, {0, 2}, {0, -2}};",
                "if (nx > 0 && nz > 0 && nx < size - 1 && nz < size - 1 && !open[nx][nz]) nb.add(new int[]{nx, nz, d[0] / 2, d[1] / 2});",
                "int[] n = nb.get(rnd.nextInt(nb.size()));", "open[0][1] = true;", "open[size - 1][size - 2] = true;",
                "int x = x0 + i * 2, z = z0 + j * 2;", "int mid = x0 + size, midz = z0 + size;")) {
            assertTrue(maze.contains(pin), "Fun.maze changed, update MazeLayout: " + pin);
        }
        assertTrue(source.contains("maze(s, 60, 100);"), "the maze moved: update the maze anchor");
        assertTrue(source.contains("chess(s, 94, 72);"), "the chess board moved: update the chess anchor");
        assertEquals(MazeLayout.GOAL * 2 + 1, MazeLayout.SIZE, "ey's froglight (x0 + size) sits in the goal cell");
    }

    @Test
    void theLayoutIsDeterministicAndAPerfectMaze() {
        MazeLayout a = MazeLayout.generate(), b = MazeLayout.generate();
        int open = 0;
        for (int i = 0; i < MazeLayout.SIZE; i++) {
            for (int j = 0; j < MazeLayout.SIZE; j++) {
                assertEquals(a.open(i, j), b.open(i, j));
                if (a.open(i, j)) open++;
                if (i % 2 == 1 && j % 2 == 1) assertTrue(a.open(i, j), "every cell is carved");
                if (i % 2 == 0 && j % 2 == 0) assertFalse(a.open(i, j), "hedge posts stay");
            }
        }
        // 81 cells joined by 80 passages (a spanning tree), plus the entrance and the exit.
        assertEquals(81 + 80 + 2, open);
        int[][] d = a.distances();
        for (int i = 0; i < MazeLayout.SIZE; i++) {
            for (int j = 0; j < MazeLayout.SIZE; j++) assertEquals(a.open(i, j), d[i][j] >= 0, "reachable " + i + "," + j);
        }
        assertTrue(a.open(0, 1) && a.open(MazeLayout.SIZE - 1, MazeLayout.SIZE - 2));
        assertTrue(d[MazeLayout.GOAL][MazeLayout.GOAL] > 10, "the goal is a real walk in");
        assertNotEquals(signature(a), signature(MazeLayout.generate(2026)), "the seed matters");
    }

    @Test
    void crystalsGoInRealDeadEnds() {
        MazeLayout maze = MazeLayout.generate();
        List<int[]> ends = maze.deadEnds();
        assertTrue(ends.size() >= 6, "enough dead ends: " + ends.size());
        for (int[] c : ends) {
            assertEquals(1, c[0] % 2);
            assertEquals(1, c[1] % 2);
            assertEquals(1, maze.neighbours(c[0], c[1]));
            assertFalse(c[0] == MazeLayout.GOAL && c[1] == MazeLayout.GOAL);
        }
        for (int seed = 0; seed < 50; seed++) {
            List<int[]> picked = maze.pick(3, new Random(seed));
            assertEquals(3, picked.size());
            Set<String> distinct = new HashSet<>();
            for (int[] c : picked) {
                distinct.add(c[0] + "," + c[1]);
                assertEquals(1, maze.neighbours(c[0], c[1]));
            }
            assertEquals(3, distinct.size());
        }
    }

    @Test
    void blocksMapToGridSquares() {
        assertEquals(0, MazeLayout.grid(0));
        assertEquals(0, MazeLayout.grid(1));
        assertEquals(1, MazeLayout.grid(2));
        assertEquals(18, MazeLayout.grid(37));
        assertEquals(-1, MazeLayout.grid(38));
        assertEquals(-1, MazeLayout.grid(-1));
    }

    private static String signature(MazeLayout m) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < MazeLayout.SIZE; i++) for (int j = 0; j < MazeLayout.SIZE; j++) s.append(m.open(i, j) ? '.' : '#');
        return s.toString();
    }
}
