package ro.nibiru.events.api.event;

/** Tipurile de evenimente pe care le poate gazdui platforma. */
public enum EventType {
    /** Concert complet, cu scene si tranzitii (gen Travis Scott in Fortnite). */
    CONCERT,
    /** Anunt de artist: countdown, teaser, reveal, recompensa. */
    ARTIST_ANNOUNCEMENT,
    /** Activare a unui brand: lansare de produs, zona tematica, challenge. */
    BRAND_ACTIVATION,
    /** Festival: grupeaza mai multe evenimente sub un singur nume. */
    FESTIVAL,
    /** Meet & greet cu un artist sau creator. */
    MEET_AND_GREET
}
