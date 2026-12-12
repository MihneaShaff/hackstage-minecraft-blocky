package ro.nibiru.events.hypeplay;

import java.util.concurrent.ThreadLocalRandom;

/** Milliseconds since the start of one game, driven by EventClock. Inputs are left/right clicks. */
final class Round {
    enum Game { REACTION, MEMORY, SPRINT, HOOP, CLAW, FOOTBALL, DANCE, CONSOLE, PHOTO, PRIZES, BOARD, VR }

    final Game game;
    final double beat;
    final long duration;
    private final int pattern;
    private final int start;
    private int lastSlot = -1;
    private long lastClick = -1000;
    private boolean ended;
    int score;
    int attempts;
    String result = "";

    Round(Game game, double beat) {
        this.game = game;
        this.beat = beat;
        pattern = ThreadLocalRandom.current().nextInt();
        start = ThreadLocalRandom.current().nextInt(1600, 4400);
        duration = switch (game) {
            case REACTION -> start + 1200;
            case MEMORY -> 13000;
            case HOOP -> 16000;
            case CLAW -> 10000;
            case DANCE -> Math.round(beat * 19);
            case PHOTO -> 3100;
            case FOOTBALL -> 30000;
            default -> 8000;
        };
    }

    boolean done(long t) {
        return ended || t >= duration;
    }

    static int position(long t) {
        return (int) Math.round(10 - Math.abs(t % 2000 - 1000) / 100.0);
    }

    static int prize(int error) {
        return error == 0 ? 100 : error == 1 ? 30 : 0;
    }

    static boolean goal(boolean left, boolean opponentLeft) {
        return left != opponentLeft;
    }

    static int shot(int error, boolean aimed) {
        return aimed && error <= 1 ? error == 0 ? 3 : 2 : 0;
    }

    static int points(int score, int max) {
        return score <= 0 || max <= 0 ? 0 : Math.max(1, (int) Math.round(Math.min(100, score) * max / 100.0));
    }

    private boolean left(int step) {
        return (pattern & (1 << step)) != 0;
    }

    private String arrow(int step) {
        return left(step) ? "←" : "→";
    }

    private int danceSlot(long t) {
        return (int) Math.floor(t / beat / 2);
    }

    int target() {
        return 2 + Math.floorMod(pattern >> (attempts * 3), 7);
    }

    private String meter(long t) {
        StringBuilder bar = new StringBuilder();
        for (int i = 0; i <= 10; i++) {
            if (i == position(t)) bar.append(i == target() ? "<green>◆</green>" : "<gold>◆</gold>");
            else bar.append(i == target() ? "<aqua>O</aqua>" : "-");
        }
        return bar.toString();
    }

    String cue(long t) {
        int seconds = (int) Math.ceil((duration - t) / 1000.0);
        return switch (game) {
            case REACTION -> t < start ? "Asteapta..." : "<green>ACUM!</green>";
            case MEMORY -> t < 4000 ? "Retine: " + arrow((int) (t / 800)) + "  " + (1 + t / 800) + "/5"
                    : "Repeta cu click: " + attempts + "/5";
            case SPRINT -> "Click rapid! " + attempts + " / " + seconds + "s";
            case HOOP -> "Scor " + score + "  " + meter(t) + "  " + attempts + "/5 " + result;
            case CLAW -> "Prinde O " + meter(t) + "  " + seconds + "s";
            case CONSOLE -> "Combo " + arrow(attempts) + "  " + score + "  " + seconds + "s";
            case DANCE -> {
                int slot = danceSlot(t);
                yield slot >= 9 ? "Final!" : slot == lastSlot ? result :
                        arrow(slot) + (Math.abs(t / beat - (slot * 2 + 1)) <= 0.42 ? " <green>ACUM!</green>" : " ...");
            }
            case PHOTO -> "Poza! " + Math.min(3, seconds) + "  SHIFT = poza jos";
            default -> "";
        };
    }

    void click(long t, boolean isLeft, boolean aimed) {
        if (done(t) || t < 0 || t - lastClick < 75) return;
        lastClick = t;
        switch (game) {
            case REACTION -> {
                score = t < start ? 0 : Math.max(0, 120 - (int) (t - start) / 8);
                result = t < start ? "Prea devreme" : (t - start) + " ms";
                ended = true;
            }
            case MEMORY -> {
                if (t < 4000) return;
                if (isLeft == left(attempts)) score += 20;
                else ended = true;
                if (++attempts >= 5) ended = true;
            }
            case SPRINT -> score = ++attempts * 2;
            case CONSOLE -> {
                score = Math.max(0, score + (isLeft == left(attempts) ? 5 : -5));
                attempts++;
            }
            case HOOP -> {
                int basket = shot(Math.abs(position(t) - target()), aimed);
                score += basket;
                result = basket == 0 ? "Ratat" : "+" + basket;
                if (++attempts == 5) ended = true;
            }
            case CLAW -> {
                score = prize(Math.abs(position(t) - target()));
                result = score == 100 ? "Premiu rar!" : score > 0 ? "Prins!" : "Ratat";
                ended = true;
            }
            case DANCE -> {
                int slot = danceSlot(t);
                if (slot >= 9 || slot == lastSlot) return;
                lastSlot = slot;
                boolean hit = left(slot) == isLeft && Math.abs(t / beat - (slot * 2 + 1)) <= 0.42;
                if (hit) score += 12;
                result = hit ? "<green>Super!</green>" : "Ratat";
            }
            default -> { }
        }
    }

    int percent() {
        return switch (game) {
            case HOOP -> score * 100 / 15;
            case FOOTBALL -> score * 100 / 3;
            default -> score;
        };
    }
}
