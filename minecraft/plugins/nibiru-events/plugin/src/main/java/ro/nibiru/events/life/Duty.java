package ro.nibiru.events.life;

import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.bukkit.entity.Player;

/**
 * What an operator NPC does when a player right-clicks it, registered in code by the system that owns the action
 * ({@link LifeService#duty}). The NPC itself (position, skin, name, talk, start and closed lines) comes from
 * {@code life.yml}, section {@code operators:}. Docs: docs/ZONE-LIFE.md, "Operators".
 *
 * @param present the NPC exists only while this is true (the ride is loaded, the overlay is built...)
 * @param open    false: the NPC says its {@code closed} line; the action still runs, so it can explain why
 * @param use     runs the action; true when it started (the NPC says its {@code start} line)
 * @param label   text floating over the NPC (MiniMessage), or null/empty for none; read every half second
 * @param says    the start line when the NPC's {@code start} in life.yml is empty (empty: {@link #START})
 */
public record Duty(BooleanSupplier present, BooleanSupplier open, Predicate<Player> use, Supplier<String> label, String says) {

    public static final String CLOSED = "Acum e inchis. Mai treci pe aici!";
    public static final String START = "Hai, distractie placuta!";

    public static Duty of(Predicate<Player> use) {
        return new Duty(() -> true, () -> true, use, () -> null, "");
    }

    public Duty when(BooleanSupplier present) {
        return new Duty(present, open, use, label, says);
    }

    public Duty open(BooleanSupplier open) {
        return new Duty(present, open, use, label, says);
    }

    public Duty label(Supplier<String> label) {
        return new Duty(present, open, use, label, says);
    }

    public Duty says(String start) {
        return new Duty(present, open, use, label, start);
    }

    /** Which line the NPC says after a click: the closed line, the start line, or nothing (the action refused). */
    String line(boolean open, boolean started, LifeSpec.Npc spec) {
        if (!open) return spec.closed().isBlank() ? CLOSED : spec.closed();
        if (!started) return "";
        return !spec.start().isBlank() ? spec.start() : says.isBlank() ? START : says;
    }

    /** True when a key {@code area/npc}, {@code area/prefix*} or {@code area/*} covers this NPC. */
    static boolean covers(String key, String area, String npc) {
        if (!key.startsWith(area + "/")) return false;
        String selector = key.substring(area.length() + 1);
        return selector.equals(npc) || selector.endsWith("*") && npc.startsWith(selector.substring(0, selector.length() - 1));
    }

    /** Rows of a label, for the speech bubble to start above it. */
    static int rows(String label) {
        return label == null || label.isBlank() ? 0 : label.split("\n", -1).length;
    }
}
