package ro.nibiru.events.fixture;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;
import ro.nibiru.events.api.fixture.Fixture;
import ro.nibiru.events.api.fixture.FixtureAction;
import ro.nibiru.events.api.fixture.FixtureDriver;
import ro.nibiru.events.api.fixture.FixtureService;
import ro.nibiru.events.api.fixture.FixtureType;
import ro.nibiru.events.api.zone.ZoneService;
import ro.nibiru.events.fixture.model.FixtureModels;
import ro.nibiru.events.fx.FxRuntime;

/**
 * Echipamentele din {@code fixtures.yml} si driverele lor. Format (docs/STAGE-FX.md):
 *
 * <pre>
 * fixtures:
 *   laser-center: {type: laser, anchor: stage_truss, offset: [0, 0, 0], color: green}
 * arrays:                      # randuri de echipamente identice, distribuite intre doua puncte
 *   flames: {type: flame, anchor: stage_front, count: 6, from: [-30, 0, 1], to: [30, 0, 1], height: 8}
 * </pre>
 *
 * Orice cheie care nu e rezervata devine parametru implicit al echipamentului.
 */
public final class SimpleFixtureService implements FixtureService {

    private static final Set<String> RESERVED = Set.of(
            "type", "anchor", "offset", "groups", "group", "model", "animations", "count", "from", "to");

    private final FxRuntime runtime;
    private boolean flip;
    private final Presets presets = new Presets();
    private final Logger logger;
    private final ZoneService zones;
    private final FixtureModels models;
    private final FakeLights lights = new FakeLights();
    private final Map<String, Fixture> fixtures = new LinkedHashMap<>();
    private final Map<String, List<String>> groups = new LinkedHashMap<>();
    private final Map<FixtureType, FixtureDriver> drivers = new EnumMap<>(FixtureType.class);
    private final Set<String> warned = new HashSet<>();
    private boolean stageBuilt;
    private boolean centralBuilt;

    // Keep the original rig usable independently. Only the expansion needs the new mounting points.
    private boolean mounted(Fixture fixture) {
        if (Boolean.TRUE.equals(fixture.defaults().get("central-only"))) return centralBuilt;
        return stageBuilt || !Boolean.TRUE.equals(fixture.defaults().get("stage-only"));
    }

    public void stageBuilt(boolean built) {
        if (stageBuilt == built) return;
        stageBuilt = built;
        mount("stage-only", built);
    }

    public void centralBuilt(boolean built) {
        if (centralBuilt == built) return;
        centralBuilt = built;
        mount("central-only", built);
    }

    private void mount(String flag, boolean built) {
        for (Fixture fixture : fixtures.values()) {
            if (!Boolean.TRUE.equals(fixture.defaults().get(flag))) continue;
            if (!built) {
                runtime.stop(fixture.id());
                var driver = drivers.get(fixture.type());
                if (driver != null) driver.reset(fixture);
                models.remove(fixture.id());
            } else if (fixture.modelId().isPresent()) {
                locate(fixture).ifPresent(at -> models.place(fixture, at));
            }
        }
    }

    public SimpleFixtureService(Plugin plugin, ZoneService zones, FixtureModels models) {
        runtime = new FxRuntime(plugin);
        this.logger = plugin.getLogger();
        this.zones = zones;
        this.models = models;
    }

    /** Driverele de baza. {@code flipModels}: vezi {@code fixtures.flip-beam-models} din config.yml. */
    public void registerBuiltinDrivers(boolean flipModels) {
        flip = flipModels;
        registerDriver(FixtureType.CONFETTI, new PaperDriver(runtime, false));
        registerDriver(FixtureType.STREAMER, new PaperDriver(runtime, true));
        registerDriver(FixtureType.SMOKE, new SmokeDriver(runtime));
        registerDriver(FixtureType.WATER, new WaterDriver(runtime));
        registerDriver(FixtureType.SPARKULAR, new SparkularDriver(runtime));
        registerDriver(FixtureType.FLAME, new FlameDriver(runtime, lights));
        registerDriver(FixtureType.CO2, new Co2Driver(runtime));
        registerDriver(FixtureType.FIREWORK, new FireworkDriver(runtime));
        registerDriver(FixtureType.LASER, new LaserDriver(runtime, flipModels));
        registerDriver(FixtureType.LIGHT, new LightDriver(runtime, lights, flipModels));
    }

    // ------------------------------------------------------------------ incarcare

    public void load(File file) {
        blackout();
        models.closeAll();
        stageBuilt = false;
        centralBuilt = false;
        fixtures.clear();
        groups.clear();
        warned.clear();

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        presets.load(yaml.getConfigurationSection("presets"), logger::warning);
        add(yaml, file.getName());
        logger.info("Echipamente de scena: " + fixtures.size() + " (grupuri: " + groups().size() + ")");
    }

    /** More fixtures and rows from another file, on top of the loaded rig. Ids that exist already are reported and skipped. */
    public void extend(File file) {
        add(YamlConfiguration.loadConfiguration(file), file.getName());
    }

