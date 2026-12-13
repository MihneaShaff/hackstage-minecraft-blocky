package ro.nibiru.events.screen;

import java.util.LinkedHashMap;
import java.util.Map;
import ro.nibiru.events.show.SimpleShowService;

/**
 * Show cue {@code screen}: takes LED screens over for a moment, in sync with the music.
 *
 * <pre>
 * - {at: "1:04.200", type: screen, screen: all, show: color, color: "#ff5fb0", duration: 0.4s}
 * - {at: "1:10", type: screen, screen: arena-info, show: text, text: "DROP!", duration: 3s}
 * - {at: "1:20", type: screen, screen: arena-info, show: next}      # back to the playlist, next slide
 * </pre>
 *
 * {@code show} is any slide type (text, color, image, frames, brand, clock, next-event, pulse); the other
 * parameters are the slide's. Default screen: all.
 */
public final class ScreenCue {

    private ScreenCue() {
    }

    public static void register(SimpleShowService shows, ScreenService screens) {
        shows.registerCueHandler("screen", (cue, ctx) -> {
            String target = cue.string("screen").orElse("all");
            String show = cue.string("show").orElse("color");
            if (show.equals("next")) {
                screens.all().stream()
                        .filter(s -> target.equals("all") || s.id().equals(target))
                        .forEach(s -> screens.next(s.id()));
                return;
            }
            Map<String, Object> params = new LinkedHashMap<>(cue.params());
            params.remove("screen");
            params.remove("show");
            params.put("type", show);
            params.putIfAbsent("duration", "1s");
            screens.takeOver(target, ScreenService.slide(params));
        });
    }
}
