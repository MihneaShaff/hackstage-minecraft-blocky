package ro.nibiru.events.api.fx;

import java.util.Collection;
import java.util.Map;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * Unde si pentru cine ruleaza un efect.
 *
 * @param origin  punctul in care apare efectul (de obicei o ancora de pe scena)
 * @param viewers jucatorii care il vad; efectele sunt trimise doar lor
 * @param params  parametri optionali (durata, culoare, intensitate...)
 */
public record EffectContext(Location origin, Collection<? extends Player> viewers, Map<String, Object> params) {

    public EffectContext {
        origin = origin.clone();
        viewers = java.util.List.copyOf(viewers);
        params = Map.copyOf(params);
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
}
