package ro.nibiru.events.rides;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.life.Walkable;
import ro.nibiru.events.util.EventClock;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/**
 * The Lunapark rides (zone F) and the roller rink (zone Q), configured in {@code rides.yml}. Entrances (click
 * targets and labels) exist only while players are near; seats and props only while someone rides. Every way off
 * a ride (end, SHIFT, quit, reload, disable) lands the player on the ride's exit. Docs: docs/RIDES.md.
 */
public final class RidesService implements Listener {
    public static final List<String> IDS = List.of("wheel", "carousel", "drop", "bumper", "coaster", "swing", "rink");
    /** The bumper car game has its own arena, layout and file ({@code busculada.yml}); docs/BUMPER-GAME.md. */
    static final String GAME = "busculada";
    public static final List<String> ALL = java.util.stream.Stream.concat(IDS.stream(), java.util.stream.Stream.of(GAME)).toList();

    private record Hit(Ride ride, Ride.Button button) {}

    private final NibiruEventsPlugin plugin;
    private final ZoneId zone;
    private final RideModels models;
    private final Map<String, RideSwap> swaps = new HashMap<>();
    private final NamespacedKey recovery;
    private final Map<String, Ride> rides = new LinkedHashMap<>();
    private final Map<String, String> errors = new LinkedHashMap<>();
    private final Map<String, Interaction> buttons = new HashMap<>();
    private final Map<String, TextDisplay> labels = new HashMap<>();
    private final Map<UUID, Hit> hits = new HashMap<>();
    private final Set<UUID> pending = new HashSet<>();
    private double proximity = 40, audience = 64;
    private Instant last;
    private long ticks;

    public RidesService(NibiruEventsPlugin plugin, ZoneId zone) {
        this.plugin = plugin;
        this.zone = zone;
        recovery = new NamespacedKey(plugin, "ride_exit");
        models = RideModels.load(plugin);
        models.onReload(() -> {
            if (plugin.isEnabled()) Bukkit.getScheduler().runTask(plugin, () -> {
                for (Ride ride : rides.values()) if (ride.scene != null) ride.scene.refresh();
            });
        });
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
    }

    NibiruEventsPlugin plugin() {
        return plugin;
    }

    ZoneId zone() {
        return zone;
    }

    RideModels models() {
        return models;
    }

    // ------------------------------------------------------------------ lifecycle

