package ro.nibiru.events.api.show;

public interface ShowPlayback {
    Show show();

    int currentTick();

    void stop();
}
