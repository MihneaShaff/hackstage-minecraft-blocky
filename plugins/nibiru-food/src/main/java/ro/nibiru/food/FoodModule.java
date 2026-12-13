package ro.nibiru.food;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import io.papermc.paper.command.brigadier.Commands;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import ro.nibiru.core.api.NibiruCoreApi;
import ro.nibiru.core.api.data.PlayerStore;
import ro.nibiru.core.api.module.NibiruModule;
import ro.nibiru.core.api.points.PointsBank;

/** The core module {@code food10}: ten fast-food restaurants that take orders and serve them. docs/FOOD-BOULEVARD.md. */
public final class FoodModule implements NibiruModule, Listener {

    static final String ID = "food10";

    private final JavaPlugin plugin;
    private final File jarFile;
    private final NamespacedKey key;
    private final Items items;
    private final boolean betterModel = Bukkit.getPluginManager().getPlugin("BetterModel") != null;
    private final Set<String> warned = new HashSet<>();
    private final Map<UUID, Double> hinted = new HashMap<>();
    private final Map<String, Place> places = new LinkedHashMap<>();
    private final Map<Layout.Model, Prop> decor = new HashMap<>();
    private NibiruCoreApi api;
    private PlayerStore store;
    private Menu menu;
    private Layout layout;
    private OrderMenu orderMenu;
    private Stats stats;
    private BukkitTask task;
    private double last, nextBar, nextDecor, nextSave;
    /** Milliseconds a server tick spends on the restaurants, averaged over the last seconds. */
    private double load;
    private boolean commands;

    FoodModule(JavaPlugin plugin, File jarFile) {
        this.plugin = plugin;
        this.jarFile = jarFile;
        key = new NamespacedKey(plugin, "prop");
        items = new Items(plugin);
    }

    @Override
    public String id() {
        return ID;
    }

    // ------------------------------------------------------------------ life cycle

    @Override
    public void enable(NibiruCoreApi api) {
        this.api = api;
        store = api.playerData().namespace(ID);
        load();
        try {
            api.resourcePack().contribute(ID, extractPack(api.moduleDataFolder(ID).resolve("pack")));
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "food10: the pictures of the dishes are not in the pack", e);
        }
        sweep();
        orderMenu = new OrderMenu(this);
        stats = new Stats(api.moduleDataFolder(ID).resolve("stats.yml").toFile(), today());
        Bukkit.getPluginManager().registerEvents(this, plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
        last = seconds();
        if (!commands) {
            command();
            commands = true;
        }
        for (Player p : Bukkit.getOnlinePlayers()) arrived(p);
        plugin.getLogger().info(places.size() + " restaurants open, " + menu.restaurants().size() + " in food.yml");
    }

