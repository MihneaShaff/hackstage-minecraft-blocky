package ro.nibiru.ui;

import java.time.Instant;
import java.util.Set;

/** Everything about a player that a screen can depend on. Plain data, so every screen can be built in a test. */
record Viewer(String name, boolean romanian, boolean art, boolean organiser, double x, double z,
              Set<String> stamps, Set<String> reminders, Settings settings, Instant now) {

    record Settings(boolean hud, boolean effects, String language) {
        static final Settings DEFAULT = new Settings(true, true, "auto");
    }
}
