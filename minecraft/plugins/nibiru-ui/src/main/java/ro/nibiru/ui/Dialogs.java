package ro.nibiru.ui;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.DialogRegistryEntry;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;

import java.util.List;

/** {@link Screen} to native dialog. The game draws the window and its own mouse pointer, on 26.3 and 26.4 alike. */
final class Dialogs {

    private static final int INPUT_WIDTH = 200;

    private Dialogs() {
    }

    static Dialog build(Screen s) {
        return Dialog.create(factory -> fill(factory.empty(), s));
    }

    static void fill(DialogRegistryEntry.Builder builder, Screen s) {
        builder.base(DialogBase.builder(s.title())
                        .externalTitle(s.title())
                        .canCloseWithEscape(true)
                        .pause(false)
                        // The window stays until the server answers with the next one, so menus switch without a flash.
                        .afterAction(DialogBase.DialogAfterAction.NONE)
                        .body(s.body().stream().map(b -> DialogBody.plainMessage(b.all(), b.width())).toList())
                        .inputs(s.inputs().stream().map(Dialogs::input).toList())
                        .build())
                .type(s.buttons().isEmpty() ? DialogType.notice(button(s.exit())) : DialogType.multiAction(s.buttons().stream().map(Dialogs::button).toList(), button(s.exit()), s.columns()));
    }

    private static ActionButton button(Screen.Button b) {
        return ActionButton.create(b.label(), b.hint(), b.width(), DialogAction.customClick(b.action().key(), null));
    }

    private static DialogInput input(Screen.Input input) {
        return switch (input) {
            case Screen.Input.Toggle t -> DialogInput.bool(t.key(), t.label()).initial(t.on()).build();
            case Screen.Input.Text t -> DialogInput.text(t.key(), t.label()).width(INPUT_WIDTH).maxLength(t.maxLength()).build();
            case Screen.Input.Choice c -> {
                List<SingleOptionDialogInput.OptionEntry> options = c.options().stream()
                        .map(o -> SingleOptionDialogInput.OptionEntry.create(o.id(), o.label(), o.id().equals(c.selected()))).toList();
                yield DialogInput.singleOption(c.key(), c.label(), options).width(INPUT_WIDTH).build();
            }
        };
    }
}
