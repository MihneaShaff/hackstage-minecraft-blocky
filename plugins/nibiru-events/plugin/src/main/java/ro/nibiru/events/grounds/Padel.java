package ro.nibiru.events.grounds;

/** Coordinates relative to the generated net block. West = -1, east = +1. */
final class Padel {
    static final double R = 5.0/32, NET = 18.0/16;
    // Pane centres are at -11/+10 and -6/+5. Allow for pane thickness and ball radius.
    static final double EDGE = R + 1.0/16;
    double x, y, z, vx, vy, vz;
    int receiver, bounces;
    boolean serving;

    static int server(int west, int east) {
        return (west+east)%2 == 0 ? -1 : 1;
    }

    int point(long sinceReady, double dt) {
        return serving && sinceReady >= 6000 ? -receiver : advance(dt);
    }

    void ready(int side) {
        receiver = side;
        serving = true;
        x = side * 6;
        z = -.5;
        y = 1;
        vx = vy = vz = 0;
        bounces = 0;
    }

    boolean reachable(int side, double px, double pz) {
        return side == receiver && side*px > 0 && side*x > 0 && y <= 2.6
                && Math.hypot(px-x, pz-z) <= 2.9;
    }

    /** Assisted arc to the opposite service area. Looking down drives a low shot. */
    void strike(double aimZ, boolean low) {
        receiver = -receiver;
        serving = false;
        bounces = 0;
        double flight = low ? .72 : 1.38;
        vx = (receiver*5.2-x)/flight;
        vz = (Math.clamp(aimZ,-1,1)*4.4-.5-z)/flight;
        vy = (R-y)/flight + 5.5*flight;
    }

    /** Winner or zero. Substep to keep wall, net and bounce ordering stable across slow frames. */
    int advance(double seconds) {
        while (!serving && seconds > 0) {
            double dt = Math.min(.01, seconds);
            seconds -= dt;
            double next = x + vx*dt;
            if (x*next <= 0 && vx != 0) {
                double t = -x/vx;
                if (y + vy*t - 5.5*t*t <= NET + R) return receiver;
            }
            x = next;
            z += vz*dt;
            y += vy*dt - 5.5*dt*dt;
            vy -= 11*dt;
            if (y <= R && vy < 0) {
                if (receiver*x <= 0) return receiver;
                if (++bounces == 2) return -receiver;
                y = R;
                vy *= -.73;
            }
            if (x < -11+EDGE || x > 10-EDGE) {
                x = 2*Math.clamp(x,-11+EDGE,10-EDGE)-x;
                vx *= -.82;
            }
            if (z < -6+EDGE || z > 5-EDGE) {
                z = 2*Math.clamp(z,-6+EDGE,5-EDGE)-z;
                vz *= -.82;
            }
        }
        return 0;
    }
}
