package ro.nibiru.events.rides;

import java.time.Duration;
import java.time.Instant;

/** The course of a round of "Busculada", from the clock: people get in, 3-2-1, ninety seconds, podium, and again. */
final class SmashRound {
    enum Phase { IDLE, LOBBY, COUNTDOWN, PLAY, PODIUM }

    static final double COUNTDOWN = 3;

    private final double lobby, play, podium;
    private Phase phase = Phase.IDLE;
    private Instant since;

    SmashRound(double lobby, double play, double podium) {
        this.lobby = lobby;
        this.play = play;
        this.podium = podium;
    }

    Phase phase() {
        return phase;
    }

    /** Seconds since the phase began. */
    double elapsed(Instant now) {
        return since == null ? 0 : Duration.between(since, now).toMillis() / 1000.0;
    }

    private double length() {
        return switch (phase) {
            case IDLE -> Double.POSITIVE_INFINITY;
            case LOBBY -> lobby;
            case COUNTDOWN -> COUNTDOWN;
            case PLAY -> play;
            case PODIUM -> podium;
        };
    }

    /** Seconds left of this phase. */
    double left(Instant now) {
        return phase == Phase.IDLE ? 0 : Math.max(0, length() - elapsed(now));
    }

    /** Seconds until somebody who waits outside can get in. */
    double wait(Instant now) {
        return switch (phase) {
            case IDLE, LOBBY -> 0;
            case COUNTDOWN -> left(now) + play + podium;
            case PLAY -> left(now) + podium;
            case PODIUM -> left(now);
        };
    }

    boolean open() {
        return phase == Phase.IDLE || phase == Phase.LOBBY;
    }

    /** One step. {@code players} sit in the cars, {@code places} is how many fit. Returns true when a new phase begins. */
    boolean update(Instant now, int players, int places) {
        Phase next = phase;
        if (phase == Phase.IDLE) {
            if (players > 0) next = Phase.LOBBY;
        } else if (phase != Phase.PODIUM && players == 0) {
            next = Phase.IDLE;
        } else if (elapsed(now) >= length() || phase == Phase.LOBBY && players >= places) {
            next = switch (phase) {
                case LOBBY -> Phase.COUNTDOWN;
                case COUNTDOWN -> Phase.PLAY;
                case PLAY -> Phase.PODIUM;
                default -> Phase.IDLE;
            };
        }
        if (next == phase) return false;
        phase = next;
        since = now;
        return true;
    }

    void reset() {
        phase = Phase.IDLE;
        since = null;
    }
}
