package ro.nibiru.shop;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.entity.LookAnchor;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import ro.nibiru.core.api.NibiruCoreApi;
import ro.nibiru.core.api.menu.Menus;
import ro.nibiru.core.api.module.NibiruModule;
import ro.nibiru.core.api.points.PointsBank;
import ro.nibiru.core.api.reward.Reward;
import ro.nibiru.core.api.reward.Rewards;
import ro.nibiru.shop.Book.Order;
import ro.nibiru.shop.Book.State;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** The core module {@code shop}: puts the parts together and listens to the server. */
final class ShopModule implements NibiruModule, Listener {

    private static final String ADMIN = "nibiru.shop.admin";
    private static final double WHEEL_AUDIENCE = 28, WHEEL_REACH = 16;
    private static final Duration GREET_AGAIN = Duration.ofMinutes(10);

    private final JavaPlugin plugin;
    private final Map<UUID, Instant> greeted = new HashMap<>();
    private final Set<UUID> visitors = new HashSet<>();

    private NibiruCoreApi api;
    private Path folder;
    private YamlConfiguration settings;
    private Shelf shelf;
    private List<Earnings.Game> games;
    private int dailyCap;
    private Book book;
    private Journal journal;
    private Till till;
    private WheelShow show;
    private Wardrobe wardrobe;
    private Store store;
    private Fitting fitting;
    private Owned owned;
    private WebWins web;
    private Earnings earnings;
    private Pages pages;
    private BukkitTask ticker;
    private int ticks;

    ShopModule(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "shop";
    }

