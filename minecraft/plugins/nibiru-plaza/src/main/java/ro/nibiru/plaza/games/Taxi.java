package ro.nibiru.plaza.games;

import ro.nibiru.plaza.Court.Prop;
import ro.nibiru.plaza.Court.Spark;
import ro.nibiru.plaza.Game;
import ro.nibiru.plaza.Runner;

import java.util.ArrayList;
import java.util.List;

/** VinAcu, dodge: pick somebody up at the kerb, cross three lanes of traffic, drop them at the stop of their colour. */
public final class Taxi extends Game {

    static final double KERB = -3.9, STOP = 3.8, END = 4.9;
    static final double[] LANES = {-1.9, 0, 1.9};
    private static final String[] FLOOR = {"light_blue_concrete", "yellow_concrete", "pink_concrete"};
    private static final String[] NAME = {"<aqua>albastra", "<yellow>galbena", "<light_purple>roz"};
    private static final String[] THANKS = {"Pastrati restul!", "Cinci stele!", "Am ametit, dar multumesc!", "Pe aici era mai scurt!"};

    static final class Car {
        int lane, way;
        double u, speed;
        Prop body, roof;
    }

    static final class Fare {
        int stop;
        double u;
        Runner by;
        Prop body, head;
        int wrong = -1;
    }

    final List<Car> cars = new ArrayList<>();
    final List<Fare> fares = new ArrayList<>();
    private final java.util.Map<Runner, Double> hurt = new java.util.HashMap<>();
    private int delivered, streak, best;
    private double last, nextFare = 0.3;

    static double stopU(int stop) {
        return -3 + 3 * stop;
    }

    @Override
    public int length() {
        return 50;
    }

    @Override
    protected void start() {
        for (double lane : LANES) {
            court.panel(0, lane, 9, 1.5, "gray_concrete");
            for (int u = -3; u <= 3; u += 2) court.panel(u, lane, 0.7, 0.12, "white_concrete");
        }
        for (int i = 0; i < 3; i++) court.panel(stopU(i), STOP, 2.6, 1.2, FLOOR[i]);
        for (int i = 0; i < 3; i++) car(i, i == 1 ? -1 : 1, between(-4, 4));
    }

    Car car(int lane, int way, double u) {
        Car c = new Car();
        c.lane = lane;
        c.way = way;
        c.u = u;
        c.speed = between(2.3, 3);
        c.body = court.block("yellow_concrete", u, 0.12, LANES[lane], 1.7, 0.5, 1);
        c.roof = court.block("black_stained_glass", u, 0.62, LANES[lane], 0.9, 0.35, 0.85);
        cars.add(c);
        return c;
    }

    static boolean hits(Car c, Runner r) {
        return r.y < 0.7 && Math.abs(r.u - c.u) < 1.15 && Math.abs(r.v - LANES[c.lane]) < 0.78;
    }

    @Override
    protected void tick() {
        double dt = Math.min(0.25, now - last);
        last = now;
        if (cars.size() == 3 && now > 15) car(0, 1, -END);
        if (cars.size() == 4 && now > 28) car(2, 1, -END);
        for (Car c : cars) drive(c, dt);
        long waiting = fares.stream().filter(f -> f.by == null).count();
        if (now >= nextFare && waiting < 2 + runners.size() / 2) {
            nextFare = now + 0.7;
            fare(random.nextInt(3));
        }
        for (Fare f : List.copyOf(fares)) {
            if (f.by != null) ride(f);
            else for (Runner r : runners) if (r.near(f.u, KERB, 1) && load(r) == null) {
                f.by = r;
                court.note(r, 2);
                break;
            }
        }
    }

    private void drive(Car c, double dt) {
        c.u += c.way * c.speed * (1 + 0.5 * pace()) * dt;
        int ms = 100;
        if (Math.abs(c.u) > END) { // back in at the other side
            c.u = -c.way * END;
            c.speed = between(2.3, 3.4);
            ms = 0;
        }
        c.body.to(c.u, 0.12, LANES[c.lane], ms);
        c.roof.to(c.u, 0.62, LANES[c.lane], ms);
        for (Runner r : runners) {
            if (!hits(c, r) || now < hurt.getOrDefault(r, 0.0)) continue;
            hurt.put(r, now + 1.3);
            court.push(r, c.way * 0.35, 0.3, -0.25);
            court.sound("entity.goat.horn_break", 0.7, 1.6);
            streak = 0;
            Fare f = load(r);
            if (f != null) drop(f);
            miss(r, f == null ? "Tiiit! Ochii pe drum!" : "Tiiit! Clientul a fugit la metrou.");
        }
    }

    Fare fare(int stop) {
        Fare f = new Fare();
        f.stop = stop;
        double u;
        int tries = 0;
        do u = between(-3.9, 3.9); while (crowded(u) && ++tries < 20);
        f.u = u;
        f.body = court.block(FLOOR[stop].replace("concrete", "wool"), f.u, 0.05, KERB, 0.45, 0.7, 0.35);
        f.head = court.item("player_head", f.u, 1.05, KERB, 0.8);
        fares.add(f);
        return f;
    }

    private boolean crowded(double u) {
        return fares.stream().anyMatch(f -> f.by == null && Math.abs(f.u - u) < 1.1);
    }

    private Fare load(Runner r) {
        for (Fare f : fares) if (f.by == r) return f;
        return null;
    }

    private void ride(Fare f) {
        Runner r = f.by;
        f.body.to(r.u, r.y + 1.95, r.v, 100);
        f.head.to(r.u, r.y + 2.9, r.v, 100);
        int at = Math.abs(r.v - STOP) <= 0.9 ? (int) Math.clamp(Math.round((r.u + 3) / 3), 0, 2) : -1;
        if (at == f.stop) {
            drop(f);
            delivered++;
            best = Math.max(best, ++streak);
            court.spark(Spark.COIN, stopU(at), 1, STOP, 10, 0.5);
            gain(r, r.streak >= 2 ? 3 : 2, THANKS[random.nextInt(THANKS.length)]);
        } else if (at != f.wrong) {
            f.wrong = at;
            if (at >= 0) miss(r, "Nu aici! Statia " + NAME[f.stop]);
        }
    }

    private void drop(Fare f) {
        fares.remove(f);
        f.body.remove();
        f.head.remove();
    }

    @Override
    protected void left(Runner who) {
        Fare f = load(who);
        if (f != null) drop(f);
    }

    @Override
    public String board() {
        return streak < 2 ? "" : "SERIE X" + streak;
    }

    @Override
    public double progress() {
        return Math.min(1, delivered / (7 * Math.pow(Math.max(1, runners.size()), 0.8)));
    }

    @Override
    public int par(int team) {
        return 18;
    }

    @Override
    protected String hint(Runner who) {
        Fare f = load(who);
        return f == null ? "Ia un client de la bordura!" : "Du-l la statia " + NAME[f.stop] + "<white>, printre masini";
    }

    @Override
    protected void finale(double t, boolean full) {
        shower(t, full, Spark.COIN);
    }
}