    private void add(YamlConfiguration yaml, String file) {
        Set<String> before = Set.copyOf(fixtures.keySet());
        ConfigurationSection single = yaml.getConfigurationSection("fixtures");
        if (single != null) {
            for (String id : single.getKeys(false)) {
                try {
                    add(parse(id, single.getConfigurationSection(id), null));
                } catch (RuntimeException e) {
                    logger.severe("Fixture '" + id + "' din " + file + " e invalid: " + e.getMessage());
                }
            }
        }
        ConfigurationSection arrays = yaml.getConfigurationSection("arrays");
        if (arrays != null) {
            for (String name : arrays.getKeys(false)) {
                try {
                    expandArray(name, arrays.getConfigurationSection(name));
                } catch (RuntimeException e) {
                    logger.severe("Randul '" + name + "' din " + file + " e invalid: " + e.getMessage());
                }
            }
        }
        for (Fixture fixture : fixtures.values()) {
            if (!before.contains(fixture.id()) && mounted(fixture) && fixture.modelId().isPresent()) {
                locate(fixture).ifPresent(at -> models.place(fixture, at));
            }
        }
    }

    private void expandArray(String name, ConfigurationSection section) {
        int count = section.getInt("count", 1);
        double[] from = vector(section, "from");
        double[] to = section.contains("to") ? vector(section, "to") : from;
        for (int i = 0; i < count; i++) {
            double t = count == 1 ? 0.5 : i / (double) (count - 1);
            double[] offset = new double[3];
            for (int axis = 0; axis < 3; axis++) {
                offset[axis] = from[axis] + (to[axis] - from[axis]) * t;
            }
            add(parse(name + "-" + (i + 1), section, offset).withGroup(name));
        }
    }

    /** Un fixture si grupul randului din care face parte (randul e si el un grup). */
    private record Parsed(Fixture fixture, String extraGroup) {
        Parsed withGroup(String group) {
            return new Parsed(fixture, group);
        }
    }

    private Parsed parse(String id, ConfigurationSection section, double[] offsetOverride) {
        if (section == null) {
            throw new IllegalArgumentException("lipseste definitia");
        }
        FixtureType type = FixtureType.parse(section.getString("type", ""));
        String anchor = section.getString("anchor");
        if (anchor == null || anchor.isBlank()) {
            throw new IllegalArgumentException("lipseste 'anchor'");
        }
        double[] offset = offsetOverride != null ? offsetOverride
                : section.contains("offset") ? vector(section, "offset") : new double[3];
        List<String> groupNames = new ArrayList<>(section.getStringList("groups"));
        if (section.isString("group")) {
            groupNames.add(section.getString("group"));
        }
        Map<String, Object> defaults = new LinkedHashMap<>();
        for (String key : section.getKeys(false)) {
            if (!RESERVED.contains(key) || (offsetOverride == null && key.equals("count"))) {
                Object value = section.get(key);
                defaults.put(key, value instanceof ConfigurationSection nested ? nested.getValues(false) : value);
            }
        }
        Map<String, String> animations = new LinkedHashMap<>();
        ConfigurationSection rawAnimations = section.getConfigurationSection("animations");
        if (rawAnimations != null) {
            rawAnimations.getKeys(false).forEach(key -> animations.put(key, rawAnimations.getString(key)));
        }
        return new Parsed(new Fixture(id, type, anchor, offset, groupNames, defaults,
                section.getString("model"), animations), null);
    }

    private void add(Parsed parsed) {
        Fixture fixture = parsed.fixture();
        if (fixtures.containsKey(fixture.id())) {
            throw new IllegalArgumentException("id duplicat: " + fixture.id());
        }
        fixtures.put(fixture.id(), fixture);
        Set<String> memberOf = new LinkedHashSet<>(fixture.groups());
        if (parsed.extraGroup() != null) {
            memberOf.add(parsed.extraGroup());
        }
        for (String group : memberOf) {
            groups.computeIfAbsent(group.toLowerCase(Locale.ROOT), g -> new ArrayList<>()).add(fixture.id());
        }
    }

    private static double[] vector(ConfigurationSection section, String key) {
        List<?> raw = section.getList(key);
        if (raw == null || raw.size() != 3) {
            throw new IllegalArgumentException("'" + key + "' trebuie sa fie [dreapta, sus, inainte]");
        }
        double[] values = new double[3];
        for (int i = 0; i < 3; i++) {
            values[i] = Double.parseDouble(String.valueOf(raw.get(i)));
        }
        return values;
    }

    // ------------------------------------------------------------------ API

    @Override
    public Collection<Fixture> all() {
        return Collections.unmodifiableCollection(fixtures.values());
    }

    @Override
    public Optional<Fixture> get(String fixtureId) {
        return Optional.ofNullable(fixtures.get(fixtureId));
    }

