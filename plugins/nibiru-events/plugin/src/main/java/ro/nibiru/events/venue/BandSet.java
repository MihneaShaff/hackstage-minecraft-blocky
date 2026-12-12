package ro.nibiru.events.venue;

import java.util.ArrayList;
import java.util.List;

/**
 * The Beraria house band's looping set: an original 16-bar folk-pop tune in G at 120 BPM (verse G D Em C, chorus
 * C G D Em), noteblock instruments, then a two-bar break for applause. Pure data on the clock: step {@code n} is the
 * n-th eighth note since the epoch, so every server and every listener hears the same bar at the same moment and the
 * life groove ({@code bpm: 120}) dances on the same grid. Keys are noteblock semitones 0..24 above each instrument's F#.
 */
final class BandSet {
    static final int BPM = 120;
    /** One eighth note at 120 BPM: exactly five game ticks. */
    static final long STEP_MS = 60_000L / BPM / 2;
    static final int BAR = 8, SONG_BARS = 16, BREAK_BARS = 2;
    static final int SONG_STEPS = SONG_BARS * BAR, LOOP_STEPS = (SONG_BARS + BREAK_BARS) * BAR;

    /** Who plays it decides where the note particle rises: voce (singer), chitara (guitar and bass) or toba. */
    record Note(String sound, int key, float volume, String voice) {
        float pitch() { return (float) Math.pow(2, (key - 12) / 12.0); }
    }

    private static final String[] CHORDS = {"G", "D", "Em", "C", "G", "D", "C", "D", "C", "G", "D", "Em", "C", "G", "D", "G"};
    // Melody, eight eighth notes per bar ("-" = rest). Flute range F#4..F#6.
    private static final String MELODY = String.join(" | ",
            "D5 - B4 - G4 - B4 D5", "E5 - D5 - A4 - F#4 -", "G4 - B4 - E5 - D5 B4", "C5 - - - E5 - - -",
            "D5 - B4 - G4 - B4 D5", "E5 - F#5 - E5 - D5 -", "C5 - E5 - G5 - E5 C5", "D5 - - A4 - - D5 -",
            "E5 - E5 - G5 - E5 -", "D5 - B4 - D5 - G5 -", "F#5 - E5 - D5 - A4 -", "B4 - D5 - E5 - - -",
            "E5 - G5 - E5 - C5 -", "D5 - G5 - F#5 - G5 -", "A5 - F#5 - D5 - E5 F#5", "G5 - - - D5 - G4 -");
    private static final int[][] MELODY_KEYS = melody();

    private BandSet() {}

    static int midi(String note) {
        int base = switch (note.charAt(0)) {
            case 'C' -> 0; case 'D' -> 2; case 'E' -> 4; case 'F' -> 5; case 'G' -> 7; case 'A' -> 9; case 'B' -> 11;
            default -> throw new IllegalArgumentException(note);
        };
        boolean sharp = note.charAt(1) == '#';
        int octave = note.charAt(sharp ? 2 : 1) - '0';
        return 12 * (octave + 1) + base + (sharp ? 1 : 0);
    }

    private static int[][] melody() {
        String[] bars = MELODY.split("\\s*\\|\\s*");
        int[][] keys = new int[bars.length][BAR];
        for (int b = 0; b < bars.length; b++) {
            String[] steps = bars[b].trim().split("\\s+");
            if (steps.length != BAR) throw new IllegalStateException("bar " + b);
            for (int s = 0; s < BAR; s++) keys[b][s] = steps[s].equals("-") ? -1 : midi(steps[s]) - midi("F#4");
        }
        return keys;
    }

    /** Guitar (F#2..F#4) voicing of a chord. */
    static int[] chord(String name) {
        return switch (name) {
            case "G" -> new int[]{1, 5, 8, 13};
            case "D" -> new int[]{8, 12, 15};
            case "Em" -> new int[]{10, 13, 17};
            case "C" -> new int[]{6, 10, 13};
            default -> throw new IllegalArgumentException(name);
        };
    }

    /** Bass (F#1..F#3) root and fifth. */
    static int[] bass(String name) {
        return switch (name) {
            case "G" -> new int[]{1, 8};
            case "D" -> new int[]{8, 15};
            case "Em" -> new int[]{10, 17};
            case "C" -> new int[]{6, 13};
            default -> throw new IllegalArgumentException(name);
        };
    }

    static long step(long epochMillis) {
        return Math.floorDiv(epochMillis, STEP_MS);
    }

    static long loop(long step) {
        return Math.floorDiv(step, LOOP_STEPS);
    }

    /** True while the band plays (false during the applause break). */
    static boolean playing(long step) {
        return Math.floorMod(step, LOOP_STEPS) < SONG_STEPS;
    }

    static boolean chorus(long step) {
        int s = (int) Math.floorMod(step, LOOP_STEPS);
        return s >= SONG_STEPS / 2 && s < SONG_STEPS;
    }

    /** Everything that sounds on one eighth note. */
    static List<Note> at(long step) {
        int s = (int) Math.floorMod(step, LOOP_STEPS);
        var out = new ArrayList<Note>();
        if (s >= SONG_STEPS) {
            if (s == SONG_STEPS) { // the last chord rings out over the applause
                for (int k : chord("G")) out.add(new Note("minecraft:block.note_block.guitar", k, .8f, "chitara"));
                out.add(new Note("minecraft:block.note_block.bell", 13, .9f, "voce"));
                out.add(new Note("minecraft:block.note_block.basedrum", 12, 1.4f, "toba"));
                out.add(new Note("minecraft:block.note_block.chime", 13, .8f, "toba"));
            }
            return out;
        }
        int bar = s / BAR, beat = s % BAR;
        boolean chorus = bar >= SONG_BARS / 2, fill = bar % 8 == 7 && beat >= 4;
        String chord = CHORDS[bar];
        int melody = MELODY_KEYS[bar][beat];
        if (melody >= 0) {
            out.add(new Note("minecraft:block.note_block.flute", melody, 2f, "voce"));
            if (chorus) out.add(new Note("minecraft:block.note_block.bell", melody, .5f, "voce"));
        }
        // Folk strum: down on 1, up on 2-and, down on 3, up on 4.
        if (beat == 0 || beat == 3 || beat == 4 || beat == 6)
            for (int k : chord(chord)) out.add(new Note("minecraft:block.note_block.guitar", k, beat % 2 == 0 ? .9f : .6f, "chitara"));
        int[] bass = bass(chord);
        if (beat == 0 || beat == 4) out.add(new Note("minecraft:block.note_block.bass", bass[0], 1.6f, "chitara"));
        if (beat == 6) out.add(new Note("minecraft:block.note_block.bass", bass[1], 1.3f, "chitara"));
        if (fill) {
            out.add(new Note("minecraft:block.note_block.snare", 8 + beat, 1.2f, "toba"));
        } else {
            if (beat == 0 || beat == 4 || (chorus && beat == 3)) out.add(new Note("minecraft:block.note_block.basedrum", 12, 1.4f, "toba"));
            if (beat == 2 || beat == 6) out.add(new Note("minecraft:block.note_block.snare", 12, 1.1f, "toba"));
        }
        if (beat % 2 == 1 || chorus) out.add(new Note("minecraft:block.note_block.hat", 14, .45f, "toba"));
        return out;
    }
}
