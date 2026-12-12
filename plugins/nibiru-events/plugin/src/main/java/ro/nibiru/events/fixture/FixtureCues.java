package ro.nibiru.events.fixture;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import ro.nibiru.events.api.fixture.FixtureAction;
import ro.nibiru.events.api.fixture.FixtureService;
import ro.nibiru.events.api.show.Cue;
import ro.nibiru.events.api.show.ShowService;

/**
 * Cue-urile de show pentru echipamentele de scena:
 *
 * <pre>
 * - beat: drop 1.1
 *   type: fixture
 *   target: flames          # sau targets: [flames, co2]
 *   action: fire
 *   pattern: chase          # optional
 *   height: 9               # orice alt parametru merge la driver
 *
 * - beat: 25.1
 *   type: blackout          # stinge tot
 * </pre>
 */
public final class FixtureCues {

    private static final Set<String> OWN_PARAMS = Set.of("target", "targets", "action", "pattern", "always", "_step");

    private FixtureCues() {
    }

    public static void register(ShowService shows, FixtureService fixtures) {
        shows.registerCueHandler("fixture", (cue, ctx) -> {
            List<String> targets = cue.strings("targets").isEmpty() ? cue.strings("target") : cue.strings("targets");
            if (targets.isEmpty()) {
                throw new IllegalArgumentException("Cue-ul fixture nu are 'target'");
            }
            fixtures.trigger(targets, cue.string("pattern").orElse("all"), action(cue, List.copyOf(ctx.audience().players())));
        });
        if (fixtures instanceof SimpleFixtureService rig) {
            shows.registerCueHandler("preset", (cue, ctx) -> rig.presets().play(rig,
                    cue.string("name").orElseGet(() -> cue.requireString("preset")), ctx.audience().players(),
                    cue.number("_beat_ms", 0), (int) cue.number("_step", 0), cue.number("_lead_ms", 0)));
        }
        shows.registerCueHandler("blackout", (cue, ctx) -> fixtures.blackout());
    }

    static FixtureAction action(Cue cue, List<? extends org.bukkit.entity.Player> viewers) {
        Map<String, Object> params = new LinkedHashMap<>();
        cue.params().forEach((key, value) -> {
            if (!OWN_PARAMS.contains(key)) {
                params.put(key, value);
            }
        });
        return new FixtureAction(cue.requireString("action"), params, viewers,
                cue.number("_beat_ms", 0), (int) cue.number("_step", 0));
    }
}
