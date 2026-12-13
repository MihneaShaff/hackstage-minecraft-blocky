package ro.nibiru.events.core;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import ro.nibiru.core.api.Ids;
import ro.nibiru.core.api.NibiruCoreApi;
import ro.nibiru.core.api.data.PlayerStore;
import ro.nibiru.core.api.module.NibiruModule;
import ro.nibiru.core.api.pack.ResourcePackMode;
import ro.nibiru.core.api.point.Point;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.api.show.ShowContext;
import ro.nibiru.events.api.show.ShowPlayback;
import ro.nibiru.events.util.EventClock;
import ro.nibiru.events.zone.SimpleZoneService;

/**
 * NibiruEvents as the {@code events} module of NibiruCore (docs/CORE-API.md). While enabled it plugs the events
 * module into the core's shared services:
 *
 * <ul>
 *   <li><b>points</b>: anchors can live in the core's {@code /wp} registry as {@code events-<anchor>};</li>
 *   <li><b>zones</b>: a show or event can target a core zone (for example {@code arena});</li>
 *   <li><b>clock</b>: shows and events follow the core clock, including its rehearsal offset;</li>
 *   <li><b>telemetry</b>: every analytics line is also sent to the core as {@code events.<name>};</li>
 *   <li><b>player data</b>: shows seen per player, in the core's namespace {@code events};</li>
 *   <li><b>resource pack</b>: the core owns the one server pack, so NibiruEvents stops sending its own;</li>
 *   <li><b>commands</b>: the whole {@code /ne} tree is also {@code /nebuniru events ...}.</li>
 * </ul>
 *
 * <p>Without NibiruCore none of this class is loaded and NibiruEvents runs on its own files. Only the
 * {@code ro.nibiru.events.core} package refers to the core API.
 */
public final class EventsModule implements NibiruModule {

    public static final String ID = "events";

    private final NibiruEventsPlugin plugin;
    private NibiruCoreApi api;
    private PlayerStore stats;
    private boolean listening;

    public EventsModule(NibiruEventsPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public void enable(NibiruCoreApi api) {
        this.api = api;
        apply();
        plugin.setAfterReload(this::apply);
        plugin.getServer().getServicesManager().register(ro.nibiru.core.api.points.PointsBank.class,
                new CoreBank(plugin.points()), plugin, org.bukkit.plugin.ServicePriority.Normal);
        plugin.openStage().setPages(new CorePages());
        if (!listening) {
            plugin.shows().addFinishListener(this::countShow);
            // Zone intros (life.yml) also start when a player enters one of the core's zones.
            plugin.getServer().getPluginManager().registerEvents(new org.bukkit.event.Listener() {
                @org.bukkit.event.EventHandler
                public void onCoreZoneEnter(ro.nibiru.core.api.zone.ZoneEnterEvent event) {
                    if (api != null) {
                        plugin.life().enteredZone(event.getPlayer(), event.getZoneId());
                    }
                }
            }, plugin);
            listening = true;
        }
        try {
            api.commands().register(ID, plugin.command().tree(ID));
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "/nebuniru " + ID + " nu a putut fi inregistrat; /ne merge in continuare", e);
        }
        plugin.getLogger().info("Conectat la NibiruCore " + api.version() + " ca modulul '" + ID + "'.");
    }

    /** {@code /nebuniru reload}: the core reloads its points and zones first, then we re-read our YAML (and core:). */
    @Override
    public void reload() {
        plugin.reloadContent();
    }

    @Override
    public void disable() {
        // The core removes our /nebuniru subcommands itself. Everything else goes back to standalone mode.
        plugin.setAfterReload(null);
        plugin.openStage().setPages(null);
        plugin.getServer().getServicesManager().unregister(ro.nibiru.core.api.points.PointsBank.class);
        plugin.zones().link(null, null);
        plugin.analytics().setForward(null);
        plugin.resourcePack().setOwnedBy(null);
        EventClock.useSystem();
        stats = null;
        api = null;
    }

    /** (Re)applies the {@code core:} section of config.yml. */
    private void apply() {
        if (api == null) {
            return;
        }
        ConfigurationSection config = plugin.getConfig().getConfigurationSection("core");
        if (config == null) {
            config = new YamlConfiguration();
        }

        plugin.zones().link(new CorePlaces(api, plugin), config.getString("point-prefix", "events-"));

        if (config.getBoolean("use-core-clock", true)) {
            NibiruCoreApi core = api;
            EventClock.use(() -> core.clock().now());
        } else {
            EventClock.useSystem();
        }

        if (config.getBoolean("telemetry", true) && api.telemetry().enabled()) {
            NibiruCoreApi core = api;
            plugin.analytics().setForward((name, player, props) -> {
                String event = telemetryName(name);
                if (event != null) {
                    core.telemetry().track(event, player, props);
                }
            });
        } else {
            plugin.analytics().setForward(null);
        }

        ResourcePackMode mode = api.resourcePack().mode();
        plugin.resourcePack().setOwnedBy(mode == ResourcePackMode.OFF ? null : "NibiruCore (" + mode.name().toLowerCase() + ")");

        stats = config.getBoolean("player-stats", true) ? api.playerData().namespace(ID) : null;
    }

    /** Shows seen per player, for the core's player data (NibiruUI's passport can read them). */
    private void countShow(ShowPlayback playback) {
        PlayerStore store = stats;
        if (store == null || !(playback instanceof ShowContext context)) {
            return;
        }
        String showId = playback.show().id();
        for (Player player : List.copyOf(context.audience().players())) {
            UUID id = player.getUniqueId();
            store.increment(id, "stats.shows_seen", 1);
            store.set(id, "stats.last_show", showId);
            String key = "shows." + showId.toLowerCase() + ".seen";
            if (Ids.isValidKey(key)) {
                store.increment(id, key, 1);
            }
        }
    }

    /** Our analytics name as a core telemetry name: {@code events.<name>}, or null if the core would reject it. */
    static String telemetryName(String name) {
        if (name == null) {
            return null;
        }
        String event = ID + "." + name.toLowerCase();
        return Ids.isValidKey(event) ? event : null;
    }

    /** The core's points and zones, as {@link SimpleZoneService.LinkedPlaces}. */
    private record CorePlaces(NibiruCoreApi api, NibiruEventsPlugin plugin) implements SimpleZoneService.LinkedPlaces {

        @Override
        public Optional<Location> point(String pointId) {
            return Ids.isValid(pointId) ? api.points().location(pointId) : Optional.empty();
        }

        @Override
        public void savePoint(String pointId, Location location) {
            if (!Ids.isValid(pointId)) {
                plugin.getLogger().warning("Ancora nu poate deveni punct in NibiruCore (id invalid): " + pointId);
                return;
            }
            try {
                api.points().set(pointId, location, ID);
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.WARNING, "Nu am putut salva punctul " + pointId + " in NibiruCore", e);
            }
        }

        @Override
        public List<String> pointIds(String prefix) {
            return api.points().withPrefix(prefix).stream().map(Point::id).toList();
        }

        @Override
        public boolean hasZone(String zoneId) {
            return Ids.isValid(zoneId) && api.zones().get(zoneId).isPresent();
        }

        @Override
        public Collection<? extends Player> playersIn(String zoneId) {
            return api.zones().playersIn(zoneId);
        }
    }
}
