package ro.nibiru.circus;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.joml.Quaternionf;

import java.util.function.Supplier;

/** One shown model. The only implementation is {@link Models}, loaded while BetterModel is on the server. */
interface Visual {
    void show(Player p);

    void hide(Player p);

    void move(Location at);

    /** Plays an animation of the model, if it has it. */
    void play(String animation);

    void stop(String animation);

    /** Turns a bone by code, on top of its animation. Asked from BetterModel's own thread. */
    void turn(String bone, Supplier<Quaternionf> by);

    void close();
}
