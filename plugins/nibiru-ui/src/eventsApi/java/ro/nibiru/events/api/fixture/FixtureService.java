package ro.nibiru.events.api.fixture;

import java.util.List;

public interface FixtureService {
    List<?> resolve(String target);

    void trigger(List<String> targets, String pattern, FixtureAction action);

    void blackout();
}
