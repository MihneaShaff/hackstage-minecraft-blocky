package ro.nibiru.events.grounds.chess;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One game: the current position, the moves so far and how it ended. Draws by stalemate, the fifty-move rule,
 * threefold repetition and insufficient material end the game on their own (no claim needed: nobody types on a
 * giant board). Resignation and the move clock belong to the venue.
 */
public final class ChessGame {
    public enum End { NONE, CHECKMATE, STALEMATE, FIFTY_MOVES, REPETITION, MATERIAL }

    /** Player-facing piece names (Romanian, plain letters; the bishop is the "alfil"). */
    public static final String[] NAMES = {"", "Pion", "Cal", "Alfil", "Turn", "Regina", "Rege"};

    private Position position;
    private final Map<String, Integer> seen = new HashMap<>();
    private final List<Move> moves = new ArrayList<>();
    private End end = End.NONE;

    public ChessGame() {
        this(Position.start());
    }

    public ChessGame(Position start) {
        position = start;
        seen.merge(position.key(), 1, Integer::sum);
        end = judge();
    }

    public Position position() {
        return position;
    }

    public End end() {
        return end;
    }

    public boolean over() {
        return end != End.NONE;
    }

    /** +1 white, -1 black, 0 draw or still playing. */
    public int winner() {
        return end == End.CHECKMATE ? -position.side() : 0;
    }

    public List<Move> moves() {
        return List.copyOf(moves);
    }

    /** The legal move from one square to another (a promotion becomes a queen), or null. */
    public Move find(int from, int to) {
        for (Move m : position.movesFrom(from)) if (m.to() == to) return m;
        return null;
    }

    /** Plays a legal move. Returns false (and changes nothing) for an illegal one or after the end. */
    public boolean play(Move m) {
        if (over() || !position.legalMoves().contains(m)) return false;
        position = position.play(m);
        moves.add(m);
        seen.merge(position.key(), 1, Integer::sum);
        end = judge();
        return true;
    }

    private End judge() {
        if (position.legalMoves().isEmpty()) return position.inCheck() ? End.CHECKMATE : End.STALEMATE;
        if (position.insufficientMaterial()) return End.MATERIAL;
        if (position.halfmove() >= 100) return End.FIFTY_MOVES;
        if (seen.getOrDefault(position.key(), 0) >= 3) return End.REPETITION;
        return End.NONE;
    }

    /** "Cal g1-f3", "Pion e5xd6 en passant", "Rege rocada mica", "Pion e7-e8 = Regina". */
    public static String describe(Position before, Move m) {
        int type = Math.abs(before.at(m.from()));
        if (before.isCastle(m)) return "Rege, rocada " + (m.to() > m.from() ? "mica" : "mare");
        boolean capture = before.capturedSquare(m) >= 0;
        String text = NAMES[type] + " " + Position.name(m.from()) + (capture ? "x" : "-") + Position.name(m.to());
        if (before.enPassantVictim(m) >= 0) text += " en passant";
        if (m.promo() != 0) text += " = " + NAMES[m.promo()];
        return text;
    }

    public static String color(int side) {
        return side == Position.WHITE ? "Alb" : "Negru";
    }

    /** The reason a game ended, for players. */
    public static String reason(End end) {
        return switch (end) {
            case CHECKMATE -> "Sah mat";
            case STALEMATE -> "Pat (remiza)";
            case FIFTY_MOVES -> "Remiza: 50 de mutari fara captura";
            case REPETITION -> "Remiza: aceeasi pozitie de 3 ori";
            case MATERIAL -> "Remiza: material insuficient";
            case NONE -> "";
        };
    }
}
