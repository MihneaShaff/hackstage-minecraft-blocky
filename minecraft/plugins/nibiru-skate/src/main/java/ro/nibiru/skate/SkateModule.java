package ro.nibiru.skate;

import com.mojang.brigadier.Command;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.event.player.PlayerArmSwingEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInputEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.ServiceRegisterEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import ro.nibiru.core.api.NibiruCoreApi;
import ro.nibiru.core.api.data.PlayerStore;
import ro.nibiru.core.api.module.NibiruModule;
import ro.nibiru.core.api.points.PointsBank;
import ro.nibiru.core.api.reward.Rewards;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/** The skatepark: shop, rides, records and the people in it. Geometry comes from {@link Park}, never from here. */
final class SkateModule implements NibiruModule, Listener {

    private static final double MARKER = 1.7;

    private final JavaPlugin plugin;
    private final Park park = Park.load();
    private final Shop shop = new Shop(this);
    private final Map<UUID, Ride> rides = new HashMap<>();
    private final Panel controls = new Panel();
    private final Set<UUID> guests = new HashSet<>();
    private NibiruCoreApi api;
    private YamlConfiguration config;
    private PlayerStore store;
    private Gear gear;
    private Records records;
    private Crew crew;
    private World world;
    private BukkitTask task;
    private long last;
    private double slow;
    private String best = "";

    SkateModule(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "skate";
    }

    @Override
    public void enable(NibiruCoreApi api) {
        this.api = api;
        store = api.playerData().namespace(id());
        gear = new Gear(plugin, store);
        Path folder = api.moduleDataFolder(id());
        records = new Records(folder.resolve("records.yml").toFile(), plugin.getLogger());
        try {
            Files.createDirectories(folder);
            if (Files.notExists(folder.resolve("config.yml"))) Files.copy(Objects.requireNonNull(plugin.getResource("config.yml")), folder.resolve("config.yml"));
            Skin.writePack(folder.resolve("pack"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        api.resourcePack().contribute(id(), folder.resolve("pack"));
        Bukkit.getPluginManager().registerEvents(this, plugin);
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> event.registrar().register(command().build(),
                "Skatepark: placi, cursa de 60 de secunde si trucuri"));
        load();
        Rewards.find().ifPresent(shop::hooks);
    }

    private com.mojang.brigadier.builder.LiteralArgumentBuilder<io.papermc.paper.command.brigadier.CommandSourceStack> command() {
        return Commands.literal("skate").requires(s -> s.getSender() instanceof Player)
                .executes(c -> run(c.getSource().getSender(), shop::open))
                .then(Commands.literal("placa").executes(c -> run(c.getSource().getSender(), this::mountHere)))
                .then(Commands.literal("cursa").executes(c -> run(c.getSource().getSender(), this::startRun)))
                .then(Commands.literal("magazin").executes(c -> run(c.getSource().getSender(), shop::open)))
                .then(Commands.literal("ui").executes(c -> run(c.getSource().getSender(), this::togglePanel)));
    }

    private static int run(org.bukkit.command.CommandSender who, java.util.function.Consumer<Player> what) {
        if (who instanceof Player p) what.accept(p);
        return Command.SINGLE_SUCCESS;
    }

    private void load() {
        config = YamlConfiguration.loadConfiguration(api.moduleDataFolder(id()).resolve("config.yml").toFile());
        config.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(Objects.requireNonNull(plugin.getResource("config.yml")), StandardCharsets.UTF_8)));
        world = Bukkit.getWorld(config.getString("world", "world"));
        if (world == null) {
            plugin.getLogger().warning("Lumea " + config.getString("world") + " nu exista. Skateparkul sta inchis.");
            return;
        }
        crew = new Crew(this, world);
        last = System.nanoTime();
        refreshBest();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
    }

    private void stop() {
        if (task != null) task.cancel();
        task = null;
        List.copyOf(rides.values()).forEach(this::finish);
        if (crew != null) crew.remove();
        crew = null;
        for (Player p : Bukkit.getOnlinePlayers()) gear.take(p);
        guests.clear();
    }

    @Override
    public void reload() {
        stop();
        load();
    }

    @Override
    public void disable() {
        stop();
        HandlerList.unregisterAll(this);
    }

    // ------------------------------------------------------------------ every tick

