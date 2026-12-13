package ro.nibiru.skate;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Skateboard physics on the {@link Park}. No Bukkit and no ticks: {@link #advance} takes real seconds and works in fixed
 * steps of 1/120 s, so a slow server changes nothing about the ride. Angles are radians, yaw as in Minecraft
 * (0 = south, growing clockwise); the board always rolls forward: when it starts to roll back, the heading turns around
 * and {@link #switched} flips, which looks the same because a deck has two equal ends.
 */
final class Board {

    enum Mode { GROUND, AIR, GRIND, BAIL }

    enum Happening { POP, LAUNCH, LAND, FLIP, GRAB, GRIND, MANUAL, BUMP, BAIL, RESPAWN }

    /** {@code value}: impact speed for LAND, airtime for nothing else; {@code text} tells the player about a bail. */
    record Event(Happening what, Trick trick, double value, String text) {
    }

    static final double STEP = 1 / 120.0, GRAVITY = 13, TOP_SPEED = 14, PUSH_SPEED = 7.5;
    /** A click is one kick: up to this much speed, at most one every {@link #KICK_GAP} seconds of game time. */
    static final double KICK = 2.2, KICK_GAP = .28, KICK_WAIT = .2;
    private static final double SAFE_IMPACT = 11, GRIND_REACH = .5;

    private final Park park;
    private final RandomGenerator random;
    /** Protection: pads take a harder landing, a helmet gets you back on your feet faster. */
    boolean pads, helmet;

    Mode mode = Mode.GROUND;
    double x, y, z, heading;
    /** Speed along the surface or rail; in the air the velocity is in vx, vy, vz. */
    double speed, vx, vy, vz;
    boolean switched;
    /** Board tilt: nose up and left side up. */
    double pitch, roll;
    /** 0..1 while SPACE is held on the ground. */
    double charge;
    /** Push stroke 0..1, or -1 while not pushing. */
    double push = -1;
    /** Turning effort -1 (left) .. 1 (right), for the rider's lean. */
    double carve;
    /** Balance on a grind or manual, falls at -1 and 1. */
    double balance;
    boolean manual;
    Trick flip, grab, grind;
    double flipTime, airTime, bailTime, spun;

    private double leftOver, balanceSpeed, viewOffset, lastView = Double.NaN;
    private boolean charging, jumpWas, forwardWas, backWas, forwardFresh, backFresh, vert, transfer;
    private double latePop, grabHeld, holdTime;
    private Park.Rail rail, lastRail;
    private double railAt, railDir, railCooldown, kickWait, kickQueued;
    private double safeX, safeZ, safeHeading, safeClock;
    private final List<Event> events = new ArrayList<>();

    Board(Park park, RandomGenerator random, double x, double z, double headingDegrees) {
        this.park = park;
        this.random = random;
        place(x, z, Math.toRadians(headingDegrees));
        safeX = x;
        safeZ = z;
        safeHeading = heading;
    }

    private void place(double x, double z, double heading) {
        this.x = x;
        this.z = z;
        this.heading = heading;
        y = park.height(x, z);
        mode = Mode.GROUND;
        speed = vx = vy = vz = charge = balance = spun = airTime = 0;
        charging = manual = false;
        flip = grab = grind = null;
        rail = null;
        push = -1;
        lastView = Double.NaN;
        viewOffset = 0;
        tilt(1);
    }

    /**
     * A mouse click: one kick on the flat, like a few strokes of W. A click in the air is kept for a moment, so a kick
     * right before the landing still counts; faster clicks change nothing, so spam can't go past W's speed.
     */
    void kick() {
        kickQueued = KICK_WAIT;
    }

    /** Moves by {@code seconds} of real time and returns what happened, in order. */
    List<Event> advance(double seconds, Controls in) {
        events.clear();
        leftOver += Math.min(seconds, .5);
        while (leftOver >= STEP) {
            leftOver -= STEP;
            step(in);
        }
        return List.copyOf(events);
    }

    /** Turn the view made since the last call because of A and D, in degrees: the camera may follow it. */
    double takeTurn() {
        double t = turned;
        turned = 0;
        return Math.toDegrees(t);
    }

    private double turned;

    private void step(Controls in) {
        boolean press = in.jump() && !jumpWas, release = !in.jump() && jumpWas;
        jumpWas = in.jump();
        if (in.forward() != forwardWas) forwardFresh = in.forward();
        if (in.back() != backWas) backFresh = in.back();
        forwardWas = in.forward();
        backWas = in.back();
        railCooldown -= STEP;
        kickWait -= STEP;
        kickQueued -= STEP;
        if (flip != null && (flipTime += STEP) >= Trick.FLIP_TIME) flip = null;
        switch (mode) {
            case GROUND -> ground(in, press, release);
            case AIR -> air(in, press, release);
            case GRIND -> grind(in, press);
            case BAIL -> bailing();
        }
    }

    // ------------------------------------------------------------------ ground

    private void ground(Controls in, boolean press, boolean release) {
        if (press) charging = true;
        charge = charging ? Math.min(1, charge + STEP / .4) : 0;

        steer(in);
        double dx = -Math.sin(heading), dz = Math.cos(heading);
        double s = park.slope(x, z, dx, dz), cos = 1 / Math.sqrt(1 + s * s), sin = s * cos;
        double across = park.slope(x, z, -dz, dx); // uphill to the right
        // Gravity also pulls the nose down the slope, so nobody can roll along a wall forever.
        heading -= across / Math.sqrt(1 + across * across) * GRAVITY * .28 / Math.max(speed, 3) * STEP;

        double a = -GRAVITY * sin;
        boolean wantManual = speed > 1.2 && (in.sprint() || in.forward() && in.back()) && Math.abs(s) < .5;
        if (wantManual != manual) {
            manual = wantManual;
            balance(manual);
            if (manual) happen(Happening.MANUAL, Trick.MANUAL, 0, null);
        }
        if (manual) {
            if (!keepBalance(in, 1)) return;
        } else if (in.back()) {
            a -= speed > .05 ? 9 : 0;
            if (speed < .15 && Math.abs(a) < 12 && Math.abs(s) < .3) {
                speed = 0;
                a = 0;
            }
        } else if (in.forward()) {
            double bend = bend(dx, dz);
            if (Math.abs(s) > .12 || bend > .05) {
                a += Math.min(5, .8 * Math.max(0, bend) * speed * speed); // pumping through the curve
                if (speed < 2 && Math.abs(s) < .4) a += 4;
            } else if (speed < PUSH_SPEED) {
                a += 5.5 * (1 - speed / (PUSH_SPEED * 1.15));
            }
        }
        // The stroke is only for the eyes; the force above is even.
        push = in.forward() && !in.back() && !charging && speed < PUSH_SPEED && Math.abs(s) < .12
                ? (push < 0 ? 0 : (push + STEP / .75) % 1) : push > 0 && push < .95 ? push + STEP / .4 : -1;

        if (kickQueued > 0 && kickWait <= 0 && !manual && !charging && !in.back() && Math.abs(s) < .12 && speed < PUSH_SPEED) {
            speed = Math.min(PUSH_SPEED, speed + KICK * (1 - speed / (PUSH_SPEED * 1.15)));
            kickWait = KICK_GAP;
            kickQueued = 0;
            if (push < 0) push = .001;
        }
        double drag = .2 + .004 * speed * speed;
        if (speed == 0 && Math.abs(a) < .6) a = 0;
        speed += a * STEP;
        speed = speed > 0 ? Math.max(0, speed - drag * STEP) : Math.min(0, speed + drag * STEP);
        speed = Math.min(speed, TOP_SPEED);
        if (speed < 0) turnAround();
        dx = -Math.sin(heading);
        dz = Math.cos(heading);

        if (charging && (release || !in.jump())) {
            pop(dx, dz);
            return;
        }

        double go = speed * (speed > 0 && s != 0 ? cos : 1) * STEP;
        double nx = x + dx * go, nz = z + dz * go;
        if (!park.free(nx, nz, y) || park.height(nx, nz) - y > .34) {
            bump();
            return;
        }
        double h = park.height(nx, nz), drop = y - h;
        double rise = park.slope(x, z, dx, dz);
        x = nx;
        z = nz;
        if (drop > .3 || leavesGround(dx, dz, rise, h)) {
            double flat = speed / Math.sqrt(1 + rise * rise);
            vx = dx * flat;
            vz = dz * flat;
            vy = drop > .3 ? Math.min(0, flat * rise) : flat * rise;
            if (drop <= .3) y = h;
            launch(rise, in);
            happen(Happening.LAUNCH, null, 0, null);
            return;
        }
        y = h;
        tilt(STEP * 14);
        safeClock += STEP;
        if (safeClock > .5 && Math.abs(rise) < .05 && Math.abs(across) < .05 && park.material(x, z) == park.floor) {
            safeClock = 0;
            safeX = x;
            safeZ = z;
            safeHeading = heading;
        }
    }

    /** The rider rolls backwards: call the other end of the board the nose. Nothing moves on the screen. */
    private void turnAround() {
        speed = -speed;
        heading += Math.PI;
        switched = !switched;
        pitch = -pitch;
        roll = -roll;
        viewOffset = Double.NaN;
    }

    /** A and D turn the board; moving the mouse away from the direction of travel turns it too, moving back does not. */
    private void steer(Controls in) {
        double want = (in.right() ? 1 : 0) - (in.left() ? 1 : 0);
        double rate = speed < .4 ? 2.6 : 2.5 - Math.min(1, speed / TOP_SPEED) * .7;
        if (manual) rate *= .4;
        double turn = want * rate * STEP;
        if (!Double.isNaN(in.view())) {
            double d = wrap(Math.toRadians(in.view()) - heading);
            if (Double.isNaN(lastView) || Double.isNaN(viewOffset) || want != 0) viewOffset = d;
            else if (viewOffset * d <= 0) viewOffset = 0;
            else if (Math.abs(d) < Math.abs(viewOffset)) viewOffset = d;
            lastView = in.view();
            if (want == 0 && !manual) turn = clamp((d - viewOffset) * 7, 2.8) * STEP;
        }
        heading = wrap(heading + turn);
        if (want != 0) turned += turn;
        carve += (clamp(turn / STEP / 2.2, 1) * Math.min(1, speed / 4) - carve) * Math.min(1, STEP * 8);
    }

    /** How much the surface curves upwards ahead of the board, per metre. */
    private double bend(double dx, double dz) {
        return (park.slope(x + dx * .5, z + dz * .5, dx, dz) - park.slope(x - dx * .5, z - dz * .5, dx, dz));
    }

    /** True if the ground falls away faster than gravity can pull the board down. */
    private boolean leavesGround(double dx, double dz, double rise, double h) {
        if (speed < 1.6) return false;
        double flat = speed / Math.sqrt(1 + rise * rise), up = flat * rise;
        for (double t : new double[]{.03, .07, .13}) {
            double ax = x + dx * flat * t, az = z + dz * flat * t;
            if (!park.free(ax, az, h + up * t)) return false;
            double gap = h + up * t - GRAVITY / 2 * t * t - park.height(ax, az);
            if (gap < (t > .1 ? .13 : -.008)) return false;
        }
        return true;
    }

    private void pop(double dx, double dz) {
        double rise = park.slope(x, z, dx, dz), flat = speed / Math.sqrt(1 + rise * rise);
        vx = dx * flat;
        vz = dz * flat;
        vy = flat * rise + 3.4 + 2.5 * charge;
        launch(0, Controls.NONE);
        latePop = 0;
        happen(Happening.POP, Trick.OLLIE, 0, null);
    }

    /** Off a steep wall without W the rider comes back down into the ramp; with W they carry over onto the deck. */
    private void launch(double rise, Controls in) {
        mode = Mode.AIR;
        airTime = spun = 0;
        grabHeld = 0;
        latePop = charging ? .16 : 0;
        forwardFresh = backFresh = false;
        manual = false;
        push = -1;
        transfer = in.forward();
        vert = rise > 1.3 && !transfer;
        if (vert) {
            double dx = -Math.sin(heading), dz = Math.cos(heading);
            // Keep only the part of the speed that runs along the lip, and drift a little back over the ramp.
            double ax = park.slope(x - dx * .3, z - dz * .3, 1, 0), az = park.slope(x - dx * .3, z - dz * .3, 0, 1);
            double n = Math.hypot(ax, az);
            if (n > .1) {
                ax /= n;
                az /= n;
                double up = vx * ax + vz * az;
                vx -= (up + .45) * ax;
                vz -= (up + .45) * az;
            }
        } else if (vy > 3) {
            aim();
        }
    }

    /** Too fast for the landing? Shorten the jump (by 40% at most) so it ends on the slope behind the gap, not past it. */
    private void aim() {
        for (double k = 1; k >= .6; k -= .05) {
            if (impact(vx * k, vz * k) < SAFE_IMPACT * .75) {
                vx *= k;
                vz *= k;
                return;
            }
        }
    }

    /** How hard a jump with this flat speed ends. */
    private double impact(double vx, double vz) {
        double px = x, py = y, pz = z, up = vy;
        for (double t = 0; t < 4; t += .02) {
            px += vx * .02;
            pz += vz * .02;
            up -= GRAVITY * .02;
            py += up * .02;
            if (!park.free(px, pz, py)) return 99;
            if (py > park.height(px, pz) || up > 0) continue;
            double gx = park.slope(px, pz, 1, 0), gz = park.slope(px, pz, 0, 1);
            return (vx * gx - up + vz * gz) / Math.sqrt(1 + gx * gx + gz * gz);
        }
        return 99;
    }

    // ------------------------------------------------------------------ air

    private void air(Controls in, boolean press, boolean release) {
        airTime += STEP;
        if (latePop > 0 && charging) {
            latePop -= STEP;
            if (release || !in.jump()) {
                vy += 1.6 + 2 * charge;
                latePop = 0;
                happen(Happening.POP, Trick.OLLIE, 0, null);
            }
        }
        if (latePop <= 0) {
            charging = false;
            charge = Math.max(0, charge - STEP * 5);
        }

        if (press && flip == null && grab == null) {
            flip = in.left() ? Trick.HEELFLIP : in.right() ? Trick.TRE_FLIP : in.back() ? Trick.SHOVE_IT
                    : in.forward() ? Trick.IMPOSSIBLE : Trick.KICKFLIP;
            flipTime = 0;
            backFresh = forwardFresh = false;
            happen(Happening.FLIP, flip, 0, null);
        }
        boolean wantGrab = flip == null && airTime > .08 && (in.forward() && forwardFresh || in.back() && backFresh);
        grabHeld = wantGrab ? grabHeld + STEP : 0;
        if (grab == null && grabHeld > .1) {
            grab = in.forward() ? in.sprint() ? Trick.NOSEGRAB : Trick.MELON : in.sprint() ? Trick.TAILGRAB : Trick.INDY;
            happen(Happening.GRAB, grab, 0, null);
        } else if (grab != null && !wantGrab) {
            grab = null;
        }

        double want = (in.right() ? 1 : 0) - (in.left() ? 1 : 0);
        double ground = park.height(x, z);
        if (Double.isNaN(ground)) ground = y - 5;
        if (want != 0 && flip == null) {
            spin += (want * 7.2 - spin) * Math.min(1, STEP * 12);
        } else {
            spin *= Math.max(0, 1 - STEP * 9);
            // A little help before landing: the nearer end of the board swings towards where the rider flies.
            double flat = Math.hypot(vx, vz);
            if (vy < 0 && flat > 1) {
                double off = wrap(Math.atan2(-vx, vz) - heading);
                if (Math.abs(off) > Math.PI / 2) off = wrap(off + Math.PI);
                if (Math.abs(off) < 1.1) heading = wrap(heading + clamp(off * 6, 3.4) * STEP);
            }
        }
        heading = wrap(heading + spin * STEP);
        spun += spin * STEP;
        carve += (clamp(spin / 7, 1) - carve) * Math.min(1, STEP * 8);

        double oldY = y, oldGround = ground;
        vy -= GRAVITY * STEP;
        double nx = x + vx * STEP, nz = z + vz * STEP, ny = y + vy * STEP;
        if (!park.free(nx, nz, ny) || park.height(nx, nz) - oldGround > .5 && park.height(nx, nz) > ny + .3) {
            // The side of a wall, a fence or the edge of the park.
            double hit = Math.hypot(vx, vz);
            vx *= -.25;
            vz *= -.25;
            if (hit > 7) {
                bail("Ai intrat in zid!");
                return;
            }
            happen(Happening.BUMP, null, hit, null);
            nx = x;
            nz = z;
            if (!park.free(nx, nz, ny)) {
                respawn();
                return;
            }
        }
        x = nx;
        z = nz;
        y = ny;
        if (catchRail(oldY, in)) return;
        double h = park.height(x, z);
        if (y <= h) {
            if (airTime < .07 && vy > 0) y = h; // still brushing the lip it left
            else land(h);
            if (mode != Mode.AIR) return;
        }
        // Above a ramp the board lines up with it, so it touches down with all four wheels.
        double dx = -Math.sin(heading), dz = Math.cos(heading);
        double near = vert ? 1 : clamp(1 - (y - h) / 3, 1), k = Math.min(1, STEP * (vert ? 5 : 3.5));
        if (near > 0) {
            pitch += (Math.atan(park.slope(x, z, dx, dz)) - pitch) * k * near;
            roll += (Math.atan(park.slope(x, z, dz, -dx)) - roll) * k * near;
        } else {
            pitch -= pitch * k * .5;
            roll -= roll * k * .5;
        }
        if (airTime > 8) respawn();
    }

    private double spin;

    private void land(double h) {
        double gx = park.slope(x, z, 1, 0), gz = park.slope(x, z, 0, 1), len = Math.sqrt(1 + gx * gx + gz * gz);
        double into = -(vx * -gx + vy + vz * -gz) / len; // speed into the surface
        if (into < 0) into = 0;
        double tx = vx + into * -gx / len, ty = vy + into / len, tz = vz + into * -gz / len;
        double along = Math.sqrt(tx * tx + ty * ty + tz * tz), flat = Math.hypot(tx, tz);
        y = h;
        if (into > SAFE_IMPACT + (pads ? 3 : 0)) {
            bail("Prea tare! Cauta o panta pentru aterizare.");
            return;
        }
        if (flip != null && flipTime < Trick.FLIP_TIME * .8) {
            bail("Placa nu s-a intors pana la capat.");
            return;
        }
        if (grab != null) {
            bail("Da drumul la placa inainte sa aterizezi.");
            return;
        }
        double off = 0;
        if (along > 1.5 && flat > .6) {
            double travel = Math.atan2(-tx, tz);
            off = wrap(travel - heading);
            if (Math.abs(off) > Math.PI / 2) {
                heading = wrap(heading + Math.PI);
                switched = !switched;
                pitch = -pitch;
                roll = -roll;
                off = wrap(travel - heading);
            }
            if (Math.abs(off) > Math.toRadians(52)) {
                bail("Ai aterizat de-a latul.");
                return;
            }
            heading = travel;
        } else {
            along = 0;
        }
        mode = Mode.GROUND;
        flip = null;
        speed = along * (1 - .25 * Math.abs(off));
        spin = 0;
        viewOffset = Double.NaN;
        safeClock = 0;
        happen(Happening.LAND, null, into, Math.abs(off) < .16 ? "perfect" : null);
    }

    // ------------------------------------------------------------------ rails

    private boolean catchRail(double oldY, Controls in) {
        if (vy > .6 || airTime < .12 || flip != null && flipTime < Trick.FLIP_TIME * .75) return false;
        for (Park.Rail r : park.rails) {
            if (r == lastRail && railCooldown > 0) continue;
            double start = 0;
            for (int i = 0; i + 1 < r.points().length; i++) {
                double[] a = r.points()[i], b = r.points()[i + 1];
                double lx = b[0] - a[0], lz = b[2] - a[2], len = Math.hypot(lx, lz);
                double t = ((x - a[0]) * lx + (z - a[2]) * lz) / (len * len);
                if (t < 0 || t > 1) {
                    start += len;
                    continue;
                }
                double top = a[1] + (b[1] - a[1]) * t;
                double side = Math.hypot(x - a[0] - lx * t, z - a[2] - lz * t);
                double along = (vx * lx + vz * lz) / len, flat = Math.hypot(vx, vz);
                boolean line = Math.abs(along) > (r.coping() ? 2.4 : 1.5) && Math.abs(along) / flat > (r.coping() ? .8 : .45);
                if (side < GRIND_REACH && line && oldY >= top - .12 && y <= top + .1) {
                    rail = lastRail = r;
                    railAt = start + len * t;
                    railDir = Math.signum(along);
                    speed = Math.max(Math.abs(along), flat * .85);
                    startGrind(lx / len * railDir, lz / len * railDir, in);
                    return true;
                }
                start += len;
            }
        }
        return false;
    }

    private void startGrind(double dx, double dz, Controls in) {
        double off = Math.abs(wrap(Math.atan2(-dx, dz) - heading));
        boolean acrossRail = off > Math.toRadians(50) && off < Math.toRadians(130);
        grind = acrossRail ? Trick.BOARDSLIDE : in.back() ? Trick.FIVE_O : in.forward() && forwardFresh ? Trick.NOSEGRIND : Trick.FIFTY;
        if (!acrossRail) {
            if (off > Math.PI / 2) {
                switched = !switched;
            }
            heading = Math.atan2(-dx, dz);
        }
        mode = Mode.GRIND;
        flip = grab = null;
        vert = false;
        spin = 0;
        roll = 0;
        balance(true);
        onRail();
        happen(Happening.GRIND, grind, 0, null);
    }

    /** Puts the board on the rail at {@link #railAt}; false past its end. */
    private boolean onRail() {
        double at = railAt;
        double[][] p = rail.points();
        if (at < 0) return false;
        for (int i = 0; i + 1 < p.length; i++) {
            double len = Math.hypot(p[i + 1][0] - p[i][0], p[i + 1][2] - p[i][2]);
            if (at <= len) {
                double t = at / len;
                x = p[i][0] + (p[i + 1][0] - p[i][0]) * t;
                y = p[i][1] + (p[i + 1][1] - p[i][1]) * t;
                z = p[i][2] + (p[i + 1][2] - p[i][2]) * t;
                railSlope = (p[i + 1][1] - p[i][1]) / len * railDir;
                railX = (p[i + 1][0] - p[i][0]) / len * railDir;
                railZ = (p[i + 1][2] - p[i][2]) / len * railDir;
                return true;
            }
            at -= len;
        }
        return false;
    }

    private double railSlope, railX, railZ;

    private void grind(Controls in, boolean press) {
        if (!keepBalance(in, 1.15)) return;
        speed += (-GRAVITY * railSlope * .8 - .9) * STEP;
        railAt += speed * railDir / Math.sqrt(1 + railSlope * railSlope) * STEP;
        double tip = grind == Trick.FIVE_O ? .3 : grind == Trick.NOSEGRIND ? -.3 : 0;
        double want = grind == Trick.BOARDSLIDE ? 0 : Math.atan(railSlope) + tip;
        pitch += (want - pitch) * Math.min(1, STEP * 14);
        boolean on = speed > .5 && onRail();
        if (on && !press) return;
        vx = railX * speed;
        vz = railZ * speed;
        vy = press ? 4.4 : Math.min(0, speed * railSlope);
        if (!on) { // off the end: a little forward, so the wheels clear the rail
            x += railX * .06;
            z += railZ * .06;
        }
        boolean stalled = speed <= .5;
        rail = null;
        grind = null;
        railCooldown = .45;
        launch(0, Controls.NONE);
        latePop = 0;
        charging = false;
        if (stalled) { // step down beside the rail instead of hanging on it
            vx += -railZ * 1.4;
            vz += railX * 1.4;
        }
        if (press) happen(Happening.POP, Trick.OLLIE, 0, null);
        else happen(Happening.LAUNCH, null, 0, null);
    }

    // ------------------------------------------------------------------ balance

    private void balance(boolean start) {
        balance = start ? (random.nextBoolean() ? .12 : -.12) : 0;
        balanceSpeed = 0;
        holdTime = 0;
    }

    /** Tips over faster and faster; A and D push it back. Returns false after a fall. */
    private boolean keepBalance(Controls in, double hard) {
        holdTime += STEP;
        double want = (in.right() ? 1 : 0) - (in.left() ? 1 : 0);
        balanceSpeed += (balance * (2.2 + holdTime * .5) * hard + want * 4.2 - balanceSpeed * .9) * STEP;
        balance += balanceSpeed * STEP;
        if (Math.abs(balance) < 1) return true;
        bail("Ai pierdut echilibrul. Tine-l cu A si D.");
        return false;
    }

    // ------------------------------------------------------------------ falls

    private void bump() {
        if (speed > 6.5) {
            bail("Ai intrat in bordura!");
            return;
        }
        if (speed > 1) happen(Happening.BUMP, null, speed, null);
        speed = speed > 1 ? -speed * .3 : 0;
        if (speed < 0) turnAround();
    }

    private void bail(String why) {
        if (mode == Mode.GROUND || mode == Mode.GRIND) {
            vx = -Math.sin(heading) * speed;
            vz = Math.cos(heading) * speed;
            vy = 1.5;
        } else {
            vy = 2;
        }
        mode = Mode.BAIL;
        bailTime = 0;
        flip = grab = grind = null;
        rail = null;
        manual = charging = false;
        charge = speed = spin = 0;
        push = -1;
        happen(Happening.BAIL, null, 0, why);
    }

    private void bailing() {
        bailTime += STEP;
        double slow = Math.max(0, 1 - STEP * 2.5), h = park.height(x, z);
        vx *= slow;
        vz *= slow;
        vy -= GRAVITY * STEP;
        double nx = x + vx * STEP, nz = z + vz * STEP;
        if (park.free(nx, nz, y) && !(park.height(nx, nz) - y > .4)) {
            x = nx;
            z = nz;
            h = park.height(x, z);
        } else {
            vx = vz = 0;
        }
        y += vy * STEP;
        if (y <= h) {
            y = h;
            vy = vy < -3 ? -vy * .3 : 0;
        }
        if (bailTime > (helmet ? .85 : 1.3)) respawn();
    }

    /** Back on the board at the last calm flat spot. */
    void respawn() {
        place(safeX, safeZ, safeHeading);
        happen(Happening.RESPAWN, null, 0, null);
    }

    // ------------------------------------------------------------------ helpers

    /** Eases the board towards the tilt of the surface under its wheels. */
    private void tilt(double k) {
        double dx = -Math.sin(heading), dz = Math.cos(heading);
        pitch += (Math.atan(park.slope(x, z, dx, dz)) - pitch) * Math.min(1, k);
        roll += (Math.atan(park.slope(x, z, dz, -dx)) - roll) * Math.min(1, k);
    }

    /** Height to draw the board at: in a tight curve the wheels, not the middle, touch the surface. */
    double drawY() {
        if (mode == Mode.GRIND) return y;
        double dx = -Math.sin(heading) * .35, dz = Math.cos(heading) * .35, h = park.height(x, z);
        double f = park.height(x + dx, z + dz), b = park.height(x - dx, z - dz);
        double mid = Math.abs(f - h) < .9 && Math.abs(b - h) < .9 ? (f + b) / 2 : h;
        return Math.max(y, Math.max(h, mid));
    }

    private void happen(Happening what, Trick trick, double value, String text) {
        events.add(new Event(what, trick, value, text));
    }

    static double wrap(double a) {
        a %= 2 * Math.PI;
        return a > Math.PI ? a - 2 * Math.PI : a < -Math.PI ? a + 2 * Math.PI : a;
    }

    private static double clamp(double v, double max) {
        return Math.max(-max, Math.min(max, v));
    }
}