    public void load() {
        shutdown();
        errors.clear();
        var yaml = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "rides.yml"));
        proximity = yaml.getDouble("proximity", 40);
        audience = yaml.getDouble("audience", 64);
        File data = new File(plugin.getDataFolder(), "data/rides");
        data.mkdirs();
        for (String id : IDS) load(yaml, id, data);
        loadGame(data);
    }

    private void loadGame(File data) {
        var world = Bukkit.getWorld(plugin.getConfig().getString("venues.world", "world"));
        if (world == null) {
            errors.put(GAME, "lipseste lumea");
            return;
        }
        try (var json = plugin.getResource("layouts/lunapark.json")) {
            var cfg = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), GAME + ".yml"));
            rides.put(GAME, new Busculada(this, GAME, cfg, RideLayout.read(json), world, data));
        } catch (Exception ex) {
            errors.put(GAME, ex.toString());
            plugin.getLogger().log(Level.WARNING, "Busculada", ex);
        }
    }

    private void load(YamlConfiguration yaml, String id, File data) {
        ConfigurationSection cfg = yaml.getConfigurationSection("rides." + id);
        if (cfg == null) {
            errors.put(id, "lipseste din rides.yml");
            return;
        }
        String anchorId = cfg.getString("anchor", "ride_" + id);
        var anchor = plugin.zones().anchor(anchorId);
        if (anchor.isEmpty() || anchor.get().getWorld() == null) {
            errors.put(id, "lipseste ancora " + anchorId);
            return;
        }
        Location at = anchor.get().clone();
        try {
            Ride ride = switch (id) {
                case "wheel" -> new FerrisWheel(this, id, cfg, at);
                case "carousel" -> new Carousel(this, id, cfg, at);
                case "drop" -> new DropTower(this, id, cfg, at);
                case "bumper" -> new BumperCars(this, id, cfg, at);
                case "coaster" -> new Coaster(this, id, cfg, at);
                case "swing" -> new SwingRide(this, id, cfg, at);
                default -> new RollerRink(this, id, cfg, at, data);
            };
            swaps.put(id, swap(id, at, data));
            rides.put(id, ride);
        } catch (Exception ex) {
            errors.put(id, ex.toString());
            plugin.getLogger().log(Level.WARNING, "Ride " + id, ex);
        }
    }

    /** Reads one ride again after its blocks changed (the bumper arena scans them). */
    private void reload(String id) {
        Ride ride = rides.remove(id);
        boolean open = ride == null || ride.open;
        if (ride != null) {
            removeButtons(ride);
            ride.stop();
            ride.undress();
        }
        load(YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "rides.yml")), id,
                new File(plugin.getDataFolder(), "data/rides"));
        if (rides.get(id) != null) rides.get(id).open = open;
    }

    public void shutdown() {
        for (Ride ride : rides.values()) {
            try {
                ride.stop();
                ride.undress();
            } catch (RuntimeException ex) {
                plugin.getLogger().log(Level.WARNING, "Stopping ride " + ride.id, ex);
            }
        }
        rides.clear();
        swaps.clear();
        clearButtons();
        pending.clear();
        Props.removeAll(Seat.TAG);
    }

    private void clearButtons() {
        buttons.values().forEach(Entity::remove);
        labels.values().forEach(Entity::remove);
        buttons.clear();
        labels.clear();
        hits.clear();
    }

    // ------------------------------------------------------------------ models and the blocks they replace

    /** The saved originals are kept per world, next to the ride records. */
    private RideSwap swap(String id, Location anchor, File data) throws IOException {
        try (var in = plugin.getResource("rides/swaps/" + id + ".txt")) {
            if (in == null) throw new IOException("lipseste rides/swaps/" + id + ".txt din jar");
            var list = RideSwap.read(new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList());
            return new RideSwap(list, data.toPath().resolve("swaps").resolve(anchor.getWorld().getUID().toString())
                    .resolve(id + ".txt"));
        }
    }

    /** What keeps a ride from using its models, or null. */
    private String unmodelled(Ride ride) {
        if (!models.present()) return "BetterModel nu e pe server";
        if (!RideSite.ALL.get(ride.id).at(ride.anchor)) return "ancora nu mai e la locul din harta generata";
        String setting = ride.misfit();
        if (setting != null) return "modelele nu se potrivesc cu " + setting + " din rides.yml";
        var needed = new ArrayList<>(ride.models());
        needed.add("rides_arch_" + ride.id);
        needed.add("rides_queue_rails");
        needed.removeIf(models::has);
        return needed.isEmpty() ? null : "lipsesc din BetterModel: " + String.join(", ", needed);
    }

    /** Puts the models up as soon as the blocks are out of the way and BetterModel has loaded them. */
    private void dress(Ride ride) {
        if (ride.scene != null) ride.scene.keep();
        else if (swaps.containsKey(ride.id) && ride.riders() == 0 && swaps.get(ride.id).done() && unmodelled(ride) == null)
            ride.dress(models, RideSite.ALL.get(ride.id));
    }

    private String swap(Ride ride) {
        var swap = swaps.get(ride.id);
        String reason = unmodelled(ride);
        if (reason != null) return "<red>" + ride.id + " • blocurile raman: " + Text.escape(reason);
        if (swap.size() == 0) return "<aqua>" + ride.id + " • nu are blocuri de inlocuit";
        try {
            boolean before = swap.done();
            ride.stop();
            int cleared = swap.swap(RideSwap.grid(ride.anchor.getWorld()));
            if (cleared == 0) return before ? "<aqua>" + ride.id + " • e deja pe modele"
                    : "<red>" + ride.id + " • nu am gasit blocurile atractiei, nu am schimbat nimic";
            reload(ride.id);
            return "<green>" + ride.id + " • modele in loc de " + cleared + " blocuri; originalele sunt salvate";
        } catch (IOException | RuntimeException ex) {
            plugin.getLogger().log(Level.WARNING, "Swap of ride " + ride.id, ex);
            return "<red>" + ride.id + " • schimbul a esuat: " + Text.escape(String.valueOf(ex.getMessage()));
        }
    }

    private String restore(Ride ride) {
        var swap = swaps.get(ride.id);
        if (swap.size() == 0 || !swap.done()) return "<aqua>" + ride.id + " • nu are blocuri de pus la loc";
        try {
            ride.stop();
            var back = swap.restore(RideSwap.grid(ride.anchor.getWorld()));
            reload(ride.id);
            return "<green>" + ride.id + " • " + back.blocks() + " blocuri puse la loc"
                    + (back.kept() == 0 ? "" : ", " + back.kept() + " lasate (acolo e altceva acum)");
        } catch (IOException | RuntimeException ex) {
            plugin.getLogger().log(Level.WARNING, "Restore of ride " + ride.id, ex);
            return "<red>" + ride.id + " • refacerea a esuat: " + Text.escape(String.valueOf(ex.getMessage()));
        }
    }

    // ------------------------------------------------------------------ admin

    /** {@code /ne rides status|reload|open <ride>|close <ride>|swap <ride|all>|restore <ride|all>}. */
    public List<String> command(String action, String id) {
        List<String> out = new ArrayList<>();
        switch (action) {
            case "reload" -> {
                load();
                out.add("<green>rides.yml reincarcat: " + rides.size() + " atractii active.");
            }
            case "open", "close" -> {
                Ride ride = rides.get(id);
                if (ride == null) {
                    out.add("<red>Atractie necunoscuta sau inactiva: " + Text.escape(String.valueOf(id)));
                    return out;
                }
                ride.open = action.equals("open");
                if (!ride.open) ride.stop();
                removeButtons(ride);
                out.add("<aqua>" + ride.name + " • " + (ride.open ? "deschisa" : "inchisa"));
                return out;
            }
            case "swap", "restore" -> {
                for (String rideId : IDS) {
                    Ride ride = rides.get(rideId);
                    if (ride == null || !"all".equals(id) && !rideId.equals(id)) continue;
                    out.add(action.equals("swap") ? swap(ride) : restore(ride));
                }
                if (out.isEmpty()) out.add("<red>Atractie necunoscuta sau inactiva: " + Text.escape(String.valueOf(id)));
                return out;
            }
            default -> {
            }
        }
        for (String rideId : ALL) {
            Ride ride = rides.get(rideId);
            if (ride == null) {
                out.add("<red>" + rideId + " • " + Text.escape(errors.getOrDefault(rideId, "inactiva")));
                continue;
            }
            var a = ride.anchor;
            out.add((ride.open ? "<aqua>" : "<gray>") + rideId + " • " + ride.name + " • "
                    + (ride.open ? "deschisa" : "inchisa") + " • " + ride.state() + " • " + look(ride)
                    + " <dark_gray>(" + a.getBlockX() + " " + a.getBlockY() + " " + a.getBlockZ() + ")");
        }
        return out;
    }

    private String look(Ride ride) {
        if (ride.scene != null) return "modele (" + ride.scene.size() + ")";
        if (!swaps.containsKey(ride.id)) return models.has("rides_bumper_car") ? "modele" : "blocuri";
        if (!swaps.get(ride.id).done()) return "blocuri";
        String reason = unmodelled(ride);
        return reason == null ? "modelele apar acum" : "<red>fara modele: " + Text.escape(reason) + "</red>";
    }

    public List<String> ids() {
        return IDS;
    }

    // ------------------------------------------------------------------ helpers for the rides

    /** Players within a radius of a point (a new, modifiable list). */
    List<Player> audience(Location at, double radius) {
        return new ArrayList<>(Props.playersNear(at, radius));
    }

    void reveal(Display display, Player player) {
        player.showEntity(plugin, display);
    }

    /** Shows a ride's props to everyone near it and to its riders; hides them from everyone else. */
    void showProps(Ride ride) {
        var viewers = audience(ride.centre(), audience);
        for (Player p : ride.seats.keySet()) if (!viewers.contains(p)) viewers.add(p);
        for (Display d : ride.props()) if (d.isValid()) Props.audience(plugin, d, viewers);
        for (Entity e : ride.people()) if (e.isValid()) Props.audience(plugin, e, viewers);
    }

    /** True while the player sits on any ride. */
    boolean busy(Player player) {
        return rides.values().stream().anyMatch(r -> r.has(player));
    }

    /** A ride seated somebody by itself (the queue of the arena): remember the way off, like after a click. */
    void boarded(Ride ride, Player player) {
        remember(player, ride.exit());
        showProps(ride);
    }

    /** Removes a rider on the next tick (never from inside a dismount event). */
    void leaveLater(Ride ride, Player player) {
        if (!pending.add(player.getUniqueId())) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            pending.remove(player.getUniqueId());
            if (!ride.has(player) || rides.get(ride.id) != ride) return;
            var centre = ride.centre();
            boolean near = player.isOnline() && player.getWorld() == centre.getWorld()
                    && player.getLocation().distanceSquared(centre) < 80 * 80;
            // A player teleported away by someone else stays where they are.
            if (near) ride.leave(player);
            else ride.drop(player);
        });
    }

    /** Puts a player safely on the ground near {@code target} (the ride exit). */
    boolean land(Player player, Location target) {
        if (!player.isOnline()) return false;
        var spot = target.clone();
        spot.setY(Math.floor(spot.getY()));
        Location safe = Walkable.near(spot, l -> true).orElseGet(() -> spot.getWorld().getSpawnLocation());
        safe.setYaw(player.getLocation().getYaw());
        safe.setPitch(player.getLocation().getPitch());
        if (player.isInsideVehicle()) player.leaveVehicle();
        player.setFallDistance(0);
        player.setVelocity(new Vector());
        boolean ok = player.teleport(safe);
        if (ok) player.getPersistentDataContainer().remove(recovery);
        return ok;
    }

    private void remember(Player player, Location exit) {
        player.getPersistentDataContainer().set(recovery, PersistentDataType.STRING,
                exit.getWorld().getUID() + ";" + exit.getX() + ";" + exit.getY() + ";" + exit.getZ());
    }

    // ------------------------------------------------------------------ tick

    private void tick() {
        Instant now = EventClock.now();
        double dt = last == null ? .05 : Math.clamp(Ride.seconds(last, now), 0, .25);
        last = now;
        ticks++;
        for (Ride ride : rides.values()) {
            try {
                ride.tick(now, dt);
            } catch (RuntimeException ex) {
                plugin.getLogger().log(Level.WARNING, "Ride " + ride.id + " stopped after an error", ex);
                ride.stop();
            }
        }
        if (ticks % 10 == 0) presence();
    }

    private void presence() {
        for (Ride ride : rides.values()) {
            dress(ride);
            for (var button : ride.buttons()) {
                String key = ride.id + "/" + button.id();
                var at = button.at();
                boolean near = Props.loaded(at) && Props.anyPlayerNear(at, proximity);
                Interaction hit = buttons.get(key);
                if (!near) {
                    if (hit != null) {
                        hits.remove(hit.getUniqueId());
                        hit.remove();
                        buttons.remove(key);
                    }
                    var label = labels.remove(key);
                    if (label != null) label.remove();
                    continue;
                }
                if (hit == null || !hit.isValid()) {
                    if (hit != null) hits.remove(hit.getUniqueId());
                    hit = at.getWorld().spawn(at, Interaction.class, i -> {
                        Props.tag(i, Seat.TAG);
                        i.setInteractionWidth(button.width());
                        i.setInteractionHeight(button.height());
                        i.setResponsive(true);
                    });
                    buttons.put(key, hit);
                    hits.put(hit.getUniqueId(), new Hit(ride, button));
                }
                TextDisplay label = labels.get(key);
                if (label == null || !label.isValid()) {
                    String text = button.label() + (ride.open ? "" : "\n<red>Inchis momentan</red>");
                    label = at.getWorld().spawn(at.clone().add(0, button.height() + .35, 0), TextDisplay.class, d -> {
                        Props.tag(d, Seat.TAG);
                        d.setVisibleByDefault(false);
                        d.text(Text.mm(text));
                        d.setBillboard(Display.Billboard.VERTICAL);
                        d.setBrightness(new Display.Brightness(15, 15));
                    });
                    labels.put(key, label);
                }
                Props.audience(plugin, label, Props.playersNear(at, proximity));
            }
            if (!ride.props().isEmpty()) showProps(ride);
        }
    }

    private void removeButtons(Ride ride) {
        for (var button : ride.buttons()) {
            String key = ride.id + "/" + button.id();
            var hit = buttons.remove(key);
            if (hit != null) {
                hits.remove(hit.getUniqueId());
                hit.remove();
            }
            var label = labels.remove(key);
            if (label != null) label.remove();
        }
    }

    // ------------------------------------------------------------------ events

    @EventHandler(ignoreCancelled = true)
    public void click(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Player player = event.getPlayer();
        for (Ride ride : rides.values()) if (ride.attends(event.getRightClicked())) {
            event.setCancelled(true);
            use(player, ride, "entrance");
            return;
        }
        Hit hit = hits.get(event.getRightClicked().getUniqueId());
        if (hit == null) return;
        event.setCancelled(true);
        if (player.getWorld() != hit.button().at().getWorld()
                || player.getLocation().distanceSquared(hit.button().at()) > 25) {
            player.sendActionBar(Text.mm("<gold>Vino mai aproape.</gold>"));
            return;
        }
        use(player, hit.ride(), hit.button().id());
    }

    /** Somebody wants on: the checks every ride shares, then the ride's own. */
    private void use(Player player, Ride ride, String button) {
        String refused;
        if (player.getGameMode() == GameMode.SPECTATOR) refused = "Atractiile nu merg in modul spectator.";
        else if (!ride.open) refused = ride.name + " e inchisa acum.";
        else if (player.isInsideVehicle()) refused = "Coboara intai (SHIFT).";
        else if (rides.values().stream().anyMatch(r -> r != ride && r.has(player)))
            refused = "Esti deja la alta atractie.";
        else refused = ride.click(player, button, EventClock.now());
        if (refused != null) {
            player.sendActionBar(Text.mm("<gold>" + refused + "</gold>"));
            return;
        }
        if (ride.seats.containsKey(player)) {
            boarded(ride, player);
        }
    }

    @EventHandler
    public void swing(io.papermc.paper.event.player.PlayerArmSwingEvent event) {
        for (Ride ride : rides.values()) if (ride.has(event.getPlayer())) ride.swing(event.getPlayer());
    }

    /** Clicks on a ride are for the ride: nobody breaks the floor from a seat, not even in creative. */
    @EventHandler(ignoreCancelled = true)
    public void dig(org.bukkit.event.block.BlockBreakEvent event) {
        if (rides.values().stream().anyMatch(r -> r.seats.containsKey(event.getPlayer()))) event.setCancelled(true);
    }

    /** Nobody on a ride can be hurt: a hit in creative goes through {@code setInvulnerable}. */
    @EventHandler(ignoreCancelled = true)
    public void damage(org.bukkit.event.entity.EntityDamageEvent event) {
        if (Props.isOurs(event.getEntity(), Seat.TAG)) event.setCancelled(true);
    }

    @EventHandler
    public void dismount(EntityDismountEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        for (Ride ride : rides.values()) {
            Seat seat = ride.seats.get(player);
            if (seat == null || !seat.mount.equals(event.getDismounted())) continue;
            if (seat.ending) return;
            // SHIFT: stay seated until the ride puts the player on the exit (next tick), never mid-air.
            if (event.isCancellable() && player.isOnline() && player.getCurrentInput().isSneak())
                event.setCancelled(true);
            leaveLater(ride, player);
            return;
        }
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        for (Ride ride : rides.values()) {
            if (!ride.has(player)) continue;
            boolean seated = ride.seats.containsKey(player);
            ride.leave(player);
            // The last save can precede the teleport: land again on the next join.
            if (seated) remember(player, ride.exit());
        }
        pending.remove(player.getUniqueId());
    }

    @EventHandler
    public void join(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        String saved = player.getPersistentDataContainer().get(recovery, PersistentDataType.STRING);
        if (saved == null) return;
        try {
            String[] parts = saved.split(";");
            var world = Bukkit.getWorld(UUID.fromString(parts[0]));
            if (world == null) return;
            land(player, new Location(world, Double.parseDouble(parts[1]), Double.parseDouble(parts[2]),
                    Double.parseDouble(parts[3])));
        } catch (RuntimeException ex) {
            player.getPersistentDataContainer().remove(recovery);
        }
    }
}
