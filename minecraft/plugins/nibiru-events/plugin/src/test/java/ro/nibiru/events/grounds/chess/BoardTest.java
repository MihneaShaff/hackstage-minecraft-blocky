package ro.nibiru.events.grounds.chess;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class BoardTest {

    @Test
    void squaresMapOntoEysTilesLikeARealBoard() {
        for (int sq = 0; sq < 64; sq++) assertEquals(sq, BoardMap.squareAt(BoardMap.centreX(sq), BoardMap.centreZ(sq)));
        int a1 = Position.square("a1"), h1 = Position.square("h1"), a8 = Position.square("a8");
        assertFalse(BoardMap.lightTile(a1), "a1 is dark");
        assertTrue(BoardMap.lightTile(h1), "h1 is light");
        assertTrue(BoardMap.lightTile(Position.square("d1")), "the white queen starts on her colour");
        assertEquals(15, BoardMap.centreX(a1));          // file a at the east end (white looks +Z)
        assertEquals(1, BoardMap.centreZ(a1));           // rank 1 at the north edge
        assertEquals(15, BoardMap.centreZ(a8));
        assertEquals(-1, BoardMap.squareAt(-0.1, 3));
        assertEquals(-1, BoardMap.squareAt(3, 16));
    }

    @Test
    void aLookRayPicksThePieceOrTheFloor() {
        double[] heights = new double[64];
        int e2 = Position.square("e2"), e4 = Position.square("e4");
        // Standing north of the board (white podium), eye at 1.62, looking down at e4's centre.
        double ex = 8, ey = 1.62, ez = -2.5;
        double tx = BoardMap.centreX(e4), tz = BoardMap.centreZ(e4);
        assertEquals(e4, BoardMap.pick(ex, ey, ez, tx - ex, -ey, tz - ez, heights, 40));
        // With the e2 pawn standing in the way, the same ray picks the pawn, and so does a ray at its body.
        heights[e2] = PieceShapes.height(Position.PAWN);
        assertEquals(e2, BoardMap.pick(ex, ey, ez, tx - ex, -ey, tz - ez, heights, 40));
        double px = BoardMap.centreX(e2), pz = BoardMap.centreZ(e2);
        assertEquals(e2, BoardMap.pick(ex, ey, ez, px - ex, 1.0 - ey, pz - ez, heights, 40));
        // Looking at the sky misses.
        assertEquals(-1, BoardMap.pick(ex, ey, ez, 0, 1, 1, heights, 40));
        // Looking away from the board misses.
        assertEquals(-1, BoardMap.pick(ex, ey, ez, 0, -0.3, -1, heights, 40));
    }

    @Test
    void piecesAreReadableAndNeverFlicker() {
        double last = 0;
        for (int type : new int[]{Position.PAWN, Position.KNIGHT, Position.BISHOP, Position.QUEEN, Position.KING}) {
            double h = PieceShapes.height(type);
            assertTrue(h > last, "taller with rank: " + type);
            last = h;
        }
        assertTrue(PieceShapes.height(Position.ROOK) > PieceShapes.height(Position.PAWN));
        for (int type = Position.PAWN; type <= Position.KING; type++) {
            for (int forward : new int[]{1, -1}) {
                List<PieceShapes.Part> parts = PieceShapes.parts(type, forward);
                assertTrue(parts.size() <= 10, "few displays per piece");
                for (PieceShapes.Part part : parts) {
                    assertTrue(Math.abs(part.cx()) + part.sx() / 2 <= 0.95 && Math.abs(part.cz()) + part.sz() / 2 <= 0.95,
                            "inside the 2x2 tile");
                }
                for (int i = 0; i < parts.size(); i++) {
                    for (int j = i + 1; j < parts.size(); j++) {
                        assertFalse(coplanar(parts.get(i), parts.get(j)), "type " + type + " parts " + i + "/" + j);
                    }
                }
            }
        }
    }

    /** Two axis-aligned boxes with a face on the same plane and an overlapping area (z-fighting). */
    private static boolean coplanar(PieceShapes.Part a, PieceShapes.Part b) {
        if (a.yaw() != 0 || b.yaw() != 0) return false;   // turned boxes never line up with the straight ones
        double[][] ra = range(a), rb = range(b);
        for (int axis = 0; axis < 3; axis++) {
            for (double pa : ra[axis]) {
                for (double pb : rb[axis]) {
                    if (Math.abs(pa - pb) > 1e-6) continue;
                    boolean overlap = true;
                    for (int other = 0; other < 3; other++) {
                        if (other == axis) continue;
                        double lo = Math.max(ra[other][0], rb[other][0]), hi = Math.min(ra[other][1], rb[other][1]);
                        overlap &= hi - lo > 1e-6;
                    }
                    if (overlap) return true;
                }
            }
        }
        return false;
    }

    private static double[][] range(PieceShapes.Part p) {
        return new double[][]{{p.cx() - p.sx() / 2, p.cx() + p.sx() / 2}, {p.y(), p.y() + p.sy()}, {p.cz() - p.sz() / 2, p.cz() + p.sz() / 2}};
    }
}
