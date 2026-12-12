package ro.nibiru.events.life;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Vanilla glyphs usually advance six pixels. Reserve extra room for capitals. */
final class BubbleLayout {
    static final int WIDTH = 124;
    static final float SCALE = 0.62f;
    static final double GAP = 0.62; // three 10px rows at .025 blocks/px plus padding

    record Spot(double x, double y, double z) {}

    static double bottom(double x, double feet, double z, Collection<Spot> active) {
        double y = feet + 2.62;
        for (Spot other : active.stream().sorted(java.util.Comparator.comparingDouble(Spot::y)).toList()) {
            if (Math.hypot(x - other.x, z - other.z) < 6 && Math.abs(y - other.y) < GAP) {
                y = other.y + GAP;
            }
        }
        return y;
    }

    static String wrap(String text) {
        List<String> rows = new ArrayList<>();
        String line = "";
        for (String word : text.strip().split("\\s+")) {
            if (!line.isEmpty() && line.length() + word.length() >= 20) {
                rows.add(line);
                line = "";
            }
            while (word.length() > 20) {
                rows.add(word.substring(0, 20));
                word = word.substring(20);
            }
            line = line.isEmpty() ? word : line + " " + word;
        }
        rows.add(line);
        if (rows.size() > 3) {
            rows.set(2, rows.get(2).substring(0, Math.min(17, rows.get(2).length())) + "...");
        }
        return String.join("\n", rows.subList(0, Math.min(3, rows.size())));
    }
}
