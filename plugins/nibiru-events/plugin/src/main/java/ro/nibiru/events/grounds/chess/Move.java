package ro.nibiru.events.grounds.chess;

/** A move from one square to another; {@code promo} is the piece type a pawn becomes, or 0. */
public record Move(int from, int to, int promo) {

    /** Coordinate notation, for example {@code e2e4} or {@code e7e8q}. */
    public String uci() {
        return Position.name(from) + Position.name(to) + (promo == 0 ? "" : String.valueOf(".pnbrqk".charAt(promo)));
    }

    public static Move parse(String uci) {
        int promo = uci.length() > 4 ? ".pnbrqk".indexOf(uci.charAt(4)) : 0;
        return new Move(Position.square(uci.substring(0, 2)), Position.square(uci.substring(2, 4)), promo);
    }

    @Override
    public String toString() {
        return uci();
    }
}
