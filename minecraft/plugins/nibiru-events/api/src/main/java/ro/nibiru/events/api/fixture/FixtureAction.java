package ro.nibiru.events.api.fixture;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.bukkit.entity.Player;

/**
 * O comanda trimisa unui echipament: "fire", "on", "sweep"...
 *
 * @param action     numele actiunii
 * @param params     parametrii (impliciti ai echipamentului + cei din cue)
 * @param viewers    publicul care vede efectul
 * @param beatMillis durata unui beat din piesa show-ului (0 daca show-ul nu are muzica)
 * @param step       al catelea pas dintr-un cue repetat (pentru pattern-uri: chase, alternate...)
 */
public record FixtureAction(String action, Map<String, Object> params, Collection<? extends Player> viewers,
                            double beatMillis, int step) {

    public FixtureAction {
        params = Map.copyOf(params);
        viewers = List.copyOf(viewers);
    }

    public FixtureAction withParams(Map<String, Object> merged) {
        return new FixtureAction(action, merged, viewers, beatMillis, step);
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

    public String string(String key, String fallback) {
        Object value = params.get(key);
        return value == null ? fallback : String.valueOf(value);
    }

    public boolean flag(String key, boolean fallback) {
        Object value = params.get(key);
        return value == null ? fallback : Boolean.parseBoolean(String.valueOf(value));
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
