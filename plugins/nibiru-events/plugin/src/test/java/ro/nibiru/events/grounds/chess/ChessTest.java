package ro.nibiru.events.grounds.chess;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import org.junit.jupiter.api.Test;

class ChessTest {
    private static final String KIWIPETE = "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1";
    private static final String POS3 = "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1";
    private static final String POS4 = "r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1";
    private static final String POS5 = "rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8";

    // ------------------------------------------------------------------ perft (published reference counts)

    @Test
    void perftFromTheStart() {
        Position p = Position.start();
        assertEquals(20, p.perft(1));
        assertEquals(400, p.perft(2));
        assertEquals(8_902, p.perft(3));
        assertEquals(197_281, p.perft(4));
    }

    @Test
    void perftKiwipeteCastlingPinsAndEnPassant() {
        Position p = Position.fen(KIWIPETE);
        assertEquals(48, p.perft(1));
        assertEquals(2_039, p.perft(2));
        assertEquals(97_862, p.perft(3));
    }

    @Test
    void perftRookEndgameWithDiscoveredChecks() {
        Position p = Position.fen(POS3);
        assertEquals(14, p.perft(1));
        assertEquals(191, p.perft(2));
        assertEquals(2_812, p.perft(3));
        assertEquals(43_238, p.perft(4));
    }

    @Test
    void perftPromotionsAndCheckEvasions() {
        Position p = Position.fen(POS4);
        assertEquals(6, p.perft(1));
        assertEquals(264, p.perft(2));
        assertEquals(9_467, p.perft(3));
        Position q = Position.fen(POS5);
        assertEquals(44, q.perft(1));
        assertEquals(1_486, q.perft(2));
        assertEquals(62_379, q.perft(3));
    }

    // ------------------------------------------------------------------ rules

    @Test
    void fenRoundTrips() {
        for (String fen : List.of(Position.START, KIWIPETE, POS3, POS4, POS5)) assertEquals(fen, Position.fen(fen).fen());
    }

    private static ChessGame play(String... moves) {
        ChessGame game = new ChessGame();
        for (String m : moves) assertTrue(game.play(Move.parse(m)), m + " in " + game.position());
        return game;
    }

    @Test
    void foolsMateIsCheckmateForBlack() {
        ChessGame game = play("f2f3", "e7e5", "g2g4", "d8h4");
        assertEquals(ChessGame.End.CHECKMATE, game.end());
        assertEquals(Position.BLACK, game.winner());
        assertFalse(game.play(Move.parse("a2a3")), "no moves after the end");
    }

    @Test
    void stalemateIsADraw() {
        ChessGame game = new ChessGame(Position.fen("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1"));
        assertEquals(ChessGame.End.STALEMATE, game.end());
        assertEquals(0, game.winner());
    }

    @Test
    void threefoldRepetitionEndsTheGame() {
        ChessGame game = play("g1f3", "g8f6", "f3g1", "f6g8", "g1f3", "g8f6", "f3g1");
        assertFalse(game.over());
        assertTrue(game.play(Move.parse("f6g8")));
        assertEquals(ChessGame.End.REPETITION, game.end());
    }

    @Test
    void fiftyMovesAndBareKingsAreDraws() {
        assertEquals(ChessGame.End.FIFTY_MOVES, new ChessGame(Position.fen("4k3/8/8/8/8/8/8/R3K3 w - - 100 80")).end());
        assertEquals(ChessGame.End.MATERIAL, new ChessGame(Position.fen("4k3/8/8/8/8/8/8/2B1K3 w - - 0 1")).end());
        assertEquals(ChessGame.End.NONE, new ChessGame(Position.fen("4k3/8/8/8/8/8/8/R3K3 w - - 0 1")).end());
    }

    @Test
    void castlingMovesTheRookAndNeedsSafeSquares() {
        Position p = Position.fen("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1");
        assertTrue(p.legalMoves().contains(Move.parse("e1g1")));
        assertTrue(p.legalMoves().contains(Move.parse("e1c1")));
        Position after = p.play(Move.parse("e1g1"));
        assertEquals(Position.ROOK, after.at(Position.square("f1")));
        assertEquals(0, after.at(Position.square("h1")));
        assertTrue(after.key().contains(" kq "), "white lost both rights: " + after.key());
        // A black rook on f8 covers f1: no short castling through check; long castling still fine.
        Position covered = Position.fen("r3kr2/8/8/8/8/8/8/R3K2R w KQq - 0 1");
        assertFalse(covered.legalMoves().contains(Move.parse("e1g1")));
        assertTrue(covered.legalMoves().contains(Move.parse("e1c1")));
        // In check (rook on e8): no castling at all.
        assertFalse(Position.fen("4r1k1/8/8/8/8/8/8/R3K2R w KQ - 0 1").legalMoves().stream()
                .anyMatch(m -> m.from() == 4 && Math.abs(m.to() - m.from()) == 2));
        // A rook that moved loses its right.
        Position moved = p.play(Move.parse("h1h2")).play(Move.parse("a8a7")).play(Move.parse("h2h1")).play(Move.parse("a7a8"));
        assertFalse(moved.legalMoves().contains(Move.parse("e1g1")));
        assertTrue(moved.legalMoves().contains(Move.parse("e1c1")));
    }

