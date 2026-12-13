package ro.nibiru.events;

import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.io.File;
import java.time.ZoneId;
import java.util.List;
import org.bukkit.plugin.java.JavaPlugin;
import ro.nibiru.events.api.NibiruEvents;
import ro.nibiru.events.api.NibiruEventsApi;
import ro.nibiru.events.analytics.JsonlAnalyticsService;
import ro.nibiru.events.brand.SimpleBrandService;
import ro.nibiru.events.campaign.SimpleCampaignService;
import ro.nibiru.events.command.EventsCommand;
import ro.nibiru.events.event.SimpleEventService;
import ro.nibiru.events.fixture.FixtureCues;
import ro.nibiru.events.fixture.SimpleFixtureService;
import ro.nibiru.events.fixture.model.FixtureModels;
import ro.nibiru.events.fx.BuiltinEffects;
import ro.nibiru.events.fx.SimpleEffectService;
import ro.nibiru.events.music.SimpleMusicService;
import ro.nibiru.events.pack.ResourcePackService;
import ro.nibiru.events.show.BuiltinCues;
import ro.nibiru.events.show.SimpleShowService;
import ro.nibiru.events.stage.StageService;
import ro.nibiru.events.grounds.FoodCourt;
import ro.nibiru.events.grounds.Sports;
import ro.nibiru.events.grounds.Chess;
import ro.nibiru.events.grounds.Maze;
import ro.nibiru.events.stage.StagePlayback;
import ro.nibiru.events.util.Durations;
import ro.nibiru.events.zone.SimpleZoneService;
import ro.nibiru.events.activation.ActivationService;
import ro.nibiru.events.life.LifeService;
import ro.nibiru.events.venue.VenueService;
import ro.nibiru.events.hypeplay.HypePlayService;
import ro.nibiru.events.points.PointsApi;
import ro.nibiru.events.points.PointsHud;
import ro.nibiru.events.points.PointsService;
import ro.nibiru.events.screen.ScreenCue;
import ro.nibiru.events.screen.ScreenService;
import ro.nibiru.events.screen.Slides;
import ro.nibiru.events.report.BrandReports;
import ro.nibiru.events.util.EventClock;
import ro.nibiru.events.util.Props;

/**
 * Pluginul NibiruEvents, modulul {@code events} al NibiruCore. Porneste serviciile, incarca configuratia, expune
 * {@link NibiruEventsApi} si, daca NibiruCore e pe server, se inregistreaza ca modul (docs/CORE-API.md).
 * Arhitectura: docs/EVENTS-MODULE.md; echipamentele de scena: docs/STAGE-FX.md; muzica: docs/MUSIC-SYNC.md.
 */
public final class NibiruEventsPlugin extends JavaPlugin implements NibiruEventsApi {

    /** Fisierele de configurare copiate la prima pornire in plugins/NibiruEvents/. */
    private static final List<String> DEFAULT_FILES = List.of(
            "config.yml",
            "wheel.yml",
            "brands.yml",
            "zones.yml",
            "events.yml",
            "campaigns.yml",
            "tracks.yml",
            "fixtures.yml",
            "life.yml",
            "venue-staff.yml",
            "shows/central-stage-demo.yml",
            "hypeplay.yml",
            "food.yml",
            "fences.yml",
            "screens.yml",
            "activations.yml",
            "stage.yml",
            "rides.yml",
            "busculada.yml",
            "ziplines.yml",
            "fair.yml",
            "shows/artist-reveal-demo.yml",
            "shows/concert-demo.yml",
            "shows/mega-demo.yml",
            "shows/main-stage-demo.yml",
            "shows/pyro-demo.yml",
            "cinematics/presentation.yml",
            "programme/programme.yml",
            "programme/fixtures.yml",
            "programme/tracks.yml",
            "programme/moments.yml",
            "programme/yourshow.yml",
            "programme/arena.yml",
            "programme/lightshows.yml",
            "shows/programme/act-wiz-cafealifa.yml",
            "shows/programme/act-playboi-carti.yml",
            "shows/programme/act-tigaia.yml",
            "shows/programme/act-don-tolanit.yml",
            "shows/programme/act-lil-auzi.yml",
            "shows/programme/act-asap-imediat.yml",
            "shows/programme/act-50-de-bani.yml",
            "shows/programme/act-restul.yml",
            "shows/programme/act-bad-bunica.yml");

