package ro.nibiru.skate;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Puts the board and the eight body parts where a skater has them: standing sideways, feet over the trucks, knees bent
 * (two-bone legs), arms out for balance, a hand on the deck for a grab. Pure geometry in metres around the point where
 * the wheels touch the ground; local axes are x = left, y = up, z = direction of travel.
 */
final class Pose {

    static final int BOARD = 0, TORSO = 1, HEAD = 2, ARM_L = 3, ARM_R = 4, THIGH_L = 5, SHIN_L = 6, THIGH_R = 7, SHIN_R = 8,
            HELMET = 9, PARTS = 10;
    /** One skin pixel in metres: player models are drawn at 15/16. */
    static final float PX = .9375f / 16;
    private static final float DECK = 4 / 16f, AXLE = 3 / 16f, LEG = 6 * PX, FOOT = .3f;

    final Vector3f[] at = new Vector3f[PARTS];
    final Quaternionf[] turn = new Quaternionf[PARTS];

    private final Quaternionf root = new Quaternionf();

    Pose() {
        for (int i = 0; i < PARTS; i++) {
            at[i] = new Vector3f();
            turn[i] = new Quaternionf();
        }
    }

    void set(Stance s) {
        root.identity().rotateY((float) -s.heading).rotateX((float) -s.pitch).rotateZ((float) s.roll);
        float crouch = (float) s.crouch, fall = s.fall < 0 ? 0 : (float) ease(s.fall / .35);

        // The board in the root frame.
        Quaternionf deck = new Quaternionf();
        Vector3f deckAt = new Vector3f(0, AXLE, 0);
        float feetUp = 0;
        if (s.manual) {
            deck.rotateX(-.3f);
            Vector3f rear = new Vector3f(0, .06f, -.31f);
            deckAt.sub(rear);
            deck.transform(deckAt).add(rear);
        }
        if (s.flip != null) {
            float p = (float) Math.clamp(s.flipAt, 0, 1), full = (float) (2 * Math.PI) * p;
            deck.rotateY((float) (full * s.flip.yaw)).rotateX((float) (full * s.flip.pitch)).rotateZ((float) (full * s.flip.roll));
            deckAt.y += .1f * (float) Math.sin(Math.PI * p);
            feetUp = .26f * (float) Math.sin(Math.PI * p);
        }
        if (s.grab != null) deckAt.y += .12f;
        if (fall > 0) { // the board shoots away and rolls over
            deckAt.add(.7f * fall, 0, 1.1f * fall);
            deck.rotateY(2.4f * fall);
        }
        Vector3f[] feet = new Vector3f[2]; // 0 = front
        for (int i = 0; i < 2; i++) {
            float z = i == 0 ? FOOT : -FOOT;
            feet[i] = s.flip != null || fall > 0 ? new Vector3f(0, DECK + feetUp, z)
                    : deck.transform(new Vector3f(0, DECK - AXLE, z)).add(deckAt);
        }
        if (s.switched) deck.rotateY((float) Math.PI); // the same two ends: nothing turns on the screen
        put(BOARD, deckAt, deck);

        // The body: everything leans as one around the deck, so the feet stay put.
        Quaternionf lean = new Quaternionf().rotateZ((float) (s.carve * .32 + s.balance * .4));
        if (s.manual) lean.rotateX(-.22f);
        float side = s.switched ? 1 : -1;
        Quaternionf body = new Quaternionf(lean).rotateY(side * (float) Math.PI / 2);
        Vector3f forward = body.transform(new Vector3f(0, 0, 1)); // where the chest points
        Vector3f hip = lean.transform(new Vector3f(0, .66f - .3f * crouch, s.push >= 0 ? .1f : 0)).add(0, DECK, 0);
        hip.add(new Vector3f(forward).mul(-.16f * crouch));

        if (s.push >= 0 && s.fall < 0) feet[1] = stroke((float) s.push, forward);

        Quaternionf chest = new Quaternionf(body).rotateY(-side * .35f).rotateX(.16f + .75f * crouch);
        Vector3f neck = chest.transform(new Vector3f(0, 12 * PX, 0)).add(hip);
        Quaternionf face = new Quaternionf(lean).rotateY(side * .3f).rotateX(.1f);
        Quaternionf down = fall > 0 ? new Quaternionf().rotateX(1.45f * fall) : null; // onto the chest, forwards

        place(TORSO, chest.transform(new Vector3f(0, 6 * PX, 0)).add(hip), chest, down);
        place(HEAD, face.transform(new Vector3f(0, 4 * PX, 0)).add(neck), face, down);
        // The helmet model is 10 wide around (8, 3..8, 8) and looks to -z.
        place(HELMET, face.transform(new Vector3f(0, (4 + 1.5f + 5) * PX, 0)).add(neck), new Quaternionf(face).rotateY((float) Math.PI), down);

        for (int arm = 0; arm < 2; arm++) {
            int left = arm == 0 ? 1 : -1;
            Vector3f shoulder = chest.transform(new Vector3f(left * 6 * PX, 10 * PX, 0)).add(hip);
            Vector3f to;
            if (fall > 0) {
                to = chest.transform(new Vector3f(left * .5f, 1, .2f));
            } else if (s.grab != null && hand(s.grab, side) == left) {
                float z = s.grab == Trick.NOSEGRAB ? .5f : s.grab == Trick.TAILGRAB ? -.5f : 0;
                to = new Vector3f(deckAt).add(new Vector3f(forward).mul(.16f)).add(0, .04f, z).sub(shoulder);
            } else {
                double out = Math.toRadians(14 + 62 * s.arms) + (s.balance + s.carve * .4) * .5 * left * side;
                to = body.transform(new Vector3f((float) (left * Math.sin(out)), (float) -Math.cos(out), .25f * (1 - (float) s.arms)));
            }
            to.normalize();
            place(arm == 0 ? ARM_L : ARM_R, new Vector3f(to).mul(4 * PX).add(shoulder), along(to, forward), down);

            // Left leg in front for a regular stance, right leg in front when switched.
            Vector3f joint = body.transform(new Vector3f(left * 2 * PX, 0, 0)).add(hip);
            Vector3f foot = feet[(left == 1) == (side < 0) ? 0 : 1];
            leg(arm == 0 ? THIGH_L : THIGH_R, joint, foot, forward, down);
        }
    }

