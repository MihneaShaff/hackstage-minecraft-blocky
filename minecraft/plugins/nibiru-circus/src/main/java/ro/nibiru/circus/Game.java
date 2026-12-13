package ro.nibiru.circus;

import org.bukkit.entity.Player;

/** A game in the tent, one player at a time. */
interface Game {

    Player player();

    /** Every tick, also while nobody plays. */
    void tick(double now);

    /** A click anywhere, by the player of this game. */
    void click();

    /** SPACE pressed or let go, by the player of this game. */
    default void space(boolean down) {
        if (down) click();
    }

    /** True while SHIFT must not take the player off the seat. */
    default boolean locked() {
        return false;
    }

    /** Ends the game now and puts the player on the ground: SHIFT, quit, death, reload. */
    void stop();
}
