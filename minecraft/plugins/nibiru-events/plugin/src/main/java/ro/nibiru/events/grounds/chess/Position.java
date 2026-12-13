package ro.nibiru.events.grounds.chess;

import java.util.ArrayList;
import java.util.List;

/**
 * A chess position with the full rules: legal moves including check, castling, en passant and promotion. Squares are
 * {@code rank * 8 + file}, file 0 = a, rank 0 = the white back rank. Pieces are signed: positive white, negative black.
 * Immutable from the outside: {@link #play(Move)} returns a new position (copy-make), which keeps the engine simple.
 * No Bukkit types, so it runs in unit tests (perft) and in the NPC search.
 */
public final class Position {
    public static final int PAWN = 1, KNIGHT = 2, BISHOP = 3, ROOK = 4, QUEEN = 5, KING = 6;
    public static final int WHITE = 1, BLACK = -1;
    public static final String START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
    private static final int WK = 1, WQ = 2, BK = 4, BQ = 8;
    private static final int[][] KNIGHT_STEPS = {{1, 2}, {2, 1}, {2, -1}, {1, -2}, {-1, -2}, {-2, -1}, {-2, 1}, {-1, 2}};
    private static final int[][] KING_STEPS = {{1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}};
    private static final int[][] DIAGONALS = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
    private static final int[][] LINES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final String LETTERS = ".pnbrqk";

    private final int[] board = new int[64];
    private int side = WHITE;
    private int castling;
    private int ep = -1;
    private int halfmove;
    private int fullmove = 1;

    private Position() {
    }

    public static Position start() {
        return fen(START);
    }

    /** Reads a FEN string (all six fields; the two counters may be omitted). */
    public static Position fen(String fen) {
        String[] f = fen.trim().split("\\s+");
        Position p = new Position();
        int rank = 7, file = 0;
        for (char c : f[0].toCharArray()) {
            if (c == '/') {
                rank--;
                file = 0;
            } else if (Character.isDigit(c)) {
                file += c - '0';
            } else {
                int type = LETTERS.indexOf(Character.toLowerCase(c));
                if (type <= 0 || file > 7 || rank < 0) throw new IllegalArgumentException("FEN: " + fen);
                p.board[rank * 8 + file++] = Character.isUpperCase(c) ? type : -type;
            }
        }
        p.side = f.length > 1 && f[1].equals("b") ? BLACK : WHITE;
        if (f.length > 2) {
            for (char c : f[2].toCharArray()) {
                p.castling |= switch (c) { case 'K' -> WK; case 'Q' -> WQ; case 'k' -> BK; case 'q' -> BQ; default -> 0; };
            }
        }
        p.ep = f.length > 3 && !f[3].equals("-") ? square(f[3]) : -1;
        p.halfmove = f.length > 4 ? Integer.parseInt(f[4]) : 0;
        p.fullmove = f.length > 5 ? Integer.parseInt(f[5]) : 1;
        return p;
    }

    public String fen() {
        return key() + " " + halfmove + " " + fullmove;
    }

    /** FEN without the move counters: equal keys mean the same position for the repetition rule. */
    public String key() {
        StringBuilder s = new StringBuilder();
        for (int rank = 7; rank >= 0; rank--) {
            int empty = 0;
            for (int file = 0; file < 8; file++) {
                int piece = board[rank * 8 + file];
                if (piece == 0) {
                    empty++;
                    continue;
                }
                if (empty > 0) s.append(empty);
                empty = 0;
                char c = LETTERS.charAt(Math.abs(piece));
                s.append(piece > 0 ? Character.toUpperCase(c) : c);
            }
            if (empty > 0) s.append(empty);
            if (rank > 0) s.append('/');
        }
        s.append(side == WHITE ? " w " : " b ");
        String rights = (castling & WK) != 0 ? "K" : "";
        rights += (castling & WQ) != 0 ? "Q" : "";
        rights += (castling & BK) != 0 ? "k" : "";
        rights += (castling & BQ) != 0 ? "q" : "";
        s.append(rights.isEmpty() ? "-" : rights).append(' ');
        // Only an en passant square that can really be used changes the position (FIDE repetition rule).
        s.append(ep >= 0 && epCapturable() ? name(ep) : "-");
        return s.toString();
    }

    private boolean epCapturable() {
        for (Move m : legalMoves()) if (m.to() == ep && Math.abs(board[m.from()]) == PAWN) return true;
        return false;
    }

    public static int square(String name) {
        int file = name.charAt(0) - 'a', rank = name.charAt(1) - '1';
        if (file < 0 || file > 7 || rank < 0 || rank > 7) throw new IllegalArgumentException(name);
        return rank * 8 + file;
    }

    public static String name(int square) {
        return "" + (char) ('a' + square % 8) + (char) ('1' + square / 8);
    }

    public int at(int square) {
        return board[square];
    }

    public int side() {
        return side;
    }

    public int halfmove() {
        return halfmove;
    }

    public int fullmove() {
        return fullmove;
    }

