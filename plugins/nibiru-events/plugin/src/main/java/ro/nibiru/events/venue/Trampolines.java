package ro.nibiru.events.venue;

import java.io.File;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.Vector;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.grounds.Limit;
import ro.nibiru.events.util.EventClock;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/**
 * The live side of {@link TrampolinePlan}: landing on a mat throws the player up, one level higher on every bounce that
 * follows the last within {@link #CHAIN_MS}; sneaking on landing stops. Each trampoline has a ring over it, and rising
 * through it counts. All six rings in one run of {@link #RUN_MS} earn points once a day. No fall damage in the park.
 * Sounds and particles reach the jumper and the players watching from nearby only. Docs: docs/TRAMPOLINES.md.
 */
final class Trampolines implements Listener {
    /** Upward speed of bounce levels 1..6, blocks per tick; vanilla jump is 0.42. Peaks: 3.1, 4.4, 5.9, 7.6, 9.4, 11.4. */
    static final double[] POWER = {0.7, 0.85, 1.0, 1.15, 1.3, 1.45};
    /** The mat is round: a bounce needs the feet this close to the centre. */
    static final double MAT_R = 2.3;
    /** Rings: inner radius 1.25; the chest (feet + 1) must rise through the ring plane inside it. */
    static final double RING_R = 1.25, CHEST = 1.0;
    /** A bounce chains onto the previous one when it lands within this time (the highest flight lasts 1.75 s). */
    static final long CHAIN_MS = 2600, REBOUND_MS = 300, RUN_MS = 120_000;
    static final int RING_POINT = 1, ALL_RINGS_POINTS = 3;
    private static final double AUDIENCE = 24;

    private static final class State {
        int level;
        long lastBounce = Long.MIN_VALUE / 2;
        double lastY = Double.NaN;
        int rings;
        long runStart;
    }

    private final NibiruEventsPlugin plugin;
    private final Map<UUID, State> states = new HashMap<>();
    private Limit limits;
    private World world;
    private boolean open;

    Trampolines(NibiruEventsPlugin plugin) { this.plugin = plugin; }

    void open(World world) {
        this.world = world;
        try {
            limits = new Limit(new File(plugin.getDataFolder(), "data/trampoline/limits.yml"),
                    ZoneId.of(plugin.getConfig().getString("timezone", "Europe/Bucharest")));
        } catch (Exception ex) {
            limits = null;
            plugin.getLogger().log(Level.WARNING, "trampoline limits: punctele raman oprite", ex);
        }
        open = true;
    }

    void close() {
        open = false;
        states.clear();
    }

    // ------------------------------------------------------------------ rules, pure

    static boolean inPark(double x, double z) {
        return x >= TrampolinePlan.X1 && x < TrampolinePlan.X2 + 1 && z >= TrampolinePlan.Z1 && z < TrampolinePlan.Z2 + 1;
    }

    /** The trampoline whose mat is under (x, z), or -1. */
    static int bedAt(double x, double z) {
        for (int i = 0; i < TrampolinePlan.BEDS.size(); i++) {
            var b = TrampolinePlan.BEDS.get(i);
            if (Math.hypot(x - b.cx(), z - b.cz()) <= MAT_R) return i;
        }
        return -1;
    }

    /** Bounce level after landing: one more when it chains onto the last bounce, back to 1 otherwise. */
    static int next(int level, long sinceLastMs) {
        return sinceLastMs <= CHAIN_MS ? Math.min(POWER.length, level + 1) : 1;
    }

    /** True when the chest went up through ring i between two ticks, inside the ring. */
    static boolean through(int i, double x, double z, double feetBefore, double feetNow) {
        var b = TrampolinePlan.BEDS.get(i);
        double y = b.ringY();
        return feetBefore + CHEST < y && feetNow + CHEST >= y && Math.hypot(x - b.cx(), z - b.cz()) <= RING_R;
    }

    /** Peak height above the mat of a bounce at speed v, with vanilla gravity and drag. */
    static double peak(double v) {
        double y = 0, top = 0;
        while (v > 0 || y > 0) {
            y += v;
            v = (v - .08) * .98;
            top = Math.max(top, y);
            if (v < 0 && y <= 0) break;
        }
        return top;
    }

    // ------------------------------------------------------------------ live

