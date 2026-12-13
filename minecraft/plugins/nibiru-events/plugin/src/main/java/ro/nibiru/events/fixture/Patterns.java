package ro.nibiru.events.fixture;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

/**
 * Pattern-uri de scena, ca pe o consola de lumini: la fiecare pas al unui cue repetat
 * ({@code repeat} + {@code every-beats}) raspunde alt subset din echipamente.
 *
 * <p>Echipamentele sunt in ordinea din fixtures.yml (de obicei de la stanga la dreapta).
 */
public final class Patterns {

    public static final List<String> NAMES = List.of(
            "all", "chase", "chase-back", "bounce", "alternate", "inside-out", "outside-in", "halves", "random");

    private Patterns() {
    }

    public static <T> List<T> select(List<T> items, String pattern, int step) {
        int n = items.size();
        if (n == 0) {
            return List.of();
        }
        int s = Math.max(0, step);
        String name = pattern == null ? "all" : pattern.trim().toLowerCase(Locale.ROOT);
        return switch (name) {
            case "all" -> List.copyOf(items);
            case "chase" -> List.of(items.get(s % n));
            case "chase-back" -> List.of(items.get(n - 1 - s % n));
            case "bounce" -> {
                if (n == 1) {
                    yield List.copyOf(items);
                }
                int period = 2 * n - 2;
                int position = s % period;
                yield List.of(items.get(position < n ? position : period - position));
            }
            case "alternate" -> {
                List<T> picked = new ArrayList<>();
                for (int i = s % 2; i < n; i += 2) {
                    picked.add(items.get(i));
                }
                yield picked;
            }
            case "inside-out" -> {
                int k = s % ((n + 1) / 2);
                yield pick(items, (n - 1) / 2 - k, n / 2 + k);
            }
            case "outside-in" -> {
                int k = s % ((n + 1) / 2);
                yield pick(items, k, n - 1 - k);
            }
            case "halves" -> {
                int half = (n + 1) / 2;
                yield s % 2 == 0 ? List.copyOf(items.subList(0, half)) : List.copyOf(items.subList(half, n));
            }
            // Determinist: aceeasi alegere la fiecare repetitie a show-ului (si pe toate serverele).
            case "random" -> List.of(items.get(new Random(s * 7_919L + n).nextInt(n)));
            default -> throw new IllegalArgumentException("Pattern necunoscut: '" + pattern + "'. Pattern-uri: " + NAMES);
        };
    }

    private static <T> List<T> pick(List<T> items, int first, int second) {
        Set<T> picked = new LinkedHashSet<>();
        picked.add(items.get(first));
        picked.add(items.get(second));
        return List.copyOf(picked);
    }
}
