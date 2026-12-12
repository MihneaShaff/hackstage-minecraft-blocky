package ro.nibiru.events.api;

import ro.nibiru.events.api.fixture.FixtureService;
import ro.nibiru.events.api.show.ShowService;

public interface NibiruEventsApi {
    ShowService shows();

    FixtureService fixtures();
}
