package ro.nibiru.ui;

import net.kyori.adventure.text.Component;

import java.util.List;

/** One window, independent of how it is drawn. {@link Dialogs} turns it into a native Minecraft dialog. */
record Screen(String id, Component title, List<Body> body, List<Input> inputs, List<Button> buttons, int columns, Button exit) {

    record Body(Component text, int width) {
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
