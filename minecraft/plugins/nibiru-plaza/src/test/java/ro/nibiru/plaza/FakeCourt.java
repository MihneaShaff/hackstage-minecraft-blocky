package ro.nibiru.plaza;

import java.util.ArrayList;
import java.util.List;

/** A court that only remembers: what is there, what sounded, which sparks flew. */
public final class FakeCourt implements Court {

    public final class Thing implements Prop {
        public final String kind;
        public String look;
        public double u, y, v;
        public boolean gone;
        public Runner only;

        Thing(String kind, String look, double u, double y, double v) {
            this.kind = kind;
            this.look = look;
            this.u = u;
            this.y = y;
            this.v = v;
            things.add(this);
        }

        @Override
        public Prop to(double u, double y, double v, int ms) {
            this.u = u;
            this.y = y;
            this.v = v;
            return this;
        }

        @Override
        public Prop size(double times, int ms) {
            return this;
        }

        @Override
        public Prop look(String look) {
            this.look = look;
            return this;
        }

        @Override
        public void remove() {
            gone = true;
        }
    }

    public final List<Thing> things = new ArrayList<>();
    public final List<String> heard = new ArrayList<>();
    public final List<Spark> sparks = new ArrayList<>();
    public int clears;

    public List<Thing> live() {
        return things.stream().filter(t -> !t.gone).toList();
    }

    public List<Thing> live(String look) {
        return live().stream().filter(t -> t.look.equals(look)).toList();
    }

    @Override
    public Prop panel(double u, double v, double width, double depth, String block) {
        return new Thing("panel", block, u, 0, v);
    }

    @Override
    public Prop block(String block, double u, double y, double v, double width, double height, double depth) {
        return new Thing("block", block, u, y, v);
    }

    @Override
    public Prop ribbon(double u1, double v1, double u2, double v2, double width, String block) {
        return new Thing("ribbon", block, (u1 + u2) / 2, 0, (v1 + v2) / 2);
    }

    @Override
    public Prop item(String item, double u, double y, double v, double size) {
        return new Thing("item", item, u, y, v);
    }

    @Override
    public Prop text(String mini, double u, double y, double v, double size) {
        return new Thing("text", mini, u, y, v);
    }

    @Override
    public Prop only(Runner who, Prop prop) {
        ((Thing) prop).only = who;
        return prop;
    }

    @Override
    public void spark(Spark kind, double u, double y, double v, int count, double spread) {
        sparks.add(kind);
    }

    @Override
    public void spark(Runner only, Spark kind, double u, double y, double v, int count, double spread) {
    }

    @Override
    public void note(int step) {
        heard.add("note " + step);
    }

    @Override
    public void note(Runner only, int step) {
        heard.add(only.name + " " + step);
    }

    @Override
    public void thud(Runner only) {
        heard.add("thud");
    }

    @Override
    public void sound(String key, double volume, double pitch) {
        heard.add(key);
    }

    @Override
    public void push(Runner who, double u, double y, double v) {
        heard.add("push " + who.name);
    }

    @Override
    public void clear() {
        things.forEach(t -> t.gone = true);
        clears++;
    }
}
