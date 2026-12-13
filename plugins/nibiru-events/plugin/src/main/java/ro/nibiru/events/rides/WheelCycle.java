package ro.nibiru.events.rides;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What the Ferris wheel does and when, without Bukkit: it turns all the time, stops once to load everybody who waited
 * in the boarding zone, then runs without a stop until the last rider's cabin comes back down. Positions are in steps,
 * one step is one gondola: at a whole step, gondola {@code step mod gondolas} is at the bottom. Docs: docs/RIDES.md.
 *
 * @param <P> a player
 */
final class WheelCycle<P> {
    enum Phase { CRUISE, BRAKE, LOAD, RUN }

    /**
     * @param countdown seconds between the first player in the zone and boarding
     * @param turn      seconds for one turn at full speed
     * @param turns     turns every rider gets
     * @param ramp      seconds from standing still to full speed
     * @param dwell     seconds a gondola stands at the bottom while its riders are seated
     * @param move      seconds to the next gondola while loading
     * @param share     two players this close (blocks) when the counter ends share a gondola
     */
    record Settings(int gondolas, int places, double countdown, double turn, double turns, double ramp,
                    double dwell, double move, double share) {
        /** Steps per second at full speed. */
        double speed() {
            return gondolas / turn;
        }

        double rideSteps() {
            return turns * gondolas;
        }
    }

    /** Somebody in the boarding zone. */
    record Spot<P>(P who, double x, double z) {}

    record Rider(int gondola, int place, double boarded) {}

    interface Crew<P> {
        /** Seats a player in the gondola at the bottom; false when that is not possible. */
        boolean seat(P who, int gondola, int place);

        /** The player's ride is over and the gondola is at the bottom. */
        void done(P who);

        /** The counter ended with more players than places: these wait for the next round, first in line. */
        default void full(List<P> left) {
        }

        default void phase(Phase phase) {
        }
    }

    /** The least warning before boarding: the zone always hears the last seconds, also when a run ends early. */
    static final double NOTICE = 5;
    /** Seconds an emergency stop and the restart after it take. */
    static final double HALT = 1.2;
    /** Steps the wheel needs to stop from full speed. */
    private static final double BRAKING = .35;

    private final Settings cfg;
    private final Crew<P> crew;
    /** Seconds on the wheel's own clock, which stands still during an emergency stop. */
    private double time, rate = 1;
    private boolean halted, open = true;
    private Phase phase = Phase.CRUISE;
    private Motion motion;
    /** Players in the zone, in the order they came, with the time they did. */
    private final Map<P, Double> waiting = new LinkedHashMap<>();
    private double counting = Double.NaN;
    private double earliest = NOTICE;
    private final Deque<List<P>> groups = new ArrayDeque<>();
    private final Map<P, Rider> riders = new LinkedHashMap<>();
    /** LOAD: the gondola at the bottom already has riders, so the next group needs the next one. */
    private boolean taken;
    private double seatedAt;

    WheelCycle(Settings cfg, Crew<P> crew) {
        this.cfg = cfg;
        this.crew = crew;
        motion = new Turning(0, 0, 0, cfg.speed());
    }

    // ------------------------------------------------------------------ motion

    /** Where the wheel is as a function of time. Each motion starts where, and as fast as, the one before ended. */
    private sealed interface Motion {
        double at(double t);

        /** When this motion is over; never for a wheel that just turns. */
        default double end() {
            return Double.POSITIVE_INFINITY;
        }
    }

    private record Turning(double from, double since, double ramp, double speed) implements Motion {
        @Override
        public double at(double t) {
            double u = Math.max(0, t - since);
            if (u < ramp) return from + speed * ramp * RideMath.smoothArea(u / ramp);
            return from + speed * (u - ramp / 2);
        }

        /** When the wheel gets to a position. */
        double reaches(double position) {
            double d = position - from;
            if (d >= speed * ramp / 2) return since + d / speed + ramp / 2;
            double lo = 0, hi = ramp;
            for (int i = 0; i < 40; i++) {
                double mid = (lo + hi) / 2;
                if (speed * ramp * RideMath.smoothArea(mid / ramp) < d) lo = mid;
                else hi = mid;
            }
            return since + hi;
        }
    }

    /** Goes on at full speed until the stop is close, then slows down to stand exactly on a whole step. */
    private record Braking(double from, double since, double stop, double speed) implements Motion {
        double brakeAt() {
            return since + (stop - BRAKING - from) / speed;
        }

        @Override
        public double end() {
            return brakeAt() + 2 * BRAKING / speed;
        }

        @Override
        public double at(double t) {
            double u = t - brakeAt(), length = 2 * BRAKING / speed;
            if (u <= 0) return from + speed * (t - since);
            return stop - speed * length * RideMath.smoothArea(Math.max(0, 1 - u / length));
        }
    }

