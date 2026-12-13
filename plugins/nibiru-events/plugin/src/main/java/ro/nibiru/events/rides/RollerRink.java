package ro.nibiru.events.rides;

import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.joml.Vector3f;
import ro.nibiru.events.grounds.Limit;
import ro.nibiru.events.util.Text;

/**
 * Roller rink ({@code Fun.rollerRink}, zone Q): the entrance gate gives skates and lets the player in. Skates are a
 * speed boost plus an ice floor sent only to the skater (the client slides on it; nobody else sees it), and both
 * go away as soon as the skater leaves the rink. Laps around the orange track are timed; each valid lap pays
 * points (daily limits), the best lap of the day is kept. While anyone skates: disco ball, light beams and a
 * note block beat for the audience.
 */
final class RollerRink extends Ride {
    @Override
    List<String> models() {
        return List.of("rides_rink_disco");
    }

    private final class Skater {
        final LapCounter laps = new LapCounter(inner, outer, minLapMs);
        long iceAt;
    }

    private final Map<Player, Skater> skaters = new LinkedHashMap<>();
    private final NamespacedKey skates;
    private final double inner, outer, radius, boost;
    private final long minLapMs;
    private final int lapPoints, dailyLaps, recordBonus;
    private final double bpm;
    private final BlockData ice;
    private final List<Location> floor = new ArrayList<>();
    private final Limit limits;
    private final File records;
    private BlockDisplay ball;
    private Scene.Piece planet;
    private Instant musicStart;
    private long lastBeat = -1, lastHud = -1, lastLight = -1;

