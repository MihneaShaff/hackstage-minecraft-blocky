package ro.nibiru.plaza.games;

import ro.nibiru.plaza.Court.Prop;
import ro.nibiru.plaza.Court.Spark;
import ro.nibiru.plaza.Game;
import ro.nibiru.plaza.Runner;

import java.util.ArrayList;
import java.util.List;

/** eMagie, sort: parcels on a belt, carry each to the lane of its colour. Glass ones break when somebody runs or jumps. */
public final class Sorting extends Game {

    static final double BELT = 3.6, LANE = -3.4, RUN = 4.95;
    static final String[] WOOL = {"light_blue_wool", "yellow_wool", "pink_wool"};
    private static final String[] GLASS = {"light_blue_stained_glass", "yellow_stained_glass", "pink_stained_glass"};
    private static final String[] NAME = {"<aqua>albastru", "<yellow>galben", "<light_purple>roz"};

    static double laneU(int colour) {
        return -3 + 3 * colour;
    }

    static int laneAt(double u, double v) {
        for (int i = 0; i < 3; i++) if (Math.abs(u - laneU(i)) <= 1.25 && Math.abs(v - LANE) <= 1.1) return i;
        return -1;
    }

    static final class Parcel {
        int colour;
        boolean fragile;
        double u, born, fastSince = -1;
        Runner by;
        Prop box;
        int wrong = -1;
    }

    final List<Parcel> parcels = new ArrayList<>();
    private double next = 0.6;
    private int sorted;

    @Override
    public int length() {
        return 45;
    }

    @Override
    protected void start() {
        court.panel(0, BELT, 9, 1.1, "gray_concrete");
        for (int u = -4; u <= 4; u += 2) court.panel(u, BELT, 0.25, 1.1, "orange_concrete");
        for (int i = 0; i < 3; i++) court.panel(laneU(i), LANE, 2.5, 1.9, WOOL[i].replace("wool", "concrete"));
    }

    @Override
    protected void tick() {
        if (now >= next && now < length() - 4) {
            next = now + Math.max(0.8, 2.4 / Math.pow(Math.max(1, runners.size()), 0.75));
            make(random.nextInt(3), random.nextInt(4) == 0);
        }
        for (Parcel p : List.copyOf(parcels)) {
            if (p.by == null) roll(p);
            else carry(p);
        }
    }

    Parcel make(int colour, boolean fragile) {
        Parcel p = new Parcel();
        p.colour = colour;
        p.fragile = fragile;
        p.born = now;
        p.u = -4.3;
        p.box = court.block((fragile ? GLASS : WOOL)[colour], p.u, 0.1, BELT, 0.75, 0.75, 0.75).to(4.3, 0.1, BELT, 6600);
        parcels.add(p);
        return p;
    }

    private void roll(Parcel p) {
        p.u = -4.3 + (now - p.born) * 8.6 / 6.6;
        if (p.u > 4.3) {
            drop(p);
            return;
        }
        for (Runner r : runners) {
            if (!r.near(p.u, BELT, 1.15) || load(r) != null) continue;
            p.by = r;
            p.fastSince = -1;
            court.note(r, 2);
            if (p.fragile) tell(r, "<aqua>FRAGIL! <white>La pas, fara sarituri.");
            return;
        }
    }

    private Parcel load(Runner r) {
        for (Parcel p : parcels) if (p.by == r) return p;
        return null;
    }

    private void carry(Parcel p) {
        Runner r = p.by;
        p.box.to(r.u, r.y + 2.05, r.v, 100);
        if (p.fragile) {
            boolean rough = r.speed > RUN || r.y > 0.4;
            if (!rough) p.fastSince = -1;
            else if (p.fastSince < 0) p.fastSince = now;
            else if (now - p.fastSince > 0.25) {
                drop(p);
                court.sound("block.glass.break", 1, 1);
                court.spark(Spark.STAR, r.u, 2, r.v, 12, 0.4);
                miss(r, "Zdrang! Era fragil.");
                return;
            }
        }
        int lane = laneAt(r.u, r.v);
        if (lane == p.colour) {
            drop(p);
            sorted++;
            court.spark(Spark.STAR, laneU(lane), 0.6, LANE, 10, 0.6);
            gain(r, p.fragile ? 3 : 2, p.fragile ? "Intreg! Bravo!" : "Expediat!");
        } else if (lane != p.wrong) {
            p.wrong = lane;
            if (lane >= 0) miss(r, "Nu aici! Banda " + NAME[p.colour]);
        }
    }

    private void drop(Parcel p) {
        parcels.remove(p);
        p.box.remove();
    }

    @Override
    protected void left(Runner who) {
        Parcel p = load(who);
        if (p != null) drop(p);
    }

    @Override
    public double progress() {
        return Math.min(1, sorted / (7 * Math.pow(Math.max(1, runners.size()), 0.7)));
    }

    @Override
    public int par(int team) {
        return team > 4 ? 12 : 16;
    }

    @Override
    protected String hint(Runner who) {
        Parcel p = load(who);
        if (p == null) return "Ia un colet de pe banda!";
        return (p.fragile ? "<aqua>Mergi incet</aqua> pe " : "Du-l pe ") + NAME[p.colour];
    }

    @Override
    protected void finale(double t, boolean full) {
        shower(t, full, Spark.STAR);
    }
}
