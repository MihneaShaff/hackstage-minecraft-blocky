package ro.nibiru.events.programme;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.scheduler.BukkitTask;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.api.fixture.FixtureAction;
import ro.nibiru.events.api.show.ShowPlayback;
import ro.nibiru.events.fixture.model.FixtureModels;
import ro.nibiru.events.util.EventClock;
import ro.nibiru.events.util.Frames;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/** Puts the acts of the timetable on their stages, keeps the stages pretty in between, and takes orders from {@code /ne program}. */
public final class ProgrammeService {

    /** The stage sponsored moments and players' shows use too. */
    public static final String MAIN = "arena";
    private static final int CALM_TICKS = 14 * 20;
    private static final Duration PATIENCE = Duration.ofSeconds(75); // a sponsored moment may still be finishing

    private final NibiruEventsPlugin plugin;
    private final FixtureModels kit;
    private final ZoneId zone;
    private final Map<String, Performance> live = new LinkedHashMap<>();
    private final Map<String, Timetable.Slot> manual = new HashMap<>();
    private final Set<String> skipped = new HashSet<>();
    private final Map<UUID, String> own = new HashMap<>();
    private final Map<String, TextDisplay> signs = new HashMap<>();
    private final Map<String, String> signTexts = new HashMap<>();
    private final Map<String, Instant> watched = new HashMap<>();
    private final Set<String> holds = new HashSet<>();

    private Timetable timetable;
    private ProgrammeSpec spec;
    private File dataFile;
    private boolean enabled = true;
    private BukkitTask task;
    private long tick;

    public ProgrammeService(NibiruEventsPlugin plugin, FixtureModels kit, ZoneId zone) {
        this.plugin = plugin;
        this.kit = kit;
        this.zone = zone;
        this.timetable = new UiTimetable(new File(plugin.getDataFolder().getParentFile(), "NibiruCore/modules/ui"), zone, plugin.getLogger());
    }

