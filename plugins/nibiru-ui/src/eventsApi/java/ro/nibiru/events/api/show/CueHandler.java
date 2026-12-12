package ro.nibiru.events.api.show;

@FunctionalInterface
public interface CueHandler {
    void handle(Cue cue, ShowContext context);
}