    // ------------------------------------------------------------------ attacks

    private static boolean on(int file, int rank) {
        return file >= 0 && file < 8 && rank >= 0 && rank < 8;
    }

    /** True when a piece of {@code by} attacks the square. */
    public boolean attacked(int square, int by) {
        int file = square % 8, rank = square / 8;
        // Pawns attack diagonally forward: a white pawn on rank-1 attacks this square.
        int pr = rank - by;
        for (int df : new int[]{-1, 1}) {
            if (on(file + df, pr) && board[pr * 8 + file + df] == by * PAWN) return true;
        }
        for (int[] s : KNIGHT_STEPS) {
            if (on(file + s[0], rank + s[1]) && board[(rank + s[1]) * 8 + file + s[0]] == by * KNIGHT) return true;
        }
        for (int[] s : KING_STEPS) {
            if (on(file + s[0], rank + s[1]) && board[(rank + s[1]) * 8 + file + s[0]] == by * KING) return true;
        }
        return ray(file, rank, DIAGONALS, by, BISHOP) || ray(file, rank, LINES, by, ROOK);
    }

    private boolean ray(int file, int rank, int[][] dirs, int by, int slider) {
        for (int[] d : dirs) {
            int f = file + d[0], r = rank + d[1];
            while (on(f, r)) {
                int piece = board[r * 8 + f];
                if (piece != 0) {
                    if (piece == by * slider || piece == by * QUEEN) return true;
                    break;
                }
                f += d[0];
                r += d[1];
            }
        }
        return false;
    }

    public int king(int color) {
        for (int i = 0; i < 64; i++) if (board[i] == color * KING) return i;
        return -1;
    }

    public boolean inCheck() {
        int k = king(side);
        return k >= 0 && attacked(k, -side);
    }

    // ------------------------------------------------------------------ move generation

    /** Moves that follow the piece rules but may leave the own king in check. Promotions come in all four kinds. */
    public List<Move> pseudoMoves() {
        return pseudoMoves(side);
    }

    List<Move> pseudoMoves(int color) {
        List<Move> out = new ArrayList<>(48);
        for (int from = 0; from < 64; from++) {
            int piece = board[from];
            if (piece == 0 || Integer.signum(piece) != color) continue;
            int file = from % 8, rank = from / 8;
            switch (Math.abs(piece)) {
                case PAWN -> pawn(out, from, file, rank, color);
                case KNIGHT -> steps(out, from, file, rank, KNIGHT_STEPS, color);
                case BISHOP -> slide(out, from, file, rank, DIAGONALS, color);
                case ROOK -> slide(out, from, file, rank, LINES, color);
                case QUEEN -> {
                    slide(out, from, file, rank, DIAGONALS, color);
                    slide(out, from, file, rank, LINES, color);
                }
                case KING -> {
                    steps(out, from, file, rank, KING_STEPS, color);
                    castles(out, from, color);
                }
                default -> { }
            }
        }
        return out;
    }

    private void pawn(List<Move> out, int from, int file, int rank, int color) {
        int r1 = rank + color;
        if (!on(file, r1)) return;
        boolean promotes = r1 == 7 || r1 == 0;
        if (board[r1 * 8 + file] == 0) {
            add(out, from, r1 * 8 + file, promotes);
            int startRank = color == WHITE ? 1 : 6, r2 = rank + 2 * color;
            if (rank == startRank && board[r2 * 8 + file] == 0) out.add(new Move(from, r2 * 8 + file, 0));
        }
        for (int df : new int[]{-1, 1}) {
            if (!on(file + df, r1)) continue;
            int to = r1 * 8 + file + df, target = board[to];
            if (target != 0 && Integer.signum(target) == -color) add(out, from, to, promotes);
            else if (to == ep && target == 0) out.add(new Move(from, to, 0));
        }
    }

    private static void add(List<Move> out, int from, int to, boolean promotes) {
        if (!promotes) {
            out.add(new Move(from, to, 0));
            return;
        }
        for (int type : new int[]{QUEEN, ROOK, BISHOP, KNIGHT}) out.add(new Move(from, to, type));
    }

    private void steps(List<Move> out, int from, int file, int rank, int[][] steps, int color) {
        for (int[] s : steps) {
            int f = file + s[0], r = rank + s[1];
            if (!on(f, r)) continue;
            int target = board[r * 8 + f];
            if (target == 0 || Integer.signum(target) == -color) out.add(new Move(from, r * 8 + f, 0));
        }
    }

    private void slide(List<Move> out, int from, int file, int rank, int[][] dirs, int color) {
        for (int[] d : dirs) {
            int f = file + d[0], r = rank + d[1];
            while (on(f, r)) {
                int target = board[r * 8 + f];
                if (target != 0) {
                    if (Integer.signum(target) == -color) out.add(new Move(from, r * 8 + f, 0));
                    break;
                }
                out.add(new Move(from, r * 8 + f, 0));
                f += d[0];
                r += d[1];
            }
        }
    }

