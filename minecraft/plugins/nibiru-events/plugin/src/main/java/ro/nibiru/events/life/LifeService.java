package ro.nibiru.events.life;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MainHand;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import ro.nibiru.events.api.analytics.AnalyticsService;
import ro.nibiru.events.api.zone.ZoneEnterEvent;
import ro.nibiru.events.api.zone.ZoneService;
import ro.nibiru.events.util.EventClock;
import ro.nibiru.events.util.Frames;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/**
 * Makes the zones feel alive. Each area in {@code life.yml} has NPCs (mannequins: player-shaped, with skins from the
 * resource pack) that play a looping scene (lines in speech bubbles, gestures, sounds), and an intro a player sees
 * when arriving (title, narration, camera flight). NPCs exist only while a player is near, so empty areas cost
 * nothing. Format and commands: docs/ZONE-LIFE.md.
 */
public final class LifeService implements Listener {

    static final String OWNER = "life";
    private static final long TICK = 2;

    private final Plugin plugin;
    private final Logger logger;
    private final ZoneService zones;
    private final AnalyticsService analytics;
    private final ZoneId timezone;
    private final IntroPlayer intros;
    private final Map<String, LifeSpec.Area> areas = new LinkedHashMap<>();
    private final Map<String, Live> live = new HashMap<>();
    private final Map<UUID, Map<String, String>> seen = new HashMap<>();
    private final Set<UUID> optOut = new HashSet<>();

    private File seenFile;
    private boolean introsEnabled = true;
    private boolean cameraEnabled = true;
    private boolean dirty;
    private BukkitTask task;
    private long ticks;

    /** Runtime state of an area while players are near. */
    private static final class Live {
        final Map<String, Mannequin> npcs = new LinkedHashMap<>();
        final Map<String, Entity> chairs = new HashMap<>();
        boolean local;
        final Set<UUID> inside = new HashSet<>();
        final Map<UUID, Bubble> bubbles = new HashMap<>();
        final Map<String, Route> routes = new HashMap<>();
        final Map<UUID, Long> greeting = new HashMap<>();
        final Map<String, Float> facing = new HashMap<>();
        final Map<String, TextDisplay> labels = new HashMap<>();
        final Map<String, Integer> talkNext = new HashMap<>();
        Location center;
        double sceneStart;
        double lastSceneTime = -1;
        boolean spawned;
        double lastBeat = Double.NaN;
        Instant nextLights = Instant.MIN;
        int lightCycle;
        List<UUID> lightViewers = List.of();
    }

    private ro.nibiru.events.fixture.SimpleFixtureService fixtures;

    /** The stage fixtures, for areas with {@code lights:} (the silent disco). */
    public void setFixtures(ro.nibiru.events.fixture.SimpleFixtureService fixtures) {
        this.fixtures = fixtures;
    }

