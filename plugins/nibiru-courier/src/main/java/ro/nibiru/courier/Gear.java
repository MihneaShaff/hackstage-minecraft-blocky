package ro.nibiru.courier;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Collection;

/** The backpack on a courier's back and the parcel in front of who gets it. Everybody around sees them. */
interface Gear {

    String BACKPACK = "courier_backpack_worn";

    /** Puts the backpack on. Harmless when it is already there; call it again after a respawn. */
    void wear(Player player);

    void takeOff(Player player);

    /** Stands a parcel in the world for a moment. {@code size}: small, medium or fragile. */
    void parcel(String size, Location at, Collection<Player> viewers, int ticks);

    void close();

    /** Without BetterModel there is nothing to show; the game itself goes on. */
    Gear NONE = new Gear() {
        @Override
        public void wear(Player player) {
        }

        @Override
        public void takeOff(Player player) {
        }

        @Override
        public void parcel(String size, Location at, Collection<Player> viewers, int ticks) {
        }

        @Override
        public void close() {
        }
    };
}