    private ZoneId timezone;
    private JsonlAnalyticsService analytics;
    private SimpleBrandService brands;
    private SimpleZoneService zones;
    private SimpleEffectService effects;
    private SimpleShowService shows;
    private SimpleMusicService music;
    private SimpleFixtureService fixtures;
    private StageService stage;
    private SimpleCampaignService campaigns;
    private SimpleEventService events;
    private ResourcePackService resourcePack;
    private PointsService points;
    private PointsHud pointsHud;
    private PointsApi pointsApi;
    private ro.nibiru.events.web.WheelSite wheelSite;
    private ScreenService screens;
    private LifeService life;
    private VenueService venues;

    public VenueService venues() { return venues; }
    private ro.nibiru.events.rides.RidesService rides;

    public ro.nibiru.events.rides.RidesService rides() { return rides; }
    private HypePlayService hypePlay;
    private Sports sports;
    private FoodCourt food;

    public Sports sports() { return sports; }
    public FoodCourt food() { return food; }
    private Chess chess;
    private Maze maze;
    public Chess chess() { return chess; }
    public Maze maze() { return maze; }
    private ActivationService activations;
    private BrandReports reports;
    private ro.nibiru.events.programme.ProgrammeService programme;

    public ro.nibiru.events.programme.ProgrammeService programme() { return programme; }
    private ro.nibiru.events.sponsor.MomentService moments;

    public ro.nibiru.events.sponsor.MomentService moments() { return moments; }
    private ro.nibiru.events.openstage.OpenStageService openStage;

    public ro.nibiru.events.openstage.OpenStageService openStage() { return openStage; }
    private ro.nibiru.events.arena.ArenaService arena;
    public ro.nibiru.events.arena.ArenaService arena() { return arena; }

    public BrandReports reports() { return reports; }

    /** What the brand reports read from the running plugin (main thread only). */
    private BrandReports.Context reportContext() {
        return new BrandReports.Context() {
            @Override
            public java.util.Optional<String[]> brand(String brandId) {
                return brands.get(brandId).map(b -> new String[]{b.name(), b.color()});
            }

            @Override
            public java.util.Map<String, String> activationBrands() {
                java.util.Map<String, String> map = new java.util.HashMap<>();
                activations.all().forEach(a -> map.put(a.id(), a.brand()));
                return map;
            }

            @Override
            public String activationName(String brandId) {
                return activations.all().stream().filter(a -> a.brand().equals(brandId))
                        .map(ro.nibiru.events.activation.Activation::name).findFirst().orElse(brandId);
            }

            @Override
            public String playerName(String uuid) {
                return getServer().getOfflinePlayer(java.util.UUID.fromString(uuid)).getName();
            }

            @Override
            public java.util.List<String> brandIds() {
                return java.util.stream.Stream.concat(activations.all().stream().map(ro.nibiru.events.activation.Activation::brand),
                        moments.brands().stream()).distinct().toList();
            }
        };
    }
    private ro.nibiru.events.cinematic.CinematicService cinematics;
    private ro.nibiru.events.venue.BrandPlaza brandPlaza;
    private ro.nibiru.events.fair.Fair fair;
    private EventsCommand command;
    private String coreStatus = "independent (fara NibiruCore)";
    /** Runs after every reload; the NibiruCore module uses it to re-apply the core: section. */
    private volatile Runnable afterReload = () -> { };

