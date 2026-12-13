package ro.nibiru.events.rides;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import ro.nibiru.events.util.Text;

/**
 * A ride that runs in cycles: the first rider opens a boarding window ({@code boarding} seconds) while the seats
 * wait at the start; then the ride runs for {@link #runSeconds()} and everyone is set down at the exit. Seat
 * positions are a function of the run time only.
 */
abstract class CycleRide extends Ride {
    enum Phase { IDLE, BOARDING, RUNNING }

    final double boarding;
    Phase phase = Phase.IDLE;
    Instant since;
    private final Map<Player, Integer> slots = new java.util.HashMap<>();
    /** The last rider left, but the models are still moving. */
    private boolean emptied;

    CycleRide(RidesService service, String id, ConfigurationSection cfg, Location anchor) {
        super(service, id, cfg, anchor);
        boarding = cfg.getDouble("boarding", 12);
    }

    abstract int capacity();

    abstract double runSeconds();

    /** Where seat {@code slot} is {@code t} seconds into the run (t = 0 while boarding). */
    abstract Location seatAt(int slot, double t);

    /** Creates the seat display for a slot (body block, size, extra parts). */
    abstract Seat seat(int slot, Location at);

    /** Per tick, after the seats moved: sounds, particles, action bar. */
    void effects(double t, Instant now) {
    }

    /** Called once when the run starts and when it ends. */
    void started() {
    }

    void finished() {
    }

    /** Moves extra parts of a seat (poles, chains) after the seat moved. */
    void parts(Seat seat, int slot, double t, Location at) {
    }

    /** Moves the ride's models to where they are {@code t} seconds into the run. */
    void pose(double t) {
    }

    /**
     * Where the run continues after the last rider left at {@code t}: models can't jump back to the start. By default
     * the run just goes on to its end; rides that spin go straight to slowing down.
     */
    double runOut(double t) {
        return t;
    }

    /** Which way a rider in this slot looks when they sit down. */
    float heading(int slot) {
        return seatAt(slot, 0).getYaw();
    }

    @Override
    String click(Player player, String button, Instant now) {
        if (phase == Phase.RUNNING) {
            long left = Math.max(1, Math.round(runSeconds() - seconds(since, now)));
            return name + " e in cursa. Urmatoarea tura in " + left + "s.";
        }
        if (seats.size() >= capacity()) return "Toate locurile sunt ocupate. Asteapta tura urmatoare.";
        int slot = 0;
        while (slots.containsValue(slot)) slot++;
        Location at = seatAt(slot, 0);
        Seat seat = scene == null ? seat(slot, at) : bare(at);
        if (!seat.mount(service, player)) {
            seat.remove();
            return "Nu te-am putut aseza. Mai incearca o data.";
        }
        if (scene != null) player.setRotation(heading(slot), 0);
        seats.put(player, seat);
        slots.put(player, slot);
        if (phase == Phase.IDLE) {
            phase = Phase.BOARDING;
            since = now;
        }
        long left = Math.max(1, Math.round(boarding - seconds(since, now)));
        player.sendActionBar(Text.mm("<aqua>" + name + " porneste in " + left + "s • SHIFT: cobori</aqua>"));
        return null;
    }

    @Override
    void left(Player player) {
        slots.remove(player);
    }

    @Override
    void tick(Instant now, double dt) {
        for (var entry : List.copyOf(seats.entrySet())) {
            if (!entry.getValue().seated()) service.leaveLater(this, entry.getKey());
        }
        if (phase == Phase.IDLE) return;
        double elapsed = seconds(since, now);
        if (seats.isEmpty()) {
            if (scene == null || phase != Phase.RUNNING) {
                phase = Phase.IDLE;
                since = null;
                finished();
                return;
            }
            if (!emptied) {
                emptied = true;
                double next = runOut(elapsed);
                since = since.minusMillis(Math.round((next - elapsed) * 1000));
                elapsed = next;
            }
        }
        if (phase == Phase.BOARDING) {
            if (elapsed < boarding) {
                if ((int) (elapsed * 20) % 20 == 0) {
                    long left = Math.max(1, Math.round(boarding - elapsed));
                    for (Player p : seats.keySet())
                        p.sendActionBar(Text.mm("<aqua>Pornim in " + left + "s • SHIFT: cobori</aqua>"));
                }
                return;
            }
            phase = Phase.RUNNING;
            since = now;
            emptied = false;
            started();
            elapsed = 0;
        }
        if (elapsed >= runSeconds()) {
            finish();
            return;
        }
        for (var entry : seats.entrySet()) {
            int slot = slots.getOrDefault(entry.getKey(), 0);
            Location at = seatAt(slot, elapsed);
            entry.getValue().move(at);
            if (scene == null) parts(entry.getValue(), slot, elapsed, at);
        }
        if (scene != null) pose(elapsed);
        effects(elapsed, now);
    }

    void finish() {
        for (Player p : List.copyOf(seats.keySet())) {
            leave(p);
            p.sendActionBar(Text.mm("<green>Multumim ca ai ales " + name + "!</green>"));
        }
        phase = Phase.IDLE;
        since = null;
        finished();
        if (scene != null) pose(0);
    }

    @Override
    void stop() {
        super.stop();
        phase = Phase.IDLE;
        since = null;
        finished();
        if (scene != null) pose(0);
    }

    @Override
    String state() {
        return switch (phase) {
            case IDLE -> "libera";
            case BOARDING -> "imbarcare, " + riders() + "/" + capacity();
            case RUNNING -> "in cursa, " + riders() + " pasageri";
        };
    }
}