    RollerRink(RidesService service, String id, ConfigurationSection cfg, Location anchor, File data) throws Exception {
        super(service, id, cfg, anchor);
        skates = new NamespacedKey(service.plugin(), "rink_skates");
        inner = cfg.getDouble("track-inner", 8.5);
        outer = cfg.getDouble("track-outer", 15.6);
        radius = cfg.getDouble("radius", 17.5);
        boost = cfg.getDouble("speed-boost", .35);
        minLapMs = Math.round(cfg.getDouble("min-lap", 6) * 1000);
        lapPoints = cfg.getInt("points-per-lap", 3);
        dailyLaps = cfg.getInt("daily-laps", 10);
        recordBonus = cfg.getInt("record-bonus", 10);
        bpm = cfg.getDouble("bpm", 124);
        String block = cfg.getString("ice-block", "minecraft:packed_ice");
        ice = block.isBlank() || block.equals("none") ? null : Bukkit.createBlockData(block);
        int r = (int) Math.floor(cfg.getDouble("floor-radius", 15));
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++)
            if (Math.hypot(dx, dz) <= r) floor.add(anchor.clone().add(dx, -1, dz));
        limits = new Limit(new File(data, "limits.yml"), service.zone());
        records = new File(data, "rink-records.yml");
    }

    @Override
    List<Button> buttons() {
        return List.of(new Button("entrance", at("entrance", 0, 0, -18), 1.6f, 2f,
                        "<gradient:#ff9a3d:#ff4fd8><bold>ROLLER RINK</bold></gradient>\n<white>Click dreapta: ia patinele"),
                new Button("inside", at("inside", 0, 0, -13), 1.6f, 2f,
                        "<white>Click dreapta: iesi si lasa patinele"));
    }

    @Override
    Location exit() {
        return at("exit", 2, 0, -18);
    }

    @Override
    boolean has(Player player) {
        return skaters.containsKey(player);
    }

    @Override
    int riders() {
        return skaters.size();
    }

    @Override
    String click(Player player, String button, Instant now) {
        if (button.equals("inside")) {
            if (!skaters.containsKey(player)) return "Iesirea e aici. Patinele se iau de la intrare.";
            leave(player);
            player.sendActionBar(Text.mm("<green>Ai lasat patinele. Revino oricand!</green>"));
            return null;
        }
        if (skaters.containsKey(player)) return "Ai deja patinele. Intra pe pista!";
        if (!service.land(player, at("inside", 0, 0, -13))) return "Nu am gasit loc la intrare. Mai incearca o data.";
        skaters.put(player, new Skater());
        var speed = player.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speed != null && speed.getModifier(skates) == null)
            speed.addTransientModifier(new AttributeModifier(skates, boost, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
        sendIce(player, true);
        if (musicStart == null) musicStart = now;
        player.playSound(player.getLocation(), "minecraft:item.armor.equip_leather", 1, 1.2f);
        player.sendMessage(Text.prefixed("<gold>Patinele sunt ale tale!</gold> <gray>Fa ture pe pista portocalie (in orice sens). "
                + "Fiecare tura valida aduce puncte, iar cea mai buna tura a zilei intra in clasament. "
                + "Iesirea: la poarta de nord.</gray>"));
        return null;
    }

    private void sendIce(Player player, boolean on) {
        if (ice == null) return;
        List<BlockState> states = new ArrayList<>(floor.size());
        for (Location l : floor) {
            BlockState state = l.getBlock().getState();
            if (on) {
                if (state.getType().isAir()) continue;
                state.setBlockData(ice);
            }
            states.add(state);
        }
        player.sendBlockChanges(states);
    }

    @Override
    void drop(Player player) {
        end(player);
    }

    /** Takes the skates off (speed boost, ice view) without moving the player. */
    private void end(Player player) {
        if (skaters.remove(player) == null) return;
        var speed = player.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(skates);
        if (player.isOnline()) sendIce(player, false);
        if (skaters.isEmpty()) stopDisco();
    }

    @Override
    void stop() {
        for (Player p : List.copyOf(skaters.keySet())) {
            boolean inside = inRink(p);
            end(p);
            if (inside) service.land(p, exit());
        }
        stopDisco();
    }

    private boolean inRink(Player p) {
        var l = p.getLocation();
        return p.isOnline() && l.getWorld() == anchor.getWorld() && Math.abs(l.getY() - anchor.getY()) < 3
                && Math.hypot(l.getX() - anchor.getX(), l.getZ() - anchor.getZ()) <= radius;
    }

    @Override
    void tick(Instant now, double dt) {
        long ms = now.toEpochMilli();
        for (Player p : List.copyOf(skaters.keySet())) {
            if (!inRink(p) || p.isInsideVehicle()) {
                end(p);
                if (p.isOnline()) p.sendActionBar(Text.mm("<gray>Ai iesit de pe patinoar. Patinele raman la intrare.</gray>"));
                continue;
            }
            Skater s = skaters.get(p);
            var l = p.getLocation();
            var result = s.laps.update(ms, l.getX() - anchor.getX(), l.getZ() - anchor.getZ());
            if (result == LapCounter.Result.LAP) lap(p, s.laps.last(), now);
            else if (result == LapCounter.Result.CUT)
                p.sendActionBar(Text.mm("<red>Ai taiat prin mijloc: tura nu se pune. Ramai pe pista portocalie.</red>"));
            // Chunk resends and block updates can wipe the client-side ice: refresh it every few seconds.
            if (ms - s.iceAt > 5000) {
                s.iceAt = ms;
                sendIce(p, true);
            }
        }
        if (skaters.isEmpty()) return;
        double t = seconds(musicStart, now);
        long half = (long) Math.floor(t * 2);
        if (half != lastHud) {
            lastHud = half;
            String record = record(now);
            for (var entry : skaters.entrySet()) {
                var laps = entry.getValue().laps;
                entry.getKey().sendActionBar(Text.mm("<gold>Tura " + (laps.laps() + 1) + " • "
                        + LapCounter.format(laps.current(ms)) + "</gold><gray>"
                        + (laps.best() > 0 ? " • cea mai buna " + LapCounter.format(laps.best()) : "")
                        + (record.isEmpty() ? "" : " • record azi " + record) + "</gray>"));
            }
        }
        disco(t);
    }

    private void lap(Player p, long time, Instant now) {
        p.playSound(p.getLocation(), "minecraft:entity.experience_orb.pickup", .8f, 1.3f);
        p.sendMessage(Text.prefixed("<gold>Tura in " + LapCounter.format(time) + "</gold>"));
        if (lapPoints > 0 && limits.available("rink-lap", p.getUniqueId(), now, dailyLaps, 0)
                && service.plugin().points().award(p, lapPoints, "rides:rink", "Tura de patinaj") > 0)
            mark("rink-lap", p, now);
        record(now);
        long best = recordMs;
        if (best != 0 && time >= best) return;
        recordMs = time;
        recordName = p.getName();
        var data = YamlConfiguration.loadConfiguration(records);
        data.set(recordDay + ".ms", time);
        data.set(recordDay + ".name", recordName);
        try {
            data.save(records);
        } catch (IOException ex) {
            service.plugin().getLogger().log(Level.WARNING, "rink records", ex);
        }
        for (Player l : service.audience(anchor, 40))
            l.sendMessage(Text.prefixed("<light_purple>Record de patinaj azi: " + Text.escape(p.getName()) + ", "
                    + LapCounter.format(time) + "!</light_purple>"));
        if (best != 0 && recordBonus > 0 && limits.available("rink-record", p.getUniqueId(), now, 1, 0)
                && service.plugin().points().award(p, recordBonus, "rides:rink-record", "Record de patinaj") > 0)
            mark("rink-record", p, now);
    }

    private void mark(String activity, Player p, Instant now) {
        try {
            limits.mark(activity, p.getUniqueId(), now);
        } catch (IOException ex) {
            service.plugin().getLogger().log(Level.WARNING, "rink limits", ex);
        }
    }

    private String recordDay = "";
    private String recordName = "";
    private long recordMs;

    /** Today's best lap ("12.9s (Name)"), read from the records file once per day. */
    private String record(Instant now) {
        String day = LocalDate.ofInstant(now, service.zone()).toString();
        if (!day.equals(recordDay)) {
            var data = YamlConfiguration.loadConfiguration(records);
            recordDay = day;
            recordMs = data.getLong(day + ".ms", 0);
            recordName = data.getString(day + ".name", "?");
        }
        return recordMs == 0 ? "" : LapCounter.format(recordMs) + " (" + Text.escape(recordName) + ")";
    }

    // ------------------------------------------------------------------ disco

    private static final int[] BASS = {0, 0, 7, 0, 5, 5, 3, 5};
    private static final Color[] COLOURS = {Color.fromRGB(0xff4fd8), Color.fromRGB(0x43e0ff), Color.fromRGB(0xffe14f),
            Color.fromRGB(0x9b5cff), Color.fromRGB(0xff9a3d), Color.fromRGB(0x4fff9a)};

    private void disco(double t) {
        var top = anchor.clone().add(0, cfg.getDouble("ball-height", 10), 0);
        if (scene != null) {
            var turn = Pose.spin(-Math.toRadians(t * 45 % 360));
            if (planet == null) planet = scene.add("rides_rink_disco", top, turn);
            else planet.move(top, turn);
        } else if (ball == null || !ball.isValid()) {
            ball = Seat.spawn(top, "minecraft:sea_lantern", new Vector3f(1.4f), new Vector3f(-.7f));
            service.showProps(this);
        }
        top.setYaw((float) (t * 45 % 360));
        if (ball != null) Seat.move(ball, top);
        var audience = service.audience(anchor, 40);
        for (Player p : skaters.keySet()) if (!audience.contains(p)) audience.add(p);
        double beat = 60 / bpm;
        long index = (long) Math.floor(t / (beat / 2));
        if (index != lastBeat) {
            lastBeat = index;
            long step = index / 2;
            for (Player p : audience) {
                var at = p.getLocation();
                if (index % 2 == 0) {
                    p.playSound(at, "minecraft:block.note_block.basedrum", .55f, 1);
                    p.playSound(at, "minecraft:block.note_block.bass", .5f, Carousel.pitch(BASS[(int) (step % BASS.length)] + 6));
                    if (step % 4 == 0) p.playSound(at, "minecraft:block.note_block.chime", .35f, Carousel.pitch(18 + (int) (step / 4 % 3) * 2));
                } else {
                    p.playSound(at, "minecraft:block.note_block.hat", .35f, 1.2f);
                }
            }
        }
        long frame = (long) Math.floor(t * 10);
        if (frame == lastLight) return;
        lastLight = frame;
        int beams = 6;
        long bar = (long) Math.floor(t / (beat * 4));
        for (int i = 0; i < beams; i++) {
            double a = t * .7 + i * 2 * Math.PI / beams;
            double reach = 6 + 5 * (.5 + .5 * Math.sin(t * .9 + i));
            var end = anchor.clone().add(Math.cos(a) * reach, .2, Math.sin(a) * reach);
            var colour = new Particle.DustOptions(COLOURS[(int) ((i + bar) % COLOURS.length)], 1.3f);
            var spot = new Particle.DustOptions(colour.getColor(), 2.6f);
            for (Player p : audience) {
                for (int k = 1; k <= 8; k++) {
                    double f = k / 8.0;
                    p.spawnParticle(Particle.DUST, top.getX() + (end.getX() - top.getX()) * f,
                            top.getY() + (end.getY() - top.getY()) * f, top.getZ() + (end.getZ() - top.getZ()) * f,
                            1, 0, 0, 0, 0, colour);
                }
                p.spawnParticle(Particle.DUST, end, 3, .3, 0, .3, 0, spot);
            }
        }
    }

    private void stopDisco() {
        if (ball != null) ball.remove();
        if (planet != null) planet.remove();
        ball = null;
        planet = null;
        musicStart = null;
        lastBeat = lastHud = lastLight = -1;
    }

    @Override
    Collection<Display> props() {
        return ball == null ? List.of() : List.of(ball);
    }

    @Override
    String state() {
        return skaters.isEmpty() ? "liber" : skaters.size() + " patinatori, record azi " + record(ro.nibiru.events.util.EventClock.now());
    }
}