    void tick() {
        if (!open || world == null) return;
        long now = EventClock.now().toEpochMilli();
        for (Player p : world.getPlayers()) {
            Location at = p.getLocation();
            if (!inPark(at.getX(), at.getZ()) || at.getY() > 100 || p.getGameMode() == GameMode.SPECTATOR) {
                states.remove(p.getUniqueId());
                continue;
            }
            State s = states.computeIfAbsent(p.getUniqueId(), id -> new State());
            double y = at.getY();
            if (!Double.isNaN(s.lastY))
                for (int i = 0; i < TrampolinePlan.BEDS.size(); i++)
                    if (through(i, at.getX(), at.getZ(), s.lastY, y)) ring(p, s, i, now);
            int bed = bedAt(at.getX(), at.getZ());
            boolean landed = bed >= 0 && !p.isFlying() && !p.isInsideVehicle()
                    && Math.abs(y - TrampolinePlan.MAT_Y) < .2 && (Double.isNaN(s.lastY) || y <= s.lastY + 1e-3);
            if (landed && now - s.lastBounce >= REBOUND_MS) {
                if (p.isSneaking()) {
                    if (s.level > 0) p.sendActionBar(Text.mm("<gray>Te-ai oprit. Ridica-te din SHIFT ca sa sari iar.</gray>"));
                    s.level = 0;
                } else bounce(p, s, now);
            }
            s.lastY = y;
        }
    }

    private void bounce(Player p, State s, long now) {
        s.level = next(s.level, now - s.lastBounce);
        s.lastBounce = now;
        Vector v = p.getVelocity();
        p.setVelocity(new Vector(v.getX(), POWER[s.level - 1], v.getZ()));
        Location feet = p.getLocation();
        float pitch = .7f + .12f * s.level;
        for (Player viewer : Props.playersNear(feet, AUDIENCE)) {
            viewer.playSound(feet, "minecraft:block.slime_block.fall", SoundCategory.PLAYERS, .7f, pitch);
            viewer.spawnParticle(Particle.CLOUD, feet, 4, .25, .02, .25, .02);
        }
        int got = Integer.bitCount(s.rings);
        p.sendActionBar(Text.mm("<aqua>Saritura " + s.level + "/" + POWER.length + "</aqua> <gray>|</gray> <gold>Inele "
                + got + "/" + TrampolinePlan.BEDS.size() + "</gold> <gray>| SHIFT = stop</gray>"));
    }

    private void ring(Player p, State s, int i, long now) {
        if (s.rings == 0 || now - s.runStart > RUN_MS) {
            s.rings = 0;
            s.runStart = now;
        }
        if ((s.rings & 1 << i) != 0) return;
        s.rings |= 1 << i;
        var b = TrampolinePlan.BEDS.get(i);
        Location centre = new Location(world, b.cx(), b.ringY(), b.cz());
        int got = Integer.bitCount(s.rings), all = TrampolinePlan.BEDS.size();
        p.playSound(centre, "minecraft:entity.experience_orb.pickup", SoundCategory.PLAYERS, 1f, .8f + .15f * got);
        for (Player viewer : Props.playersNear(centre, AUDIENCE))
            viewer.spawnParticle(Particle.FIREWORK, centre, 24, .7, .05, .7, .02);
        p.sendActionBar(Text.mm("<gold>Inel " + got + "/" + all + "!</gold>"));
        award(p, "ring", RING_POINT, "Primul inel al zilei");
        if (got == all) {
            s.rings = 0;
            p.showTitle(net.kyori.adventure.title.Title.title(Text.mm("<gold><b>Toate inelele!</b></gold>"),
                    Text.mm("<white>Ai trecut prin cele " + all + " inele.</white>")));
            p.playSound(centre, "minecraft:ui.toast.challenge_complete", SoundCategory.PLAYERS, 1f, 1f);
            award(p, "all", ALL_RINGS_POINTS, "Toate inelele");
        }
    }

    private void award(Player p, String activity, int points, String reason) {
        if (limits == null) return;
        try {
            var now = EventClock.now();
            if (!limits.available(activity, p.getUniqueId(), now, 1, 0)) return;
            if (plugin.points().award(p, points, "trampoline:" + activity, reason) > 0)
                limits.mark(activity, p.getUniqueId(), now);
        } catch (Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "Saving trampoline limits", ex);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void fall(EntityDamageEvent event) {
        if (!open || event.getCause() != EntityDamageEvent.DamageCause.FALL || !(event.getEntity() instanceof Player p)) return;
        Location at = p.getLocation();
        // A bounce can drift past the wall: the landing area reaches 8 blocks round the park.
        if (p.getWorld() == world && at.getX() >= TrampolinePlan.X1 - 8 && at.getX() < TrampolinePlan.X2 + 9
                && at.getZ() >= TrampolinePlan.Z1 - 8 && at.getZ() < TrampolinePlan.Z2 + 9) event.setCancelled(true);
    }
}
