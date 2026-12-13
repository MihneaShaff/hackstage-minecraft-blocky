package ro.nibiru.plaza.games;

import ro.nibiru.plaza.Court.Prop;
import ro.nibiru.plaza.Court.Spark;
import ro.nibiru.plaza.Game;
import ro.nibiru.plaza.Runner;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Puf de Plaja, race: touch the sea, run back and get under a parasol before the sun comes out. */
public final class Shade extends Game {

    static final double SEA = 3.7, REACH = 1.0;

    static final class Parasol {
        double u, v;
        int room = 1;
        final List<Runner> under = new ArrayList<>();
        final List<Prop> props = new ArrayList<>();
    }

    final List<Parasol> parasols = new ArrayList<>();
    final Set<Runner> wet = new HashSet<>();
    private Prop sea, sign, sun;
    double burn;
    private double calm = 1;
    private boolean running;
    private int wave, saved, beeps;

    @Override
    public int length() {
        return 55;
    }

    @Override
    protected void start() {
        sea = court.panel(0, SEA, 9, 1.6, "blue_concrete");
        sign = court.text("", 0, 3.2, 4.1, 1.5);
        sun = court.block("shroomlight", 0, 4, 4.1, 0.6, 0.6, 0.3);
    }

    private double limit() {
        return mix(5.4, 3.3, wave / 8.0);
    }

    /** Fewer places than people, and the last round has a single parasol for two. */
    static int parasols(int people, boolean last) {
        return last ? 1 : Math.max(1, (int) Math.ceil(people * 0.7));
    }

    private void wave() {
        running = true;
        wet.clear();
        burn = now + limit();
        beeps = 0;
        boolean last = burn + 1.3 + limit() > length();
        int n = parasols(runners.size(), last && runners.size() > 1);
        for (int i = 0; i < n; i++) {
            Parasol p = new Parasol();
            p.room = last ? 2 : 1;
            p.u = mix(-3.7, 3.7, (i + between(0.15, 0.85)) / n);
            p.v = between(-3.8, -1.2);
            p.props.add(court.panel(p.u, p.v, 1.9, 1.9, "gray_concrete"));
            p.props.add(court.block("birch_planks", p.u, 0.06, p.v, 0.12, 2.6, 0.12));
            p.props.add(court.block(i % 2 == 0 ? "orange_wool" : "magenta_wool", p.u, 2.5, p.v, 2, 0.2, 2));
            p.props.add(court.block("white_wool", p.u, 2.65, p.v, 1.2, 0.2, 1.2));
            parasols.add(p);
        }
        sea.look("light_blue_concrete");
        sign.look("<aqua><b>La apa!" + (last ? " <yellow>Ultima umbra!" : ""));
        sun.size(1, 0);
        sun.size(2.2, (int) (limit() * 1000));
        court.sound("ambient.underwater.enter", 0.6, 1.4);
        court.note(4);
    }

    @Override
    protected void tick() {
        if (!running) {
            if (now >= calm && length() - now > limit() + 0.5) wave();
            return;
        }
        for (Runner r : runners) if (r.v > SEA - 1 && wet.add(r)) {
            boolean first = wet.size() == 1;
            court.spark(Spark.SPLASH, r.u, 0.4, r.v, 20, 0.4);
            court.note(r, 6);
            if (first && runners.size() > 1) gain(r, 1, "Primul in apa!");
            else tell(r, "<aqua>Ud! <white>Acum la umbra!");
        }
        for (Parasol p : parasols) {
            p.under.removeIf(r -> !r.near(p.u, p.v, REACH + 0.2) || !runners.contains(r));
            for (Runner r : runners)
                if (wet.contains(r) && r.near(p.u, p.v, REACH) && p.under.size() < p.room && !p.under.contains(r)) {
                    p.under.add(r);
                    court.note(r, 9);
                }
        }
        while (beeps < 3 && now >= burn - 1.5 + beeps * 0.5) court.note(1 + beeps++);
        boolean all = runners.stream().allMatch(this::safe);
        if (now >= burn || all) sunshine();
    }

    boolean safe(Runner r) {
        return parasols.stream().anyMatch(p -> p.under.contains(r));
    }

    private void sunshine() {
        running = false;
        boolean any = false;
        for (Runner r : runners) {
            if (safe(r)) {
                any = true;
                saved++;
                gain(r, 2, "Racoare!");
            } else {
                miss(r, wet.contains(r) ? "Prajit! Umbra era ocupata." : "Prajit! Intai la apa.");
                court.spark(Spark.SMOKE, r.u, 1.8, r.v, 8, 0.2);
            }
        }
        marks.add(any);
        if (marks.size() > 12) marks.removeFirst();
        court.spark(Spark.FLASH, 0, 3.6, 3.6, 1, 0);
        parasols.forEach(p -> p.props.forEach(Prop::remove));
        parasols.clear();
        sea.look("blue_concrete");
        sign.look("<yellow><b>Soare!");
        sun.size(1, 300);
        wave++;
        calm = now + 1.3;
    }

    @Override
    public double progress() {
        return Math.min(1, saved / (7 * Math.pow(Math.max(1, runners.size()), 0.75)));
    }

    @Override
    public int par(int team) {
        return team == 1 ? 16 : 12;
    }

    @Override
    protected String hint(Runner who) {
        if (!running) return "Pregateste-te de alergat!";
        return wet.contains(who) ? safe(who) ? "<green>La umbra! Nu te misca." : "<yellow>Sub o umbrela, repede!" : "<aqua>Alearga la apa!";
    }

    @Override
    protected void finale(double t, boolean full) {
        shower(t, full, Spark.SPLASH);
    }
}
