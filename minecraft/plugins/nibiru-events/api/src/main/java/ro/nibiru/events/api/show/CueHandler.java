package ro.nibiru.events.api.show;

/**
 * Executa un tip de cue. Core-ul vine cu handlere de baza (fx, title, sound, teleport...),
 * iar alte pluginuri pot inregistra tipuri noi cu {@link ShowService#registerCueHandler}.
 */
@FunctionalInterface
public interface CueHandler {

    void handle(Cue cue, ShowContext context);
}
