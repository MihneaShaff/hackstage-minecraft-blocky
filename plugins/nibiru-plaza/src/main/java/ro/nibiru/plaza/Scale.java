package ro.nibiru.plaza;

/** Two octaves of a scale in which no two notes clash (pentatonic); steps above 10 are the same notes on bells. */
final class Scale {

    private static final int[] PENTATONIC = {0, 2, 4, 7, 9};

    private Scale() {
    }

    /** The pitch of a note block sound, 0.5 to 2. */
    static float pitch(int step) {
        int s = Math.clamp(step, 0, 14);
        if (s > 10) s -= 5;
        return (float) Math.pow(2, (12 * (s / 5) + PENTATONIC[s % 5] - 12) / 12.0);
    }
}
