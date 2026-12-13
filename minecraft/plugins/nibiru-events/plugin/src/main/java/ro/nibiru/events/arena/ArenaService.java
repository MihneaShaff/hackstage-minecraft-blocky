package ro.nibiru.events.arena;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.sound.SoundStop;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.api.music.Track;
import ro.nibiru.events.life.LifeService;
import ro.nibiru.events.programme.Fans;
import ro.nibiru.events.programme.ProgrammeService;
import ro.nibiru.events.programme.ProgrammeSpec;
import ro.nibiru.events.util.Frames;
import ro.nibiru.events.util.Props;

/**
 * Arena A between the acts (docs/PROGRAMME.md#arena-a-between-the-acts): the crowd that lives in front of the stage, the music
 * that plays when nobody is on, and the playlist of light shows for Your show.
 */
public final class ArenaService {

    private final NibiruEventsPlugin plugin;
    private final Random random = new Random();
    private BukkitTask task;
    private long tick;

    // arena.yml
    private boolean crowdOn;
    private int front;
    private int back;
    private List<CrowdPlan.Box> frontBoxes = List.of();
    private List<CrowdPlan.Box> backBoxes = List.of();
    private List<CrowdPlan.Box> keep = List.of();
    private double up;
    private List<ItemStack> holds = List.of();
    private int holdEvery;
    private int riders;
    private double radius;
    private int lingerTicks;
    private boolean musicOn;
    private double volume;
    private long gapMillis;
    private Deck<String> tracks = new Deck<>(List.of(), random);
    private Deck<LightShow> lightShows = new Deck<>(List.of(), random);

    private Fans crowd;
    private long lastNear = Long.MIN_VALUE / 2;

    private Track playing;
    private long startedAt;          // System.nanoTime() of beat zero of the file
    private long nextAt;             // when the next song may start, after a gap
    private final Set<UUID> heard = new HashSet<>();

    public ArenaService(NibiruEventsPlugin plugin) {
        this.plugin = plugin;
    }

