package ro.nibiru.plaza;

/**
 * The floor a game is played on, in the game's own measures: {@code u} to the right and {@code v} towards the screen,
 * both -4.5 to 4.5 with 0 in the middle, {@code y} above the floor, up to 5. So a game knows nothing of the world, plays
 * the same in both rows of the plaza and can be tested without a server. Everybody nearby sees and hears all of it,
 * unless it says {@code only}. The round engine clears everything when the round is over.
 */
public interface Court {

    double EDGE = 4.5;

    /** A thing on the court that can move. Never a block of the world. */
    interface Prop {
        /** Glides there in a straight line. 0 ms: jumps. */
        Prop to(double u, double y, double v, int ms);

        /** 1 is the size it was made with. */
        Prop size(double times, int ms);

        /** Another block, item or text, the same kind as it was made with. */
        Prop look(String look);

        void remove();
    }

    enum Spark {BUBBLE, COIN, CONFETTI, STAR, SMOKE, SPLASH, FLASH, FRUIT, HEART, SIGNAL, GLOW}

    /** A lit patch on the floor, centred at u, v. */
    Prop panel(double u, double v, double width, double depth, String block);

    /** A block of any size; y is its underside. */
    Prop block(String block, double u, double y, double v, double width, double height, double depth);

    /** A flat ribbon on the floor between two points. */
    Prop ribbon(double u1, double v1, double u2, double v2, double width, String block);

    /** A picture of an item that turns towards whoever looks. */
    Prop item(String item, double u, double y, double v, double size);

    Prop text(String mini, double u, double y, double v, double size);

    /** Only this player sees the thing. */
    Prop only(Runner who, Prop prop);

    void spark(Spark kind, double u, double y, double v, int count, double spread);

    void spark(Runner only, Spark kind, double u, double y, double v, int count, double spread);

    /** A note of the scale that always sounds right, from 0 (low) to 14, for everybody. */
    void note(int step);

    /** The same note, only for one player, in front of the others' music. */
    void note(Runner only, int step);

    /** Something went wrong, a soft low knock. Null: for everybody. */
    void thud(Runner only);

    /** Any sound of the game, for everybody. */
    void sound(String key, double volume, double pitch);

    /** A soft push, in blocks per tick. */
    void push(Runner who, double u, double y, double v);

    /** Takes away everything that is still there. */
    void clear();
}
