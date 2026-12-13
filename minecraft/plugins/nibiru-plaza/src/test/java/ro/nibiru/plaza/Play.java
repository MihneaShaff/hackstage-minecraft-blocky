package ro.nibiru.plaza;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/** Drives one game without a server: runners are moved by the test, time runs in steps of a tick. */
public final class Play {

    public final FakeCourt court = new FakeCourt();
    public final Game game;
    public final List<Runner> runners = new ArrayList<>();
    public final List<String> said = new ArrayList<>();

    public Play(Game game, int people, long seed) {
        this.game = game;
        for (int i = 0; i < people; i++) runners.add(new Runner(UUID.nameUUIDFromBytes(("p" + i).getBytes()), "P" + i));
        game.ready(court, runners, new Random(seed), (r, s) -> said.add(r.name + ": " + s));
        game.now = 0;
        game.start();
    }

    public Runner r(int i) {
        return runners.get(i);
    }

    /** Puts a runner somewhere; the speed comes from the move, as on a server. */
    public Play at(int i, double u, double v) {
        return at(i, u, 0, v);
    }

    public Play at(int i, double u, double y, double v) {
        Runner r = runners.get(i);
        r.see(new Runner.Seen(r.id, r.name, u, y, v, r.yaw, r.pitch, r.sneaking), game.now);
        return this;
    }

    public Play tick() {
        game.now += 0.05;
        game.tick();
        return this;
    }

    /** Runs until then, every runner standing still. */
    public Play until(double t) {
        while (game.now < t) {
            game.now += 0.05;
            for (int i = 0; i < runners.size(); i++) at(i, r(i).u, r(i).y, r(i).v);
            game.tick();
        }
        return this;
    }

    public void click(int i) {
        game.click(runners.get(i));
    }

    public double now() {
        return game.now;
    }
}
