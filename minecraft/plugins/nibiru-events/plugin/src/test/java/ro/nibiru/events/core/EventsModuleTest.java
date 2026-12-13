package ro.nibiru.events.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class EventsModuleTest {

    @Test
    void analyticsNamesBecomeCoreTelemetryNames() {
        assertEquals("events.show.pornit", EventsModule.telemetryName("show.pornit"));
        assertEquals("events.zona.intrare", EventsModule.telemetryName("zona.intrare"));
        assertEquals("events.pack.status", EventsModule.telemetryName("Pack.Status"));
    }

    @Test
    void namesTheCoreWouldRejectAreDropped() {
        assertNull(EventsModule.telemetryName(null));
        assertNull(EventsModule.telemetryName("show start"));
        assertNull(EventsModule.telemetryName("show."));
    }
}