    @Test
    void enPassantRemovesThePassedPawn() {
        ChessGame game = play("e2e4", "a7a6", "e4e5", "d7d5");
        Position p = game.position();
        Move ep = Move.parse("e5d6");
        assertTrue(p.legalMoves().contains(ep));
        assertEquals(Position.square("d5"), p.enPassantVictim(ep));
        assertEquals(Position.square("d5"), p.capturedSquare(ep));
        assertTrue(ChessGame.describe(p, ep).contains("en passant"));
        Position after = p.play(ep);
        assertEquals(0, after.at(Position.square("d5")));
        assertEquals(Position.PAWN, after.at(Position.square("d6")));
    }

    @Test
    void theBoardPromotesToAQueen() {
        ChessGame game = new ChessGame(Position.fen("8/P6k/8/8/8/8/8/K7 w - - 0 1"));
        Move m = game.find(Position.square("a7"), Position.square("a8"));
        assertEquals(Position.QUEEN, m.promo());
        assertEquals(1, game.position().movesFrom(Position.square("a7")).size(), "one promotion choice on the board");
        assertTrue(game.play(m));
        assertEquals(Position.QUEEN, game.position().at(Position.square("a8")));
        assertEquals("Pion a7-a8 = Regina", ChessGame.describe(Position.fen("8/P6k/8/8/8/8/8/K7 w - - 0 1"), m));
    }

    @Test
    void pinnedPiecesCannotMove() {
        Position p = Position.fen("4k3/4r3/8/8/8/8/4N3/4K3 w - - 0 1");
        assertTrue(p.movesFrom(Position.square("e2")).isEmpty(), "the knight is pinned to the king");
    }

    @Test
    void playerTextUsesAlfilAndPlainLetters() throws Exception {
        assertEquals("Alfil", ChessGame.NAMES[Position.BISHOP]);
        assertEquals("Alfil c1-f4", ChessGame.describe(play("d2d4", "d7d5").position(), Move.parse("c1f4")));
        for (Path dir : List.of(Path.of("src/main/java/ro/nibiru/events/grounds/chess"), Path.of("src/main/java/ro/nibiru/events/grounds/maze"))) {
            try (var files = Files.walk(dir)) {
                for (Path f : files.filter(Files::isRegularFile).toList()) {
                    assertFalse(Files.readString(f).toLowerCase(Locale.ROOT).contains("nebun"), f.toString());
                }
            }
        }
        for (String f : List.of("Chess.java", "Maze.java")) {
            assertFalse(Files.readString(Path.of("src/main/java/ro/nibiru/events/grounds", f)).toLowerCase(Locale.ROOT).contains("nebun"), f);
        }
    }

    // ------------------------------------------------------------------ NPC

    @Test
    void theBotOnlyPlaysLegalMovesAndGamesFinish() {
        Random random = new Random(7);
        for (int g = 0; g < 6; g++) {
            ChessGame game = new ChessGame();
            int plies = 0;
            while (!game.over() && plies < 240) {
                Position p = game.position();
                List<Move> legal = p.legalMoves();
                Move m = plies % 2 == g % 2 ? ChessBot.choose(p, random) : legal.get(random.nextInt(legal.size()));
                assertNotNull(m);
                assertTrue(legal.contains(m), "bot move " + m + " illegal in " + p);
                assertTrue(game.play(m));
                plies++;
            }
        }
    }

    @Test
    void theBotTakesMateInOneAndFreeMaterial() {
        Position mate = Position.fen("6k1/5ppp/8/8/8/8/8/R5K1 w - - 0 1");
        for (int seed = 0; seed < 5; seed++) assertEquals(Move.parse("a1a8"), ChessBot.choose(mate, new Random(seed)));
        Position hanging = Position.fen("4k3/8/8/3q4/8/8/3R4/4K3 w - - 0 1");
        for (int seed = 0; seed < 5; seed++) assertEquals(Move.parse("d2d5"), ChessBot.choose(hanging, new Random(seed)));
        assertNull(ChessBot.choose(Position.fen("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1"), new Random()));
    }

    @Test
    void theBotPromotesToAQueen() {
        Position p = Position.fen("7k/P7/8/8/8/8/8/K7 w - - 0 1");
        assertEquals(Move.parse("a7a8q"), ChessBot.choose(p, new Random(2)));
    }

    @Test
    void theBotIsFastEnoughForTheMainThreadFallback() {
        Position p = Position.fen(KIWIPETE);
        long t = System.nanoTime();
        ChessBot.choose(p, new Random(3));
        assertTrue(System.nanoTime() - t < 2_000_000_000L);
    }
}