    @Override
    public void reload() {
        closeEverything("reload");
        try {
            load();
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.SEVERE, "food10: the new files have a mistake, the old menu stays", e);
            build();
        }
    }

    @Override
    public void disable() {
        HandlerList.unregisterAll(this);
        if (task != null) task.cancel();
        closeEverything("stop");
        sweep();
        save();
    }

    private void closeEverything(String why) {
        orderMenu.closeAll();
        for (Place place : places.values()) {
            for (Order o : List.copyOf(place.orders)) if (o.player != null && o.owed()) cancel(place, o, why);
            place.shut();
            for (Order o : List.copyOf(place.orders)) place.purge(o);
        }
        decor.values().forEach(Prop::remove);
        decor.clear();
        for (Player p : Bukkit.getOnlinePlayers()) items.takeLocators(p);
    }

    /** Sprites and menu cards travel in the jar; the core zips them into the server pack. */
    private Path extractPack(Path folder) throws IOException {
        try (var jar = new java.util.zip.ZipFile(jarFile)) {
            for (var e : java.util.Collections.list(jar.entries())) {
                if (e.isDirectory() || !e.getName().startsWith("pack/")) continue;
                Path to = folder.resolve(e.getName().substring(5)).normalize();
                if (!to.startsWith(folder)) continue;
                Files.createDirectories(to.getParent());
                try (var in = jar.getInputStream(e)) {
                    Files.copy(in, to, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
        return folder;
    }

    private void load() {
        Path dir = api.moduleDataFolder(ID);
        try {
            Files.createDirectories(dir);
            Path file = dir.resolve("food.yml");
            if (!Files.exists(file)) try (var in = plugin.getResource("food.yml")) {
                Files.copy(in, file);
            }
            var yml = new YamlConfiguration();
            yml.load(file.toFile());
            try (Reader in = new InputStreamReader(plugin.getResource("food.yml"), StandardCharsets.UTF_8)) {
                yml.setDefaults(YamlConfiguration.loadConfiguration(in));   // texts added later come from the jar
            }
            Menu menu = Menu.parse(yml);
            Layout layout = new Layout(List.of(), Map.of());
            File own = dir.resolve("food.json").toFile();
            if (own.exists()) try (Reader in = Files.newBufferedReader(own.toPath())) {
                layout = Layout.parse(in);
            } else if (plugin.getResource("food.json") != null)
                try (Reader in = new InputStreamReader(plugin.getResource("food.json"), StandardCharsets.UTF_8)) {
                    layout = Layout.parse(in);
                }
            this.menu = menu;
            this.layout = layout;
        } catch (Exception e) {
            throw new IllegalStateException("food10: " + e.getMessage(), e);
        }
        build();
    }

    private void build() {
        places.clear();
        World world = Bukkit.getWorlds().getFirst();
        menu.restaurants().forEach((id, r) -> {
            var site = layout.sites().get(id);
            if (site == null) return;
            if (!site.open()) {
                plugin.getLogger().warning(id + " stays closed, missing in food.json: " + site.missing());
                return;
            }
            places.put(id, new Place(this, r, site, world));
        });
    }

    /** Removes what an older run of the plugin may have left. */
    private void sweep() {
        for (World w : Bukkit.getWorlds()) for (Entity e : w.getEntities())
            if (e.getPersistentDataContainer().has(key)) e.remove();
    }

    private void tick() {
        double now = seconds(), dt = Math.min(.25, now - last);
        last = now;
        for (Place place : places.values()) try {
            place.tick(now, dt);
        } catch (RuntimeException e) {   // one restaurant must never stop the others
            if (warned.add(place.r.id() + e)) plugin.getLogger().log(Level.SEVERE, "food10: " + place.r.id(), e);
        }
        load += ((seconds() - now) * 1000 - load) * .01;
        if (now >= nextBar) {
            nextBar = now + 1;
            for (Place place : places.values()) for (Order o : place.orders) if (o.player != null) bar(place, o, now);
        }
        if (now >= nextDecor) {
            nextDecor = now + .5;
            decor();
        }
        if (now >= nextSave) {
            nextSave = now + 60;
            var done = stats.roll(today());
            if (done != null) done.getValue().forEach((id, counts) -> {
                var props = new HashMap<String, Object>(counts);
                props.put("restaurant", id);
                props.put("date", done.getKey().toString());
                api.telemetry().track("food10.day", props);
            });
            save();
        }
    }

    private void save() {
        try {
            stats.save();
        } catch (java.io.IOException e) {
            plugin.getLogger().log(Level.WARNING, "food10: can't save stats.yml", e);
        }
    }

    /** Models from food.json, only where somebody can see them. */
    private void decor() {
        if (!betterModel || layout.models().isEmpty()) return;
        World world = Bukkit.getWorlds().getFirst();
        for (var model : layout.models()) {
            boolean near = world.getPlayers().stream().anyMatch(p -> Math.abs(p.getLocation().getY() - model.at().y()) < 48
                    && model.at().flat(p.getLocation().getX(), p.getLocation().getZ()) < 48);
            Prop prop = decor.get(model);
            if (prop != null && (!near || prop.gone())) {
                prop.remove();
                decor.remove(model);
                prop = null;
            }
            if (!near) continue;
            if (prop == null) {
                prop = Prop.at(this, model.id(), null, null, new Location(world, model.at().x(), model.at().y(), model.at().z(), model.at().yaw(), 0));
                if (prop == null) {
                    warnOnce("model " + model.id() + " is not in BetterModel (yet)");
                    continue;
                }
                decor.put(model, prop);
            } else prop.refresh();
        }
    }

    // ------------------------------------------------------------------ helpers for the others

    NibiruCoreApi api() {
        return api;
    }

    JavaPlugin plugin() {
        return plugin;
    }

    Menu menu() {
        return menu;
    }

    Items items() {
        return items;
    }

    double seconds() {
        return System.nanoTime() / 1e9;
    }

    private java.time.LocalDate today() {
        return api.clock().localNow().toLocalDate();
    }

    long day() {
        return today().toEpochDay();
    }

    <T extends Entity> void tag(T e) {
        e.setPersistent(false);
        e.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
    }

    private boolean ours(Entity e) {
        return e.getPersistentDataContainer().has(key);
    }

    Prop.Model model(String id, Location at, double scale) {
        if (!betterModel) return null;
        try {
            return Models.create(id, at, scale);
        } catch (RuntimeException | LinkageError e) {
            warnOnce("BetterModel can't show " + id + ": " + e);
            return null;
        }
    }

    void warnOnce(String text) {
        if (warned.add(text)) plugin.getLogger().warning(text);
    }

    Collection<Player> near(Location at, double radius) {
        return api.audiences().near(at, radius);
    }

    String text(String key, Object... holes) {
        return Look.fill(menu.texts(), key, holes);
    }

    void tell(Player p, Menu.Restaurant r, String key, Object... holes) {
        p.sendMessage(Look.mm(Look.fill(menu.texts(), "prefix", "color", r.ink(), "restaurant", r.name()) + text(key, holes)));
    }

    /** The same, at most every three seconds: for clicks that can repeat. */
    void hint(Player p, Menu.Restaurant r, String key, Object... holes) {
        double now = seconds();
        if (now < hinted.getOrDefault(p.getUniqueId(), 0.0)) return;
        hinted.put(p.getUniqueId(), now + 3);
        tell(p, r, key, holes);
    }

    int balance(Player p) {
        return PointsBank.find().map(b -> b.balance(p.getUniqueId())).orElse(0);
    }

    String unit() {
        return PointsBank.find().map(PointsBank::unit).orElse("puncte");
    }

    int stamps(Player p) {
        return store.getInt(p.getUniqueId(), "stamps", 0);
    }

    int freeMenus(Player p) {
        return store.getInt(p.getUniqueId(), "free", 0);
    }

    /** The model somebody stands in front of, or the spot right ahead while the layout has none. */
    Layout.Spot thing(Layout.Spot from, String model) {
        Layout.Spot best = null;
        for (var other : layout.models()) if (other.id().startsWith(model) && Math.abs(other.at().y() - from.y()) < 2
                && other.at().flat(from.x(), from.z()) < (best == null ? 2.6 : best.flat(from.x(), from.z()))) best = other.at();
        return best != null ? best : from.forward(.9);
    }

    private record Open(Place place, Order order) {}

    private Open open(UUID player) {
        for (Place place : places.values()) for (Order o : place.orders) if (player.equals(o.player) && o.open()) return new Open(place, o);
        return null;
    }

    void log(String event, Order o, Map<String, ?> props) {
        if (o.player != null) api.telemetry().track(event, o.player, props);
    }

    // ------------------------------------------------------------------ money

    /** Takes the points and sends the order to the kitchen. Everything that can go wrong is checked before the money moves. */
    boolean pay(Player p, Place place, List<Order.Line> lines, int price, boolean free, String payment) {
        var r = place.r;
        if (places.get(r.id()) != place) return false;   // reloaded meanwhile
        var mine = open(p.getUniqueId());
        if (mine != null) {
            tell(p, r, "has_order", "n", mine.order.number, "at", mine.place.r.name());
            return false;
        }
        if (place.full()) {
            tell(p, r, "kitchen_full");
            return false;
        }
        if (p.getInventory().firstEmpty() < 0) {
            tell(p, r, "no_space");
            return false;
        }
        UUID id = p.getUniqueId();
        if (free) {
            if (freeMenus(p) < 1) return false;
            store.increment(id, "free", -1);
        } else {
            var bank = PointsBank.find().orElse(null);
            if (bank == null) {
                tell(p, r, "no_bank");
                return false;
            }
            if (!bank.spend(p, price, payment, r.name())) {
                tell(p, r, "no_points", "missing", Math.max(1, price - bank.balance(id)), "unit", bank.unit());
                p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, .7f, 1);
                return false;
            }
        }
        Order o = place.accept(p, lines, price, free, seconds());
        // Survives a crash: on the next join an order that was never served is paid back.
        store.set(id, "open", r.id() + "|" + o.number + "|" + price + "|" + free);
        p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, .8f, 1.2f);
        tell(p, r, free ? "paid_free" : "paid", "n", o.number, "price", price, "unit", unit());
        if (!place.anyFree()) tell(p, r, "ready_counter", "n", o.number);
        stats.add(r.id(), "orders", 1);
        stats.add(r.id(), "points", free ? 0 : price);
        if (free) stats.add(r.id(), "free_menus", 1);
        long specials = lines.stream().filter(l -> l.dish() == r.special(day())).count();
        api.telemetry().track("food10.order", id, Map.of("restaurant", r.id(), "number", o.number, "price", free ? 0 : price,
                "free", free, "items", lines.stream().map(l -> l.dish().id()).toList(),
                "extras", lines.stream().flatMap(l -> l.extras().stream()).map(Menu.Extra::id).toList(), "specials", specials));
        return true;
    }

    /** The order can't be served: money (or the free menu) back, nothing left behind. */
    void cancel(Place place, Order o, String why) {
        if (o.player == null || !o.owed()) return;
        Player p = Bukkit.getPlayer(o.player);
        if (p != null) {
            items.takeLocators(p);
            refund(p, place.r, o.number, o.price, o.free);
        }   // offline: the note in the player's data pays it back when they return
        stats.add(place.r.id(), "refunds", 1);
        log("food10.refund", o, Map.of("restaurant", place.r.id(), "price", o.free ? 0 : o.price, "reason", why));
        place.purge(o);
    }

    private void refund(Player p, Menu.Restaurant r, int number, int price, boolean free) {
        UUID id = p.getUniqueId();
        if (free) {
            store.increment(id, "free", 1);
            tell(p, r, "refund_free");
        } else {
            var bank = PointsBank.find().orElse(null);
            if (bank == null) return;   // the note stays for the next join
            bank.refund(p, price, r.name());
            tell(p, r, "refund", "n", number, "price", price, "unit", bank.unit());
        }
        store.remove(id, "open");
    }

    /** The food reached the player: stamp, counts, and no refund any more. */
    void served(Order o, String where) {
        if (o.player == null) return;
        store.remove(o.player, "open");
        double wait = seconds() - o.placedAt;
        stats.add(o.at.id(), "served", 1);
        stats.add(o.at.id(), "served_" + where, 1);
        stats.add(o.at.id(), "wait_seconds", Math.round(wait));
        log("food10.served", o, Map.of("restaurant", o.at.id(), "where", where, "table", o.table == null ? 0 : o.table.number(),
                "seconds", Math.round(wait)));
        Player p = Bukkit.getPlayer(o.player);
        if (o.free || p == null) return;
        long stamps = store.increment(o.player, "stamps", 1);
        int full = menu.settings().stamps();
        if (stamps >= full) {
            store.set(o.player, "stamps", stamps - full);
            store.increment(o.player, "free", 1);
            tell(p, o.at, "stamp_full");
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, .6f, 1.2f);
            log("food10.card_full", o, Map.of("restaurant", o.at.id()));
        } else tell(p, o.at, "stamp", "stamps", stamps, "of", full);
    }

    // ------------------------------------------------------------------ action bar

    private void bar(Place place, Order o, double now) {
        Player p = Bukkit.getPlayer(o.player);
        if (p == null) return;
        String head = "<" + place.r.ink() + "><b>" + o.number + "</b></" + place.r.ink() + "> ";
        String put = o.locator == Order.Locator.STAND ? "<yellow>ia locatorul de pe stand</yellow>"
                : o.locator == Order.Locator.HAND ? "<yellow>pune locatorul pe o masa</yellow>" : "";
        String text = switch (o.step()) {
            case COOKING -> {
                int done = (int) Math.round(o.cooked(now) * 10);
                yield head + "<gray>se gateste <#7dff9a>" + "|".repeat(done) + "</#7dff9a><dark_gray>" + "|".repeat(10 - done) + "</dark_gray> "
                        + (int) Math.ceil(o.readyAt - now) + " s</gray>" + (put.isEmpty() ? "" : " <dark_gray>-</dark_gray> " + put);
            }
            case READY -> o.table == null ? head + "<#7dff9a>gata!</#7dff9a> " + put + " <gray>sau cere tava unui ospatar</gray>"
                    : head + "<#7dff9a>gata!</#7dff9a> <gray>un coleg o aduce imediat</gray>";
            case SERVING -> head + "<#7dff9a>vine spre masa ta</#7dff9a>";
            case SERVED -> o.eaten < o.lines.size() && place.sits(p) && items.dish(p.getInventory().getItemInMainHand()) == null
                    ? head + "<white>click dreapta pe masa ca sa mananci</white>"
                    : o.eaten < o.lines.size() && place.sits(p) ? head + "<white>tine apasat click dreapta</white>" : null;
            default -> null;
        };
        if (text != null) p.sendActionBar(Look.mm(text));
    }

    // ------------------------------------------------------------------ events

    private Place.Hit hit;

    private Place find(UUID entity) {
        for (Place place : places.values()) if ((hit = place.hit(entity)) != null) return place;
        return null;
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onEntity(PlayerInteractEntityEvent e) {
        Entity clicked = e.getRightClicked();
        if (!ours(clicked)) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        Place place = find(clicked.getUniqueId());
        if (place != null) {
            click(e.getPlayer(), place, hit);
            return;
        }
        for (Place other : places.values()) {
            if (other.guest(clicked.getUniqueId(), seconds())) return;
            if (other.staff(clicked.getUniqueId(), seconds())) {
                var open = open(e.getPlayer().getUniqueId());   // a tray that waits can be had from anybody behind the counter
                if (open != null && open.place == other) click(e.getPlayer(), other, new Place.Hit(Place.What.STAND, null, 0));   // take-away or the number, as at the stand
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBlock(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) return;
        Player p = e.getPlayer();
        boolean locator = items.isLocator(e.getItem());
        if (locator) e.setUseItemInHand(Event.Result.DENY);
        if (items.dish(p.getInventory().getItemInMainHand()) != null) {   // eating comes before doors and trapdoors
            e.setUseInteractedBlock(Event.Result.DENY);
            return;
        }
        if (e.getHand() != EquipmentSlot.HAND || p.isSneaking() && !locator) return;
        if (next(p)) {
            e.setCancelled(true);
            return;
        }
        var b = e.getClickedBlock().getLocation();
        for (Place place : places.values()) {
            if (!place.active || !place.site.near(b.getX(), b.getY(), b.getZ(), 2)) continue;
            var hit = place.hit(e.getClickedBlock());
            if (hit == null) continue;
            e.setCancelled(true);
            click(p, place, hit);
            return;
        }
    }

    /** In front of their tray any click takes the next dish: nobody has to aim. */
    private boolean next(Player p) {
        var open = open(p.getUniqueId());
        if (open == null || open.order.step() != Order.Step.SERVED || !open.place.sits(p, open.order.table)) return false;
        open.place.take(open.order, p);
        return true;
    }

    private void click(Player p, Place place, Place.Hit hit) {
        if (next(p)) return;
        var open = open(p.getUniqueId());
        Order o = open != null && open.place == place ? open.order : null;
        boolean locator = items.isLocator(p.getInventory().getItemInMainHand());
        switch (hit.what()) {
            case KIOSK -> {
                if (open != null) hint(p, place.r, "has_order", "n", open.order.number, "at", open.place.r.name());
                else orderMenu.open(p, place, p.getLocation());
            }
            case STAND -> {
                if (o == null || place.takeAway(o, p)) return;
                if (o.locator == Order.Locator.STAND) place.giveLocator(o, p);
            }
            case TABLE -> {
                if (locator && place(p, open, place, hit.table())) return;
                if (o != null && o.step() == Order.Step.SERVED && o.table == hit.table()) {
                    if (!place.sits(p)) place.sit(p, o.table, o.seat);
                    place.take(o, p);
                } else if (o != null && o.step() == Order.Step.SERVED) {
                    hint(p, place.r, "other_table");
                } else if (!place.sits(p)) {
                    int seat = o != null && o.table == hit.table() ? o.seat : place.free(hit.table(), p.getUniqueId());
                    if (seat >= 0) place.sit(p, hit.table(), seat);
                }
            }
            case SEAT -> {
                if (locator) place(p, open, place, hit.table());
                if (!place.sits(p)) place.sit(p, hit.table(), hit.seat());
                else if (o != null) place.take(o, p);
            }
        }
    }

    private boolean place(Player p, Open open, Place place, Layout.Table table) {
        if (open == null) {
            items.takeLocators(p);
            return false;
        }
        if (open.place != place) {
            hint(p, place.r, "wrong_table", "at", open.place.r.name());
            return true;
        }
        if (open.order.owed() && open.order.table == null) place.put(open.order, p, table);
        return true;
    }

    @EventHandler(ignoreCancelled = true)
    public void onEat(PlayerItemConsumeEvent e) {
        String[] dish = items.dish(e.getItem());
        if (dish == null) return;
        Player p = e.getPlayer();
        var r = menu.restaurants().get(dish[0]);
        if (r == null) return;
        var d = r.dishes().stream().filter(x -> x.id().equals(dish[1])).findFirst().orElse(null);
        if (d == null) return;
        var effects = new ArrayList<>(d.effects());
        int extras = 0;
        for (String extra : dish[2].split(",")) if (menu.extras().containsKey(extra)) {
            extras++;
            effects.addAll(menu.extras().get(extra).effects());
        }
        Effects.play(this, p, effects, extras * 5);
        stats.add(r.id(), "eaten", 1);
        api.telemetry().track("food10.eaten", p.getUniqueId(), Map.of("restaurant", r.id(), "dish", d.id()));
        String taste = "taste." + r.id();
        if (menu.settings().firstTaste() > 0 && !store.getBoolean(p.getUniqueId(), taste, false)) {
            store.set(p.getUniqueId(), taste, true);
            PointsBank.find().ifPresent(b -> b.award(p, menu.settings().firstTaste(), ID + "." + r.id(), text("first_taste", "restaurant", r.name())));
        }
        var open = open(p.getUniqueId());
        if (open == null || open.order.step() != Order.Step.SERVED || open.order.eaten >= open.order.taken || open.place.r != r) return;
        open.order.eaten++;
        open.order.doneAt = seconds();
        Bukkit.getScheduler().runTask(plugin, () -> {   // the next one right away, as long as they sit there
            if (p.isOnline() && open.place.sits(p)) open.place.take(open.order, p);
        });
    }

    @EventHandler
    public void onDismount(EntityDismountEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        for (Place place : places.values()) if (place.chair(e.getDismounted(), p.getUniqueId())) {
            Bukkit.getScheduler().runTask(plugin, () -> place.stand(p.getUniqueId()));
            return;
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        arrived(e.getPlayer());
    }

    private void arrived(Player p) {
        items.takeLocators(p);
        // A little later: the points are loaded by then.
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            String note = store.getString(p.getUniqueId(), "open", null);
            if (note == null || !p.isOnline() || open(p.getUniqueId()) != null) return;
            String[] n = note.split("\\|");
            var r = menu.restaurants().get(n[0]);
            if (r == null) r = menu.restaurants().values().iterator().next();
            refund(p, r, Integer.parseInt(n[1]), Integer.parseInt(n[2]), Boolean.parseBoolean(n[3]));
            stats.add(r.id(), "refunds", 1);
            api.telemetry().track("food10.refund", p.getUniqueId(), Map.of("restaurant", r.id(), "price", Integer.parseInt(n[2]), "reason", "crash"));
        }, 40);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        orderMenu.forget(p);
        hinted.remove(p.getUniqueId());
        for (Place place : places.values()) {
            place.stand(p.getUniqueId());
            place.forget(p);
        }
        decor.values().forEach(d -> d.leave(p));
        var open = open(p.getUniqueId());
        if (open != null) {
            if (open.order.owed()) cancel(open.place, open.order, "quit");
            else open.order.servedAt = -1e9;   // the table is cleared like after any meal
        }
        items.takeLocators(p);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        if (items.isLocator(e.getItemDrop().getItemStack())) e.setCancelled(true);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        e.getDrops().removeIf(items::isLocator);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (items.isLocator(e.getItemInHand())) e.setCancelled(true);
    }

    /** The locator stays with its owner: not into chests, frames or crafting. */
    @EventHandler(ignoreCancelled = true)
    public void onMove(InventoryClickEvent e) {
        if (e.getView().getTopInventory().getType() == InventoryType.CRAFTING) return;
        int hotbar = e.getHotbarButton();
        if (items.isLocator(e.getCurrentItem()) || items.isLocator(e.getCursor())
                || hotbar >= 0 && items.isLocator(e.getWhoClicked().getInventory().getItem(hotbar))) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (ours(e.getEntity())) e.setCancelled(true);
    }

    // ------------------------------------------------------------------ /nebuniru food10

    private void command() {
        var arg = Commands.argument("restaurant", StringArgumentType.word()).suggests((c, b) -> {
            places.keySet().stream().filter(id -> id.startsWith(b.getRemainingLowerCase())).forEach(b::suggest);
            return b.buildFuture();
        });
        api.commands().register(ID, Commands.literal(ID).requires(s -> s.getSender().hasPermission("nibiru.admin"))
                .then(Commands.literal("status").executes(c -> {
                    var to = c.getSource().getSender();
                    if (places.isEmpty()) say(to, "<gray>Niciun restaurant in food.json.");
                    places.forEach((id, place) -> say(to, "<" + place.r.ink() + ">" + id + "</" + place.r.ink() + "> " + place.status()));
                    say(to, "<gray>Serverul lucreaza <white>" + String.format(java.util.Locale.ROOT, "%.2f", load) + " ms</white> pe tick pentru toate restaurantele.");
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("stats").executes(c -> {
                    var to = c.getSource().getSender();
                    if (stats.today().isEmpty()) say(to, "<gray>Azi nu a comandat nimeni inca.");
                    stats.today().forEach((id, counts) -> say(to, "<white>" + id + " <gray>" + counts));
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("check").executes(c -> {
                    var to = c.getSource().getSender();
                    int problems = 0;
                    for (String id : menu.restaurants().keySet()) {
                        var site = layout.sites().get(id);
                        var list = site == null ? List.of("not in food.json") : places.containsKey(id) ? places.get(id).check() : site.missing();
                        problems += list.size();
                        say(to, (list.isEmpty() ? "<green>" + id + " OK" : "<red>" + id + " <gray>" + String.join("; ", list)));
                    }
                    say(to, "<gray>Probleme: " + problems);
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("open").then(arg.executes(c -> {
                    if (c.getSource().getSender() instanceof Player p && places.get(StringArgumentType.getString(c, "restaurant")) instanceof Place place)
                        orderMenu.open(p, place, p.getLocation());
                    return Command.SINGLE_SUCCESS;
                }))));
    }

    private static void say(CommandSender to, String text) {
        to.sendMessage(Look.mm(text));
    }
}
