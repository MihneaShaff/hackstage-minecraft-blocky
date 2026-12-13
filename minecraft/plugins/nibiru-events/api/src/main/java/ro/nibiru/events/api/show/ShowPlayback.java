package ro.nibiru.events.api.show;

import java.time.Instant;
import java.util.UUID;

/** O rulare in desfasurare a unui show. */
public interface ShowPlayback {

    UUID id();

    Show show();

    /** Momentul absolut al cue-ului de la 0s. Poate fi in viitor (playback armat, asteapta). */
    Instant startsAt();

    /** Tick-ul curent al show-ului, calculat din ceas. Negativ inainte de start. */
    int currentTick();

    boolean isRunning();

    /** True when stopped explicitly, including during reload or shutdown. */
    default boolean wasStopped() { return false; }

    void stop();
}