    private record Step(double from, double since, double move) implements Motion {
        @Override
        public double end() {
            return since + move;
        }

        @Override
        public double at(double t) {
            return from + RideMath.smooth((t - since) / move);
        }
    }

    // ------------------------------------------------------------------ the clock

    /** Moves everything {@code dt} seconds on. {@code zone} is who stands in the boarding zone now and may ride. */
    void tick(double dt, List<Spot<P>> zone) {
        double before = rate;
        rate = halted || !open ? Math.max(0, rate - dt / HALT) : Math.min(1, rate + dt / HALT);
        time += dt * (before + rate) / 2;
        count(zone);
        switch (phase) {
            case CRUISE -> {
                if (!waiting.isEmpty() && rate == 1 && time >= boardingAt()) board(zone);
            }
            case BRAKE -> {
                if (time >= motion.end()) {
                    taken = false;
                    enter(Phase.LOAD);
                    load();
                }
            }
            case LOAD -> {
                if (time >= motion.end() && time >= seatedAt + cfg.dwell()) load();
            }
            case RUN -> {
                double position = position();
                for (var entry : List.copyOf(riders.entrySet())) {
                    if (position < entry.getValue().boarded() + cfg.rideSteps()) continue;
                    riders.remove(entry.getKey());
                    crew.done(entry.getKey());
                }
                if (riders.isEmpty()) rest();
            }
        }
    }

    private void count(List<Spot<P>> zone) {
        Set<P> here = new HashSet<>();
        for (var spot : zone) {
            if (riders.containsKey(spot.who())) continue;
            here.add(spot.who());
            waiting.putIfAbsent(spot.who(), time);
        }
        waiting.keySet().retainAll(here);
        if (waiting.isEmpty()) counting = Double.NaN;
        else if (Double.isNaN(counting)) counting = time;
    }

    private double boardingAt() {
        return Math.max(counting + cfg.countdown(), earliest);
    }

    /** The counter ended: whoever is in the zone now gets a gondola, and the wheel slows down for them. */
    private void board(List<Spot<P>> zone) {
        Map<P, Spot<P>> spots = new LinkedHashMap<>();
        for (P who : waiting.keySet())
            zone.stream().filter(s -> s.who().equals(who)).findFirst().ifPresent(s -> spots.put(who, s));
        var line = new ArrayList<>(spots.values());
        groups.clear();
        groups.addAll(groups(line, cfg.gondolas(), cfg.places(), cfg.share()));
        int room = cfg.gondolas() * cfg.places();
        double from = position();
        motion = new Braking(from, time, Math.ceil(from + BRAKING), cfg.speed());
        enter(Phase.BRAKE);
        if (line.size() > room) crew.full(line.subList(room, line.size()).stream().map(Spot::who).toList());
    }

    /** Seats the next group that still waits, one gondola further if the one at the bottom is taken. */
    private void load() {
        while (!groups.isEmpty() && groups.peek().stream().noneMatch(waiting::containsKey)) groups.poll();
        if (groups.isEmpty()) {
            motion = new Turning(position(), time, cfg.ramp(), cfg.speed());
            if (riders.isEmpty()) rest();
            else enter(Phase.RUN);
            return;
        }
        if (taken) {
            motion = new Step(Math.rint(position()), time, cfg.move());
            taken = false;
            return;
        }
        double step = Math.rint(position());
        int gondola = (int) Math.floorMod((long) step, (long) cfg.gondolas()), place = 0;
        for (P who : groups.poll()) {
            if (!waiting.containsKey(who) || !crew.seat(who, gondola, place)) continue;
            waiting.remove(who);
            riders.put(who, new Rider(gondola, place++, step));
        }
        taken = place > 0;
        // Nobody could be seated: no reason to stand around.
        if (taken) seatedAt = time;
    }

    /** Nobody on board: the wheel goes on turning and may board again. */
    private void rest() {
        earliest = Math.max(time + NOTICE, upToSpeed());
        enter(Phase.CRUISE);
    }

    /** The wheel only starts to brake from full speed. */
    private double upToSpeed() {
        return motion instanceof Turning t ? Math.max(time, t.since() + t.ramp()) : time;
    }

    private void enter(Phase next) {
        phase = next;
        crew.phase(next);
    }

    // ------------------------------------------------------------------ who shares a gondola