    private void tick() {
        long now = System.nanoTime();
        double dt = (now - last) / 1e9;
        last = now;
        for (Ride ride : List.copyOf(rides.values())) {
            if (!ride.seated()) {
                finish(ride);
                continue;
            }
            try {
                ride.tick(dt);
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.SEVERE, "Ride of " + ride.player.getName(), e);
                finish(ride);
            }
        }
        crew.tick(dt, config.getBoolean("npcs"));
        slow -= dt;
        if (slow > 0) return;
        slow = .5;
        for (Ride ride : rides.values()) {
            var near = api.audiences().near(ride.player.getLocation(), 72);
            if (!near.contains(ride.player)) near.add(ride.player);
            ride.figure.audience(near);
            near.forEach(ride::conceal);
        }
        for (Player p : Bukkit.getOnlinePlayers()) visit(p);
    }

    /** A guest gets the board at the edge of the park and gives it back on the way out. */
    private void visit(Player p) {
        boolean in = inPark(p);
        if (in == guests.contains(p.getUniqueId())) return;
        if (in) {
            guests.add(p.getUniqueId());
            if (p.getGameMode() == GameMode.SPECTATOR) return;
            loadSkin(p);
            boolean given = gear.give(p);
            if (!store.getBoolean(p.getUniqueId(), "welcomed", false)) {
                store.set(p.getUniqueId(), "welcomed", true);
                p.sendMessage(Texts.chat(given ? "Ai o placa in mana de jos. Click dreapta cu ea si pleci. Placi noi si protectii: la Bogdan, langa intrare."
                        : "Scrie /skate placa ca sa urci pe placa. Placi noi si protectii: la Bogdan, langa intrare."));
            }
        } else {
            guests.remove(p.getUniqueId());
            gear.take(p);
        }
    }

    boolean inPark(Player p) {
        Location l = p.getLocation();
        return world != null && l.getWorld() == world && park.inside("skate.park", l.getX(), l.getY(), l.getZ());
    }

    // ------------------------------------------------------------------ rides

    void mountHere(Player p) {
        Location l = p.getLocation();
        if (!inPark(p)) {
            p.sendMessage(Texts.chat("Placa merge doar in skatepark."));
            return;
        }
        double x = l.getX(), z = l.getZ();
        if (!park.rideable(x, z) || Math.abs(park.height(x, z) - l.getY()) > 1.6) {
            p.sendActionBar(Texts.mm("<#f5b014>Aici nu merge placa. Fa cativa pasi spre pista."));
            return;
        }
        mount(p, x, z, l.getYaw());
    }

    /** {@code /skate ui}: the controls panel on or off, remembered. */
    void togglePanel(Player p) {
        boolean on = !store.getBoolean(p.getUniqueId(), "panel", true);
        store.set(p.getUniqueId(), "panel", on);
        if (on && rides.containsKey(p.getUniqueId())) controls.show(p);
        if (!on) controls.hide(p);
        p.sendMessage(Texts.chat(on ? "Panoul cu controale apare cand esti pe placa." : "Panoul cu controale e ascuns. <gray>/skate ui</gray> il aduce inapoi."));
    }

    void startRun(Player p) {
        double[] s = park.point(startMarker());
        if (rides.containsKey(p.getUniqueId())) finish(rides.get(p.getUniqueId()));
        if (p.getGameMode() == GameMode.SPECTATOR || !built(p)) return;
        p.leaveVehicle();
        if (!p.teleport(new Location(world, s[0], s[1], s[2], (float) s[3], 12))) return;
        // The client needs the new place before it can sit down there.
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline() && atStart(p.getX(), p.getY(), p.getZ())) mount(p, s[0], s[2], s[3]);
        }, 10);
    }

    private void mount(Player p, double x, double z, double yaw) {
        if (rides.containsKey(p.getUniqueId()) || p.isInsideVehicle() || p.getGameMode() == GameMode.SPECTATOR || !built(p)) return;
        if (rides.size() >= config.getInt("max-riders")) {
            p.sendMessage(Texts.chat("Pista e plina acum. Mai incearca peste un minut."));
            return;
        }
        // The board is under the feet now. A held item would float next to the figure: the player is invisible, their hand is not.
        gear.ride(p);
        emptyHand(p);
        Ride ride = new Ride(this, p, Ride.board(park, x, z, yaw), world, skinFor(p, gear.wears(p.getUniqueId(), Gear.Item.PADS)));
        rides.put(p.getUniqueId(), ride);
        if (store.getBoolean(p.getUniqueId(), "panel", true)) controls.show(p);
        ride.keys(p.getCurrentInput());
        api.telemetry().track("skate.ride", p.getUniqueId(), Map.of("board", gear.board(p.getUniqueId()).key()));
        if (store.increment(p.getUniqueId(), "rides", 1) <= 2) {
            p.sendMessage(Texts.chat("<#f5b014>W</#f5b014> impingi, <#f5b014>S</#f5b014> franezi, <#f5b014>A D</#f5b014> virezi, <#f5b014>SPACE</#f5b014> tinut si lasat: ollie."));
            p.sendMessage(Texts.chat("In aer: <#f5b014>SPACE</#f5b014> flip, <#f5b014>W S</#f5b014> prinzi placa, <#f5b014>A D</#f5b014> rotiri. <#f5b014>F5</#f5b014> ca sa te vezi, <#f5b014>SHIFT</#f5b014> cobori."));
        }
    }

    /** Nothing may show in the hand while riding: the push item draws nothing there, anything else would float. */
    private void emptyHand(Player p) {
        var inv = p.getInventory();
        if (inv.getItemInMainHand().isEmpty() || gear.isBoard(inv.getItemInMainHand())) return;
        for (int i = 0; i < 9; i++)
            if (inv.getItem(i) == null || inv.getItem(i).isEmpty()) {
                inv.setHeldItemSlot(i);
                return;
            }
    }

    void finish(Ride ride) {
        rides.remove(ride.player.getUniqueId());
        if (!ride.ending) ride.end();
        controls.hide(ride.player);
        if (ride.player.isOnline() && inPark(ride.player) && ride.player.getGameMode() != GameMode.SPECTATOR) gear.give(ride.player);
        else gear.take(ride.player);
        if (ride.player.isOnline()) pay(ride.player, 1);
    }

    /** The blocks of the park must be there; before the paste this place is a lawn. */
    private boolean built(Player p) {
        int solid = 0, all = 0;
        for (var point : park.points.entrySet()) {
            if (!point.getKey().startsWith("skate.trick.")) continue;
            double[] at = point.getValue();
            all++;
            if (world.getBlockAt((int) Math.floor(at[0]), (int) Math.floor(at[1]) - 1, (int) Math.floor(at[2])).isSolid()
                    && !world.getBlockAt((int) Math.floor(at[0]), (int) Math.floor(at[1]), (int) Math.floor(at[2])).isSolid()) solid++;
        }
        if (solid == all) return true;
        p.sendMessage(Texts.chat("Skateparkul inca se construieste. Revino curand."));
        return false;
    }

    // ------------------------------------------------------------------ skins

    private final Map<UUID, java.awt.image.BufferedImage> images = new HashMap<>();
    private final Map<UUID, Boolean> slim = new HashMap<>();

    private Skin skinFor(Player p, boolean pads) {
        var image = images.get(p.getUniqueId());
        if (image != null) return new Skin(image, slim.get(p.getUniqueId()), pads);
        int n = 1 + Math.floorMod(p.getUniqueId().hashCode(), 4);
        return new Skin(Skin.bundled("teen_" + n), n % 2 == 0, pads);
    }

    /** The player's own skin, from the address in their profile; asked for at the gate, so it is there for the first ride. */
    private void loadSkin(Player p) {
        var textures = p.getPlayerProfile().getTextures();
        URL url = textures.getSkin();
        UUID id = p.getUniqueId();
        if (url == null || images.containsKey(id)) return;
        boolean thin = textures.getSkinModel() == org.bukkit.profile.PlayerTextures.SkinModel.SLIM;
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                var image = Skin.download(url.toURI());
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!p.isOnline()) return;
                    images.put(id, image);
                    slim.put(id, thin);
                });
            } catch (IOException | java.net.URISyntaxException e) {
                plugin.getLogger().warning("Skin of " + p.getName() + ": " + e.getMessage());
            }
        });
    }

    // ------------------------------------------------------------------ score, points, records

    void banked(Ride ride, int score) {
        if (score <= 0) return;
        Player p = ride.player;
        store.increment(p.getUniqueId(), "open", score);
        pay(p, 5);
        record(p, Records.Kind.COMBO, score);
    }

    void finished(Ride ride, int score) {
        Player p = ride.player;
        p.sendMessage(Texts.chat("<#f5b014>Cursa s-a terminat!</#f5b014> Scor: <b>" + Texts.number(score) + "</b>. Inapoi la start: /skate cursa"));
        p.showTitle(net.kyori.adventure.title.Title.title(Texts.mm("<#f5b014>" + Texts.number(score)), Texts.mm("<white>Scorul cursei")));
        api.telemetry().track("skate.run", p.getUniqueId(), Map.of("score", score));
        record(p, Records.Kind.RUN, score);
    }

    private void record(Player p, Records.Kind kind, int score) {
        boolean had = !top(kind, 1).isEmpty();
        if (!records.offer(today(), kind, p.getUniqueId(), p.getName(), score)) {
            refreshBest();
            return;
        }
        refreshBest();
        if (!had) return; // the first score of the day is not a record worth shouting about
        String what = kind == Records.Kind.COMBO ? "cel mai bun combo" : "cea mai buna cursa";
        for (Player l : api.audiences().near(p.getLocation(), 60))
            l.sendMessage(Texts.chat("<#ff5fb0>" + p.getName() + " are " + what + " de azi: <b>" + Texts.number(score) + "</b>!"));
        String key = "record." + kind.name().toLowerCase(java.util.Locale.ROOT);
        int bonus = config.getInt("points.record-bonus");
        if (bonus > 0 && !today().toString().equals(store.getString(p.getUniqueId(), key, "")))
            PointsBank.find().ifPresent(b -> {
                if (b.award(p, bonus, "skate.record", "Record la skatepark") > 0) store.set(p.getUniqueId(), key, today().toString());
            });
    }

    /** Turns the score that is still open into points, in steps of at least {@code least}, up to the daily limit. */
    private void pay(Player p, int least) {
        UUID id = p.getUniqueId();
        if (!today().toString().equals(store.getString(id, "day", ""))) {
            store.set(id, "day", today().toString());
            store.set(id, "earned", 0);
        }
        int per = Math.max(1, config.getInt("points.score-per-point"));
        int left = config.getInt("points.daily") - store.getInt(id, "earned", 0);
        long open = left > 0 ? store.getLong(id, "open", 0) : 0;
        int points = (int) Math.min(open / per, left);
        if (points >= least) {
            var bank = PointsBank.find().orElse(null);
            if (bank == null) return;
            int got = bank.award(p, points, "skate.tricks", "Trucuri in skatepark");
            store.increment(id, "earned", points);
            open -= (long) points * per;
            if (got > 0) api.telemetry().track("skate.points", id, Map.of("points", got));
        }
        store.set(id, "open", open);
    }

    private LocalDate today() {
        return LocalDate.ofInstant(api.clock().now(), api.clock().zone());
    }

    List<Records.Entry> top(Records.Kind kind, int count) {
        return records.top(today(), kind, count);
    }

    private void refreshBest() {
        var combo = top(Records.Kind.COMBO, 1);
        best = combo.isEmpty() ? "" : "  <dark_gray>|  <gray>combo-ul zilei <white>" + Texts.number(combo.getFirst().score());
        if (crew != null) crew.scores(board());
    }

    /** Text of the score board on the stand. */
    String board() {
        StringBuilder s = new StringBuilder("<#43e0ff><b>RECORDURILE ZILEI</b>\n");
        for (Records.Kind kind : Records.Kind.values()) {
            s.append("\n<#f5b014>").append(kind == Records.Kind.COMBO ? "Combo" : "Cursa de " + runSeconds() + " s").append('\n');
            var list = top(kind, 3);
            if (list.isEmpty()) s.append("<gray>liber\n");
            for (int i = 0; i < list.size(); i++)
                s.append("<white>").append(i + 1).append(". ").append(list.get(i).name()).append("  <#91e84e>").append(Texts.number(list.get(i).score())).append('\n');
        }
        return s.toString().stripTrailing();
    }

    // ------------------------------------------------------------------ what rides ask for

    JavaPlugin plugin() { return plugin; }

    NibiruCoreApi api() { return api; }

    Park park() { return park; }

    Gear gear() { return gear; }

    String bestToday() { return best; }

    boolean cameraFollows() { return config.getBoolean("camera-follow"); }

    int runSeconds() { return config.getInt("run.seconds"); }

    int markerScore() { return config.getInt("run.marker-score"); }

    int price(Gear.Item item) { return config.getInt("prices." + item.key(), 100); }

    String startMarker() { return "skate.trick.1"; }

    int markerCount() { return (int) park.points.keySet().stream().filter(k -> k.startsWith("skate.trick.")).count(); }

    boolean atStart(double x, double y, double z) { return startMarker().equals(markerAt(x, y, z)); }

    /** The painted marker under the board, or null. */
    String markerAt(double x, double y, double z) {
        for (var e : park.points.entrySet()) {
            double[] p = e.getValue();
            if (e.getKey().startsWith("skate.trick.") && Math.abs(y - p[1]) < 1.5 && Math.hypot(x - p[0], z - p[2]) < MARKER) return e.getKey();
        }
        return null;
    }

    // ------------------------------------------------------------------ events

    @EventHandler
    void onInput(PlayerInputEvent e) {
        Ride ride = rides.get(e.getPlayer().getUniqueId());
        if (ride != null) ride.keys(e.getInput());
    }

    // A click while riding is a kick and nothing else: no hit, no block, no shop, no menu of another plugin.

    @EventHandler(priority = EventPriority.LOWEST)
    void onSwing(PlayerArmSwingEvent e) {
        Ride ride = rides.get(e.getPlayer().getUniqueId());
        if (ride != null) ride.board.kick();
    }

    @EventHandler(priority = EventPriority.LOWEST)
    void onRiderClick(PlayerInteractEvent e) {
        Ride ride = rides.get(e.getPlayer().getUniqueId());
        if (ride == null) return;
        e.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
        e.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
        if (e.getAction().isRightClick()) ride.board.kick();
    }

    @EventHandler(priority = EventPriority.LOWEST)
    void onRiderTouch(PlayerInteractEntityEvent e) {
        Ride ride = rides.get(e.getPlayer().getUniqueId());
        if (ride == null) return;
        e.setCancelled(true);
        ride.board.kick();
    }

    @EventHandler(priority = EventPriority.LOWEST)
    void onRiderTouchAt(org.bukkit.event.player.PlayerInteractAtEntityEvent e) {
        if (rides.containsKey(e.getPlayer().getUniqueId())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    void onRiderHit(PrePlayerAttackEntityEvent e) {
        if (rides.containsKey(e.getPlayer().getUniqueId())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    void onRiderDig(org.bukkit.event.block.BlockDamageEvent e) {
        if (rides.containsKey(e.getPlayer().getUniqueId())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    void onRiderBreak(org.bukkit.event.block.BlockBreakEvent e) {
        if (rides.containsKey(e.getPlayer().getUniqueId())) e.setCancelled(true);
    }

    @EventHandler
    void onUse(PlayerInteractEvent e) {
        if (rides.containsKey(e.getPlayer().getUniqueId())) return;
        if (e.getHand() != EquipmentSlot.HAND || !e.getAction().isRightClick() || !gear.isBoard(e.getItem())) return;
        e.setCancelled(true);
        if (!rides.containsKey(e.getPlayer().getUniqueId())) mountHere(e.getPlayer());
    }

    @EventHandler
    void onClick(PlayerInteractEntityEvent e) {
        if (rides.containsKey(e.getPlayer().getUniqueId())) return;
        if (e.getHand() != EquipmentSlot.HAND || crew == null || !crew.isCounter(e.getRightClicked())) return;
        e.setCancelled(true);
        crew.greet(e.getPlayer());
        shop.open(e.getPlayer());
    }

    @EventHandler
    void onHit(PrePlayerAttackEntityEvent e) {
        if (rides.containsKey(e.getPlayer().getUniqueId())) return;
        if (crew == null || !crew.isCounter(e.getAttacked())) return;
        e.setCancelled(true);
        shop.open(e.getPlayer());
    }

    @EventHandler
    void onDismount(EntityDismountEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Ride ride = rides.get(p.getUniqueId());
        if (ride == null || ride.ending || !ride.figure.mount.equals(e.getDismounted())) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (rides.get(p.getUniqueId()) == ride) finish(ride);
        });
    }

    @EventHandler(priority = EventPriority.LOWEST)
    void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        Ride ride = rides.get(id);
        if (ride != null) finish(ride);
        gear.take(e.getPlayer());
        guests.remove(id);
        images.remove(id);
        slim.remove(id);
        controls.forget(e.getPlayer());
    }

    @EventHandler
    void onDamage(EntityDamageEvent e) {
        if (rides.containsKey(e.getEntity().getUniqueId()) && e.getCause() != EntityDamageEvent.DamageCause.KILL) e.setCancelled(true);
    }

    @EventHandler
    void onDrop(PlayerDropItemEvent e) {
        if (gear.isBoard(e.getItemDrop().getItemStack())) e.setCancelled(true);
    }

    @EventHandler
    void onDeath(PlayerDeathEvent e) {
        e.getDrops().removeIf(gear::isBoard);
    }

    @EventHandler
    void onService(ServiceRegisterEvent e) {
        if (e.getProvider().getProvider() instanceof Rewards r) shop.hooks(r);
    }
}