    @Override
    public Set<String> groups() {
        Set<String> names = new LinkedHashSet<>();
        names.add("all");
        fixtures.values().forEach(f -> names.add(f.type().id()));
        names.addAll(groups.keySet());
        return names;
    }

    @Override
    public List<Fixture> resolve(String target) {
        String key = target.trim().toLowerCase(Locale.ROOT);
        if (key.equals("all")) {
            return List.copyOf(fixtures.values());
        }
        Fixture single = fixtures.get(target);
        if (single != null) {
            return List.of(single);
        }
        List<String> members = groups.get(key);
        if (members != null) {
            return members.stream().map(fixtures::get).toList();
        }
        List<Fixture> byType = fixtures.values().stream().filter(f -> f.type().id().equals(key)).toList();
        if (byType.isEmpty() && warned.add(key)) {
            logger.warning("Tinta necunoscuta pentru echipamente: '" + target + "'. Grupuri: " + groups());
        }
        return byType;
    }

    @Override
    public Optional<Location> locate(Fixture fixture) {
        return zones.anchor(fixture.anchor()).map(anchor -> offset(anchor, fixture.offset()));
    }

    /** Ancora + [dreapta, sus, inainte], in sistemul ancorei (directia ei de privire, doar pe orizontala). */
    public static Location offset(Location anchor, double[] offset) {
        double yaw = Math.toRadians(anchor.getYaw());
        Vector forward = new Vector(-Math.sin(yaw), 0, Math.cos(yaw));
        Vector right = new Vector(-Math.cos(yaw), 0, -Math.sin(yaw));
        return anchor.clone()
                .add(right.multiply(offset[0]))
                .add(0, offset[1], 0)
                .add(forward.multiply(offset[2]));
    }

    @Override
    public void trigger(List<String> targets, String pattern, FixtureAction action) {
        Set<Fixture> chosen = new LinkedHashSet<>();
        for (String target : targets) {
            chosen.addAll(resolve(target));
        }
        List<Fixture> ordered = fixtures.values().stream().filter(chosen::contains).filter(this::mounted).toList();
        for (Fixture fixture : Patterns.select(ordered, pattern, action.step())) {
            FixtureDriver driver = drivers.get(fixture.type());
            if (driver == null) {
                continue;
            }
            if (!action.action().equals("off") && !driver.actions().contains(action.action())) {
                if (warned.add(fixture.type() + ":" + action.action())) {
                    logger.warning("Actiunea '" + action.action() + "' nu exista pentru " + fixture.type().id()
                            + ". Actiuni: " + driver.actions());
                }
                continue;
            }
            if (action.action().equals("off")) {
                runtime.stop(fixture.id());
                driver.reset(fixture);
                locate(fixture).ifPresent(at -> models.animate(fixture, at, "off"));
                continue;
            }
            Optional<Location> at = locate(fixture);
            if (at.isEmpty()) {
                if (warned.add("anchor:" + fixture.anchor())) {
                    logger.warning("Fixture " + fixture.id() + ": ancora '" + fixture.anchor() + "' nu exista (zones.yml)");
                }
                continue;
            }
            Map<String, Object> params = new LinkedHashMap<>(fixture.defaults());
            params.putAll(action.params());
            try {
                var viewers = action.viewers().stream()
                        .filter(p -> p.isOnline() && p.getWorld() == at.get().getWorld()).toList();
                if (viewers.isEmpty()) {
                    if (driver instanceof BeamDriver) driver.reset(fixture);
                    continue;
                }
                driver.apply(fixture, at.get(), new FixtureAction(action.action(), params, viewers, action.beatMillis(), action.step()));
                models.animate(fixture, at.get(), action.action());
            } catch (RuntimeException e) {
                logger.log(Level.WARNING, "Fixture " + fixture.id() + ", actiunea " + action.action() + ": " + e.getMessage(), e);
            }
        }
    }

    @Override
    public void blackout() {
        for (Fixture fixture : fixtures.values()) {
            FixtureDriver driver = drivers.get(fixture.type());
            if (driver != null) {
                driver.reset(fixture);
            }
            if (fixture.modelId().isPresent()) {
                Optional<Location> at = locate(fixture);
                at.ifPresent(location -> models.animate(fixture, location, "off"));
            }
        }
        runtime.clear();
        lights.clearAll();
    }

    public void shutdown() {
        blackout();
        models.closeAll();
    }

    @Override
    public void registerDriver(FixtureType type, FixtureDriver driver) {
        drivers.put(type, driver);
    }

    public Set<String> actions() {
        Set<String> all = new LinkedHashSet<>();
        drivers.values().forEach(driver -> all.addAll(driver.actions()));
        all.add("off");
        return all;
    }

    public Presets presets() { return presets; }

    public Set<String> actions(FixtureType type) {
        return drivers.containsKey(type) ? drivers.get(type).actions() : Set.of();
    }

    public OneShots shots() { return new OneShots(runtime, lights, flip); }

    public String modelsInfo() {
        return models.describe();
    }
}
