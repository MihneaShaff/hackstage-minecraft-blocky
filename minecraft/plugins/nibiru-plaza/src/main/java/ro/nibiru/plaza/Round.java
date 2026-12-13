package ro.nibiru.plaza;

import ro.nibiru.plaza.Runner.Seen;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * What every court of the plaza does: somebody steps on it, the lobby counts down, the round runs, the results show,
 * the court is clean again. Knows neither Bukkit nor the game's rules.
 */
public final class Round {

    public enum Phase {IDLE, LOBBY, PLAY, RESULT}

    /**
     * {@code stepOn}: how long somebody has to stand there before it starts. {@code leave}: how long they may be away.
     * {@code courtStarts}: false (the default of plaza.yml) = only the host opens a round; stepping on the court joins an
     * open lobby. True = standing on the court is enough.
     */
    public record Rules(double lobby, double result, int most, double stepOn, double leave, boolean courtStarts) {
    }

    /** What the engine wants players to notice. */
    public interface Out {
        void lobby(int seconds, Collection<UUID> in);

        void full(UUID who);

        void started(Game game, List<Runner> runners);

        /** Every tick of the round. */
        void bar(Runner who, int score, double left, String hint);

        void left(Runner who);

        /** @param ranking best first; only people who stayed */
        void ended(Game game, List<Runner> ranking, double seconds);

        void idle();
    }

    private final Rules rules;
    private final Supplier<Game> maker;
    private final Court court;
    private final Out out;
    private final Random random;

    private Phase phase = Phase.IDLE;
    private Instant since = Instant.EPOCH;
    private final Map<UUID, Instant> standing = new LinkedHashMap<>();
    private final Set<UUID> asked = new HashSet<>();
    /** Played without doing anything: they have to step off first, so nobody plays for ever while away. */
    private final Set<UUID> asleep = new HashSet<>();
    private final Map<UUID, Runner> runners = new LinkedHashMap<>();
    private List<Runner> live = List.of();
    private Game game;
    private int counted;

    public Round(Rules rules, Supplier<Game> maker, Court court, Out out, Random random) {
        this.rules = rules;
        this.maker = maker;
        this.court = court;
        this.out = out;
        this.random = random;
    }

    public Phase phase() {
        return phase;
    }

    public Game game() {
        return game;
    }

    public List<Runner> runners() {
        return live;
    }

    /** Seconds until the lobby or the round is over. */
    public double left(Instant now) {
        return Math.max(0, switch (phase) {
            case IDLE -> 0;
            case LOBBY -> rules.lobby();
            case PLAY -> game.length();
            case RESULT -> rules.result();
        } - seconds(now));
    }

    /** Somebody clicked the host: this opens a round. @return false when a round runs and they have to wait */
    public boolean join(UUID who, Instant now) {
        asleep.remove(who);
        if (phase == Phase.PLAY) return runners.containsKey(who);
        asked.add(who);
        if (phase == Phase.IDLE) open(now);
        return true;
    }

    public void click(UUID who, Instant now) {
        Runner r = runners.get(who);
        double t = seconds(now);
        if (phase != Phase.PLAY || r == null || !r.here || t - r.clickedAt < 0.3) return; // one press can arrive as two events
        r.clickedAt = t;
        game.now = t;
        game.click(r);
    }

    /** Left the server or the world. */
    public void quit(UUID who) {
        standing.remove(who);
        asked.remove(who);
        asleep.remove(who);
        Runner r = runners.get(who);
        if (phase == Phase.PLAY && r != null) drop(r);
    }

    /** @param near everybody close to the court, on it or not */
    public void tick(Instant now, Collection<Seen> near) {
        stand(now, near);
        switch (phase) {
            case IDLE -> {
                boolean ready = rules.courtStarts() && standing.entrySet().stream().anyMatch(e -> !asleep.contains(e.getKey())
                        && Duration.between(e.getValue(), now).toMillis() >= rules.stepOn() * 1000);
                if (ready) open(now);
            }
            case LOBBY -> lobby(now, near);
            case PLAY -> play(now, near);
            case RESULT -> {
                double t = seconds(now);
                if (t >= rules.result()) rest();
                else game.finale(t, game.progress() >= 1);
            }
        }
    }