    @Override
    public void enable(NibiruCoreApi api) {
        this.api = api;
        folder = api.moduleDataFolder(id());
        Path events = plugin.getDataPath().resolveSibling("NibiruEvents");
        journal = new Journal(folder.resolve("journal.jsonl"), plugin.getLogger());
        book = new Book(journal);
        try {
            load();
            book.load();
        } catch (IOException e) {
            throw new UncheckedIOException("NibiruShop can't read its files, so it stays closed", e);
        }
        web = new WebWins(events.resolve("data/wheel/wins.jsonl"), plugin.getLogger());
        earnings = new Earnings(events.resolve("data/points/ledger.jsonl"), zone(), plugin.getLogger());
        earnings.update(today());
        show = new WheelShow(new OnStage(), api.clock()::now);
        till = new Till(book, this::shelf, () -> PointsBank.find().orElse(null), api.clock()::now, this::today, new SecureRandom(), plugin.getLogger());
        owned = new Owned(book, web, this::shelf, show::running);
        pages = new Pages(this);
        wardrobe = new Wardrobe(plugin, api.playerData().namespace(id()), this::shelf, api.clock()::now, api.plugin().getDataPath().resolve("resourcepack/base"));
        furnish();

        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getPluginManager().registerEvents(wardrobe, plugin);
        Bukkit.getServicesManager().register(Rewards.class, owned, plugin, ServicePriority.Normal);
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            Commands c = event.registrar();
            c.register(page("inventar", p -> pages.inventory(p, Reward.Kind.VOUCHER)), "Codurile, merch-ul si tot ce ai strans", List.of("inventory"));
            c.register(page("castiga", pages::earn), "Cum castigi puncte", List.of("puncte"));
            c.register(page("magazin", p -> {
                if (inShop(p)) pages.hub(p);
                else travel(p);
            }), "NEBUNIRU Shop");
        });
        api.commands().register(id(), admin());
        for (Player p : Bukkit.getOnlinePlayers()) arrive(p);
        ticker = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
    }

    /** Defaults from the jar, changed by the organisers' file, which starts empty. So new defaults always arrive. */
    private YamlConfiguration yaml(String name) throws IOException {
        byte[] bundled = bundled(name + ".yml");
        Files.write(folder.resolve(name + ".defaults.yml"), bundled);
        Path own = folder.resolve(name + ".yml");
        if (Files.notExists(own)) Files.writeString(own, "# Only what differs from " + name + ".defaults.yml goes in here. Guide: docs/SHOP.md\n");
        try {
            return overlay(new String(bundled, StandardCharsets.UTF_8), Files.readString(own));
        } catch (org.bukkit.configuration.InvalidConfigurationException e) {
            throw new IllegalArgumentException(own + ": " + e.getMessage(), e);
        }
    }

    /** Every value of {@code own} replaces the one in {@code bundled}. Not setDefaults(): getString(path, "") ignores those. */
    static YamlConfiguration overlay(String bundled, String own) throws org.bukkit.configuration.InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration(), changes = new YamlConfiguration();
        yaml.loadFromString(bundled);
        changes.loadFromString(own);
        changes.getValues(true).forEach((path, value) -> {
            if (!(value instanceof org.bukkit.configuration.ConfigurationSection)) yaml.set(path, value);
        });
        return yaml;
    }

    private byte[] bundled(String name) throws IOException {
        try (InputStream in = Objects.requireNonNull(plugin.getResource(name), name)) {
            return in.readAllBytes();
        }
    }

    private void load() throws IOException {
        YamlConfiguration fresh = yaml("shop");
        Shelf read = Shelf.read(fresh);
        games = Earnings.read(yaml("games"));
        settings = fresh;
        shelf = read;
        dailyCap = YamlConfiguration.loadConfiguration(plugin.getDataPath().resolveSibling("NibiruEvents").resolve("activations.yml").toFile()).getInt("points.daily-cap", 300);
    }

    private void furnish() {
        Store.Layout layout;
        try {
            Path own = folder.resolve("layout.json");
            layout = Store.Layout.read(Files.exists(own) ? Files.readString(own) : new String(bundled("shop.json"), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        store = new Store(plugin, layout, world(), shelf, wardrobe, settings, show::angle, new Store.Clicked() {
            @Override
            public void rack(Player player, String collection) {
                pages.collection(player, collection);
            }

            @Override
            public void reception(Player player) {
                pages.hub(player);
            }

            @Override
            public void rewards(Player player) {
                speak(player, store.npc("shop.rewards"));
                pages.rewards(player);
            }

            @Override
            public void mirror(Player player, int number) {
                pages.mirror(player);
            }

            @Override
            public void staff(Player player, String npc) {
                speak(player, store.npc(npc));
            }
        });
        fitting = new Fitting(plugin, api, store, wardrobe, settings.getDouble("mirror-distance"), settings.getInt("try-on-seconds"), (p, item) -> pages.item(p, item, item.collection()));
    }

    /** Prices, texts and the layout again. The journal stays open and a spin goes on: its prize is already decided. */
    @Override
    public void reload() {
        try {
            load();
        } catch (IOException | IllegalArgumentException e) {
            plugin.getLogger().warning("Reload rejected, the shop stays as it was: " + e.getMessage());
            return;
        }
        fitting.shutdown();
        store.shutdown();
        furnish();
        Bukkit.getOnlinePlayers().forEach(wardrobe::show);
    }

    @Override
    public void disable() {
        HandlerList.unregisterAll(this);
        if (ticker != null) ticker.cancel();
        if (wardrobe != null) {
            HandlerList.unregisterAll(wardrobe);
            wardrobe.undress();
        }
        if (show != null) show.clear();
        if (fitting != null) fitting.shutdown();
        if (store != null) store.shutdown();
        Bukkit.getServicesManager().unregister(Rewards.class);
        if (journal != null) journal.close();
    }

    // ------------------------------------------------------------------ what the pages need

    Shelf shelf() {
        return shelf;
    }

    Book book() {
        return book;
    }

    Till till() {
        return till;
    }

    WheelShow show() {
        return show;
    }

    Wardrobe wardrobe() {
        return wardrobe;
    }

    Fitting fitting() {
        return fitting;
    }

    Owned owned() {
        return owned;
    }

    Earnings earnings() {
        return earnings;
    }

    List<Earnings.Game> games() {
        return games;
    }

    YamlConfiguration settings() {
        return settings;
    }

    JavaPlugin plugin() {
        return plugin;
    }

    int dailyCap() {
        return dailyCap;
    }

    ZoneId zone() {
        return api.clock().zone();
    }

    Instant now() {
        return api.clock().now();
    }

    LocalDate today() {
        return api.clock().localNow().toLocalDate();
    }

    Instant validUntil(Instant won) {
        return won.plus(Duration.ofDays(settings.getInt("voucher-days")));
    }

    int balance(Player p) {
        return PointsBank.find().map(b -> b.balance(p.getUniqueId())).orElse(0);
    }

    String unit() {
        return PointsBank.find().map(PointsBank::unit).orElse("puncte");
    }

    World world() {
        World world = Bukkit.getWorld(settings.getString("world", "world"));
        return world == null ? Bukkit.getWorlds().getFirst() : world;
    }

    boolean inShop(Player p) {
        return p.getWorld() == store.world() && store.layout().inside(p.getLocation());
    }

    boolean nearWheel(Player p) {
        Location wheel = store.at("shop.wheel");
        return p.getWorld() == wheel.getWorld() && p.getLocation().distance(wheel) < WHEEL_REACH;
    }

    /** In front of the wheel, looking at it. */
    Location wheelSide() {
        Store.Spot wheel = store.layout().point("shop.wheel"), side = wheel.ahead(8);
        return new Location(store.world(), side.x(), side.y(), side.z(), wheel.yaw() + 180, 0);
    }

    void track(String event, Player p, Map<String, Object> props) {
        api.telemetry().track(event, p.getUniqueId(), props);
    }

    void travel(Player p) {
        teleport(p, store.at("shop.door"));
    }

    void teleport(Player p, Location to) {
        Pages.close(p);
        p.teleportAsync(to).thenAccept(ok -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (ok && p.isOnline()) Say.sound(p, "entity.enderman.teleport", 0.5f, 1.4f);
        }));
    }

    // ------------------------------------------------------------------ the server's rhythm

    private void tick() {
        ticks++;
        show.update();
        fitting.tick();
        if (ticks % 10 == 0) {
            store.pulse(today());
            fitting.pulse();
            welcome();
        }
        if (ticks % 100 == 0) {
            wardrobe.refreshSelf();
            if (journal.waiting() > 0) journal.retry();
        }
    }

    private void welcome() {
        for (Player p : store.world().getPlayers()) {
            UUID id = p.getUniqueId();
            if (!inShop(p)) {
                visitors.remove(id);
                continue;
            }
            if (!visitors.add(id) || greeted.containsKey(id) && now().isBefore(greeted.get(id).plus(GREET_AGAIN))) continue;
            greeted.put(id, now());
            speak(p, store.npc("shop.staff.1"));
            track("shop.visit", p, Map.of());
        }
    }

    private void speak(Player p, Store.Npc npc) {
        if (npc == null || npc.says().isEmpty()) return;
        p.sendMessage(Say.parse("<#ff7ac0><b>" + Say.safe(npc.name()) + "</b></#ff7ac0> <dark_gray>»</dark_gray> <white>"
                + npc.says().replace("<price>", "<#ffd05a>" + shelf.wheel().price() + " " + unit() + "</#ffd05a>").replace("<drop>", "<#ffd05a>" + Say.safe(shelf.drop(today()).name()) + "</#ffd05a>")));
        Say.sound(p, "entity.villager.ambient", 0.5f, 1.3f);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        arrive(e.getPlayer());
    }

    private void arrive(Player p) {
        wardrobe.joined(p);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline()) return;
            till.settle(p, show::running);
            for (Order o : List.copyOf(book.of(p.getUniqueId()))) {
                if (!o.spin() || o.seen || o.state != State.PAID || show.running(o)) continue;
                book.seen(o);
                if (o.code != null || o.item != null || o.back > 0) {
                    Say.chat(p, "<white>Cat ai lipsit, roata s-a oprit pe <#ffd05a>" + Say.safe(o.title) + "</#ffd05a>. Premiul e in <click:run_command:'/inventar'><u>/inventar</u></click>.");
                } else {
                    Say.chat(p, "<gray>Cat ai lipsit, roata s-a oprit pe: " + Say.safe(o.title) + ".");
                }
            }
        }, 40);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        show.finish(id);
        fitting.leave(id);
        wardrobe.left(e.getPlayer());
        visitors.remove(id);
    }

    // ------------------------------------------------------------------ the wheel, seen by everyone near it

    private final class OnStage implements WheelShow.Stage {

        private Collection<Player> audience() {
            return api.audiences().near(store.at("shop.wheel"), WHEEL_AUDIENCE);
        }

        @Override
        public void starts(Order order, int index) {
            Player p = Bukkit.getPlayer(order.player);
            if (!order.free()) store.host(order.name);
            if (p != null && nearWheel(p)) {
                Location hub = store.at("shop.wheel").add(0, 2.9, 0);
                p.lookAt(hub.getX(), hub.getY(), hub.getZ(), LookAnchor.EYES);
            }
            for (Player v : audience()) {
                v.sendActionBar(Say.parse("<#ffd05a>" + order.name + "</#ffd05a> <white>invarte roata..."));
                Say.sound(v, "entity.breeze.wind_burst", 0.6f, 0.8f);
            }
        }

        @Override
        public void tick(int under, double speed) {
            String label = shelf.wheel().segments().get(under).label();
            for (Player v : audience()) {
                Say.sound(v, "block.note_block.hat", 0.7f, (float) (0.9 + speed * 0.9));
                v.sendActionBar(Say.parse("<white>" + Say.safe(label)));
            }
        }

        @Override
        public void ends(Order order, int index, Player player) {
            Wheel.Segment won = shelf.wheel().segments().get(index);
            track(order);
            if (won.again()) {                // the free spin is already in line behind this one
                for (Player v : audience()) {
                    Say.sound(v, "block.note_block.bell", 0.9f, 1.4f);
                    v.sendActionBar(Say.parse("<#ffd05a><b>" + Say.safe(won.label()) + "!</b></#ffd05a> <white>Roata se invarte din nou, gratis."));
                }
                if (player != null) book.seen(order);
                return;
            }
            if (won.wins()) celebrate(order, won);
            else for (Player v : audience()) {
                Say.sound(v, "block.note_block.didgeridoo", 0.8f, 0.7f);
                v.sendActionBar(Say.parse("<white>" + Say.safe(won.label())));
            }
            if (player == null) return;     // told when they come back
            book.seen(order);
            till.back(player, order);
            if (order.code != null) {
                Say.chat(player, "<white>Ai castigat <#ffd05a>" + Say.safe(order.title) + "</#ffd05a>! Cod: <click:copy_to_clipboard:'" + order.code + "'><hover:show_text:'Copiaza'><#ffd05a><b>"
                        + order.code + "</b></hover></click>. E si in /inventar.");
            }
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                // Never over a page they opened meanwhile.
                if (player.isOnline() && nearWheel(player) && Menus.find().flatMap(m -> m.page(player)).isEmpty()) pages.won(player, order);
            }, 35);
        }

        private void track(Order o) {
            api.telemetry().track("shop.spin", o.player, Map.of("prize", o.prize, "cost", o.cost));
        }

        private void celebrate(Order order, Wheel.Segment won) {
            boolean big = won.discount() >= 50;
            Collection<Player> all = audience();
            Location hub = store.at("shop.wheel").add(0, 3, 0);
            ThreadLocalRandom r = ThreadLocalRandom.current();
            for (int color : new int[]{0xFF5FB0, 0xF5B014, 0x43E0FF, 0x8A3FFC, 0x7FD13B}) {
                api.audiences().particle(all, Particle.DUST, hub, big ? 60 : 30, 2, 1.8, 2, 0, new Particle.DustOptions(Color.fromRGB(color), 1.6f));
            }
            api.audiences().particle(all, Particle.TOTEM_OF_UNDYING, hub, big ? 160 : 60, 1.4, 1.4, 1.4, 0.35, null);
            for (Player v : all) {
                Say.sound(v, "entity.firework_rocket.twinkle", 0.9f, 1.1f);
                Say.sound(v, big ? "ui.toast.challenge_complete" : "entity.player.levelup", 0.8f, 1.2f);
                v.showTitle(Title.title(Component.empty(), Say.parse("<#ffd05a>" + order.name + "</#ffd05a> <white>ia <b>" + Say.safe(order.code != null ? won.label() : order.title) + "</b>"),
                        Title.Times.times(Duration.ofMillis(150), Duration.ofMillis(2200), Duration.ofMillis(500))));
            }
            if (big) for (int i = 1; i <= 4; i++) Bukkit.getScheduler().runTaskLater(plugin, () -> {
                Location at = hub.clone().add(r.nextDouble(-4, 4), r.nextDouble(0, 2), r.nextDouble(-4, 0));
                Collection<Player> now = audience();
                api.audiences().particle(now, Particle.FIREWORK, at, 40, 0.2, 0.2, 0.2, 0.15, null);
                now.forEach(v -> Say.sound(v, "entity.firework_rocket.blast", 0.7f, 1));
            }, i * 8L);
        }
    }

    // ------------------------------------------------------------------ commands

    private static LiteralCommandNode<CommandSourceStack> page(String name, java.util.function.Consumer<Player> open) {
        return Commands.literal(name).requires(s -> s.getExecutor() instanceof Player).executes(ctx -> {
            if (ctx.getSource().getExecutor() instanceof Player p) open.accept(p);
            return Command.SINGLE_SUCCESS;
        }).build();
    }

    /** /nebuniru shop status | export | code &lt;code&gt; [use] | open &lt;player&gt; &lt;page&gt; */
    private LiteralArgumentBuilder<CommandSourceStack> admin() {
        return Commands.literal(id()).requires(s -> s.getSender().hasPermission(ADMIN))
                .then(Commands.literal("status").executes(ctx -> status(ctx.getSource().getSender())))
                .then(Commands.literal("export").executes(ctx -> export(ctx.getSource().getSender())))
                .then(Commands.literal("code").then(Commands.argument("code", StringArgumentType.word())
                        .executes(ctx -> code(ctx.getSource().getSender(), StringArgumentType.getString(ctx, "code"), false))
                        .then(Commands.literal("use").executes(ctx -> code(ctx.getSource().getSender(), StringArgumentType.getString(ctx, "code"), true)))))
                .then(Commands.literal("open").then(Commands.argument("player", StringArgumentType.word()).suggests((ctx, b) -> {
                    Bukkit.getOnlinePlayers().forEach(p -> b.suggest(p.getName()));
                    return b.buildFuture();
                }).then(Commands.argument("page", StringArgumentType.word()).suggests((ctx, b) -> {
                    List.of("shop", "rewards", "inventar", "castiga").forEach(b::suggest);
                    return b.buildFuture();
                }).executes(ctx -> {
                    Player p = Bukkit.getPlayerExact(StringArgumentType.getString(ctx, "player"));
                    if (p == null) return 0;
                    switch (StringArgumentType.getString(ctx, "page")) {
                        case "shop" -> pages.hub(p);
                        case "rewards" -> pages.rewards(p);
                        case "castiga" -> pages.earn(p);
                        default -> pages.inventory(p, Reward.Kind.VOUCHER);
                    }
                    return Command.SINGLE_SUCCESS;
                }))));
    }

    private static void tell(CommandSender to, String mini) {
        to.sendMessage(Say.parse(mini));
    }

    private int status(CommandSender to) {
        LocalDate day = today();
        tell(to, "<#ffd05a>NEBUNIRU Shop</#ffd05a> <gray>" + store.describe() + ", menus " + (Menus.find().isPresent() ? "on" : "<red>missing</red>") + ", points "
                + (PointsBank.find().isPresent() ? "on" : "<red>missing</red>"));
        Shelf.Item drop = shelf.drop(day);
        tell(to, "<gray>Drop: <white>" + drop.name() + "</white>, " + till.left(drop) + " of " + shelf.dropStock() + " left. Wheel line: " + show.waiting());
        List<String> odds = new ArrayList<>();
        for (int i = 0; i < shelf.wheel().segments().size(); i++) {
            Wheel.Segment s = shelf.wheel().segments().get(i);
            odds.add(s.label() + " " + Pages.percent(shelf.wheel().weight(i, till::soldOut), shelf.wheel().total()) + " (" + book.given(s.id(), day) + (s.dailyStock() > 0 ? "/" + s.dailyStock() : "") + ")");
        }
        tell(to, "<gray>Odds now (given today): <white>" + Say.safe(String.join(", ", odds)));
        tell(to, book.waiting() == 0 ? "<green>Journal saved." : "<red>Disk problem: " + book.waiting() + " journal line(s) not saved yet. Free some space before a restart!");
        return Command.SINGLE_SUCCESS;
    }

    private record Found(String who, String title, Instant at) {
    }

    private int code(CommandSender to, String typed, boolean use) {
        String code = Codes.clean(typed);
        Found found = book.code(code).map(o -> new Found(o.name, o.title, o.at))
                .or(() -> web.code(code).map(w -> new Found(w.name(), w.reward().title(), w.reward().at())))
                .or(() -> book.grants().stream().filter(g -> code.equals(g.reward().code())).findFirst().map(g -> new Found(g.name(), g.reward().title(), g.reward().at())))
                .orElse(null);
        if (found == null) {
            tell(to, "<red>" + Say.safe(code) + ": unknown code.");
            return 0;
        }
        DateTimeFormatter time = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(zone());
        tell(to, "<#ffd05a>" + code + "</#ffd05a> <white>" + Say.safe(found.title) + "</white> <gray>- " + found.who + ", won " + time.format(found.at) + ", valid until " + time.format(validUntil(found.at)));
        Optional<Book.Used> before = book.used(code);
        if (before.isPresent()) {
            tell(to, "<red>Already used " + time.format(before.get().at()) + ", marked by " + Say.safe(before.get().by()) + ".");
            return 0;
        }
        if (validUntil(found.at).isBefore(now())) {
            tell(to, "<red>Expired.");
            return 0;
        }
        if (!use) {
            tell(to, "<green>Valid.</green> <click:suggest_command:'/nebuniru shop code " + code + " use'><u>Mark as used</u></click>");
            return Command.SINGLE_SUCCESS;
        }
        try {
            book.use(code, to.getName(), now());
        } catch (IOException e) {
            plugin.getLogger().log(java.util.logging.Level.SEVERE, "Could not mark a code as used", e);
            tell(to, "<red>The disk refused it: the code is NOT marked. Try again.");
            return 0;
        }
        tell(to, "<green>Marked as used now.");
        return Command.SINGLE_SUCCESS;
    }

    private int export(CommandSender to) {
        DateTimeFormatter time = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(zone());
        StringBuilder csv = new StringBuilder("code,prize,player,uuid,won,valid_until,source,used,used_by\n");
        for (Order o : book.orders()) if (o.code != null && o.state == State.PAID) row(csv, time, o.code, o.title, o.name, o.player, o.at, "IRL Rewards");
        for (WebWins.Win w : web.all()) row(csv, time, w.reward().code(), w.reward().title(), w.name(), w.player(), w.reward().at(), "website");
        for (Book.Grant g : book.grants()) if (g.reward().code() != null) row(csv, time, g.reward().code(), g.reward().title(), g.name(), g.player(), g.reward().at(), g.reward().source());
        Path file = folder.resolve("export").resolve("codes-" + DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(zone()).format(now()) + ".csv");
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, csv);
        } catch (IOException e) {
            tell(to, "<red>Export failed: " + Say.safe(String.valueOf(e.getMessage())));
            return 0;
        }
        tell(to, "<green>" + (csv.chars().filter(c -> c == '\n').count() - 1) + " codes</green> <gray>in plugins/NibiruCore/modules/shop/export/" + file.getFileName());
        return Command.SINGLE_SUCCESS;
    }

    private void row(StringBuilder csv, DateTimeFormatter time, String code, String prize, String name, UUID player, Instant won, String source) {
        Optional<Book.Used> used = book.used(code);
        List<String> cells = List.of(code, prize, name, player.toString(), time.format(won), time.format(validUntil(won)), source, used.map(u -> time.format(u.at())).orElse(""), used.map(Book.Used::by).orElse(""));
        csv.append(String.join(",", cells.stream().map(ShopModule::cell).toList())).append('\n');
    }

    /** Quoted, and never a formula: a prize starts with a minus, which spreadsheets would calculate. */
    static String cell(String text) {
        String safe = text.matches("^[=+@\\-].*") ? "'" + text : text;
        return '"' + safe.replace("\"", "\"\"") + '"';
    }
}
