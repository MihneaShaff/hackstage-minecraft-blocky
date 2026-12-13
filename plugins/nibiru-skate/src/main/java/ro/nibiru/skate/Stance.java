package ro.nibiru.skate;

/** What a skater looks like at one moment, for {@link Pose}. Players fill it from their {@link Board}, NPCs from their path. */
final class Stance {
    double heading, pitch, roll;
    boolean switched;
    /** 0 = tall, 1 = deep. */
    double crouch;
    /** Lean into a turn and wobble on a grind, -1 (left) .. 1 (right). */
    double carve, balance;
    /** Push stroke 0..1, or -1. */
    double push = -1;
    /** Arms out: 0 relaxed, 1 wide. */
    double arms;
    boolean manual;
    Trick flip, grab;
    double flipAt;
    /** Seconds since the fall, or -1. */
    double fall = -1;

    void from(Board b, double dt) {
        heading = b.heading;
        pitch = b.pitch;
        roll = b.roll;
        switched = b.switched;
        carve = b.carve;
        balance = b.mode == Board.Mode.GRIND || b.manual ? b.balance : 0;
        push = b.push;
        manual = b.manual;
        flip = b.flip;
        flipAt = b.flipTime / Trick.FLIP_TIME;
        grab = b.grab;
        fall = b.mode == Board.Mode.BAIL ? b.bailTime : -1;
        boolean air = b.mode == Board.Mode.AIR;
        double want = b.grab != null ? 1 : b.charge > 0 ? .35 + .65 * b.charge
                : air ? .55 : b.mode == Board.Mode.GRIND ? .5 : b.push >= 0 ? .1 : .25 + Math.min(.3, Math.abs(b.pitch) * .4);
        ease(want, b.charge > 0 ? .75 : air || b.mode == Board.Mode.GRIND || b.manual ? 1 : .25 + .4 * Math.abs(b.carve), dt);
    }

    void ease(double crouchTo, double armsTo, double dt) {
        double k = Math.min(1, dt * 10);
        crouch += (crouchTo - crouch) * k;
        arms += (armsTo - arms) * k;
    }
}
