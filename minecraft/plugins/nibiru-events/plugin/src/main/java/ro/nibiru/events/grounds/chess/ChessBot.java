package ro.nibiru.events.grounds.chess;

import java.util.List;
import java.util.Random;

/**
 * The NPC opponent: a two-ply search (its move, the best reply) over material, mobility and a little piece placement,
 * with a few points of noise so games differ. It always takes a mate in one and sees every reply to its move, but it
 * does not see further: a festival guest can beat it with a simple two-move tactic.
 */
public final class ChessBot {
    static final int[] VALUE = {0, 100, 320, 330, 500, 900, 0};
    static final int MATE = 100_000;

    private ChessBot() {
    }

    /** The bot's move for the side to move, or null when it has none. Promotions are always to a queen. */
    public static Move choose(Position p, Random random) {
        int me = p.side();
        Move pick = null;
        int best = Integer.MIN_VALUE;
        for (Move m : p.legalMoves()) {
            if (m.promo() != 0 && m.promo() != Position.QUEEN) continue;
            Position next = p.play(m);
            List<Move> replies = next.legalMoves();
            int score;
            if (replies.isEmpty()) {
                if (next.inCheck()) return m;                 // mate in one
                score = -evaluate(next, me) / 2;              // stalemate: welcome only when losing
            } else {
                score = Integer.MAX_VALUE;
                for (Move r : replies) {
                    if (r.promo() != 0 && r.promo() != Position.QUEEN) continue;
                    int value = leaf(next.play(r), me);
                    if (value < score) score = value;
                    if (score <= best) break;                 // alpha-beta: this move is already worse
                }
            }
            score += random.nextInt(-12, 13);
            if (pick == null || score > best) {
                best = score;
                pick = m;
            }
        }
        return pick;
    }

    private static int leaf(Position p, int me) {
        if (p.side() == me && p.legalMoves().isEmpty()) return p.inCheck() ? -MATE : 0;
        return evaluate(p, me);
    }

    /** Static score for {@code me} in centipawns. */
    static int evaluate(Position p, int me) {
        int material = 0, place = 0;
        int whiteKing = -1, blackKing = -1;
        for (int sq = 0; sq < 64; sq++) {
            int piece = p.at(sq);
            if (piece == 0) continue;
            int color = Integer.signum(piece), type = Math.abs(piece);
            material += color * VALUE[type];
            int file = sq % 8, rank = sq / 8;
            double centre = Math.abs(file - 3.5) + Math.abs(rank - 3.5);
            switch (type) {
                case Position.PAWN -> place += color * ((color > 0 ? rank - 1 : 6 - rank) * 6 + (file >= 2 && file <= 5 ? 4 : 0));
                case Position.KNIGHT, Position.BISHOP -> place += color * (int) ((7 - centre) * 4);
                case Position.KING -> {
                    if (color > 0) whiteKing = sq; else blackKing = sq;
                }
                default -> { }
            }
        }
        int mobility = p.pseudoMoves(Position.WHITE).size() - p.pseudoMoves(Position.BLACK).size();
        int score = material + place + mobility * 3;
        // A side well ahead drives the other king to the edge, so endgames get finished instead of shuffled.
        if (Math.abs(material) >= 300 && whiteKing >= 0 && blackKing >= 0) {
            int loser = material > 0 ? blackKing : whiteKing, winner = material > 0 ? whiteKing : blackKing;
            int edge = (int) (Math.abs(loser % 8 - 3.5) + Math.abs(loser / 8 - 3.5));
            int near = Math.abs(loser % 8 - winner % 8) + Math.abs(loser / 8 - winner / 8);
            score += Integer.signum(material) * (edge * 12 - near * 4);
        }
        return score * me;
    }
}
