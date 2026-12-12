package ro.nibiru.events.api.event;

/**
 * Ciclul de viata al unei rulari de eveniment. Starea se calculeaza din ceas
 * (nu din ce a apucat serverul sa faca), asa ca mai multe servere ajung la aceeasi stare.
 */
public enum EventState {
    /** Programat, inca nu a inceput warmup-ul. */
    SCHEDULED,
    /** Pre-show: lobby deschis, countdown, hype. */
    WARMUP,
    /** Show-ul ruleaza. */
    LIVE,
    /** Show-ul s-a terminat. */
    ENDED,
    /** Anulat manual. */
    CANCELLED;

    public boolean isActive() {
        return this == WARMUP || this == LIVE;
    }
}