    /** Reads programme/programme.yml. Runs after the zones and the stage's fixtures, because it adds to both. */
    public void load(File folder) {
        closeAll();
        Props.removeAll(Fans.OWNER);
        kit.closeAll();
        dataFile = new File(plugin.getDataFolder(), "data/programme.yml");
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(new File(folder, "programme.yml"));
        enabled = YamlConfiguration.loadConfiguration(dataFile).getBoolean("enabled", yaml.getBoolean("settings.enabled", true));
        try {
            spec = ProgrammeSpec.parse(yaml);
        } catch (RuntimeException e) {
            spec = null;
            plugin.getLogger().severe("programme.yml e gresit, scenele raman goale: " + e.getMessage());
            return;
        }
        addAnchors(yaml.getConfigurationSection("anchors"));
        plugin.fixtures().extend(new File(folder, "fixtures.yml"));
        kit.audienceRadius(96);
        for (ProgrammeSpec.Stage stage : spec.stages().values()) {
            plugin.zones().anchor(stage.anchor()).ifPresentOrElse(at -> {
                int i = 0;
                for (ProgrammeSpec.Piece piece : stage.kit()) {
                    Location place = Frames.offset(at, piece.offset());
                    place.setYaw(at.getYaw() + piece.yaw());
                    kit.place("programme-" + stage.id() + "-" + i++, piece.model(), place);
                }
            }, () -> plugin.getLogger().warning("Programul: scena '" + stage.id() + "' nu are ancora '" + stage.anchor() + "'"));
        }
        if (task == null) task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 40L, 1L);
        plugin.getLogger().info("Programul: " + spec.acts().size() + " artisti pe " + spec.stages().size() + " scene, orar din " + timetable.source()
                + (enabled ? "" : " (oprit)"));
    }

    /** Stage places we bring along. One that exists already, moved by a builder or in zones.yml, wins. */
    private void addAnchors(ConfigurationSection section) {
        if (section == null) return;
        for (String id : section.getKeys(false)) {
            List<Double> p = section.getDoubleList(id);
            if (p.size() < 4) continue;
            plugin.zones().addDefaultAnchor(id, new Location(Bukkit.getWorlds().getFirst(), p.get(0), p.get(1), p.get(2), p.get(3).floatValue(), 0));
        }
    }

    public void shutdown() {
        if (task != null) task.cancel();
        task = null;
        closeAll();
        kit.closeAll();
    }

    private void closeAll() {
        live.values().forEach(Performance::close);
        live.clear();
        own.clear();
        holds.clear();
        signs.values().forEach(TextDisplay::remove);
        signs.clear();
        signTexts.clear();
    }

    // ------------------------------------------------------------------ the loop

    private void tick() {
        tick++;
        Instant now = EventClock.now();
        if (tick % 20 == 0) {
            try {
                reconcile(now);
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.WARNING, "Programul: nu am putut citi orarul", e);
            }
            kit.refreshAudience();
        }
        for (var it = live.entrySet().iterator(); it.hasNext(); ) {
            Performance performance = it.next().getValue();
            try {
                performance.tick(now);
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.WARNING, "Programul: " + performance.act.id() + " s-a oprit", e);
                performance.close();
                skipped.add(performance.slot.key());
            }
            if (performance.done()) it.remove();
        }
        if (tick % CALM_TICKS == 0) calm();
    }

    private void reconcile(Instant now) {
        if (spec == null) return;
        manual.values().removeIf(slot -> !slot.live(now));
        own.keySet().removeIf(id -> plugin.shows().active().stream().noneMatch(p -> p.id().equals(id)));
        for (ProgrammeSpec.Stage stage : spec.stages().values()) {
            Location at = plugin.zones().anchor(stage.anchor()).orElse(null);
            if (at == null) continue;
            Timetable.Slot slot = due(stage, now).orElse(null);
            Performance running = live.get(stage.id());
            boolean taken = stage.main() && organiserShow();
            boolean near = Props.loaded(at) && (!audience(stage).isEmpty() || Props.anyPlayerNear(at, spec.awakeRadius()));
            if (near) watched.put(stage.id(), now);
            boolean awake = near || watched.getOrDefault(stage.id(), Instant.MIN).plusSeconds(10).isAfter(now);
            if (running != null) {
                if (!awake || taken) {
                    running.close();
                    live.remove(stage.id());
                } else if (slot == null || !slot.key().equals(running.slot.key())) {
                    running.finish();
                }
            } else if (slot != null && near && !taken && !holds.contains(stage.id())) {
                boolean arrive = now.isBefore(slot.start().plus(PATIENCE)) || manual.containsValue(slot);
                live.put(stage.id(), new Performance(plugin, this, stage, spec.act(slot.act(), slot.title()), slot, at, arrive));
                plugin.analytics().track("program.artist", Map.of("artist", slot.act(), "scena", stage.id()));
            }
            sign(stage, at, near, now);
        }
    }

    /** What should be on this stage now: an organiser's choice first, then the act that started last. */
    private Optional<Timetable.Slot> due(ProgrammeSpec.Stage stage, Instant now) {
        Timetable.Slot chosen = manual.get(stage.id());
        if (chosen != null) return Optional.of(chosen);
        if (!enabled) return Optional.empty();
        return timetable.between(now.minusSeconds(1), now.plusSeconds(1)).stream()
                .filter(s -> s.place().equals(stage.id()) && s.live(now) && !skipped.contains(s.key())).reduce((a, b) -> b);
    }

    private Optional<Timetable.Slot> upcoming(String stageId, Instant now) {
        if (!enabled) return Optional.empty();
        return timetable.between(now, now.plus(Duration.ofHours(24))).stream()
                .filter(s -> s.place().equals(stageId) && s.start().isAfter(now) && !skipped.contains(s.key())).findFirst();
    }

    // ------------------------------------------------------------------ the stage between acts

    private void calm() {
        if (spec == null) return;
        for (ProgrammeSpec.Stage stage : spec.stages().values()) {
            Performance running = live.get(stage.id());
            if (stage.calm().isEmpty() || running != null && running.singing() || holds.contains(stage.id()) || stage.main() && organiserShow()) continue;
            List<Player> viewers = audience(stage);
            if (viewers.isEmpty()) continue;
            light(stage, stage.calm().get((int) (tick / CALM_TICKS % stage.calm().size())), viewers);
        }
    }

    /** The crowd that lives at a stage (Arena A's, from arena.yml), if there is one now. */
    private java.util.function.Function<String, Fans> shared = id -> null;

    public void shareCrowd(java.util.function.Function<String, Fans> crowds) {
        shared = crowds == null ? id -> null : crowds;
    }

    /** The people in front of the stage: the crowd that lives there, or a new one that walks up for this act or show. */
    public Fans crowd(ProgrammeSpec.Stage stage, Location anchor, Location face, String hold, long seed) {
        Fans here = shared.apply(stage.id());
        return here != null ? here : new Fans(stage, anchor, face, hold, seed, plugin.getLogger());
    }

    /** Runs a few fixture actions now; targets may name parts of the rig, as in act shows. */
    public void light(ProgrammeSpec.Stage stage, List<ProgrammeSpec.Light> lights, Collection<? extends Player> viewers) {
        light(stage, lights, viewers, 500, 0);
    }

    /** The same, on a song's beat: {@code 2b} in a parameter is two beats of it, {@code step} drives the patterns. */
    public void light(ProgrammeSpec.Stage stage, List<ProgrammeSpec.Light> lights, Collection<? extends Player> viewers, double beatMillis, int step) {
        for (ProgrammeSpec.Light light : lights) {
            List<String> targets = new ArrayList<>();
            for (String target : light.targets()) {
                if (target.startsWith("act-")) targets.addAll(stage.rig().getOrDefault(target.substring(4), List.of()));
                else targets.add(target);
            }
            if (targets.isEmpty()) continue;
            Map<String, Object> params = new LinkedHashMap<>(light.params());
            Object pattern = params.remove("pattern");
            plugin.fixtures().trigger(targets, pattern == null ? "all" : String.valueOf(pattern),
                    new FixtureAction(light.action(), params, viewers, beatMillis, step));
        }
    }

    public void dark(ProgrammeSpec.Stage stage) {
        if (!stage.dark().isEmpty()) plugin.fixtures().trigger(stage.dark(), "all", new FixtureAction("off", Map.of(), List.of(), 0, 0));
    }

    private void sign(ProgrammeSpec.Stage stage, Location at, boolean near, Instant now) {
        if (stage.sign() == null) return;
        TextDisplay sign = signs.get(stage.id());
        if (!near) {
            if (sign != null) sign.remove();
            signs.remove(stage.id());
            signTexts.remove(stage.id());
            return;
        }
        Performance running = live.get(stage.id());
        String text = running != null
                ? "<" + running.act.color() + "><b>" + Text.escape(running.act.name()) + "</b>" + running.songName().map(s -> "\n<white>" + Text.escape(s)).orElse("")
                : upcoming(stage.id(), now).map(s -> "<#ffd05a>Urmeaza la " + clock(s.start()) + "\n<white><b>" + Text.escape(s.title()) + "</b>")
                        .orElse("<#ffd05a><b>" + Text.escape(stage.name()) + "</b>");
        if (sign != null && sign.isValid() && text.equals(signTexts.get(stage.id()))) return;
        signTexts.put(stage.id(), text);
        Component component = Text.mm(text);
        if (sign != null && sign.isValid()) {
            sign.text(component);
            return;
        }
        signs.put(stage.id(), at.getWorld().spawn(Frames.offset(at, stage.sign()), TextDisplay.class, d -> {
            d.text(component);
            d.setBillboard(Display.Billboard.VERTICAL);
            d.setBackgroundColor(org.bukkit.Color.fromARGB(0xE0211637));
            d.setBrightness(new Display.Brightness(15, 15));
            d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.Quaternionf(),
                    new org.joml.Vector3f(2), new org.joml.Quaternionf()));
            Props.tag(d, Fans.OWNER);
        }));
    }

    private String clock(Instant at) {
        return DateTimeFormatter.ofPattern("HH:mm").withZone(zone).format(at);
    }

    // ------------------------------------------------------------------ for the rest of the plugin

    public List<Player> audience(ProgrammeSpec.Stage stage) {
        if (!stage.zone().isEmpty()) return List.copyOf(plugin.zones().playersIn(stage.zone()));
        return plugin.zones().anchor(stage.anchor()).map(at -> Props.playersNear(at, stage.radius())).orElse(List.of());
    }

    void own(ShowPlayback playback, String stageId) {
        own.put(playback.id(), stageId);
    }

    /** One of our songs: its stage goes dark by itself, so it must not black out the other stages. */
    public boolean owns(ShowPlayback playback) {
        return own.containsKey(playback.id());
    }

    /** A song of ours on a stage that is not Arena A. */
    public boolean elsewhere(ShowPlayback playback) {
        String stage = own.get(playback.id());
        return stage != null && !stage.equals(MAIN);
    }

    /** An organiser's show on Arena A, running or starting within half a minute. Acts make room for it. */
    public boolean organiserShow() {
        return plugin.shows().active().stream().anyMatch(p -> p.isRunning() && !owns(p) && p.currentTick() > -600
                && plugin.events().venueOf(p).orElse("mainstage").equals("mainstage"));
    }

    public Optional<Performance> on(String stageId) {
        return Optional.ofNullable(live.get(stageId));
    }

    public Optional<ProgrammeSpec.Stage> stage(String id) {
        return spec == null ? Optional.empty() : Optional.ofNullable(spec.stages().get(id));
    }

    /** Keeps acts off a stage while somebody else uses it (a player's show). */
    public void hold(String stageId, boolean on) {
        if (on) holds.add(stageId);
        else holds.remove(stageId);
    }

    public boolean held(String stageId) {
        return holds.contains(stageId);
    }

    /** True when an act should be on this stage now, or within {@code margin}. */
    public boolean booked(String stageId, Duration margin) {
        Instant now = EventClock.now();
        ProgrammeSpec.Stage stage = spec == null ? null : spec.stages().get(stageId);
        return stage != null && (live.containsKey(stageId) || due(stage, now).isPresent()
                || upcoming(stageId, now).filter(s -> s.start().isBefore(now.plus(margin))).isPresent());
    }

    /** "URMEAZA" on the main stage's screens. */
    public Optional<Map.Entry<String, Instant>> next(String stageId) {
        return upcoming(stageId, EventClock.now()).map(s -> Map.entry(s.title(), s.start()));
    }

    // ------------------------------------------------------------------ /ne program

    public Collection<String> actIds() {
        return spec == null ? List.of() : spec.acts().keySet();
    }

    public List<String> list() {
        Instant now = EventClock.now();
        List<String> out = new ArrayList<>();
        out.add("<white>Programul urmatoarelor 24 de ore</white> <gray>(" + timetable.source() + (enabled ? "" : ", <red>oprit</red>") + ")</gray>");
        for (Timetable.Slot s : timetable.between(now, now.plus(Duration.ofHours(24)))) {
            out.add("<gray>" + clock(s.start()) + "-" + clock(s.end()) + "</gray> <white>" + Text.escape(s.title()) + "</white> <dark_gray>" + s.act() + " / " + s.place()
                    + "</dark_gray>" + (s.live(now) ? " <green>acum</green>" : "") + (skipped.contains(s.key()) ? " <red>sarit</red>" : ""));
        }
        return out;
    }

    public List<String> status() {
        List<String> out = new ArrayList<>();
        out.add(enabled ? "<green>Programul merge dupa orar.</green>" : "<yellow>Orarul e oprit; artistii urca doar cu /ne program start.</yellow>");
        if (spec == null) return List.of("<red>programme.yml e gresit; vezi consola.</red>");
        for (ProgrammeSpec.Stage stage : spec.stages().values()) {
            Performance running = live.get(stage.id());
            Instant now = EventClock.now();
            String what = running != null ? "<green>" + Text.escape(running.describe())
                    : stage.main() && organiserShow() ? "<yellow>show de organizator"
                    : due(stage, now).map(s -> "<gray>" + Text.escape(s.title()) + " asteapta public").orElse("<dark_gray>libera"
                            + upcoming(stage.id(), now).map(s -> ", urmeaza " + Text.escape(s.title()) + " la " + clock(s.start())).orElse(""));
            out.add("<white>" + stage.id() + "</white> " + what);
        }
        return out;
    }

    /** Puts an act on its stage now, for as long as the timetable gives it. */
    public String start(String act) {
        if (spec == null) return "<red>programme.yml e gresit; vezi consola.</red>";
        Instant now = EventClock.now();
        Timetable.Slot planned = timetable.between(now.minus(Duration.ofHours(12)), now.plus(Duration.ofHours(36))).stream()
                .filter(s -> s.act().equals(act)).findFirst().orElse(null);
        if (planned == null && !spec.acts().containsKey(act)) return "<red>Artist necunoscut: " + Text.escape(act) + "</red>";
        String place = planned != null && spec.stages().containsKey(planned.place()) ? planned.place() : MAIN;
        if (!spec.stages().containsKey(place)) return "<red>Artistul nu are scena in programme.yml.</red>";
        Duration length = planned == null ? Duration.ofMinutes(45) : Duration.between(planned.start(), planned.end());
        manual.put(place, new Timetable.Slot(act, planned == null ? "" : planned.title(), place, now, now.plus(length)));
        return "<green>" + Text.escape(spec.act(act, planned == null ? "" : planned.title()).name()) + " urca pe scena " + place + ".</green>"
                + (place.equals(MAIN) && organiserShow() ? " <yellow>Asteapta finalul show-ului de organizator.</yellow>" : "");
    }

    /** Ends an act that is on now, or takes its next run out of today's programme. */
    public String skip(String act) {
        Instant now = EventClock.now();
        manual.values().removeIf(s -> s.act().equals(act));
        Optional<Timetable.Slot> slot = timetable.between(now, now.plus(Duration.ofHours(24))).stream()
                .filter(s -> s.act().equals(act) && !skipped.contains(s.key())).findFirst();
        slot.ifPresent(s -> skipped.add(s.key()));
        live.values().stream().filter(p -> p.act.id().equals(act)).forEach(Performance::finish);
        return slot.isEmpty() ? "<yellow>Nimic de sarit pentru " + Text.escape(act) + " in urmatoarele 24 de ore.</yellow>"
                : "<green>Sarit: " + Text.escape(slot.get().title()) + " de la " + clock(slot.get().start()) + ".</green>";
    }

    /** Ends what is on stage now: one act, or all of them with null. */
    public String stop(String act) {
        Instant now = EventClock.now();
        int hit = 0;
        for (Performance p : live.values()) {
            if (act != null && !p.act.id().equals(act)) continue;
            p.finish();
            hit++;
        }
        manual.values().removeIf(s -> act == null || s.act().equals(act));
        for (Timetable.Slot s : timetable.between(now.minusSeconds(1), now.plusSeconds(1))) {
            if (s.live(now) && (act == null || s.act().equals(act))) skipped.add(s.key());
        }
        return hit == 0 ? "<yellow>Nu canta nimeni acum.</yellow>" : "<green>Opriti: " + hit + ". Fac o plecaciune si pleaca.</green>";
    }

    /** Ends the act on the main stage (or the only one playing) and brings the next one of the timetable. */
    public String next() {
        Instant now = EventClock.now();
        stop(null);
        return timetable.between(now, now.plus(Duration.ofHours(24))).stream().filter(s -> s.start().isAfter(now) && !skipped.contains(s.key())).findFirst()
                .map(s -> {
                    skipped.add(s.key());
                    return start(s.act());
                }).orElse("<yellow>Nu mai urmeaza nimeni in 24 de ore.</yellow>");
    }

    public String enable(boolean on) {
        enabled = on;
        YamlConfiguration data = new YamlConfiguration();
        data.set("enabled", on);
        try {
            data.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "Nu am putut salva data/programme.yml", e);
        }
        return on ? "<green>Artistii urmeaza din nou orarul.</green>" : "<yellow>Orarul e oprit. Cine canta acum face o plecaciune si pleaca.</yellow>";
    }
}
