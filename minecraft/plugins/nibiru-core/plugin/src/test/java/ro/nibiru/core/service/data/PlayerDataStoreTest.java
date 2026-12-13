package ro.nibiru.core.service.data;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ro.nibiru.core.api.data.PlayerStore;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class PlayerDataStoreTest {

    final UUID alice = UUID.fromString("00000000-0000-0000-0000-00000000000a");

    @Test
    void namespacesAreIsolatedAndPersisted(@TempDir Path dir) {
        PlayerDataStore store = new PlayerDataStore(dir, Logger.getAnonymousLogger());
        PlayerStore events = store.namespace("events");
        PlayerStore food = store.namespace("food");
        events.set(alice, "shows_seen", 3);
        events.set(alice, "stats.last_show", "opening");
        events.set(alice, "vip", true);
        events.set(alice, "badges", List.of("first-show", "night-owl"));
        food.set(alice, "tokens", 2.5);
        assertEquals(4, events.increment(alice, "shows_seen", 1));
        assertEquals(1, food.increment(alice, "langosi", 1));

        store.flush();
        assertTrue(Files.exists(store.path(alice)));

        PlayerDataStore again = new PlayerDataStore(dir, Logger.getAnonymousLogger());
        PlayerStore ev = again.namespace("events");
        assertEquals(4, ev.getInt(alice, "shows_seen", 0));
        assertEquals("opening", ev.getString(alice, "stats.last_show", null));
        assertTrue(ev.getBoolean(alice, "vip", false));
        assertEquals(List.of("first-show", "night-owl"), ev.getStringList(alice, "badges"));
        assertEquals(2.5, again.namespace("food").getDouble(alice, "tokens", 0));
        assertEquals(Set.of("shows_seen", "stats.last_show", "vip", "badges"), ev.keys(alice));
        assertTrue(again.namespace("food").get(alice, "shows_seen").isEmpty(), "namespaces do not leak");
        assertEquals(7, ev.getLong(UUID.randomUUID(), "shows_seen", 7));
    }

    @Test
    void removeClearAndUnload(@TempDir Path dir) {
        PlayerDataStore store = new PlayerDataStore(dir, Logger.getAnonymousLogger());
        PlayerStore s = store.namespace("events");
        s.set(alice, "a", "1");
        s.set(alice, "b", "2");
        assertTrue(s.remove(alice, "a"));
        assertFalse(s.remove(alice, "a"));
        store.unload(alice);
        assertEquals(Set.of("b"), store.namespace("events").keys(alice));
        s.clear(alice);
        store.flush();
        assertTrue(new PlayerDataStore(dir, Logger.getAnonymousLogger()).namespace("events").keys(alice).isEmpty());
    }

    @Test
    void rejectsBadKeysAndValues(@TempDir Path dir) {
        PlayerDataStore store = new PlayerDataStore(dir, Logger.getAnonymousLogger());
        PlayerStore s = store.namespace("events");
        assertThrows(IllegalArgumentException.class, () -> store.namespace("Events"));
        assertThrows(IllegalArgumentException.class, () -> s.set(alice, "Bad Key", 1));
        assertThrows(IllegalArgumentException.class, () -> s.set(alice, "k", Map.of("a", 1)));
        assertThrows(IllegalArgumentException.class, () -> s.set(alice, "k", List.of(1, 2)));
        assertThrows(IllegalArgumentException.class, () -> s.set(alice, "k", Double.POSITIVE_INFINITY));
    }
}
