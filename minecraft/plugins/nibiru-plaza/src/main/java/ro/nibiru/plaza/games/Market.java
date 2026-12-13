package ro.nibiru.plaza.games;

import ro.nibiru.plaza.Court.Prop;
import ro.nibiru.plaza.Court.Spark;
import ro.nibiru.plaza.Game;
import ro.nibiru.plaza.Runner;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Ladita, aim: take the fruit that is asked for and throw it into the crate that slides along the wall. */
public final class Market extends Game {

    enum Fruit {
        APPLE("apple", "<red>MAR", "red_concrete", -4, 1.2), CARROT("carrot", "<gold>MORCOV", "orange_concrete", -4, -2.2),
        MELON("melon_slice", "<#ff8fa0>PEPENE", "pink_concrete", 4, 1.2), BERRY("glow_berries", "<yellow>STRUGURI", "yellow_concrete", 4, -2.2);

        final String item, label, floor;
        final double u, v;

        Fruit(String item, String label, String floor, double u, double v) {
            this.item = item;
            this.label = label;
            this.floor = floor;
            this.u = u;
            this.v = v;
        }
    }

    static final double CRATE = 3.9, CRATE_Y = 1.5, HIT = 0.95, SPEED = 13, FALL = 6;

    static final class Throw {
        Fruit fruit;
        boolean rotten;
        Runner by;
        double u, y, v, du, dy, dv, at;
        Prop prop;
    }

    private record Load(Fruit fruit, boolean rotten, Prop prop) {
    }

    final List<Throw> flying = new ArrayList<>();
    private final Map<Runner, Load> loads = new HashMap<>();
    private final Map<Fruit, Prop> stock = new HashMap<>();
    private Prop crate, sign, label;
    Fruit wanted = Fruit.APPLE, rotten;
    private double change, rotUntil, nextRot = 9, wobble;
    private int tower;

    @Override
    public int length() {
        return 50;
    }

    static double crateU(double t) {
        return 2.7 * Math.sin(t * 0.9);
    }

    @Override
    protected void start() {
        for (Fruit f : Fruit.values()) {
            court.panel(f.u, f.v, 1.5, 1.8, f.floor);
            stock.put(f, court.item(f.item, f.u, 1.2, f.v, 0.9));
        }
        crate = court.block("barrel", 0, CRATE_Y - 0.5, CRATE, 1.3, 1, 0.9);
        sign = court.item(wanted.item, 0, 3.3, 4.1, 1.5);
        label = court.text("", 0, 4, 4.1, 1.3);
        ask(Fruit.values()[random.nextInt(4)]);
    }

    private void ask(Fruit f) {
        wanted = f;
        change = now + mix(9, 6, pace());
        sign.look(f.item);
        label.look("<white>Vreau " + f.label + "!");
        court.note(5);
        court.note(8);
    }

    @Override
    protected void tick() {
        if (now >= change) ask(Fruit.values()[(wanted.ordinal() + 1 + random.nextInt(3)) % 4]);
        if (now >= nextRot) {
            rotten = wanted; // the bin everybody runs to
            rotUntil = now + 3;
            nextRot = now + 10;
            stock.get(rotten).look("rotten_flesh");
            court.spark(Spark.SMOKE, rotten.u, 1.2, rotten.v, 10, 0.3);
            court.sound("entity.slime.squish", 0.8, 0.6);
        }
        if (rotten != null && now >= rotUntil) {
            stock.get(rotten).look(rotten.item);
            rotten = null;
        }
        // It shakes for a moment after something wrong fell into it.
        crate.to(crateU(now + 0.1) + (now < wobble ? Math.sin(now * 40) * 0.2 : 0), CRATE_Y - 0.5, CRATE, 100);
        for (Runner r : runners) {
            Load l = loads.get(r);
            if (l != null) l.prop.to(r.u, r.y + 2.2, r.v, 100);
            else for (Fruit f : Fruit.values()) if (r.near(f.u, f.v, 1.05)) {
                boolean bad = f == rotten;
                loads.put(r, new Load(f, bad, court.item(bad ? "rotten_flesh" : f.item, r.u, 2.2, r.v, 0.6)));
                court.note(r, 1);
                break;
            }
        }
        for (Throw t : List.copyOf(flying)) fly(t);
    }

