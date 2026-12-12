package ro.nibiru.events.api.fixture;

import java.util.Locale;

/** Tipurile de echipament de scena. Fiecare tip are un driver care stie ce actiuni face. */
public enum FixtureType {
    /** Aruncator de flacari (flame jet). Actiuni: fire, hold. */
    FLAME,
    /** Rampa de artificii. Actiuni: launch, comet, mine. */
    FIREWORK,
    /** Jet de CO2 (cryo). Actiuni: blast. */
    CO2,
    /** Laser cu unul sau mai multe fascicule. Actiuni: on, off, move, sweep, color, strobe. */
    LASER,
    /** Lumina (moving head / spot). Actiuni: on, off, move, sweep, color, strobe, flash. */
    LIGHT,
    CONFETTI, STREAMER, SMOKE, WATER, SPARKULAR;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static FixtureType parse(String raw) {
        try {
            return valueOf(raw.trim().toUpperCase(Locale.ROOT).replace('-', '_'));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Tip de fixture necunoscut: '" + raw + "'. Tipuri: flame, firework, co2, laser, light, confetti, streamer, smoke, water, sparkular");
        }
    }
}
