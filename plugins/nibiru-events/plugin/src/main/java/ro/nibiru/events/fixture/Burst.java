package ro.nibiru.events.fixture;

/** Geometry in blocks. Keep expansion independent of the client's global texture clock. */
record Burst(String sprite, double diameter, int ticks) {
    record Frame(double width, double height, double drop, double brightness) {}

    static Burst of(String shell, double diameter) {
        String sprite = switch (shell) {
            case "ring", "nibiru" -> "ring";
            case "heart", "willow", "chrysanthemum", "crossette" -> shell;
            case "palm" -> "willow";
            case "crackle" -> "chrysanthemum";
            default -> "peony";
        };
        return new Burst(sprite, Double.isFinite(diameter) ? Math.clamp(diameter, 20, 40) : 34,
                sprite.equals("willow") ? 60 : 42);
    }

    Frame at(int tick) {
        double age = Math.clamp((double) tick / ticks, 0, 1);
        double radius = 1 - Math.pow(1 - Math.min(1, age * 2), 3);
        boolean willow = sprite.equals("willow");
        double width = diameter * (.06 + .94 * radius);
        return new Frame(width, willow ? width * (.72 + .48 * age) : width,
                (willow ? 13 : 5) * age * age, 1 - Math.pow(age, 3));
    }
}