    @Override
    protected void click(Runner r) {
        Load l = loads.remove(r);
        if (l == null) {
            tell(r, "<gray>Intai ia un fruct din laterale!");
            return;
        }
        l.prop.remove();
        Throw t = new Throw();
        t.fruit = l.fruit;
        t.rotten = l.rotten;
        t.by = r;
        t.at = now;
        double yaw = Math.toRadians(r.yaw), pitch = Math.toRadians(r.pitch);
        t.u = r.u;
        t.y = r.y + 1.5;
        t.v = r.v;
        t.du = Math.cos(pitch) * Math.sin(yaw) * SPEED;
        t.dv = Math.cos(pitch) * Math.cos(yaw) * SPEED;
        t.dy = -Math.sin(pitch) * SPEED + 0.8;
        t.prop = court.item(l.rotten ? "rotten_flesh" : l.fruit.item, t.u, t.y, t.v, 0.6);
        flying.add(t);
        court.sound("entity.snowball.throw", 0.7, 1);
    }

    private void fly(Throw t) {
        // Small steps, so a slow tick never throws a fruit through the crate.
        while (t.at < now) {
            double dt = Math.min(0.02, now - t.at);
            t.at += 0.02;
            t.u += t.du * dt;
            t.y += t.dy * dt;
            t.v += t.dv * dt;
            t.dy -= FALL * dt;
            if (Math.abs(t.u - crateU(t.at)) < HIT && Math.abs(t.y - CRATE_Y) < HIT && Math.abs(t.v - CRATE) < 0.6) {
                landed(t);
                return;
            }
            if (t.y < 0.1 || t.y > 4.9 || Math.abs(t.u) > 4.6 || Math.abs(t.v) > 4.6) {
                end(t);
                court.spark(Spark.FRUIT, t.u, Math.max(0.2, t.y), Math.min(4.4, t.v), 6, 0.2);
                miss(t.by, "Langa lada!");
                return;
            }
        }
        t.prop.to(t.u, t.y, t.v, 50);
    }

    private void end(Throw t) {
        flying.remove(t);
        t.prop.remove();
    }

    private void landed(Throw t) {
        end(t);
        if (t.rotten || t.fruit != wanted) {
            wobble = now + 1;
            if (t.rotten) t.by.score = Math.max(0, t.by.score - 1);
            miss(t.by, t.rotten ? "Bleah, stricat! -1" : "Nu asta am cerut!");
            court.sound("block.wood.hit", 1, 0.6);
            return;
        }
        if (tower < 14) { // both corners of the stall grow
            int side = tower % 2 == 0 ? -1 : 1;
            court.item(t.fruit.item, side * 4, 0.4 + tower / 2 * 0.62, 4, 0.8);
        }
        tower++;
        court.spark(Spark.FRUIT, crateU(now), 2.2, CRATE, 10, 0.3);
        gain(t.by, 2, t.by.streak >= 2 ? "Ce brat!" : "In lada!");
    }

    @Override
    protected void left(Runner who) {
        Load l = loads.remove(who);
        if (l != null) l.prop.remove();
    }

    @Override
    public double progress() {
        return Math.min(1, tower / (7 * Math.pow(Math.max(1, runners.size()), 0.8)));
    }

    @Override
    public int par(int team) {
        return 14;
    }

    @Override
    protected String hint(Runner who) {
        Load l = loads.get(who);
        if (l == null) return "Ia " + wanted.label + "<white> din laterale";
        return l.rotten ? "<#a8c060>Stricat! Arunca-l pe langa." : "Tinteste lada si <yellow>click!";
    }

    @Override
    protected void finale(double t, boolean full) {
        shower(t, full, Spark.FRUIT);
    }
}
