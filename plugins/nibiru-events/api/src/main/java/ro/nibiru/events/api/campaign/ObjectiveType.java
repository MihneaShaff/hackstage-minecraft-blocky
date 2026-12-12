package ro.nibiru.events.api.campaign;

/** Ce trebuie sa faca un jucator ca sa avanseze intr-o campanie. */
public enum ObjectiveType {
    /** Sa intre intr-o zona (target = id-ul zonei). */
    VISIT_ZONE,
    /** Sa fie prezent la un eveniment LIVE (target = id-ul evenimentului). */
    ATTEND_EVENT,
    /** Sa interactioneze cu ceva (NPC, stand, buton; target = id liber). */
    INTERACT,
    /** Sa colecteze obiecte (scavenger hunt; target = id-ul obiectului). */
    COLLECT,
    /** Orice altceva, raportat de un plugin extern (target = id liber). */
    CUSTOM
}
