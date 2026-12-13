package ro.nibiru.events.venue;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * One beraria.yml row: {@code "bar | id | display name | price lei"}. The bar is one of the three Beraria counters, the id
 * picks the glass sprite ({@code nibiru:drink/<id>}), so only the known ids are allowed. Everything is alcohol-free: a
 * name with a spirit or wine in it is refused, and a beer or radler must say "fara alcool". Prices are fictional.
 */
record BarDrink(String bar, String id, String name, int price) {
    static final List<String> BARS = List.of("halba", "limonada", "fresh");
    static final List<String> IDS = List.of("bere0", "radler0", "apa", "limonada", "menta", "zmeura",
            "portocale", "mere", "ceai", "cola");
    /** Most drinks one counter shows: slots 1, 3, 5 and 7 of a one-row menu. */
    static final int PER_BAR = 4;
    private static final Pattern SPIRITS = Pattern.compile(
            "\\b(vin|vinul|vodca|vodka|whisky|rom|gin|tuica|palinca|lichior|sampanie|prosecco|spritz|cocktail|shot|aperol)\\b");
    private static final Pattern BEER = Pattern.compile("\\b(bere|radler|halba)\\b");

    static BarDrink parse(String row) {
        String[] parts = row.split("\\s*\\|\\s*", -1);
        if (parts.length != 4) throw new IllegalArgumentException("Rand de meniu invalid: " + row);
        String bar = parts[0].strip(), id = parts[1].strip(), name = parts[2].strip(), price = parts[3].strip();
        if (!BARS.contains(bar) || !IDS.contains(id) || !name.matches("[A-Za-z0-9 -]{1,28}") || name.isBlank()
                || !price.matches("[1-9][0-9]{0,2} lei"))
            throw new IllegalArgumentException("Rand de meniu invalid: " + row);
        if (!alcoholFree(name)) throw new IllegalArgumentException("Doar bauturi fara alcool: " + row);
        return new BarDrink(bar, id, name, Integer.parseInt(price.split(" ")[0]));
    }

    static boolean alcoholFree(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        return !SPIRITS.matcher(lower).find() && (!BEER.matcher(lower).find() || lower.contains("fara alcool"));
    }

    /** The whole menu: unique ids, one to four drinks on every bar. */
    static List<BarDrink> menu(List<String> rows) {
        List<BarDrink> menu = rows.stream().map(BarDrink::parse).toList();
        var ids = new HashSet<String>();
        for (BarDrink d : menu) if (!ids.add(d.id())) throw new IllegalArgumentException("Bautura dublata: " + d.id());
        for (String bar : BARS) {
            long n = menu.stream().filter(d -> d.bar().equals(bar)).count();
            if (n < 1 || n > PER_BAR) throw new IllegalArgumentException("Barul " + bar + " are " + n + " bauturi (1-" + PER_BAR + ")");
        }
        return menu;
    }

    static List<BarDrink> of(List<BarDrink> menu, String bar) {
        return menu.stream().filter(d -> d.bar().equals(bar)).toList();
    }

    /** Menu slot of the n-th of {@code count} drinks: centred, one empty slot between two drinks. */
    static int slot(int index, int count) {
        return 5 - count + 2 * index;
    }

    String caption() { return name + " - " + price + " lei"; }

    String bartenderLine() {
        return switch (bar) {
            case "halba" -> "Barmanul: Halba rece, zero alcool. Noroc!";
            case "limonada" -> "Barmanita: Limonada facuta acum. Pofta!";
            default -> "Barmanul: Stors pe loc, rece si fara alcool!";
        };
    }
}