    @Override
    public void onEnable() {
        for (String path : DEFAULT_FILES) {
            if (!new File(getDataFolder(), path).exists()) {
                saveResource(path, false);
            }
        }
        reloadConfig();
        ro.nibiru.events.fx.ShaderMarker.setEnabled(getConfig().getBoolean("fixtures.shader-marker", true));
        for (String brand : List.of("bulbuc", "transilvampira", "emagie", "ladita", "opa")) {
            for (String file : List.of("demo-" + brand, brand + "-0", brand + "-1", brand + "-2", brand + "-3")) {
                String path = "screens/brands/" + file + ".png";
                if (!new File(getDataFolder(), path).exists()) {
                    saveResource(path, false);
                }
            }
        }
        for (String act : List.of("wiz-cafealifa", "playboi-carti", "tigaia", "don-tolanit", "lil-auzi", "asap-imediat", "50-de-bani", "bad-bunica", "gazda")) {
            String path = "screens/acts/" + act + ".png";
            if (!new File(getDataFolder(), path).exists()) saveResource(path, false);
        }
        try (var index = getTextResource("screens/plaza/files.txt")) {
            if (index != null) {
                for (String file : new java.io.BufferedReader(index).lines().toList()) {
                    String path = "screens/" + file;
                    if (!new File(getDataFolder(), path).exists()) saveResource(path, false);
                }
            }
        } catch (java.io.IOException e) {
            getLogger().warning("Nu pot citi lista de imagini din piata: " + e.getMessage());
        }
        timezone = ZoneId.of(getConfig().getString("timezone", "Europe/Bucharest"));

        analytics = new JsonlAnalyticsService(new File(getDataFolder(), "analytics").toPath(), timezone,
                getConfig().getBoolean("analytics.enabled", true), getLogger());
        brands = new SimpleBrandService(getLogger());
        zones = new SimpleZoneService(getLogger(), analytics);
        effects = new SimpleEffectService(getLogger());
        shows = new SimpleShowService(this, zones, analytics);
        music = new SimpleMusicService(getLogger());
        shows.setMusic(music);
        fixtures = new SimpleFixtureService(this, zones, createModels());
        stage = new StageService(this, zones, createModels());
        fixtures.registerBuiltinDrivers(getConfig().getBoolean("fixtures.flip-beam-models", true));
        campaigns = new SimpleCampaignService(getLogger(), analytics,
                new File(getDataFolder(), "data/campaign-progress.yml"));
        events = new SimpleEventService(this, shows, zones, brands, campaigns, analytics);
        resourcePack = new ResourcePackService(analytics);
        Props.init(this);
        points = new PointsService(getLogger(), analytics, timezone);
        pointsHud = new PointsHud(this, points, p -> cinematics != null && cinematics.isWatching(p));
        pointsApi = new PointsApi(this, points);
        wheelSite = new ro.nibiru.events.web.WheelSite(this, points, timezone);
        screens = new ScreenService(this, zones);
        screens.setContext(screenContext());
        brandPlaza = new ro.nibiru.events.venue.BrandPlaza(this, createModels(), screens);
        life = new LifeService(this, zones, analytics, timezone);
        sports = new Sports(this, createModels(), timezone);
        food = new FoodCourt(this, createModels(), timezone);
        chess = new Chess(this, FixtureModels.none(), timezone);
        maze = new Maze(this, FixtureModels.none(), timezone);
        venues = new VenueService(this, createModels());
        rides = new ro.nibiru.events.rides.RidesService(this, timezone);
        fair = new ro.nibiru.events.fair.Fair(this, createModels(), timezone);
        hypePlay = new HypePlayService(this, createModels(), timezone);
        activations = new ActivationService(this, zones, points, campaigns, analytics, timezone, createModels(), screens);
        activations.setBrands(id -> brands.get(id).map(b -> new String[]{b.name(), b.color()}));
        life.setFixtures(fixtures);
        reports = new BrandReports(this, analytics.directory(), timezone, reportContext());
        ScreenCue.register(shows, screens);
        programme = new ro.nibiru.events.programme.ProgrammeService(this, createModels(), timezone);
        moments = new ro.nibiru.events.sponsor.MomentService(this);
        openStage = new ro.nibiru.events.openstage.OpenStageService(this, timezone);
        arena = new ro.nibiru.events.arena.ArenaService(this);
        cinematics = new ro.nibiru.events.cinematic.CinematicService(this);

        BuiltinEffects.registerAll(fixtures.shots(), effects);
        BuiltinCues.registerAll(shows, effects, getLogger());
        FixtureCues.register(shows, fixtures);
        shows.addFinishListener(playback -> {
            if (programme.owns(playback)) return; // acts switch off their own stage
            if (playback.wasStopped() || getConfig().getBoolean("fixtures.blackout-on-show-end", true)) {
                fixtures.blackout();
            }
        });

        campaigns.loadProgress();
        loadContent();

        getServer().getPluginManager().registerEvents(zones, this);
        getServer().getPluginManager().registerEvents(campaigns, this);
        getServer().getPluginManager().registerEvents(resourcePack, this);
        getServer().getPluginManager().registerEvents(screens, this);
        getServer().getPluginManager().registerEvents(life, this);
        getServer().getPluginManager().registerEvents(activations, this);
        getServer().getPluginManager().registerEvents(pointsHud, this);
        getServer().getPluginManager().registerEvents(cinematics, this);
        cinematics.start();
        screens.start();
        life.start();
        activations.start();
        reports.start();

        shows.start();
        events.start();
        long autosave = 20L * 60 * 5;
        getServer().getScheduler().runTaskTimer(this, campaigns::saveProgress, autosave, autosave);
        getServer().getScheduler().runTaskTimer(this, () -> {
            points.save();
            life.save();
            activations.save();
        }, autosave, autosave);

        command = new EventsCommand(this);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            event.registrar().register(command.build(), "NEBUNIRU: evenimente, show-uri, efecte", List.of("nevents"));
            event.registrar().register(ro.nibiru.events.command.OpenStageCommands.player(this), "Show-ul tau pe scena Arena A");
        });

        NibiruEvents.register(this);
        connectCore();
        loadStage();
        getLogger().info("NibiruEvents pornit. Efecte: " + effects.ids().size() + ", tipuri de cue: " + shows.cueTypes().size()
                + ". NibiruCore: " + coreStatus);
    }

    /**
     * Se inregistreaza ca modulul {@code events} in NibiruCore, daca e pe server si {@code core.enabled} e true.
     * Clasa e incarcata prin reflectie, ca NibiruEvents sa porneasca si fara NibiruCore (lipsesc clasele ro.nibiru.core).
     */
    private void connectCore() {
        if (!getConfig().getBoolean("core.enabled", true)) {
            coreStatus = "dezactivat din config (core.enabled: false)";
            return;
        }
        if (!getServer().getPluginManager().isPluginEnabled("NibiruCore")) {
            return;
        }
        try {
            coreStatus = (String) Class.forName("ro.nibiru.events.core.CoreBridge")
                    .getMethod("connect", NibiruEventsPlugin.class)
                    .invoke(null, this);
        } catch (ReflectiveOperationException | LinkageError e) {
            Throwable cause = e instanceof java.lang.reflect.InvocationTargetException ite && ite.getCause() != null ? ite.getCause() : e;
            coreStatus = "conectarea a esuat (" + cause + "). Raman independent.";
            getLogger().log(java.util.logging.Level.WARNING, "Nu m-am putut conecta la NibiruCore", cause);
        }
    }

    public String coreStatus() {
        return coreStatus;
    }

    public EventsCommand command() {
        return command;
    }

    public StageService stage() {
        return stage;
    }

    public ResourcePackService resourcePack() {
        return resourcePack;
    }

    public PointsService points() {
        return points;
    }

    public PointsHud pointsHud() {
        return pointsHud;
    }

    public PointsApi pointsApi() {
        return pointsApi;
    }

    @Override
    public ScreenService screens() {
        return screens;
    }

    public HypePlayService hypePlay() {
        return hypePlay;
    }

    public LifeService life() {
        return life;
    }

    public ActivationService activations() {
        return activations;
    }

    public ro.nibiru.events.cinematic.CinematicService cinematics() {
        return cinematics;
    }

    /** What the LED screens read from the rest of the plugin: brands, the next event, the clock. */
    private Slides.Context screenContext() {
        var playback = new StagePlayback(this);
        return new Slides.Context() {
            @Override public boolean betweenSets() { return playback.betweenSets(); }
            @Override public String nowPlaying() { return playback.nowPlaying(); }
            @Override public java.util.Optional<java.util.Map.Entry<String, java.time.Instant>> nextStage() { return playback.next(); }

            @Override
            public java.util.Optional<String[]> brand(String brandId) {
                return brands.get(brandId).map(b -> new String[]{b.name(), b.color()});
            }

            @Override
            public java.util.Optional<java.util.Map.Entry<String, java.time.Instant>> nextEvent() {
                java.time.Instant now = EventClock.now();
                java.util.Map.Entry<String, java.time.Instant> best = null;
                for (var event : events.all()) {
                    for (var run : event.runs()) {
                        if (run.startsAt().isAfter(now) && (best == null || run.startsAt().isBefore(best.getValue()))) {
                            best = java.util.Map.entry(event.displayName(), run.startsAt());
                        }
                    }
                }
                return java.util.Optional.ofNullable(best);
            }

            @Override
            public java.time.Instant now() {
                return EventClock.now();
            }

            @Override
            public ZoneId zone() {
                return timezone;
            }

            @Override
            public File assets() {
                return new File(getDataFolder(), "screens");
            }
        };
    }

    @Override
    public void onDisable() {
        NibiruEvents.unregister();
        if (cinematics != null) {
            cinematics.shutdown(); // first: viewers get their game mode and position back while everything still runs
        }
        if (openStage != null) openStage.shutdown(); // players get their own things back before anything else stops
        if (arena != null) arena.shutdown();
        if (moments != null) moments.shutdown();
        if (programme != null) programme.shutdown();
        if (events != null) {
            events.shutdown();
        }
        if (shows != null) {
            shows.shutdown();
        }
        if (fixtures != null) {
            fixtures.shutdown();
        }
        if (activations != null) {
            activations.shutdown();
        }
        if (reports != null) {
            reports.shutdown();
        }
        if (sports != null) sports.shutdown();
        if (food != null) food.shutdown();
        if (chess != null) chess.shutdown();
        if (maze != null) maze.shutdown();
        if (brandPlaza != null) brandPlaza.close();
        if (venues != null) venues.shutdown();
        if (rides != null) rides.shutdown();
        if (fair != null) fair.close();
        if (hypePlay != null) {
            hypePlay.shutdown();
        }
        if (life != null) {
            life.shutdown();
        }
        if (screens != null) {
            screens.shutdown();
        }
        if (pointsApi != null) {
            pointsApi.stop();
        }
        if (wheelSite != null) {
            wheelSite.stop();
        }
        if (pointsHud != null) {
            pointsHud.shutdown();
        }
        if (points != null) {
            points.shutdown();
        }
        if (stage != null) {
            stage.shutdown();
        }
        if (campaigns != null) {
            campaigns.saveProgress();
        }
        if (analytics != null) {
            analytics.shutdown();
        }
    }

    /** Reciteste toate fisierele YAML (folosit si de {@code /ne reload}). */
    public void reloadContent() {
        loadContent();
        afterReload.run();
        loadStage();
    }

    // Resolve shared core points only after the bridge has linked the zone service.
    private void loadStage() {
        fixtures.load(new File(getDataFolder(), "fixtures.yml"));
        stage.load();
        hypePlay.load();
        sports.load();
        food.load();
        chess.load();
        maze.load();
        venues.load();
        rides.load();
        fair.load();
        programme.load(new File(getDataFolder(), "programme"));
        moments.load(new File(getDataFolder(), "programme/moments.yml"));
        openStage.load(new File(getDataFolder(), "programme/yourshow.yml"));
        arena.load(new File(getDataFolder(), "programme"));
    }

    private void loadContent() {
        reloadConfig();
        ro.nibiru.events.fx.ShaderMarker.setEnabled(getConfig().getBoolean("fixtures.shader-marker", true));
        File data = getDataFolder();
        shows.setCatchUpTicks(Durations.toTicks(getConfig().getString("show.catch-up-window", "2s")));
        events.setAnnounceWarmup(getConfig().getBoolean("events.announce-warmup", true));
        resourcePack.load(getConfig().getConfigurationSection("resource-pack"));

        brands.load(new File(data, "brands.yml"));
        zones.load(new File(data, "zones.yml"));
        music.load(new File(data, "tracks.yml"));
        music.add(new File(data, "programme/tracks.yml"));
        shows.loadDirectory(new File(data, "shows"));
        campaigns.load(new File(data, "campaigns.yml"), timezone);
        events.load(new File(data, "events.yml"), timezone);
        org.bukkit.configuration.file.YamlConfiguration activationsYaml =
                org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new File(data, "activations.yml"));
        org.bukkit.configuration.ConfigurationSection pointsYaml = activationsYaml.getConfigurationSection("points");
        points.load(pointsYaml, new File(data, "data/points"));
        pointsHud.load(pointsYaml == null ? null : pointsYaml.getConfigurationSection("hud"));
        pointsApi.load(pointsYaml == null ? null : pointsYaml.getConfigurationSection("api"), new File(data, "data/points"));
        wheelSite.load(new File(data, "wheel.yml"), new File(data, "data/wheel"));
        activations.load(activationsYaml, new File(data, "data/activation-plays.yml"));
        reports.load(getConfig().getConfigurationSection("reports"));
        life.load(new File(data, "life.yml"), new File(data, "data/life-seen.yml"));
        screens.load(new File(data, "screens.yml"), new File(data, "data/screen-maps.yml"));
        brandPlaza.load();
        cinematics.load(new File(data, "cinematics"));
    }

    public void setAfterReload(Runnable hook) {
        this.afterReload = hook == null ? () -> { } : hook;
    }

    /**
     * Modelele BetterModel pentru echipamente, daca pluginul e pe server. Clasa e incarcata prin reflectie,
     * ca NibiruEvents sa porneasca si fara BetterModel (altfel ar lipsi clasele kr.toxicity...).
     */
    private FixtureModels createModels() {
        if (!getServer().getPluginManager().isPluginEnabled("BetterModel")) {
            return FixtureModels.none();
        }
        try {
            var models = (FixtureModels) Class.forName("ro.nibiru.events.fixture.model.BetterModelRigs")
                    .getConstructor(java.util.logging.Logger.class)
                    .newInstance(getLogger());
            if (models instanceof org.bukkit.event.Listener listener) {
                getServer().getPluginManager().registerEvents(listener, this);
            }
            return models;
        } catch (ReflectiveOperationException | LinkageError e) {
            getLogger().warning("BetterModel e instalat, dar integrarea nu a pornit (" + e + "). Continui fara modele.");
            return FixtureModels.none();
        }
    }

    // ------------------------------------------------------------------ NibiruEventsApi

    @Override
    public SimpleFixtureService fixtures() {
        return fixtures;
    }

    @Override
    public SimpleMusicService music() {
        return music;
    }

    @Override
    public SimpleEventService events() {
        return events;
    }

    @Override
    public SimpleShowService shows() {
        return shows;
    }

    @Override
    public SimpleEffectService effects() {
        return effects;
    }

    @Override
    public SimpleZoneService zones() {
        return zones;
    }

    @Override
    public SimpleBrandService brands() {
        return brands;
    }

    @Override
    public SimpleCampaignService campaigns() {
        return campaigns;
    }

    @Override
    public JsonlAnalyticsService analytics() {
        return analytics;
    }
}