    /** Ends whatever runs, without points. The court is empty afterwards. */
    public void stop() {
        boolean was = phase != Phase.IDLE;
        court.clear();
        phase = Phase.IDLE;
        runners.clear();
        asleep.addAll(standing.keySet()); // or it would start again at once
        asked.clear();
        live = List.of();
        game = null;
        if (was) out.idle();
    }

    private double seconds(Instant now) {
        return Duration.between(since, now).toNanos() / 1e9;
    }

    private void stand(Instant now, Collection<Seen> near) {
        Set<UUID> on = new HashSet<>();
        for (Seen s : near) {
            if (!s.onCourt()) continue;
            on.add(s.id());
            standing.putIfAbsent(s.id(), now);
        }
        standing.keySet().retainAll(on);
        asleep.retainAll(on);
    }

    private void open(Instant now) {
        phase = Phase.LOBBY;
        since = now;
        counted = Integer.MAX_VALUE;
    }

    private void lobby(Instant now, Collection<Seen> near) {
        Map<UUID, Seen> seen = new HashMap<>();
        near.forEach(s -> seen.put(s.id(), s));
        asked.retainAll(seen.keySet());
        Set<UUID> in = new java.util.LinkedHashSet<>(standing.keySet());
        in.removeAll(asleep);
        in.addAll(asked);
        if (in.isEmpty()) {
            phase = Phase.IDLE;
            out.idle();
            return;
        }
        double left = rules.lobby() - seconds(now);
        int whole = (int) Math.ceil(left);
        if (left > 0) {
            if (whole < counted) {
                counted = whole;
                out.lobby(whole, in);
                if (whole <= 3) court.note(6 - 2 * whole);
            }
            return;
        }
        runners.clear();
        for (UUID id : in) {
            Seen s = seen.get(id);
            if (s == null) continue;
            if (runners.size() >= rules.most()) {
                out.full(id);
                continue;
            }
            Runner r = new Runner(id, s.name());
            r.see(s, 0);
            runners.put(id, r);
        }
        asked.clear();
        live = List.copyOf(runners.values());
        phase = Phase.PLAY;
        since = now;
        game = maker.get();
        game.ready(court, live, random, (r, text) -> {
            r.shout = text;
            r.shoutUntil = game.now + 0.9;
        });
        court.note(9);
        out.started(game, live);
        game.start();
    }

    private void play(Instant now, Collection<Seen> near) {
        double t = seconds(now);
        Map<UUID, Seen> seen = new HashMap<>();
        near.forEach(s -> seen.put(s.id(), s));
        for (Runner r : live) {
            Seen s = seen.get(r.id);
            if (s != null) r.see(s, t);
            if (s != null && s.onCourt()) r.goneAt = -1;
            else if (r.goneAt < 0) r.goneAt = t;
            else if (t - r.goneAt > rules.leave()) drop(r);
        }
        if (live.isEmpty()) {
            stop();
            return;
        }
        if (t >= game.length()) {
            end(now, t);
            return;
        }
        game.now = t;
        game.tick();
        for (Runner r : live) out.bar(r, r.score, game.length() - t, r.goneAt >= 0 ? "<#ff8a8a>Inapoi pe teren!" : t < r.shoutUntil ? r.shout : game.hint(r));
    }

    private void drop(Runner r) {
        r.here = false;
        live = live.stream().filter(o -> o != r).toList();
        game.runners = live;
        game.left(r);
        out.left(r);
    }

    private void end(Instant now, double t) {
        List<Runner> ranking = live.stream().sorted(Comparator.comparingInt((Runner r) -> r.score).reversed()).toList();
        for (Runner r : ranking) if (r.score == 0 && r.travelled < 3) asleep.add(r.id);
        court.clear();
        phase = Phase.RESULT;
        since = now;
        out.ended(game, ranking, t);
    }

    private void rest() {
        court.clear();
        runners.clear();
        live = List.of();
        game = null;
        phase = Phase.IDLE;
        out.idle();
    }

    /** For the admin command: who is waiting or playing. */
    public Collection<String> names() {
        return new ArrayList<>(live.stream().map(r -> r.name).toList());
    }
}
