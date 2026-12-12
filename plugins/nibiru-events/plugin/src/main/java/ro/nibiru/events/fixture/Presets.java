package ro.nibiru.events.fixture;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import ro.nibiru.events.api.fixture.FixtureAction;
import ro.nibiru.events.api.fixture.FixtureService;
import ro.nibiru.events.api.show.Cue;

public final class Presets {
    private final Map<String, List<Cue>> entries = new LinkedHashMap<>();

    void load(ConfigurationSection section, Consumer<String> warn) {
        entries.clear();
        if (section == null) return;
        for (String id : section.getKeys(false)) {
            try {
                List<Cue> actions = new ArrayList<>();
                List<?> rows = section.getList(id, List.of());
                if (rows.isEmpty() || !id.matches("[a-zA-Z0-9_-]+")) throw new IllegalArgumentException("Invalid name or empty list");
                for (Object row : rows) {
                    if (!(row instanceof Map<?, ?> map)) throw new IllegalArgumentException("Expected a list of actions");
                    Map<String, Object> params = new LinkedHashMap<>();
                    map.forEach((key, value) -> {
                        if (value != null) params.put(String.valueOf(key), value);
                    });
                    Cue cue = new Cue(0, "fixture", params);
                    if (targets(cue).isEmpty() || cue.requireString("action").isBlank())
                        throw new IllegalArgumentException("Missing target or action");
                    Patterns.select(List.of(1), cue.string("pattern").orElse("all"), 0);
                    actions.add(cue);
                }
                entries.put(id, List.copyOf(actions));
            } catch (IllegalArgumentException ex) {
                warn.accept("Preset " + id + " skipped. " + ex.getMessage());
            }
        }
    }

    private static List<String> targets(Cue cue) {
        return cue.strings("targets").isEmpty() ? cue.strings("target") : cue.strings("targets");
    }

    public Set<String> names() { return java.util.Collections.unmodifiableSet(entries.keySet()); }

    public void play(FixtureService fixtures, String name, Collection<? extends Player> viewers,
                     double beatMillis, int step, double lead) {
        List<Cue> actions = entries.get(name);
        if (actions == null) throw new IllegalArgumentException("Unknown preset " + name);
        var audience = List.copyOf(viewers);
        for (Cue cue : actions) {
            FixtureAction row = FixtureCues.action(cue, audience);
            var params = new LinkedHashMap<>(row.params());
            if (lead > 0) params.put("_lead_ms", lead);
            fixtures.trigger(targets(cue), cue.string("pattern").orElse("all"),
                    new FixtureAction(row.action(), params, audience, beatMillis, step));
        }
    }
}
