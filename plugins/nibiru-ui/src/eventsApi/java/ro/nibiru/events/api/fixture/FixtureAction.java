package ro.nibiru.events.api.fixture;

import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.Map;

public record FixtureAction(String action, Map<String, Object> params, Collection<? extends Player> viewers, double beatMillis, int step) {
}
