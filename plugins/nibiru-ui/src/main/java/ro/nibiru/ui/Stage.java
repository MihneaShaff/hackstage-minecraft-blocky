package ro.nibiru.ui;

import org.bukkit.entity.Player;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The show player and the stage equipment. {@link EventsStage} is the real one; behind this, the menus load without NibiruEvents. */
interface Stage {

    record Show(String id, String name) {
    }

    /** Seconds; {@code at} is 0 until the start. */
    record Running(String id, String name, int at, int length) {
        double part() {
            return length <= 0 ? 0 : Math.clamp((double) at / length, 0, 1);
        }
    }

    /** What our own cue types need from the rest of the plugin. */
    interface Cues {
        void screens(String show);

        void headline(Collection<? extends Player> to, Words title, Words subtitle, double staySeconds);

        /** Who may see a flash right now, possibly nobody. */
        Collection<? extends Player> flash(Collection<? extends Player> to);
    }

    /** False once the plugin behind it is gone or was started again. */
    boolean alive();

    List<Show> shows();

    Optional<Running> running();

    void play(String show, Instant at);

    void stop();

    void blackout();

    int count(List<String> targets);

    void trigger(List<String> targets, String pattern, int step, String action, Map<String, Object> params, Collection<? extends Player> viewers);
}
