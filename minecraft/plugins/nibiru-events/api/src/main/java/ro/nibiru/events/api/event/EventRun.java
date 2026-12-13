package ro.nibiru.events.api.event;

import java.time.Instant;

/**
 * O rulare concreta a unui eveniment. {@code startsAt} este un moment absolut (UTC):
 * toate serverele care ruleaza acelasi show pornesc la acelasi cue in acelasi timp.
 *
 * @param runId    identificator unic in cadrul evenimentului, ex. {@code seara-1}
 * @param startsAt momentul in care show-ul incepe (cue-ul de la 0s)
 */
public record EventRun(String runId, Instant startsAt) {
}
