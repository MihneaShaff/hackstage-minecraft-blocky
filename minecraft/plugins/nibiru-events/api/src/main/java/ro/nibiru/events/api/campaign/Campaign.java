package ro.nibiru.events.api.campaign;

import java.time.Instant;
import java.util.List;

/**
 * Campania unui brand: o perioada, niste obiective si recompensele pentru finalizare.
 *
 * @param id         identificator, ex. {@code demo-energy-summer}
 * @param brandId    brandul care ruleaza campania
 * @param name       nume afisat
 * @param startsAt   inceput (inclusiv)
 * @param endsAt     sfarsit (exclusiv)
 * @param objectives toate trebuie indeplinite ca sa fie completa
 * @param rewards    acordate o singura data, la finalizare
 */
public record Campaign(
        String id,
        String brandId,
        String name,
        Instant startsAt,
        Instant endsAt,
        List<Objective> objectives,
        List<Reward> rewards
) {
    public Campaign {
        objectives = List.copyOf(objectives);
        rewards = List.copyOf(rewards);
    }

    public boolean isActiveAt(Instant now) {
        return !now.isBefore(startsAt) && now.isBefore(endsAt);
    }
}
