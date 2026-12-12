package ro.nibiru.events.api.fixture;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Un echipament de pe scena (definit in {@code fixtures.yml}): un aruncator de flacari, un laser, o lumina...
 *
 * <p>Pozitia vine dintr-o ancora plus un offset in sistemul ancorei, nu din coordonate:
 * {@code offset: [dreapta, sus, inainte]}, unde "inainte" e directia in care priveste ancora (yaw).
 * Asa un rand de 6 flacari se pune cu o singura ancora pe marginea scenei.
 *
 * @param id        identificator, ex. {@code flame-1}
 * @param type      tipul echipamentului
 * @param anchor    ancora de care e legat
 * @param offset    [dreapta, sus, inainte] fata de ancora, in blocuri
 * @param groups    grupurile din care face parte (pe langa grupul tipului si {@code all})
 * @param defaults  parametri impliciti pentru actiuni (culoare, inaltime...); cue-ul ii poate suprascrie
 * @param model     model BetterModel optional pentru corpul echipamentului (ex. {@code moving_head})
 * @param animations actiune -> animatie BetterModel (ex. {@code on: spin}); implicit animatia are numele actiunii
 */
public record Fixture(String id, FixtureType type, String anchor, double[] offset, List<String> groups,
                      Map<String, Object> defaults, String model, Map<String, String> animations) {

    public Fixture {
        offset = offset == null ? new double[3] : offset.clone();
        if (offset.length != 3) {
            throw new IllegalArgumentException("Fixture " + id + ": offset trebuie sa fie [dreapta, sus, inainte]");
        }
        groups = List.copyOf(groups);
        defaults = Map.copyOf(defaults);
        animations = Map.copyOf(animations);
    }

    @Override
    public double[] offset() {
        return offset.clone();
    }

    public Optional<String> modelId() {
        return Optional.ofNullable(model).filter(m -> !m.isBlank());
    }
}
