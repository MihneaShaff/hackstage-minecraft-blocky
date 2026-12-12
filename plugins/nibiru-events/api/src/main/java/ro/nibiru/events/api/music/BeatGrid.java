package ro.nibiru.events.api.music;

import java.util.Locale;
import java.util.Map;

/**
 * Grila de beat-uri a unei piese: transforma pozitii muzicale (bar.beat.saisprezecime) in milisecunde
 * de la inceputul fisierului audio. Asa scriem show-urile "pe muzica", ca intr-un DAW, nu in secunde.
 *
 * <p>Pozitii acceptate (toate numerotate de la 1, ca in Ableton / FL Studio):
 * <ul>
 *   <li>{@code 17} - inceputul barei 17</li>
 *   <li>{@code 17.3} - bara 17, beat-ul 3</li>
 *   <li>{@code 17.3.2} - bara 17, beat-ul 3, a doua saisprezecime</li>
 *   <li>{@code drop} - inceputul sectiunii {@code drop}</li>
 *   <li>{@code drop 2.1} - bara 2 din sectiunea {@code drop}, beat-ul 1</li>
 * </ul>
 *
 * @param bpm          tempo-ul piesei
 * @param offsetMillis unde cade bara 1, beat-ul 1 in fisierul audio (liniste la inceput, pick-up...)
 * @param beatsPerBar  beat-uri pe bara (4 pentru 4/4)
 * @param sections     sectiuni numite -> bara la care incep (ex. {@code drop: 17})
 */
public record BeatGrid(double bpm, long offsetMillis, int beatsPerBar, Map<String, Integer> sections) {

    public BeatGrid {
        if (bpm <= 0) {
            throw new IllegalArgumentException("BPM trebuie sa fie pozitiv");
        }
        if (beatsPerBar <= 0) {
            throw new IllegalArgumentException("beats-per-bar trebuie sa fie pozitiv");
        }
        sections = Map.copyOf(sections);
    }

    /** Durata unui beat, in milisecunde (128 BPM = 468.75 ms). */
    public double beatMillis() {
        return 60_000.0 / bpm;
    }

    public double barMillis() {
        return beatMillis() * beatsPerBar;
    }

    /** Milisecunde de la inceputul fisierului audio pana la pozitia data (bar, beat, saisprezecime, de la 1). */
    public double millisAt(int bar, double beat, int sixteenth) {
        double beats = (bar - 1) * (double) beatsPerBar + (beat - 1) + (sixteenth - 1) / 4.0;
        return offsetMillis + beats * beatMillis();
    }

    /** Ca {@link #millisAt(int, double, int)}, dar dintr-un text (vezi formatele din descrierea clasei). */
    public double millisAt(String position) {
        String text = position.trim().toLowerCase(Locale.ROOT);
        if (text.isEmpty()) {
            throw new IllegalArgumentException("Pozitie muzicala goala");
        }
        int barOffset = 0;
        String numeric = text;
        char first = text.charAt(0);
        if (!Character.isDigit(first)) {
            String[] parts = text.split("\\s+", 2);
            Integer start = sections.get(parts[0]);
            if (start == null) {
                throw new IllegalArgumentException("Sectiune necunoscuta: '" + parts[0] + "'. Sectiuni: " + sections.keySet());
            }
            barOffset = start - 1;
            numeric = parts.length > 1 ? parts[1] : "1";
        }
        String[] fields = numeric.split("\\.");
        if (fields.length > 3) {
            throw new IllegalArgumentException("Pozitie muzicala invalida: '" + position + "' (format: bar.beat.saisprezecime)");
        }
        try {
            int bar = Integer.parseInt(fields[0]);
            int beat = fields.length > 1 ? Integer.parseInt(fields[1]) : 1;
            int sixteenth = fields.length > 2 ? Integer.parseInt(fields[2]) : 1;
            if (bar < 1 || beat < 1 || beat > beatsPerBar || sixteenth < 1 || sixteenth > 4) {
                throw new IllegalArgumentException("Pozitie muzicala in afara grilei: '" + position + "'");
            }
            return millisAt(bar + barOffset, beat, sixteenth);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Pozitie muzicala invalida: '" + position + "'", e);
        }
    }

    /** O durata exprimata in beat-uri (poate fi fractionara: 0.5 = optime, 0.25 = saisprezecime). */
    public double beatsToMillis(double beats) {
        return beats * beatMillis();
    }
}
