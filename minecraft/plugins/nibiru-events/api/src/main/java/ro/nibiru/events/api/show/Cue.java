package ro.nibiru.events.api.show;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Un pas din timeline-ul unui show: "la tick-ul X, fa actiunea Y cu parametrii Z".
 * Parametrii vin direct din fisierul YAML al show-ului.
 *
 * @param atTick tick-ul (1 tick = 50 ms) fata de startul show-ului
 * @param type   tipul cue-ului, ex. {@code fx}, {@code title}, {@code sound}, {@code teleport}
 * @param params parametrii cue-ului
 */
public record Cue(int atTick, String type, Map<String, Object> params) {

    public Cue {
        params = Map.copyOf(params);
    }

    public Optional<String> string(String key) {
        Object value = params.get(key);
        return value == null ? Optional.empty() : Optional.of(String.valueOf(value));
    }

    public String requireString(String key) {
        return string(key).orElseThrow(() ->
                new IllegalArgumentException("Cue '" + type + "' la tick " + atTick + " nu are parametrul '" + key + "'"));
    }

    public double number(String key, double fallback) {
        Object value = params.get(key);
        if (value instanceof Number n) {
            return n.doubleValue();
        }
        if (value != null) {
            try {
                return Double.parseDouble(String.valueOf(value));
            } catch (NumberFormatException ignored) {
                // cade pe fallback
            }
        }
        return fallback;
    }

    /** Lista de stringuri; accepta si o singura valoare. */
    public List<String> strings(String key) {
        Object value = params.get(key);
        if (value == null) {
            return List.of();
        }
        if (value instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return List.of(String.valueOf(value));
    }
}
