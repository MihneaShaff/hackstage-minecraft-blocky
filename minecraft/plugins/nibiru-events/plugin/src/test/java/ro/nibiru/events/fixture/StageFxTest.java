package ro.nibiru.events.fixture;

import static org.junit.jupiter.api.Assertions.*;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import ro.nibiru.events.api.fixture.FixtureAction;
import ro.nibiru.events.api.fixture.FixtureService;

class StageFxTest {
    @Test void fanHasSymmetricEndpointsAndSingleBeamHasNoOffset() {
        assertEquals(new BeamGeometry(160, 10), BeamGeometry.fan(180, 10, 40, 0, 5));
        assertEquals(new BeamGeometry(200, 10), BeamGeometry.fan(180, 10, 40, 4, 5));
        assertEquals(new BeamGeometry(180, 10), BeamGeometry.fan(180, 10, 40, 0, 1));
    }

    @Test void spinningRingMaintainsHalfAngleAroundPitchedAxis() {
        var axis = FxKit.direction(130, 73);
        for (int i = 0; i < 16; i++) {
            var a = BeamGeometry.cone(130, 73, 36, i, 16, 0.3);
            assertEquals(Math.cos(Math.toRadians(18)), axis.dot(FxKit.direction(a.yaw(), a.pitch())), 1e-6);
        }
    }

    @Test void paperLaunchesUnfurlsThenDescendsWithoutGoingUnderground() {
        var flight = new PaperFlight(-2, 4, 12, 0.7);
        assertEquals(0, flight.at(0).unfurl());
        assertEquals(0, flight.at(0).y());
        assertEquals(12, flight.at(0.18).y(), 1e-8);
        assertEquals(1, flight.at(0.6).unfurl());
        assertEquals(0, flight.at(1).y(), 1e-8);
        for (int i = 19; i <= 100; i++) {
            assertTrue(flight.at(i / 100.0).y() < flight.at((i - 1) / 100.0).y());
        }
        assertEquals(150, PaperFlight.count(1000, 600));
        assertEquals(8, PaperFlight.count(100, 8));
        assertEquals(0, PaperFlight.count(-3, 10));
    }

    @Test void presetRejectsBrokenRowsAndPassesClockAndStepToEveryAction() throws Exception {
        var yaml = new YamlConfiguration();
        yaml.loadFromString("""
                presets:
                  invalid:
                    - {target: flames, action: fire}
                    - {target: missing}
                  parade:
                    - {targets: [paper, ribbons], action: burst, colors: [pink, cyan], pattern: bounce}
                    - {target: flames, action: fire, duration: 2b}
                """);
        Presets presets = new Presets();
        List<String> warnings = new ArrayList<>();
        presets.load(yaml.getConfigurationSection("presets"), warnings::add);
        assertEquals(1, warnings.size());
        assertEquals(Set.of("parade"), presets.names());
        var calls = new ArrayList<FixtureAction>();
        var desk = (FixtureService) Proxy.newProxyInstance(getClass().getClassLoader(), new Class[]{FixtureService.class},
                (proxy, method, args) -> {
                    if (calls.isEmpty()) {
                        assertEquals(List.of("paper", "ribbons"), args[0]);
                        assertEquals("bounce", args[1]);
                    }
                    calls.add((FixtureAction) args[2]);
                    return null;
                });
        presets.play(desk, "parade", List.of(), 468.75, 4, 1400);
        assertEquals(2, calls.size());
        assertEquals(List.of("pink", "cyan"), calls.getFirst().strings("colors"));
        assertEquals(4, calls.getLast().step());
        assertEquals(19, FxKit.ticks(calls.getLast(), "duration", "1s"));
        assertEquals(1400, calls.getFirst().number("_lead_ms", 0));
    }
}
