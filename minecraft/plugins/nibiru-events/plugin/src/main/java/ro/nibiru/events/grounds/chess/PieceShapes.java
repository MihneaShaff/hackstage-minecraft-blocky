package ro.nibiru.events.grounds.chess;

import java.util.ArrayList;
import java.util.List;

/**
 * The big pieces as stacks of block displays: two colours per side (body, plus a gold accent on the royal crowns),
 * 1.3 blocks wide and 1.8 to 3.3 blocks tall, so the six kinds read by silhouette from the edge of the board.
 * Sizes are in blocks around the tile centre, {@code y} from the floor. No two boxes of a piece share a face plane
 * with overlapping area (a unit test checks it), so nothing flickers.
 */
public final class PieceShapes {
    /** One box: centre x/z, bottom y, size, yaw in degrees around its own centre, gold accent or body colour. */
    public record Part(double cx, double y, double cz, double sx, double sy, double sz, double yaw, boolean accent) { }

    private PieceShapes() {
    }

    private static Part box(double cx, double y, double cz, double sx, double sy, double sz) {
        return new Part(cx, y, cz, sx, sy, sz, 0, false);
    }

    private static Part gold(double cx, double y, double cz, double sx, double sy, double sz) {
        return new Part(cx, y, cz, sx, sy, sz, 0, true);
    }

    /** {@code forward} is +1 when the piece faces +Z (white), -1 for black: only the knight's head cares. */
    public static List<Part> parts(int type, int forward) {
        List<Part> p = new ArrayList<>();
        p.add(box(0, 0, 0, 1.30, 0.22, 1.30));                                   // foot
        switch (type) {
            case Position.PAWN -> {
                p.add(box(0, 0.18, 0, 0.62, 0.92, 0.62));
                p.add(box(0, 1.06, 0, 0.86, 0.12, 0.86));
                p.add(box(0, 1.14, 0, 0.66, 0.62, 0.66));
            }
            case Position.ROOK -> {
                p.add(box(0, 0.18, 0, 0.90, 1.60, 0.90));
                p.add(box(0, 1.74, 0, 1.16, 0.28, 1.16));
                for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) p.add(box(sx * 0.41, 1.98, sz * 0.41, 0.30, 0.32, 0.30));
            }
            case Position.KNIGHT -> {
                p.add(box(0, 0.20, 0, 1.04, 0.20, 1.04));
                p.add(box(0, 0.38, -0.12 * forward, 0.70, 1.00, 0.76));
                p.add(box(0, 1.30, 0.14 * forward, 0.62, 0.56, 1.20));
                for (int side : new int[]{-1, 1}) p.add(box(side * 0.18, 1.82, -0.24 * forward, 0.14, 0.30, 0.14));
                p.add(box(0, 0.90, -0.50 * forward, 0.18, 0.80, 0.30));
            }
            case Position.BISHOP -> {
                p.add(box(0, 0.20, 0, 1.04, 0.20, 1.04));
                p.add(box(0, 0.38, 0, 0.74, 0.86, 0.74));
                p.add(box(0, 1.20, 0, 0.52, 0.50, 0.52));
                p.add(box(0, 1.66, 0, 0.80, 0.10, 0.80));
                p.add(new Part(0, 1.72, 0, 0.58, 0.72, 0.58, 45, false));         // the mitre, turned into a diamond
                p.add(box(0, 2.40, 0, 0.20, 0.20, 0.20));
            }
            case Position.QUEEN -> {
                p.add(box(0, 0.20, 0, 1.04, 0.20, 1.04));
                p.add(box(0, 0.38, 0, 0.84, 1.24, 0.84));
                p.add(box(0, 1.58, 0, 0.60, 0.50, 0.60));
                p.add(box(0, 2.04, 0, 1.00, 0.20, 1.00));
                for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) p.add(gold(sx * 0.36, 2.20, sz * 0.36, 0.20, 0.34, 0.20));
                p.add(new Part(0, 2.22, 0, 0.40, 0.40, 0.40, 45, true));
            }
            case Position.KING -> {
                p.add(box(0, 0.20, 0, 1.04, 0.20, 1.04));
                p.add(box(0, 0.38, 0, 0.88, 1.42, 0.88));
                p.add(box(0, 1.76, 0, 0.64, 0.50, 0.64));
                p.add(box(0, 2.22, 0, 1.04, 0.24, 1.04));
                p.add(gold(0, 2.42, 0, 0.22, 0.86, 0.22));
                p.add(gold(0, 2.86, 0, 0.66, 0.22, 0.20));
            }
            default -> throw new IllegalArgumentException("piece " + type);
        }
        return p;
    }

    /** Top of the piece, for click picking. */
    public static double height(int type) {
        double top = 0;
        for (Part part : parts(type, 1)) top = Math.max(top, part.y() + part.sy());
        return top;
    }
}