    public LifeService(Plugin plugin, ZoneService zones, AnalyticsService analytics, ZoneId timezone) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.zones = zones;
        this.analytics = analytics;
        this.timezone = timezone;
        this.intros = new IntroPlayer(plugin);
    }

    // ------------------------------------------------------------------ load / save

    private final Set<String> venueAreas = new HashSet<>();
    /** Operator areas ({@code operators:} in life.yml, else the copy in the jar) and what their NPCs do. */
    private final Set<String> operatorAreas = new HashSet<>();
    private final Map<String, Duty> duties = new HashMap<>();
    private final Set<String> warnedHomes = new HashSet<>();

    public boolean isOperator(String id) { return operatorAreas.contains(id); }

    /**
     * Makes an NPC of an area do something when clicked. {@code npc} is an id, {@code prefix*} or {@code *}. Kept
     * across reloads of life.yml; the system that owns the action calls this again when it reloads.
     */
    public void duty(String area, String npc, Duty duty) {
        duties.put(area + "/" + npc, duty);
    }

    Duty dutyOf(String area, String npc) {
        Duty exact = duties.get(area + "/" + npc);
        if (exact != null) return exact;
        for (var e : duties.entrySet()) if (Duty.covers(e.getKey(), area, npc)) return e.getValue();
        return null;
    }

    /** False while a duty of the area says its system is not there (no ride, overlay not built...). */
    private boolean present(String area) {
        for (var e : duties.entrySet())
            if (e.getKey().startsWith(area + "/") && !e.getValue().present().getAsBoolean()) return false;
        return true;
    }

    /** The shipped copy of an operator, for {@code /ne life place} on a server whose life.yml has none yet. */
    public Optional<ConfigurationSection> shippedOperator(String id) {
        return Optional.ofNullable(shippedOperators().getConfigurationSection(id));
    }

    private ConfigurationSection shippedOperators() {
        var in = plugin.getResource("life.yml");
        if (in == null) return new YamlConfiguration();
        try (var reader = new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)) {
            var section = YamlConfiguration.loadConfiguration(reader).getConfigurationSection("operators");
            return section == null ? new YamlConfiguration() : section;
        } catch (IOException e) {
            return new YamlConfiguration();
        }
    }

    public boolean isVenue(String id) { return venueAreas.contains(id); }

    public void venue(String id, ConfigurationSection config) {
        if (areas.containsKey(id)) return;
        areas.put(id, LifeSpec.area(id, config));
        live.put(id, new Live());
        venueAreas.add(id);
    }

    public void closeVenue(String name) {
        for (String id : Set.copyOf(venueAreas)) if (id.startsWith(name + "-")) {
            var state = live.remove(id);
            if (state != null) despawn(state);
            areas.remove(id);
            venueAreas.remove(id);
        }
    }

    public void load(File file, File seenFile) {
        despawnAll();
        areas.clear();
        venueAreas.clear();
        live.clear();
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection settings = yaml.getConfigurationSection("settings");
        introsEnabled = settings == null || settings.getBoolean("intros", true);
        cameraEnabled = settings == null || settings.getBoolean("intro-camera", true);
        ConfigurationSection root = yaml.getConfigurationSection("areas");
        if (root != null) {
            for (String id : root.getKeys(false)) {
                try {
                    areas.put(id, LifeSpec.area(id, root.getConfigurationSection(id)));
                    live.put(id, new Live());
                } catch (RuntimeException e) {
                    logger.severe("Zona vie '" + id + "' din life.yml e invalida: " + e.getMessage());
                }
            }
        }
        operatorAreas.clear();
        // New operators ship in the jar: a server copy of life.yml is never overwritten, so the ones it lacks come from there.
        ConfigurationSection own = yaml.getConfigurationSection("operators");
        ConfigurationSection shipped = shippedOperators();
        Set<String> ids = new java.util.LinkedHashSet<>(shipped.getKeys(false));
        if (own != null) ids.addAll(own.getKeys(false));
        for (String id : ids) {
            ConfigurationSection section = own != null && own.isConfigurationSection(id)
                    ? own.getConfigurationSection(id) : shipped.getConfigurationSection(id);
            if (section == null || section.getBoolean("off", false) || areas.containsKey(id)) continue;
            try {
                areas.put(id, LifeSpec.area(id, section));
                live.put(id, new Live());
                operatorAreas.add(id);
            } catch (RuntimeException e) {
                logger.severe("Operatorul '" + id + "' din life.yml e invalid: " + e.getMessage());
            }
        }
        if (this.seenFile == null || !this.seenFile.equals(seenFile)) {
            this.seenFile = seenFile;
            loadSeen();
        }
        int npcs = areas.values().stream().mapToInt(a -> a.npcs().size()).sum();
        logger.info("Zone vii: " + areas.size() + " (NPC-uri: " + npcs + ", operatori: " + operatorAreas.size() + ")");
    }

    private void loadSeen() {
        seen.clear();
        optOut.clear();
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(seenFile);
        ConfigurationSection root = yaml.getConfigurationSection("seen");
        if (root != null) {
            for (String player : root.getKeys(false)) {
                ConfigurationSection p = root.getConfigurationSection(player);
                if (p == null) {
                    continue;
                }
                Map<String, String> map = new HashMap<>();
                p.getKeys(false).forEach(area -> map.put(area, p.getString(area)));
                try {
                    seen.put(UUID.fromString(player), map);
                } catch (IllegalArgumentException ignored) {
                    // skip bad keys
                }
            }
        }
        for (String id : yaml.getStringList("intro-off")) {
            try {
                optOut.add(UUID.fromString(id));
            } catch (IllegalArgumentException ignored) {
                // skip bad keys
            }
        }
    }

    public void save() {
        if (!dirty || seenFile == null) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        seen.forEach((player, map) -> map.forEach((area, when) -> yaml.set("seen." + player + "." + area, when)));
        yaml.set("intro-off", optOut.stream().map(UUID::toString).toList());
        try {
            yaml.save(seenFile);
            dirty = false;
        } catch (IOException e) {
            logger.log(Level.WARNING, "Nu am putut salva " + seenFile.getName(), e);
        }
    }

    // ------------------------------------------------------------------ lifecycle

    public void start() {
        Props.removeAll(OWNER);
        Props.removeAll("intro");
        Bukkit.getPluginManager().registerEvents(intros, plugin);
        Bukkit.getOnlinePlayers().forEach(intros::restore);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, TICK);
    }

    /** Reuse intro recovery (including SHIFT, logout and crash handling) for the lounge simulator. */
    public void simulator(Player player, Location seat) {
        var intro = new LifeSpec.Intro(true, LifeSpec.Repeat.ALWAYS, "<aqua>HYPE VR</aqua>",
                "Zbor peste statiune", List.of(new LifeSpec.Line(3, "Tine-te bine!")),
                List.of(new LifeSpec.CameraKey(0, new double[]{0, 10, 0}, new double[]{-6, 9, 15}),
                        new LifeSpec.CameraKey(2, new double[]{-6, 12, 8}, new double[]{-14, 8, 22}),
                        new LifeSpec.CameraKey(4, new double[]{-18, 15, 23}, new double[]{-32, 1, 36}),
                        new LifeSpec.CameraKey(7, new double[]{-42, 18, 35}, new double[]{-52, 0, 42})),
                "minecraft:entity.firework_rocket.launch");
        var ride = new LifeSpec.Area("hp_vr", "VR", "", null, "", 0, 0, intro, Map.of(), LifeSpec.Scene.EMPTY);
        intros.play(player, ride, seat, true);
    }

    public void stopSimulators() {
        intros.stopArea("hp_vr");
    }

    public void shutdown() {
        if (task != null) {
            task.cancel();
        }
        intros.stopAll();
        despawnAll();
        save();
    }

    private void tick() {
        ticks += TICK;
        double now = EventClock.now().toEpochMilli() / 1000.0;
        for (LifeSpec.Area area : areas.values()) {
            Live state = live.get(area.id());
            if (ticks % 20 == 0) {
                presence(area, state, now);
            }
            if (state.spawned) {
                walk(state);
                scene(area, state, now);
                if (state.local) {
                    var viewers = Props.playersNear(state.center, area.viewDistance());
                    state.chairs.values().forEach(e -> Props.audience(plugin, e, viewers));
                    state.npcs.values().forEach(e -> Props.audience(plugin, e, viewers));
                    state.bubbles.values().forEach(b -> Props.audience(plugin, b.display, viewers));
                }
                groove(area, state);
                lights(area, state);
                if (ticks % 10 == 0) {
                    proximityIntro(area, state);
                    lookAround(area, state);
                    labels(area, state);
                }
            }
            state.bubbles.values().removeIf(b -> b.update(ticks));
        }
    }

    // ------------------------------------------------------------------ presence

    /** Where an area is: its anchor or core point, else the {@code at} fallback from life.yml. */
    public Optional<Location> center(LifeSpec.Area area) {
        Optional<Location> anchor = zones.anchor(area.center());
        if (anchor.isPresent()) {
            return anchor;
        }
        double[] at = area.fallback();
        if (at == null || Bukkit.getWorlds().isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Location(Bukkit.getWorlds().getFirst(), at[0], at[1], at[2], (float) at[3], 0));
    }

    private void presence(LifeSpec.Area area, Live state, double now) {
        Optional<Location> center = center(area);
        if (center.isEmpty()) {
            return;
        }
        boolean wanted = Props.anyPlayerNear(center.get(), area.viewDistance()) && Props.loaded(center.get())
                && present(area.id());
        if (wanted) {
            if (!state.spawned) {
                state.center = center.get();
                state.local = area.id().equals("fool-club") || area.id().equals("spacetheatre-door");
                state.spawned = true;
                state.sceneStart = now;
                state.lastSceneTime = -1;
            }
            for (LifeSpec.Npc spec : area.npcs().values()) {
                Mannequin current = state.npcs.get(spec.id());
                if (current != null && current.isValid()) {
                    if (!current.isOnGround() && Math.abs(current.getVelocity().getY()) > .001
                            && current.getVelocity().getY() > -.65) continue;
                    if (validPosition(state, spec, current)) continue;
                    current.remove();
                }
                state.npcs.remove(spec.id());
                Entity oldSeat = state.chairs.remove(spec.id());
                if (oldSeat != null) oldSeat.remove();
                state.routes.remove(spec.id());
                try {
                    Walkable.near(Frames.offset(state.center, spec.offset()), at -> state.npcs.values().stream()
                            .noneMatch(other -> other.getLocation().distanceSquared(at) < .81)).ifPresent(at -> {
                        Location home = Frames.offset(state.center, spec.offset());
                        if (operatorAreas.contains(area.id()) && at.distanceSquared(home) > .01
                                && warnedHomes.add(area.id() + "/" + spec.id()))
                            logger.warning("Operatorul " + area.id() + "/" + spec.id() + " nu incape la " + home.getBlockX() + " "
                                    + home.getBlockY() + " " + home.getBlockZ() + ", sta la " + at.getBlockX() + " " + at.getBlockY()
                                    + " " + at.getBlockZ() + ". Muta-l cu /ne life place.");
                        Mannequin npc = spawn(spec, state.center, at, state.local);
                        if ("seated".equals(spec.pose())) {
                            var chair = at.getWorld().spawn(npc.getLocation(), org.bukkit.entity.ArmorStand.class, a -> {
                                Props.tag(a, OWNER);
                                a.setMarker(true);
                                a.setVisible(false);
                                a.setVisibleByDefault(!state.local);
                                a.setGravity(false);
                                a.setInvulnerable(true);
                            });
                            if (!chair.addPassenger(npc)) {
                                chair.remove();
                                npc.remove();
                                return;
                            }
                            state.chairs.put(spec.id(), chair);
                        }
                        state.npcs.put(spec.id(), npc);
                        state.facing.put(spec.id(), npc.getLocation().getYaw());
                        if (!spec.path().isEmpty()) state.routes.put(spec.id(), new Route(at, spec, state.center));
                    });
                } catch (RuntimeException e) {
                    logger.warning(area.id() + "/" + spec.id() + ": " + e.getMessage());
                }
            }
        } else if (!wanted && state.spawned) {
            lightsOff(area, state);
            despawn(state);
        }
    }

    // ------------------------------------------------------------------ silent disco: groove and lights

    private void groove(LifeSpec.Area area, Live state) {
        if (area.groove().npcs().isEmpty()) return;
        double beat = GrooveMoves.beat(EventClock.now().toEpochMilli(), area.groove().bpm());
        double last = state.lastBeat;
        state.lastBeat = beat;
        if (Double.isNaN(last)) return;
        boolean onBeat = Math.floor(beat) > Math.floor(last);
        boolean half = !onBeat && Math.floor(beat * 2) > Math.floor(last * 2);
        if (!onBeat && !half) return;
        long n = (long) Math.floor(beat);
        state.npcs.forEach((id, npc) -> {
            if (!npc.isValid() || !area.groove().selects(id) || state.bubbles.containsKey(npc.getUniqueId())) return;
            int style = GrooveMoves.style(id);
            float yaw = state.facing.getOrDefault(id, npc.getLocation().getYaw());
            if (onBeat) GrooveMoves.onBeat(npc, style, n, yaw);
            else GrooveMoves.offBeat(npc, style, yaw);
        });
    }

    /** Keeps the area's fixtures sweeping in its colours, for the players near it only. */
    private void lights(LifeSpec.Area area, Live state) {
        LifeSpec.Lights spec = area.lights();
        if (spec.targets().isEmpty() || fixtures == null || state.center == null) return;
        List<Player> viewers = Props.playersNear(state.center, spec.radius()).stream()
                .filter(p -> p.getGameMode() != GameMode.SPECTATOR).toList();
        List<UUID> ids = viewers.stream().map(Player::getUniqueId).toList();
        Instant now = EventClock.now();
        if (now.isBefore(state.nextLights) && ids.equals(state.lightViewers)) return;
        state.lightViewers = ids;
        if (viewers.isEmpty()) {
            lightsOff(area, state);
            return;
        }
        long every = Math.round(spec.every() * 1000);
        state.nextLights = now.plusMillis(every);
        int cycle = state.lightCycle++;
        List<ro.nibiru.events.api.fixture.Fixture> heads = spec.targets().stream()
                .flatMap(t -> fixtures.resolve(t).stream()).distinct().toList();
        for (int i = 0; i < heads.size(); i++) {
            String color = spec.colors().get(Math.floorMod(i + cycle, spec.colors().size()));
            boolean forward = Math.floorMod(i + cycle, 2) == 0;
            List<String> target = List.of(heads.get(i).id());
            // Sweep around the head's own aim (its yaw in fixtures.yml), not around the anchor's facing.
            double aim = heads.get(i).defaults().get("yaw") instanceof Number n ? n.doubleValue() : 0;
            fixtures.trigger(target, "all", new ro.nibiru.events.api.fixture.FixtureAction("color",
                    Map.of("color", color, "dimmer", 1), viewers, 500, 0));
            fixtures.trigger(target, "all", new ro.nibiru.events.api.fixture.FixtureAction("sweep", Map.of(
                    "color", color,
                    "from-yaw", aim + (forward ? -1 : 1) * spec.swing(), "to-yaw", aim + (forward ? 1 : -1) * spec.swing(),
                    "period", (every / 2) + "ms", "duration", (every + 1000) + "ms"), viewers, 500, 0));
        }
    }

    private void lightsOff(LifeSpec.Area area, Live state) {
        state.lightViewers = List.of();
        state.nextLights = Instant.MIN;
        if (area.lights().targets().isEmpty() || fixtures == null) return;
        fixtures.trigger(area.lights().targets(), "all",
                new ro.nibiru.events.api.fixture.FixtureAction("off", Map.of(), List.of(), 500, 0));
    }

    private static boolean validPosition(Live state, LifeSpec.Npc spec, Mannequin npc) {
        if (!"seated".equals(spec.pose())) return Walkable.valid(npc.getLocation());
        Entity chair = state.chairs.get(spec.id());
        return chair != null && chair.isValid() && chair.equals(npc.getVehicle()) && Walkable.valid(chair.getLocation());
    }

    private Mannequin spawn(LifeSpec.Npc spec, Location center, Location at, boolean local) {
        Location look = spec.lookAt() != null ? Frames.offset(center, spec.lookAt())
                : Frames.offset(center, 0, at.getY() - center.getY() + 1.6, 0);
        at = Frames.lookingAt(at, look);
        at.setPitch(0);
        return at.getWorld().spawn(at, Mannequin.class, m -> {
            NpcSkins.apply(m, spec, logger);
            m.setVisibleByDefault(!local);
            m.setDescription(null);
            m.setMainHand(MainHand.RIGHT);
            if (!spec.name().isEmpty()) {
                m.customName(Text.mm(spec.name()));
                m.setCustomNameVisible(spec.showName());
            }
            m.setInvulnerable(true);
            m.setSilent(true);
            m.setCollidable(false);
            m.setRemoveWhenFarAway(false);
            equip(m, spec);
            Pose pose = pose(spec.pose());
            if (pose != Pose.STANDING) {
                m.setPose(pose, true);
            }
            Props.tag(m, OWNER);
        });
    }

    private static void equip(Mannequin m, LifeSpec.Npc spec) {
        item(spec.mainHand()).ifPresent(i -> m.getEquipment().setItemInMainHand(i));
        item(spec.offHand()).ifPresent(i -> m.getEquipment().setItemInOffHand(i));
        item(spec.head()).ifPresent(i -> m.getEquipment().setHelmet(i));
    }

    /** A vanilla item id ({@code minecraft:cooked_beef}); with {@code @nibiru:prop/mic} after it, a custom item model. */
    public static Optional<ItemStack> item(String spec) {
        if (spec == null || spec.isBlank()) {
            return Optional.empty();
        }
        String[] parts = spec.split("@", 2);
        Material material = Material.matchMaterial(parts[0].trim());
        if (material == null || !material.isItem()) {
            return Optional.empty();
        }
        ItemStack stack = new ItemStack(material);
        if (parts.length == 2) {
            stack.editMeta(meta -> meta.setItemModel(org.bukkit.NamespacedKey.fromString(parts[1].trim())));
        }
        return Optional.of(stack);
    }

    private static Pose pose(String name) {
        try {
            Pose pose = Pose.valueOf(name.toUpperCase(Locale.ROOT));
            return Mannequin.validPoses().contains(pose) ? pose : Pose.STANDING;
        } catch (IllegalArgumentException e) {
            return Pose.STANDING;
        }
    }

    private void despawn(Live state) {
        state.npcs.values().forEach(Entity::remove);
        state.npcs.clear();
        state.chairs.values().forEach(Entity::remove);
        state.chairs.clear();
        state.facing.clear();
        state.lastBeat = Double.NaN;
        state.routes.clear();
        state.greeting.clear();
        state.bubbles.values().forEach(b -> b.display.remove());
        state.bubbles.clear();
        state.labels.values().forEach(Entity::remove);
        state.labels.clear();
        state.talkNext.clear();
        state.spawned = false;
    }

    private void despawnAll() {
        live.values().forEach(this::despawn);
    }

    // ------------------------------------------------------------------ scene

    private void scene(LifeSpec.Area area, Live state, double now) {
        LifeSpec.Scene scene = area.scene();
        if (scene.beats().isEmpty()) {
            return;
        }
        double time = (now - state.sceneStart) % scene.every();
        double last = state.lastSceneTime;
        for (LifeSpec.Beat beat : scene.beats()) {
            boolean due = last < 0 ? beat.at() <= time : (last <= time ? beat.at() > last && beat.at() <= time
                    : beat.at() > last || beat.at() <= time);
            if (due) {
                play(area, state, beat);
            }
        }
        state.lastSceneTime = time;
    }

    /** Restarts an area's scene from the first beat (an arriving player sees it from the start). */
    public void restartScene(String areaId) {
        Live state = live.get(areaId);
        if (state != null) {
            state.sceneStart = EventClock.now().toEpochMilli() / 1000.0;
            state.lastSceneTime = -1;
        }
    }

    private void play(LifeSpec.Area area, Live state, LifeSpec.Beat beat) {
        for (Mannequin npc : select(state, beat.npc())) {
            if (!beat.say().isEmpty()) {
                say(state, npc, beat.say());
            }
            if (!beat.anim().isEmpty()) {
                Animations.play(plugin, npc, beat.anim());
            }
            if (!beat.particle().isEmpty()) {
                particle(npc, beat.particle(), state.local ? Props.playersNear(state.center, area.viewDistance())
                        : Props.playersNear(npc.getLocation(), 32));
            }
            if (!beat.sound().isEmpty()) {
                sound(npc.getLocation(), beat.sound(), state.local ? Props.playersNear(state.center, area.viewDistance())
                        : Props.playersNear(npc.getLocation(), 24));
            }
        }
    }

    private static List<Mannequin> select(Live state, String selector) {
        if (selector.equals("*")) {
            return List.copyOf(state.npcs.values());
        }
        if (selector.endsWith("*")) {
            String prefix = selector.substring(0, selector.length() - 1);
            return state.npcs.entrySet().stream().filter(e -> e.getKey().startsWith(prefix)).map(Map.Entry::getValue).toList();
        }
        Mannequin npc = state.npcs.get(selector);
        return npc == null ? List.of() : List.of(npc);
    }

    private record Bubble(Mannequin speaker, TextDisplay display, BubbleLayout.Spot spot, long start) {
        boolean update(long now) {
            long age = now - start;
            if (age >= 76 || !speaker.isValid() || !display.isValid()) {
                display.remove();
                return true;
            }
            if (age == 2 || age == 66) {
                fade(display, age == 2);
            }
            return false;
        }

        static void fade(TextDisplay display, boolean visible) {
            display.setInterpolationDelay(0);
            display.setTextOpacity((byte) (visible ? 255 : 4));
            display.setBackgroundColor(Color.fromARGB(visible ? 180 : 0, 18, 10, 31));
        }
    }

    private void say(Live state, Mannequin npc, String text) {
        // Reuse the entity and renew its lifetime. No delayed task can remove a newer line.
        UUID id = npc.getUniqueId();
        Bubble old = state.bubbles.get(id);
        String plain = MiniMessage.miniMessage().stripTags(text);
        String wrapped = BubbleLayout.wrap(plain);
        var line = Text.mm(plain.equals(wrapped) ? text : Text.escape(wrapped));
        if (old != null && old.display.isValid()) {
            if (!state.local) for (Player viewer : Props.playersNear(npc.getLocation(), 32)) viewer.showEntity(plugin, old.display);
            old.display.text(line);
            Bubble.fade(old.display, true);
            state.bubbles.put(id, new Bubble(npc, old.display, old.spot, ticks));
            return;
        }
        Location at = npc.getLocation();
        // Above an operator's label, when it has one.
        int rows = state.labels.entrySet().stream().filter(e -> e.getValue().isValid() && npc.equals(state.npcs.get(e.getKey())))
                .mapToInt(e -> Duty.rows(MiniMessage.miniMessage().serialize(e.getValue().text()))).findFirst().orElse(0);
        double lift = rows == 0 ? 0 : LABEL_UP + rows * LABEL_ROW + .08 - 2.62;
        at.setY(lift + BubbleLayout.bottom(at.getX(), at.getY(), at.getZ(),
                state.bubbles.values().stream().map(Bubble::spot).toList()));
        TextDisplay bubble = at.getWorld().spawn(at, TextDisplay.class, d -> {
            d.setVisibleByDefault(false);
            d.text(line);
            d.setBillboard(Display.Billboard.CENTER);
            var transform = d.getTransformation();
            transform.getScale().set(BubbleLayout.SCALE);
            d.setTransformation(transform);
            d.setLineWidth(BubbleLayout.WIDTH);
            d.setInterpolationDuration(8);
            Bubble.fade(d, false);
            d.setShadowed(true);
            d.setViewRange(0.4f);
            Props.tag(d, OWNER);
        });
        if (!state.local) for (Player viewer : Props.playersNear(at, 32)) viewer.showEntity(plugin, bubble);
        state.bubbles.put(id, new Bubble(npc, bubble,
                new BubbleLayout.Spot(at.getX(), at.getY(), at.getZ()), ticks));
    }

    private static void particle(Mannequin npc, String name, List<Player> viewers) {
        try {
            Particle particle = Particle.valueOf(name.toUpperCase(Locale.ROOT));
            if (particle.getDataType() != Void.class) {
                return;
            }
            Location at = npc.getLocation().add(0, npc.getHeight() + 0.3, 0);
            for (Player p : viewers) {
                p.spawnParticle(particle, at, 6, 0.3, 0.2, 0.3, 0.02);
            }
        } catch (IllegalArgumentException ignored) {
            // unknown particle name: nothing
        }
    }

    private static void sound(Location at, String key, List<Player> viewers) {
        try {
            Sound sound = Sound.sound(Key.key(key), Sound.Source.NEUTRAL, 1f, 1f);
            for (Player p : viewers) {
                p.playSound(sound, at.getX(), at.getY(), at.getZ());
            }
        } catch (RuntimeException ignored) {
            // bad key: nothing
        }
    }

    static final class Route {
        final List<Location> stops = new java.util.ArrayList<>();
        int next = 1;
        long waitUntil;
        final String pickup;
        boolean serving;

        Route(Location home, LifeSpec.Npc spec, Location center) {
            pickup = spec.pickup();
            stops.add(home);
            spec.path().forEach(offset -> stops.add(Frames.offset(center, offset)));
        }

        /** Return true at the end of the exit lane, when the carried order should disappear. */
        boolean arrive(long now) {
            int stop = next;
            next = (next + 1) % stops.size();
            if (pickup.isBlank()) {
                waitUntil = now + 60;
            } else if (stop == 1) {
                serving = true;
                // Stagger the counters so the three lines do not all advance together.
                waitUntil = now + 100 + Math.floorMod(pickup.hashCode(), 41);
            } else if (stop == stops.size() - 1) {
                return true;
            }
            return false;
        }
    }

    private void walk(Live state) {
        state.routes.forEach((key, route) -> {
            Mannequin npc = state.npcs.get(key);
            if (!npc.isValid() || ticks < route.waitUntil || state.bubbles.containsKey(npc.getUniqueId())) return;
            if (route.serving) {
                item(route.pickup).ifPresent(npc.getEquipment()::setItemInMainHand);
                route.serving = false;
            }
            Location here = npc.getLocation(), target = route.stops.get(route.next);
            if (here.distanceSquared(target) < .001) {
                if (route.arrive(ticks)) npc.getEquipment().setItemInMainHand(null);
                return;
            }
            Vector step = target.toVector().subtract(here.toVector());
            if (step.lengthSquared() > 64 || Math.abs(step.getY()) > .001) return;
            Location to = here.clone().setDirection(step);
            to.add(step.multiply(Math.min(1, .14 / step.length())));
            if (Walkable.segment(here, to) && state.npcs.values().stream().noneMatch(other ->
                    other != npc && other.getLocation().distanceSquared(to) < .81)) npc.teleport(to);
        });
    }

    public List<String> check() {
        var issues = new java.util.ArrayList<String>();
        for (var area : areas.values()) {
            Location center = center(area).orElse(null);
            if (center == null) {
                issues.add(area.id() + " - lipseste centrul");
                continue;
            }
            for (var spec : area.npcs().values()) {
                String id = area.id() + "/" + spec.id();
                Location home = Frames.offset(center, spec.offset());
                if (!Walkable.valid(home)) issues.add(id + " - bloc invalid " + home.toVector());
                var npc = live.get(area.id()).npcs.get(spec.id());
                if (npc != null && npc.isValid() && (npc.isOnGround() || Math.abs(npc.getVelocity().getY()) < .001)
                        && !validPosition(live.get(area.id()), spec, npc))
                    issues.add(id + " - pozitie activa invalida " + npc.getLocation().toVector());
                var stops = new Route(home, spec, center).stops;
                for (int i=1; i<=spec.path().size()+1 && stops.size()>1; i++) {
                    if (!Walkable.segment(stops.get(i-1), stops.get(i % stops.size())))
                        issues.add(id + " - traseu blocat " + i);
                }
            }
        }
        return issues;
    }

    private void lookAround(LifeSpec.Area area, Live state) {
        state.npcs.forEach((key, npc) -> {
            if (!npc.isValid() || npc.getPose() != Pose.STANDING || area.groove().selects(key)) return;
            Location eye = npc.getEyeLocation();
            var guest = Props.playersNear(eye, 4).stream().filter(p -> p.getGameMode() != GameMode.SPECTATOR
                    && npc.hasLineOfSight(p)).min(java.util.Comparator.comparingDouble(p -> eye.distanceSquared(p.getLocation())));
            var spec = area.npcs().get(key);
            if (guest.isEmpty() && state.routes.containsKey(key)) return;
            Location target = guest.map(Player::getEyeLocation).orElseGet(() ->
                    spec.lookAt() == null ? state.center.clone().add(0,1.6,0) : Frames.offset(state.center, spec.lookAt()));
            Location turned = Frames.lookingAt(eye, target);
            npc.setRotation(turned.getYaw(), Math.clamp(turned.getPitch(), -30f, 30f));
            UUID id = npc.getUniqueId();
            if (guest.isPresent() && !spec.talk().isEmpty() && !state.bubbles.containsKey(id)
                    && ticks >= state.greeting.getOrDefault(id, 0L)) {
                say(state, npc, operatorAreas.contains(area.id()) ? nextTalk(state, key, spec) : spec.talk().getFirst());
                state.greeting.put(id, ticks + 600);
            }
        });
    }

    // ------------------------------------------------------------------ intros

    @EventHandler
    public void onZoneEnter(ZoneEnterEvent event) {
        enteredZone(event.getPlayer(), event.zone().id());
    }

    /** A player entered a zone (ours or NibiruCore's); plays the intro of every area tied to that zone. */
    public void enteredZone(Player player, String zoneId) {
        for (LifeSpec.Area area : areas.values()) {
            if (zoneId.equals(area.zone())) {
                maybeIntro(player, area);
            }
        }
    }

    private void proximityIntro(LifeSpec.Area area, Live state) {
        if (area.radius() <= 0 || state.center == null) {
            return;
        }
        Set<UUID> now = new HashSet<>();
        for (Player player : Props.playersNear(state.center, area.radius())) {
            now.add(player.getUniqueId());
            if (!state.inside.contains(player.getUniqueId())) {
                maybeIntro(player, area);
            }
        }
        state.inside.retainAll(now);
        state.inside.addAll(now);
    }

    private void maybeIntro(Player player, LifeSpec.Area area) {
        LifeSpec.Intro intro = area.intro();
        // Somebody on their way to their own show has no time for the welcome camera of the zone around the stage.
        if (ro.nibiru.events.stage.AccessZones.guest(player) || player.isInsideVehicle() || !introsEnabled || !intro.enabled() || optOut.contains(player.getUniqueId()) || intros.isRunning(player)) {
            return;
        }
        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        if (!due(player.getUniqueId(), area.id(), intro.repeat())) {
            return;
        }
        playIntro(player, area, cameraEnabled);
    }

    /** Plays an area's intro now (also used by {@code /ne life intro}). */
    public boolean playIntro(Player player, LifeSpec.Area area, boolean camera) {
        Optional<Location> center = center(area);
        if (center.isEmpty()) {
            return false;
        }
        seen.computeIfAbsent(player.getUniqueId(), id -> new HashMap<>()).put(area.id(), EventClock.now().toString());
        dirty = true;
        restartScene(area.id());
        intros.play(player, area, center.get(), camera);
        analytics.track("zona.intro", player.getUniqueId(), Map.of("zona", area.id(), "camera", camera));
        return true;
    }

    private boolean due(UUID player, String areaId, LifeSpec.Repeat repeat) {
        String last = seen.getOrDefault(player, Map.of()).get(areaId);
        if (last == null) {
            return true;
        }
        Instant when;
        try {
            when = Instant.parse(last);
        } catch (RuntimeException e) {
            return true;
        }
        Instant now = EventClock.now();
        return switch (repeat) {
            case ONCE -> false;
            case DAILY -> !LocalDate.ofInstant(when, timezone).equals(LocalDate.ofInstant(now, timezone));
            case ALWAYS -> Duration.between(when, now).toMinutes() >= 10;
        };
    }

    public boolean setIntros(Player player, boolean on) {
        boolean changed = on ? optOut.remove(player.getUniqueId()) : optOut.add(player.getUniqueId());
        dirty |= changed;
        return changed;
    }

    public boolean introsOn(Player player) {
        return !optOut.contains(player.getUniqueId());
    }

    // ------------------------------------------------------------------ NPC talk and protection

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (Props.isOurs(event.getEntity(), OWNER)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTalk(PlayerInteractEntityEvent event) {
        if (event.getHand() != org.bukkit.inventory.EquipmentSlot.HAND) return;
        Entity clicked = event.getRightClicked();
        if (!(clicked instanceof Mannequin npc) || !Props.isOurs(npc, OWNER)) {
            return;
        }
        event.setCancelled(true);
        for (Map.Entry<String, LifeSpec.Area> entry : areas.entrySet()) {
            Live state = live.get(entry.getKey());
            for (Map.Entry<String, Mannequin> n : state.npcs.entrySet()) {
                if (n.getValue().equals(npc)) {
                    Duty duty = dutyOf(entry.getKey(), n.getKey());
                    if (duty != null) {
                        operate(event.getPlayer(), entry.getValue(), state, n.getKey(), npc, duty);
                        return;
                    }
                    List<String> talk = entry.getValue().npcs().get(n.getKey()).talk();
                    if (!talk.isEmpty()) {
                        String line = talk.get(ThreadLocalRandom.current().nextInt(talk.size()));
                        say(state, npc, line);
                        npc.swingMainHand();
                        analytics.track("npc.vorbit", event.getPlayer().getUniqueId(),
                                Map.of("zona", entry.getKey(), "npc", n.getKey()));
                    }
                    return;
                }
            }
        }
    }

    /** True for an NPC of this area: for whoever does more with a click than the talk line. */
    public boolean is(Entity npc, String areaId) {
        Live state = live.get(areaId);
        return state != null && npc instanceof Mannequin m && state.npcs.containsValue(m);
    }

    // ------------------------------------------------------------------ operators

    static final double LABEL_UP = 2.5, LABEL_ROW = .2;

    /** A click on an NPC with a duty: it turns to the player, runs the action and says the start or closed line. */
    private void operate(Player player, LifeSpec.Area area, Live state, String id, Mannequin npc, Duty duty) {
        if (player.getGameMode() == GameMode.SPECTATOR) return;
        if (player.getWorld() != npc.getWorld() || player.getLocation().distanceSquared(npc.getLocation()) > 36) {
            player.sendActionBar(Text.mm("<gold>Vino mai aproape.</gold>"));
            return;
        }
        Location turned = Frames.lookingAt(npc.getEyeLocation(), player.getEyeLocation());
        npc.setRotation(turned.getYaw(), Math.clamp(turned.getPitch(), -30f, 30f));
        npc.swingMainHand();
        boolean open = duty.open().getAsBoolean();
        boolean started;
        try {
            started = duty.use().test(player);
        } catch (RuntimeException e) {
            logger.log(Level.WARNING, "Operator " + area.id() + "/" + id, e);
            started = false;
        }
        String line = duty.line(open, started, area.npcs().get(id));
        if (!line.isEmpty()) say(state, npc, line);
        state.greeting.put(npc.getUniqueId(), ticks + 600);
        analytics.track("npc.operator", player.getUniqueId(), Map.of("zona", area.id(), "npc", id,
                "pornit", String.valueOf(open && started)));
    }

    private static String nextTalk(Live state, String id, LifeSpec.Npc spec) {
        int i = state.talkNext.merge(id, 1, Integer::sum) - 1;
        return spec.talk().get(Math.floorMod(i, spec.talk().size()));
    }

    /** Keeps the label of each operator over its head, with the text its system gives right now. */
    private void labels(LifeSpec.Area area, Live state) {
        if (!operatorAreas.contains(area.id()) && duties.keySet().stream().noneMatch(k -> k.startsWith(area.id() + "/"))) return;
        for (var entry : state.npcs.entrySet()) {
            Duty duty = dutyOf(area.id(), entry.getKey());
            String text = duty == null ? null : duty.label().get();
            TextDisplay label = state.labels.get(entry.getKey());
            Mannequin npc = entry.getValue();
            if (text == null || text.isBlank() || !npc.isValid()) {
                if (label != null) label.remove();
                state.labels.remove(entry.getKey());
                continue;
            }
            Location at = npc.getLocation().add(0, LABEL_UP, 0);
            at.setPitch(0);
            if (label == null || !label.isValid()) {
                label = at.getWorld().spawn(at, TextDisplay.class, d -> {
                    d.setVisibleByDefault(false);
                    d.setBillboard(Display.Billboard.VERTICAL);
                    d.setBrightness(new Display.Brightness(15, 15));
                    d.setShadowed(true);
                    d.setLineWidth(200);
                    d.setBackgroundColor(Color.fromARGB(150, 18, 10, 31));
                    var transform = d.getTransformation();
                    transform.getScale().set(LABEL_ROW / .25f);
                    d.setTransformation(transform);
                    d.setViewRange(.5f);
                    Props.tag(d, OWNER);
                });
                state.labels.put(entry.getKey(), label);
            } else if (label.getLocation().distanceSquared(at) > .0025) {
                label.teleport(at);
            }
            var component = Text.mm(text);
            if (!component.equals(label.text())) label.text(component);
            Props.audience(plugin, label, Props.playersNear(at, area.viewDistance()));
        }
    }

    // ------------------------------------------------------------------ info (commands)

    public Collection<LifeSpec.Area> all() {
        return Collections.unmodifiableCollection(areas.values());
    }

    public Optional<LifeSpec.Area> get(String id) {
        return Optional.ofNullable(areas.get(id));
    }

    public boolean isActive(String areaId) {
        Live state = live.get(areaId);
        return state != null && state.spawned;
    }

    public int npcCount(String areaId) {
        Live state = live.get(areaId);
        return state == null ? 0 : state.npcs.size();
    }

    /** Offset {@code [right, up, forward]} of a location in an area's frame (for placing NPCs from the game). */
    public Optional<double[]> offsetOf(LifeSpec.Area area, Location at) {
        return center(area).map(c -> {
            Vector d = at.toVector().subtract(c.toVector());
            Vector right = Frames.right(c.getYaw());
            Vector forward = Frames.forward(c.getYaw());
            return new double[]{round(d.dot(right)), round(d.getY()), round(d.dot(forward))};
        });
    }

    private static double round(double v) {
        return Math.round(v * 2) / 2.0;
    }

    /** Respawns an area's NPCs (after moving them or changing life.yml). */
    public void respawn(String areaId) {
        Live state = live.get(areaId);
        if (state != null) {
            despawn(state);
        }
    }
}
