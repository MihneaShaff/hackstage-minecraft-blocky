package ro.nibiru.skate;

/** Every trick: what the player reads, what it is worth, and how the board turns (full turns) during a flip. */
enum Trick {
    OLLIE("Ollie", 60),
    KICKFLIP("Kickflip", 250, 1, 0, 0),
    HEELFLIP("Heelflip", 280, -1, 0, 0),
    TRE_FLIP("360 Flip", 450, 1, 1, 0),
    SHOVE_IT("Pop Shove-it", 200, 0, .5, 0),
    IMPOSSIBLE("Impossible", 400, 0, 0, 1),
    MELON("Melon", 150),
    INDY("Indy", 150),
    NOSEGRAB("Nosegrab", 180),
    TAILGRAB("Tailgrab", 180),
    FIFTY("50-50", 150),
    FIVE_O("5-0", 220),
    NOSEGRIND("Nosegrind", 240),
    BOARDSLIDE("Boardslide", 260),
    MANUAL("Manual", 100),
    BIG_AIR("Zbor lung", 300),
    SPIN("Rotire", 100);

    /** A flip takes this long, in seconds. */
    static final double FLIP_TIME = .46;

    final String label;
    final int base;
    final double roll, yaw, pitch;

    Trick(String label, int base) {
        this(label, base, 0, 0, 0);
    }

    Trick(String label, int base, double roll, double yaw, double pitch) {
        this.label = label;
        this.base = base;
        this.roll = roll;
        this.yaw = yaw;
        this.pitch = pitch;
    }

    boolean grab() {
        return this == MELON || this == INDY || this == NOSEGRAB || this == TAILGRAB;
    }
}