    public void load(File folder) {
        stop();
        YamlConfiguration arena = YamlConfiguration.loadConfiguration(new File(folder, "arena.yml"));
        try {
            ConfigurationSection c = arena.getConfigurationSection("crowd");
            crowdOn = c != null && c.getBoolean("enabled", true);
            if (c != null) {
                front = c.getInt("front.count", 45);
                back = c.getInt("back.count", 12);
                frontBoxes = boxes(c.getList("front.blocks"));
                backBoxes = boxes(c.getList("back.blocks"));
                keep = boxes(c.getList("keep-out"));
                up = c.getDouble("up", -5);
                holds = c.getStringList("hold").stream().map(LifeService::item).flatMap(java.util.Optional::stream).toList();
                holdEvery = c.getInt("hold-every", 3);
                riders = c.getInt("on-shoulders", 4);
                radius = c.getDouble("radius", 96);
                lingerTicks = c.getInt("linger-seconds", 30) * 20;
            }
            ConfigurationSection m = arena.getConfigurationSection("music");
            musicOn = m != null && m.getBoolean("enabled", true);
            volume = m == null ? 5 : m.getDouble("volume", 5);
            gapMillis = Math.clamp(m == null ? 800 : m.getLong("gap-ms", 800), 0, 2000);
            List<String> ids = m == null ? List.of() : m.getStringList("tracks").stream().filter(id -> plugin.music().track(id).isPresent()).toList();
            tracks = new Deck<>(ids, random);
            List<LightShow> shows = LightShow.playlist(YamlConfiguration.loadConfiguration(new File(folder, "lightshows.yml")));
            lightShows = new Deck<>(shows, random);
            plugin.getLogger().info("Arena A: " + (crowdOn ? front + back + " oameni in public, " : "fara public, ") + ids.size() + " piese intre artisti, "
                    + shows.size() + " show-uri de lumini");
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.SEVERE, "arena.yml / lightshows.yml: " + e.getMessage(), e);
        }
        plugin.programme().shareCrowd(stageId -> stageId.equals(ProgrammeService.MAIN) ? crowd : null);
        if (task == null) task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 80L, 1L);
    }

    public void shutdown() {
        if (task != null) task.cancel();
        task = null;
        stop();
    }

    private void stop() {
        quiet();
        if (crowd != null) crowd.dispose();
        crowd = null;
    }

    /** The next light show for a player's show: none twice before all have run. Null when the playlist is empty. */
    public LightShow nextLightShow() {
        return lightShows.next();
    }

    public int lightShowCount() {
        return lightShows.size();
    }

    public int crowdSize() {
        return crowd == null ? 0 : crowd.size();
    }

    public String nowPlaying() {
        return playing == null ? "" : playing.name();
    }

    // ------------------------------------------------------------------ every tick

    private void tick() {
        tick++;
        ProgrammeService programme = plugin.programme();
        ProgrammeSpec.Stage stage = programme.stage(ProgrammeService.MAIN).orElse(null);
        Location anchor = stage == null ? null : plugin.zones().anchor(stage.anchor()).orElse(null);
        if (anchor == null || !Props.loaded(anchor)) {
            if (crowd != null || playing != null) stop();
            return;
        }
        try {
            if (tick % 20 == 0) crowd(stage, anchor);
            boolean busy = programme.on(ProgrammeService.MAIN).isPresent() || programme.held(ProgrammeService.MAIN);
            boolean quiet = busy || programme.organiserShow() || plugin.moments().running();
            List<Player> audience = programme.audience(stage);
            music(stage, quiet, audience);
            // An act or a player's show leads the crowd while it is on.
            if (!busy && crowd != null) crowd.tick(beat(), 0.55);
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "Arena A: " + e.getMessage(), e);
            stop();
        }
    }

    private void crowd(ProgrammeSpec.Stage stage, Location anchor) {
        if (!crowdOn) return;
        boolean near = Props.anyPlayerNear(anchor, radius);
        if (near) lastNear = tick;
        if (crowd == null && near) {
            long seed = tick / 72000; // the same people for an hour
            List<Location> spots = new ArrayList<>();
            List<double[]> plan = new ArrayList<>(CrowdPlan.spots(frontBoxes, front, 0.7, keep, 1.25, seed));
            plan.addAll(CrowdPlan.spots(backBoxes, back, 0.2, keep, 1.6, seed + 1));
            for (double[] p : plan) {
                Location at = Fans.ground(Frames.offset(anchor, p[0], up, p[1]));
                if (at != null) spots.add(at);
            }
            Location face = Frames.offset(anchor, stage.mark("front"));
            crowd = Fans.standing(spots, face, holds, holdEvery, riders, seed, plugin.getLogger());
        } else if (crowd != null && !near && tick - lastNear > lingerTicks && plugin.programme().on(ProgrammeService.MAIN).isEmpty()
                && !plugin.programme().held(ProgrammeService.MAIN)) {
            crowd.dispose();
            crowd = null;
        }
    }

    // ------------------------------------------------------------------ the music between the acts

    private void music(ProgrammeSpec.Stage stage, boolean quiet, List<Player> audience) {
        if (!musicOn || quiet || audience.isEmpty()) {
            quiet();
            return;
        }
        long now = System.nanoTime();
        if (playing != null && millis(now) >= playing.lengthMillis()) {
            quiet();
            nextAt = now + gapMillis * 1_000_000L;
        }
        if (playing == null) {
            if (now < nextAt) return;
            String id = tracks.next();
            playing = id == null ? null : plugin.music().track(id).orElse(null);
            if (playing == null) return;
            startedAt = now;
            for (Player p : audience) hear(stage, p);
            return;
        }
        // Who walks in late hears the song from the top on the next bar: in time with the crowd and the lights, not with the others'
        // words. Close to the end they wait for the next song, which comes for everybody at once.
        double into = millis(now);
        double left = playing.lengthMillis() - into;
        Set<UUID> here = new HashSet<>();
        for (Player p : audience) {
            here.add(p.getUniqueId());
            if (heard.contains(p.getUniqueId()) || left < 15000) continue;
            heard.add(p.getUniqueId());
            double bar = playing.grid().barMillis();
            long wait = Math.max(1, Math.round((bar - Math.floorMod((long) (into - playing.grid().offsetMillis()), (long) bar)) / 50));
            Track song = playing;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (playing == song && p.isOnline()) sound(stage, p, song);
            }, wait);
        }
        // Out of the arena: the song stops for them.
        for (var it = heard.iterator(); it.hasNext(); ) {
            UUID id = it.next();
            if (here.contains(id)) continue;
            it.remove();
            Player p = Bukkit.getPlayer(id);
            if (p != null) p.stopSound(SoundStop.named(Key.key(playing.sound())));
        }
    }

    private void hear(ProgrammeSpec.Stage stage, Player player) {
        heard.add(player.getUniqueId());
        sound(stage, player, playing);
    }

    private void sound(ProgrammeSpec.Stage stage, Player player, Track track) {
        plugin.zones().anchor(stage.speaker()).ifPresent(from -> player.playSound(
                Sound.sound(Key.key(track.sound()), Sound.Source.RECORD, (float) volume, 1), from.getX(), from.getY(), from.getZ()));
    }

    /** Stops the song for everybody who has it. */
    private void quiet() {
        if (playing != null) {
            SoundStop stop = SoundStop.named(Key.key(playing.sound()));
            heard.stream().map(Bukkit::getPlayer).filter(java.util.Objects::nonNull).forEach(p -> p.stopSound(stop));
        }
        heard.clear();
        playing = null;
    }

    private double millis(long now) {
        return (now - startedAt) / 1e6;
    }

    /** Beats of the song between the acts, for the crowd; NaN when none plays. */
    private double beat() {
        if (playing == null) return Double.NaN;
        double t = millis(System.nanoTime()) - playing.grid().offsetMillis();
        return t < 0 ? Double.NaN : t / playing.grid().beatMillis();
    }

    private static List<CrowdPlan.Box> boxes(List<?> raw) {
        List<CrowdPlan.Box> out = new ArrayList<>();
        if (raw != null) for (Object o : raw) {
            if (o instanceof List<?> l && l.size() == 4) {
                double[] v = l.stream().mapToDouble(x -> ((Number) x).doubleValue()).toArray();
                out.add(new CrowdPlan.Box(v[0], v[1], v[2], v[3]));
            }
        }
        return out;
    }
}