    /**
     * The first players in line that fit, as groups in the order they came. Two who stand together share a gondola;
     * everybody else gets their own while there are enough, otherwise the ones alone are put together too.
     */
    static <P> List<List<P>> groups(List<Spot<P>> line, int gondolas, int places, double share) {
        var in = line.subList(0, Math.min(line.size(), gondolas * places));
        record Pair(int a, int b, double distance) {}
        List<Pair> close = new ArrayList<>();
        for (int a = 0; a < in.size() && places > 1; a++)
            for (int b = a + 1; b < in.size(); b++) {
                double d = Math.hypot(in.get(a).x() - in.get(b).x(), in.get(a).z() - in.get(b).z());
                if (d <= share) close.add(new Pair(a, b, d));
            }
        close.sort(java.util.Comparator.comparingDouble(Pair::distance));
        int[] mate = new int[in.size()];
        java.util.Arrays.fill(mate, -1);
        int count = in.size();
        for (Pair p : close) {
            if (mate[p.a()] >= 0 || mate[p.b()] >= 0) continue;
            mate[p.a()] = p.b();
            mate[p.b()] = p.a();
            count--;
        }
        // Too many groups: the first ones alone get company, until everybody fits.
        for (int a = 0; a < in.size() && count > gondolas && places > 1; a++) {
            if (mate[a] >= 0) continue;
            int b = a + 1;
            while (b < in.size() && mate[b] >= 0) b++;
            if (b == in.size()) break;
            mate[a] = b;
            mate[b] = a;
            count--;
        }
        List<List<P>> out = new ArrayList<>();
        if (count > gondolas) {
            // Only with three or more places per gondola: fill them in line order.
            for (int i = 0; i < in.size(); i += places)
                out.add(in.subList(i, Math.min(in.size(), i + places)).stream().map(Spot::who).toList());
            return out;
        }
        for (int a = 0; a < in.size(); a++) {
            if (mate[a] < 0) out.add(List.of(in.get(a).who()));
            else if (mate[a] > a) out.add(List.of(in.get(a).who(), in.get(mate[a]).who()));
        }
        return out;
    }

    // ------------------------------------------------------------------ for the operator

    /** Boards whoever waits right now. Returns false when there is nobody to board or the wheel is busy. */
    boolean startNow() {
        if (phase != Phase.CRUISE || waiting.isEmpty()) return false;
        counting = time - cfg.countdown();
        earliest = upToSpeed();
        return true;
    }

    /** Emergency stop: the wheel and all its counters stand still, with everybody where they are. */
    void halt(boolean stop) {
        halted = stop;
    }

    /** A closed ride stands still too, but that is no emergency. */
    void open(boolean open) {
        this.open = open;
    }

    boolean halted() {
        return halted;
    }

    /** Somebody got off by themselves. */
    void left(P who) {
        riders.remove(who);
        waiting.remove(who);
    }

    /** Back to an empty wheel that turns on from where it is. */
    void reset() {
        double position = position();
        riders.clear();
        waiting.clear();
        groups.clear();
        counting = Double.NaN;
        taken = false;
        if (!(motion instanceof Turning)) motion = new Turning(position, time, cfg.ramp(), cfg.speed());
        if (phase != Phase.CRUISE) rest();
    }

    // ------------------------------------------------------------------ what players see

    Phase phase() {
        return phase;
    }

    double position() {
        return motion.at(time);
    }

    /** 0 standing still, 1 full speed. */
    double speed() {
        double t = time, d = .05;
        return Math.clamp((motion.at(t) - motion.at(t - d)) / d / cfg.speed(), 0, 1) * rate;
    }

    int waiting() {
        return waiting.size();
    }

    boolean waits(P who) {
        return waiting.containsKey(who);
    }

    Map<P, Rider> riders() {
        return java.util.Collections.unmodifiableMap(riders);
    }

    /** Players of this round who are still on the ground. */
    int toSeat() {
        return (int) groups.stream().flatMap(List::stream).filter(waiting::containsKey).count();
    }

    /** True for somebody who was in the zone when the counter ended and gets a gondola in a moment. */
    boolean called(P who) {
        return groups.stream().anyMatch(g -> g.contains(who));
    }

    /** Seconds until the next boarding for somebody who waits in the zone now, or would walk in now. */
    double untilBoarding() {
        double counted = (Double.isNaN(counting) ? time : counting) + cfg.countdown() - time;
        return Math.max(0, Math.max(counted, untilFree()));
    }

    /** Seconds until this round is over and everybody is off. */
    private double untilFree() {
        double ride = cfg.turns() * cfg.turn() + cfg.ramp() / 2 + NOTICE;
        return switch (phase) {
            case CRUISE -> earliest - time;
            case RUN -> {
                double last = riders.values().stream().mapToDouble(r -> r.boarded() + cfg.rideSteps()).max().orElse(position());
                yield ((Turning) motion).reaches(last) - time + NOTICE;
            }
            case BRAKE -> motion.end() - time + groups.size() * cfg.dwell() + Math.max(0, groups.size() - 1) * cfg.move() + ride;
            case LOAD -> {
                double now = taken ? Math.max(0, seatedAt + cfg.dwell() - time)
                        : Double.isInfinite(motion.end()) ? 0 : Math.max(0, motion.end() - time);
                int steps = taken ? groups.size() : Math.max(0, groups.size() - 1);
                yield now + steps * cfg.move() + groups.size() * cfg.dwell() + ride;
            }
        };
    }
}
