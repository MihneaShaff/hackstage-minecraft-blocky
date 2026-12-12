package ro.nibiru.ui;

import net.kyori.adventure.key.Key;

import java.util.Locale;
import java.util.Optional;

/**
 * What a button does. It travels to the client as the key {@code ui:<verb>/<arg>} and comes back when clicked, so a
 * click is only a request: {@link UiModule} checks permission and existence again. Nothing here runs commands.
 */
public record Action(Verb verb, String arg) {

    static final String NAMESPACE = "ui";

    enum Verb {
        OPEN, PLACE, GO, SHOW, REMIND, ROULETTE, TOUR, SAVE, SET, CLOSE,
        // organisers only
        MANAGE, START, STOP, LATER, EARLIER, RESET, ANNOUNCE,
        // show control
        PICK, PLAY, HALT, BLACKOUT, PRESS, COLOR, PATTERN, SCREENS;

        boolean backstage() {
            return ordinal() >= MANAGE.ordinal();
        }
    }

    static Action of(Verb verb) {
        return new Action(verb, "");
    }

    static Action of(Verb verb, String arg) {
        return new Action(verb, arg);
    }

    Key key() {
        String verbName = verb.name().toLowerCase(Locale.ROOT);
        return Key.key(NAMESPACE, arg.isEmpty() ? verbName : verbName + "/" + arg);
    }

    /** Reads {@code open/map}: the {@code do:} value in menus.yml and the path of a clicked key. */
    static Optional<Action> parse(String text) {
        if (text == null) return Optional.empty();
        int slash = text.indexOf('/');
        String verb = slash < 0 ? text : text.substring(0, slash);
        String arg = slash < 0 ? "" : text.substring(slash + 1);
        if (!arg.matches("[a-z0-9_-]{0,64}")) return Optional.empty();
        try {
            return Optional.of(new Action(Verb.valueOf(verb.toUpperCase(Locale.ROOT)), arg));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
