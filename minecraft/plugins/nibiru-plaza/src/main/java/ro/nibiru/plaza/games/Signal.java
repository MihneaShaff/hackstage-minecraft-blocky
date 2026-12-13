package ro.nibiru.plaza.games;

import ro.nibiru.plaza.Court.Prop;
import ro.nibiru.plaza.Court.Spark;
import ro.nibiru.plaza.Game;
import ro.nibiru.plaza.Runner;

import java.util.ArrayList;
import java.util.List;

/** AloLO, surf: a pulse runs over a lit route between the bars; somebody has to stand on every tile when it arrives. */
public final class Signal extends Game {

    static final int TILES = 10;
    static final double REACH = 1.05;

    static final class Tile {
        final double u, v, at;
        Prop panel;
        boolean hit;

        Tile(double u, double v, double at) {
            this.u = u;
            this.v = v;
            this.at = at;
        }
    }

    List<Tile> route = new ArrayList<>();
    private Prop pulse;
    private int reached, full;
    private double again = 0.6;
    private boolean toRight = true, rests = true;

    @Override
    public int length() {
        return 45;
    }

    @Override
    protected void start() {
        for (int side : new int[]{-1, 1}) for (int i = 0; i < 3; i++)
            court.block("blue_concrete", side * 4.3, 0, -0.6 + i * 0.6, 0.35, 0.5 + i * 0.45, 0.35);
    }

    private double speed() {
        double alone = mix(3.5, 5, full / 6.0);
        return alone * (runners.size() <= 2 ? 1 : runners.size() <= 4 ? 1.3 : 1.6);
    }

    /** A new way across the floor. It can always be walked: each tile is one or two steps from the one before. */
    private void lay() {
        route = new ArrayList<>();
        double v = between(-2.5, 2.5), at = now + 2, oldU = 0, oldV = 0;
        for (int i = 0; i < TILES; i++) {
            double u = (toRight ? 1 : -1) * (-3.8 + i * 7.6 / (TILES - 1));
            if (i > 0) {
                double turn = between(0.4, 1.7) * (random.nextBoolean() ? 1 : -1);
                v = Math.abs(v + turn) > 3.4 ? v - turn : v + turn;
                at += Math.hypot(u - oldU, v - oldV) / speed();
            }
            Tile t = new Tile(u, v, at);
            t.panel = court.panel(u, v, 1.15, 1.15, i == 0 ? "yellow_concrete" : "light_blue_concrete");
            route.add(t);
            oldU = u;
            oldV = v;
        }
        Tile first = route.getFirst();
        pulse = court.block("sea_lantern", first.u, 0.9, first.v, 0.45, 0.45, 0.45);
        reached = 0;
        rests = false;
    }

    @Override
    protected void tick() {
        if (rests) {
            if (now >= again && length() - now > 4) lay();
            return;
        }
        while (!rests && now >= route.get(reached).at) arrive(route.get(reached));
    }

    private void arrive(Tile t) {
        List<Runner> there = runners.stream().filter(r -> r.near(t.u, t.v, REACH)).toList();
        if (there.isEmpty()) {
            t.panel.look("red_concrete");
            court.thud(null);
            court.spark(Spark.SMOKE, t.u, 0.9, t.v, 8, 0.2);
            for (Runner r : runners) {
                r.streak = 0;
                tell(r, reached == 0 ? "<#ff8a8a>Pleaca de pe patratul galben!" : "<#ff8a8a>Alo? Alo? S-a pierdut semnalul.");
            }
            over(false);
            return;
        }
        t.hit = true;
        t.panel.look("lime_concrete");
        court.note(Math.min(12, reached));
        court.spark(Spark.SIGNAL, t.u, 0.5, t.v, 6, 0.3);
        boolean last = ++reached == route.size();
        for (Runner r : there) {
            r.score++;
            r.streak++;
        }
        if (last) {
            full++;
            for (Runner r : there) gain(r, 3, "Semnal plin!");
            for (int side : new int[]{-1, 1}) court.spark(Spark.SIGNAL, side * 4.2, 2, 0, 30, 0.6);
            over(true);
        } else {
            Tile next = route.get(reached);
            pulse.to(next.u, 0.9, next.v, (int) Math.max(50, (next.at - now) * 1000));
        }
    }

    private void over(boolean ok) {
        marks.add(ok);
        rests = true;
        again = now + 0.9;
        toRight = !toRight;
        pulse.remove();
        List<Prop> old = route.stream().map(t -> t.panel).toList();
        old.forEach(p -> p.size(0.05, 800));
        fading.forEach(Prop::remove);
        fading = old;
    }

    private List<Prop> fading = List.of();

    @Override
    public double progress() {
        return Math.min(1, full / 4.0);
    }

    @Override
    public int par(int team) {
        return Math.max(14, (int) Math.round(40 / Math.pow(Math.max(1, team), 0.5)));
    }

    @Override
    protected String hint(Runner who) {
        if (rests) return "Se cauta semnal...";
        return reached == 0 ? "Treci pe patratul <yellow>galben!" : "Ramai sub lumina!";
    }

    @Override
    protected void finale(double t, boolean full) {
        shower(t, full, Spark.SIGNAL);
    }
}
