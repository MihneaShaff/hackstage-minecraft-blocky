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
import ro.nibiru.events.util.Durations;
import ro.nibiru.events.zone.SimpleZoneService;

/**
 * Pluginul NibiruEvents, modulul {@code events} al NibiruCore. Porneste serviciile, incarca configuratia, expune
 * {@link NibiruEventsApi} si, daca NibiruCore e pe server, se inregistreaza ca modul (docs/CORE-API.md).
 * Arhitectura: docs/EVENTS-MODULE.md; echipamentele de scena: docs/STAGE-FX.md; muzica: docs/MUSIC-SYNC.md.
 */
public final class NibiruEventsPlugin extends JavaPlugin implements NibiruEventsApi {

    /** Fisierele de configurare copiate la prima pornire in plugins/NibiruEvents/. */
    private static final List<String> DEFAULT_FILES = List.of(
            "config.yml",
            "brands.yml",
            "zones.yml",
            "events.yml",
            "campaigns.yml",
            "tracks.yml",
            "fixtures.yml",
            "stage.yml",
            "shows/artist-reveal-demo.yml",
            "shows/concert-demo.yml",
            "shows/mega-demo.yml",
            "shows/pyro-demo.yml");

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
        fixtures.registerBuiltinDrivers(getConfig().getBoolean("fixtures.flip-beam-models", false));
        campaigns = new SimpleCampaignService(getLogger(), analytics,
                new File(getDataFolder(), "data/campaign-progress.yml"));
        events = new SimpleEventService(this, shows, zones, brands, campaigns, analytics);
        resourcePack = new ResourcePackService(analytics);

        BuiltinEffects.registerAll(fixtures.shots(), effects);
        BuiltinCues.registerAll(shows, effects, getLogger());
        FixtureCues.register(shows, fixtures);
        shows.addFinishListener(playback -> {
            if (playback.wasStopped() || getConfig().getBoolean("fixtures.blackout-on-show-end", true)) {
                fixtures.blackout();
            }
        });

        campaigns.loadProgress();
        loadContent();

        getServer().getPluginManager().registerEvents(zones, this);
        getServer().getPluginManager().registerEvents(campaigns, this);
        getServer().getPluginManager().registerEvents(resourcePack, this);

        shows.start();
        events.start();
        long autosave = 20L * 60 * 5;
        getServer().getScheduler().runTaskTimer(this, campaigns::saveProgress, autosave, autosave);

        command = new EventsCommand(this);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register(command.build(), "NibiruEvents: evenimente, show-uri, efecte", List.of("nevents")));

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

    @Override
    public void onDisable() {
        NibiruEvents.unregister();
        if (events != null) {
            events.shutdown();
        }
        if (shows != null) {
            shows.shutdown();
        }
        if (fixtures != null) {
            fixtures.shutdown();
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
    }

    private void loadContent() {
        reloadConfig();
        File data = getDataFolder();
        shows.setCatchUpTicks(Durations.toTicks(getConfig().getString("show.catch-up-window", "2s")));
        events.setAnnounceWarmup(getConfig().getBoolean("events.announce-warmup", true));
        resourcePack.load(getConfig().getConfigurationSection("resource-pack"));

        brands.load(new File(data, "brands.yml"));
        zones.load(new File(data, "zones.yml"));
        music.load(new File(data, "tracks.yml"));
        shows.loadDirectory(new File(data, "shows"));
        campaigns.load(new File(data, "campaigns.yml"), timezone);
        events.load(new File(data, "events.yml"), timezone);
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
