package ro.nibiru.events.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class ArenaTest {

    private static YamlConfiguration bundled(String path) {
        return YamlConfiguration.loadConfiguration(new InputStreamReader(ArenaTest.class.getResourceAsStream(path), StandardCharsets.UTF_8));
    }

    @Test
    void theDeckPlaysEverythingOnceAndNeverTwiceInARow() {
        Deck<String> deck = new Deck<>(List.of("a", "b", "c", "d", "e"), new Random(7));
        String last = null;
        for (int round = 0; round < 40; round++) {
            Set<String> seen = new HashSet<>();
            for (int i = 0; i < 5; i++) {
                String next = deck.next();
                assertNotEquals(last, next);
                assertTrue(seen.add(next), "twice in one round: " + next);
                last = next;
            }
        }
        assertEquals("x", new Deck<>(List.of("x"), new Random()).next());
        assertEquals(null, new Deck<String>(List.of(), new Random()).next());
    }

    @Test
    void theCrowdStaysOutOfTheBridgeTheLaneAndTheWalkways() {
        YamlConfiguration arena = bundled("/programme/arena.yml");
        List<CrowdPlan.Box> keep = arena.getList("crowd.keep-out").stream().map(o -> {
            List<?> l = (List<?>) o;
            return new CrowdPlan.Box(((Number) l.get(0)).doubleValue(), ((Number) l.get(1)).doubleValue(), ((Number) l.get(2)).doubleValue(), ((Number) l.get(3)).doubleValue());
        }).toList();
        List<double[]> front = CrowdPlan.spots(List.of(new CrowdPlan.Box(-38, 37, 9.5, 20)), 46, 0.7, keep, 1.25, 3);
        assertTrue(front.size() >= 40, "only " + front.size() + " in front");
        for (double[] p : front) {
            assertFalse(keep.stream().anyMatch(k -> k.contains(p[0], p[1])), "in a keep-out box: " + p[0] + " " + p[1]);
            assertFalse(p[0] > -4 && p[0] < 3, "under the bridge");
        }
        for (int i = 0; i < front.size(); i++) for (int j = i + 1; j < front.size(); j++) {
            double dx = front.get(i)[0] - front.get(j)[0], dz = front.get(i)[1] - front.get(j)[1];
            assertTrue(dx * dx + dz * dz >= 1.25 * 1.25 - 1e-9, "two people in one place");
        }
        // Packed towards the pit: more in the near half than in the far one.
        long near = front.stream().filter(p -> p[1] < 14.75).count();
        assertTrue(near > front.size() / 2, near + " of " + front.size());
    }

    @Test
    void theShippedPlaylistHasAtLeastFiveShowsThatKeepTheRules() {
        List<LightShow> shows = LightShow.playlist(bundled("/programme/lightshows.yml"));
        assertTrue(shows.size() >= 5, shows.size() + " light shows");
        assertEquals(shows.size(), shows.stream().map(LightShow::id).distinct().count());
        assertTrue(shows.stream().anyMatch(LightShow::night));
        for (LightShow show : shows) {
            for (LightShow.Pulse p : show.pulses()) {
                boolean flashes = !p.preset().isBlank() || p.lights().stream().anyMatch(LightShow::flash);
                assertTrue(!flashes || p.every() >= 2, show.id());
            }
            assertFalse(show.look("hook2").isEmpty() && show.look("intro").isEmpty() && show.pulses().isEmpty(), show.id());
        }
    }

    @Test
    void aFastFlashOrAMissingShowIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> LightShow.playlist(YamlConfiguration.loadConfiguration(new StringReader("""
                playlist: [a]
                shows:
                  a: {pulses: [{every: 1, lights: [{target: act-flash, action: flash, time: 0.2s}]}]}
                """))));
        assertThrows(IllegalArgumentException.class, () -> LightShow.playlist(YamlConfiguration.loadConfiguration(new StringReader("""
                playlist: [a]
                shows:
                  a: {pulses: [{every: 1, preset: ignition}]}
                """))));
        assertThrows(IllegalArgumentException.class, () -> LightShow.playlist(YamlConfiguration.loadConfiguration(new StringReader("""
                playlist: [a, b]
                shows:
                  a: {looks: {other: [{target: act-wash, action: "on"}]}}
                """))));
    }

    @Test
    void pulsesFollowTheirSectionsAndColours() {
        LightShow show = LightShow.playlist(YamlConfiguration.loadConfiguration(new StringReader("""
                shows:
                  a:
                    looks: {hook: [{target: act-wash, action: "on", color: pink}], other: [{target: act-wash, action: "on", color: cyan}]}
                    pulses: [{in: [hook, drop], every: 4, offset: 2, colors: [red, blue], lights: [{target: act-heads, action: color}]}]
                """))).getFirst();
        LightShow.Pulse p = show.pulses().getFirst();
        assertTrue(p.fires("hook2", 2));
        assertTrue(p.fires("drop", 6));
        assertFalse(p.fires("hook", 4));
        assertFalse(p.fires("verse", 6));
        assertFalse(p.fires("hook", 0));
        assertEquals("red", p.color(0));
        assertEquals("blue", p.color(1));
        assertEquals("pink", show.look("hook2").getFirst().params().get("color"));
        assertEquals("cyan", show.look("break").getFirst().params().get("color"));
    }
}