    /** The back foot leaves the board, sweeps the ground beside it and steps back on. */
    private static Vector3f stroke(float p, Vector3f forward) {
        float down = (float) ease(Math.min(p / .15, 1)) * (float) ease(Math.min((1 - p) / .25, 1));
        float z = p < .15f ? -FOOT + (.25f + FOOT) * p / .15f : p < .65f ? .25f - .85f * (p - .15f) / .5f
                : -.6f + (.6f - FOOT) * (p - .65f) / .35f;
        float lift = p > .65f ? .12f * (float) Math.sin(Math.PI * (p - .65) / .35) : 0;
        return new Vector3f(forward).mul(.24f * down).add(0, DECK * (1 - down) + lift, z);
    }

    private static int hand(Trick grab, float side) {
        boolean front = grab == Trick.MELON || grab == Trick.NOSEGRAB;
        return front == side < 0 ? 1 : -1;
    }

    private void leg(int thigh, Vector3f joint, Vector3f foot, Vector3f forward, Quaternionf down) {
        Vector3f line = new Vector3f(foot).sub(joint);
        float d = Math.min(line.length(), 2 * LEG * .995f);
        line.normalize();
        Vector3f bend = new Vector3f(forward).sub(new Vector3f(line).mul(line.dot(forward))).normalize();
        Vector3f knee = new Vector3f(line).mul(d / 2).add(bend.mul((float) Math.sqrt(LEG * LEG - d * d / 4))).add(joint);
        Vector3f end = new Vector3f(line).mul(d).add(joint);
        Vector3f upper = new Vector3f(knee).sub(joint).normalize(), lower = new Vector3f(end).sub(knee).normalize();
        place(thigh, new Vector3f(joint).add(knee).mul(.5f), along(upper, forward), down);
        place(thigh + 1, new Vector3f(knee).add(end).mul(.5f), along(lower, forward), down);
    }

    /** A limb that hangs down {@code to}, its front towards {@code forward}. */
    private static Quaternionf along(Vector3f to, Vector3f forward) {
        Vector3f y = new Vector3f(to).negate();
        Vector3f z = new Vector3f(forward).sub(new Vector3f(y).mul(y.dot(forward)));
        if (z.lengthSquared() < 1e-4f) z.set(0, 1, 0).sub(new Vector3f(y).mul(y.y));
        z.normalize();
        return new Quaternionf().setFromNormalized(new Matrix3f(new Vector3f(y).cross(z), y, z));
    }

    private void place(int part, Vector3f where, Quaternionf rotation, Quaternionf down) {
        if (down != null) {
            down.transform(where).add(0, .16f, 0);
            rotation = new Quaternionf(down).mul(rotation);
        }
        put(part, where, rotation);
    }

    private void put(int part, Vector3f where, Quaternionf rotation) {
        root.transform(where, at[part]);
        root.mul(rotation, turn[part]);
    }

    private static double ease(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