    private void castles(List<Move> out, int from, int color) {
        int home = color == WHITE ? 4 : 60;
        if (from != home || attacked(home, -color)) return;
        int kingSide = color == WHITE ? WK : BK, queenSide = color == WHITE ? WQ : BQ;
        if ((castling & kingSide) != 0 && board[home + 3] == color * ROOK && board[home + 1] == 0 && board[home + 2] == 0
                && !attacked(home + 1, -color) && !attacked(home + 2, -color)) {
            out.add(new Move(home, home + 2, 0));
        }
        if ((castling & queenSide) != 0 && board[home - 4] == color * ROOK && board[home - 1] == 0 && board[home - 2] == 0
                && board[home - 3] == 0 && !attacked(home - 1, -color) && !attacked(home - 2, -color)) {
            out.add(new Move(home, home - 2, 0));
        }
    }

    /** Every legal move of the side to move. */
    public List<Move> legalMoves() {
        List<Move> out = new ArrayList<>(48);
        for (Move m : pseudoMoves(side)) {
            Position next = play(m);
            int k = next.king(side);
            if (k < 0 || !next.attacked(k, -side)) out.add(m);
        }
        return out;
    }

    /** Legal moves of the piece on {@code from}; a promotion is offered once, as a queen (what the board game uses). */
    public List<Move> movesFrom(int from) {
        List<Move> out = new ArrayList<>();
        for (Move m : legalMoves()) if (m.from() == from && (m.promo() == 0 || m.promo() == QUEEN)) out.add(m);
        return out;
    }

    // ------------------------------------------------------------------ making moves

    /** The position after {@code m} (assumed pseudo-legal). This position is unchanged. */
    public Position play(Move m) {
        Position n = new Position();
        System.arraycopy(board, 0, n.board, 0, 64);
        int piece = board[m.from()], type = Math.abs(piece), color = Integer.signum(piece);
        int captured = board[m.to()];
        n.side = -side;
        n.castling = castling;
        n.ep = -1;
        n.halfmove = type == PAWN || captured != 0 ? 0 : halfmove + 1;
        n.fullmove = side == BLACK ? fullmove + 1 : fullmove;
        n.board[m.from()] = 0;
        n.board[m.to()] = m.promo() != 0 ? color * m.promo() : piece;
        if (type == PAWN) {
            if (m.to() == ep && captured == 0 && m.from() % 8 != m.to() % 8) {
                n.board[m.to() - 8 * color] = 0;            // en passant: the captured pawn sits behind the target
                n.halfmove = 0;
            }
            if (Math.abs(m.to() - m.from()) == 16) n.ep = (m.from() + m.to()) / 2;
        }
        if (type == KING && Math.abs(m.to() - m.from()) == 2) {
            boolean kingSide = m.to() > m.from();
            int rookFrom = kingSide ? m.from() + 3 : m.from() - 4, rookTo = kingSide ? m.from() + 1 : m.from() - 1;
            n.board[rookTo] = n.board[rookFrom];
            n.board[rookFrom] = 0;
        }
        n.castling &= rights(m.from()) & rights(m.to());
        return n;
    }

    /** Castling rights that survive a move touching this square. */
    private static int rights(int square) {
        return switch (square) {
            case 4 -> ~(WK | WQ);
            case 0 -> ~WQ;
            case 7 -> ~WK;
            case 60 -> ~(BK | BQ);
            case 56 -> ~BQ;
            case 63 -> ~BK;
            default -> ~0;
        };
    }

    /** True for castling, so the board can slide the rook too. */
    public boolean isCastle(Move m) {
        return Math.abs(board[m.from()]) == KING && Math.abs(m.to() - m.from()) == 2;
    }

    /** The square of the pawn an en passant capture removes, or -1. */
    public int enPassantVictim(Move m) {
        int piece = board[m.from()];
        if (Math.abs(piece) != PAWN || m.to() != ep || board[m.to()] != 0 || m.from() % 8 == m.to() % 8) return -1;
        return m.to() - 8 * Integer.signum(piece);
    }

    /** Captured square for this move (the target, or the passed pawn), or -1. */
    public int capturedSquare(Move m) {
        int victim = enPassantVictim(m);
        if (victim >= 0) return victim;
        return board[m.to()] != 0 ? m.to() : -1;
    }

    /** Only kings, or kings and one minor piece: nobody can mate. */
    public boolean insufficientMaterial() {
        int minors = 0;
        for (int piece : board) {
            int type = Math.abs(piece);
            if (type == PAWN || type == ROOK || type == QUEEN) return false;
            if (type == KNIGHT || type == BISHOP) minors++;
        }
        return minors <= 1;
    }

    /** Leaf count of the legal move tree, the standard test of a move generator. */
    public long perft(int depth) {
        if (depth == 0) return 1;
        List<Move> moves = legalMoves();
        if (depth == 1) return moves.size();
        long nodes = 0;
        for (Move m : moves) nodes += play(m).perft(depth - 1);
        return nodes;
    }

    @Override
    public String toString() {
        return fen();
    }
}
