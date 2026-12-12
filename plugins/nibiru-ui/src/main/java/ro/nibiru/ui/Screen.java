package ro.nibiru.ui;

import net.kyori.adventure.text.Component;

import java.util.List;

/** One window, independent of how it is drawn. {@link Pages} lays it out full screen,
 * {@link Dialogs} turns it into a native Minecraft dialog for players without the pack. */
record Screen(String id, Component title, List<Body> body, List<Input> inputs, List<Button> buttons, int columns, Button exit,
              String place) {

    /** {@code place} is the place this screen is about, or null. */
    Screen(String id, Component title, List<Body> body, List<Input> inputs, List<Button> buttons, int columns, Button exit) {
        this(id, title, body, inputs, buttons, columns, exit, null);
    }

    /** {@code picture} (may be null) is art that only the dialog needs, drawn above the words in the same block. */
    record Body(Component picture, Component text, int width) {
        Body(Component text, int width) {
            this(null, text, width);
        }

        Component all() {
            return picture == null ? text : Component.text().append(picture, Component.newline(), text).build();
        }
    }

    /** {@code hint} is the tooltip and may be null. */
    record Button(Component label, Component hint, int width, Action action) {
    }

    sealed interface Input {
        String key();

        Component label();

        record Toggle(String key, Component label, boolean on) implements Input {
        }

        record Choice(String key, Component label, List<Option> options, String selected) implements Input {
        }

        record Option(String id, Component label) {
        }

        record Text(String key, Component label, int maxLength) implements Input {
        }
    }
}
