package ro.nibiru.events.grounds;

import java.util.List;
import java.util.Set;

/**
 * One food.yml row: {@code "id | display name | price lei"}. The id picks the stall model ({@code food_<id>}) and the
 * item model ({@code nibiru:food/<id>}), so only the eight known ids are allowed. Prices are fictional and never charged.
 */
record MenuItem(String id, String name, int price) {
    static final List<String> IDS = List.of("burger","pizza","langos","kurtos","gelato","lemonade","smoothie","coffee");
    static final Set<String> DRINKS = Set.of("lemonade","smoothie","coffee");

    static MenuItem parse(String row) {
        String[] parts = row.split("\\s*\\|\\s*", -1);
        if (parts.length != 3) throw new IllegalArgumentException("Invalid food menu row: " + row);
        String id = parts[0].strip(), name = parts[1].strip(), price = parts[2].strip();
        if (!IDS.contains(id) || !name.matches("[A-Za-z0-9 -]{1,28}") || name.isBlank()
                || !price.matches("[1-9][0-9]{0,2} lei"))
            throw new IllegalArgumentException("Invalid food menu row: " + row);
        return new MenuItem(id, name, Integer.parseInt(price.split(" ")[0]));
    }

    boolean drink() { return DRINKS.contains(id); }

    String caption() { return name + " • " + price + " lei"; }

    String vendorLine() {
        return switch (id) {
            case "coffee" -> "Barista • O cafea pentru energie!";
            case "lemonade", "smoothie" -> "Vanzatorul • Rece si fara alcool. Noroc!";
            default -> "Bucatarul • Pofta buna!";
        };
    }
}
