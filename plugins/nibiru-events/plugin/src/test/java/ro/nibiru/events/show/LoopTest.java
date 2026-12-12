package ro.nibiru.events.show;

import static org.junit.jupiter.api.Assertions.*;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ro.nibiru.events.api.analytics.AnalyticsService;

class LoopTest {
    @Test void clockWrapsWithoutDriftOrReplayOfMissedLaps(@TempDir Path temp) throws Exception {
        var file = temp.resolve("loop.yml");
        Files.writeString(file, """
                duration: 1s
                loop: true
                cues:
                  - {at: 0s, type: hit}
                  - {at: 0.95s, type: hit}
                """);
        var show = ShowLoader.load(file.toFile());
        assertTrue(show.loop());
        var loader = getClass().getClassLoader();
        var plugin = (Plugin) Proxy.newProxyInstance(loader, new Class[]{Plugin.class},
                (p, m, args) -> Logger.getAnonymousLogger());
        var analytics = (AnalyticsService) Proxy.newProxyInstance(loader, new Class[]{AnalyticsService.class},
                (p, m, args) -> null);
        var service = new SimpleShowService(plugin, null, analytics);
        List<Integer> hits = new ArrayList<>();
        service.registerCueHandler("hit", (cue, ctx) -> hits.add(cue.atTick()));
        var playback = new ActivePlayback(service, show, List::of, Instant.EPOCH, 2);
        for (long ms : new long[]{-50, 0, 1000, 1001, 10030}) playback.tick(Instant.ofEpochMilli(ms));
        assertEquals(List.of(0, 19, 0, 0), hits);
        assertTrue(playback.isRunning());
        playback.stop();
        playback.tick(Instant.ofEpochMilli(11000));
        assertEquals(4, hits.size());
        assertTrue(playback.wasStopped());
    }
}
