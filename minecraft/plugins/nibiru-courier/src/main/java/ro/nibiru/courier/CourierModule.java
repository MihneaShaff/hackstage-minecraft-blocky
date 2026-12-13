package ro.nibiru.courier;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import ro.nibiru.core.api.NibiruCoreApi;
import ro.nibiru.core.api.menu.MenuButton;
import ro.nibiru.core.api.menu.MenuCard;
import ro.nibiru.core.api.menu.MenuPage;
import ro.nibiru.core.api.module.NibiruModule;
import ro.nibiru.core.api.path.PathFinder;
import ro.nibiru.core.api.path.Route;
import ro.nibiru.core.api.points.PointsBank;
import ro.nibiru.courier.Config.Address;
import ro.nibiru.courier.Config.TourType;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** The stand, the menu and the commands; the tours themselves are in {@link Tours}. */
final class CourierModule implements NibiruModule, Listener {

    private static final String ADMIN = "nibiru.courier.admin";
    /** A tour starts at the stand; the menu shows the way there from anywhere else. */
    private static final double AT_DEPOT = 14;

    private final JavaPlugin plugin;
    private NibiruCoreApi api;
    private Path file;
    private Config config;
    private People people;
    private Gear gear = Gear.NONE;
    private Tours tours;
    private Best best;
    private BukkitTask ticker, checker;
    private int talk;

    CourierModule(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "courier";
    }

    @Override
    public void enable(NibiruCoreApi api) {
        this.api = api;
        this.file = api.moduleDataFolder(id()).resolve("courier.yml");
        Bukkit.getPluginManager().registerEvents(this, plugin);
        api.commands().register(id(), tree());
        open();
    }

    @Override
    public void disable() {
        shut();
        HandlerList.unregisterAll(this);
    }

    @Override
    public void reload() {
        shut();
        open();
    }

    private void open() {
        try {
            if (Files.notExists(file)) {
                try (InputStream in = plugin.getResource("courier.yml")) {
                    Files.createDirectories(file.getParent());
                    Files.copy(in, file);
                }
            }
            config = Config.read(YamlConfiguration.loadConfiguration(file.toFile()));
        } catch (IOException e) {
            throw new IllegalStateException(file + ": " + e, e);
        }
        config.problems().forEach(p -> plugin.getLogger().warning("courier.yml: " + p));
        World world = Bukkit.getWorld(config.world());
        if (world == null) throw new IllegalStateException("No world '" + config.world() + "'");
        gear = models();
        best = new Best(file.resolveSibling("best.yml"), config.rules().bestSize(), api.clock().now().atZone(java.time.ZoneId.of("Europe/Bucharest")).toLocalDate());
        people = new People(plugin, config.color());
        people.sweep();
        Config.Depot d = config.depot();
        people.add(People.DEPOT, d.name(), d.skin(), d.sign(), world, d.at());
        for (Address a : config.addresses().values()) people.add(a.id(), a.name(), a.skin(), "", world, a.at());
        tours = new Tours(plugin, api, config, world, people, gear, best);
        Bukkit.getPluginManager().registerEvents(tours, plugin);
        ticker = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            people.tick();
            tours.tick();
        }, 20, 2);
        checker = Bukkit.getScheduler().runTaskLater(plugin, () -> check(null), 20 * 60);
        plugin.getLogger().info(config.addresses().size() + " addresses, " + config.tours().size() + " tours");
    }

    private void shut() {
        if (ticker != null) ticker.cancel();
        if (checker != null) checker.cancel();
        ticker = checker = null;
        if (tours != null) {
            HandlerList.unregisterAll(tours);
            tours.close();
        }
        if (people != null) people.close();
        gear.close();
        tours = null;
        people = null;
        gear = Gear.NONE;
    }

    private Gear models() {
        if (!Bukkit.getPluginManager().isPluginEnabled("BetterModel")) return Gear.NONE;
        try {
            return new ModelGear(plugin);
        } catch (LinkageError e) {
            plugin.getLogger().warning("BetterModel doesn't fit, playing without the backpack: " + e);
            return Gear.NONE;
        }
    }

    // ---- clicks --------------------------------------------------------------------------------------------------

    @EventHandler
    public void onClick(PlayerInteractEntityEvent event) {
        if (people == null) return;
        people.clicked(event.getRightClicked()).ifPresent(id -> {
            event.setCancelled(true);
            if (event.getHand() == EquipmentSlot.HAND) click(event.getPlayer(), id);
        });
    }

    @EventHandler
    public void onHit(PrePlayerAttackEntityEvent event) {
        if (people == null) return;
        people.clicked(event.getAttacked()).ifPresent(id -> {
            event.setCancelled(true);
            click(event.getPlayer(), id);
        });
    }

    private void click(Player player, String id) {
        if (!id.equals(People.DEPOT)) {
            tours.clicked(player, id);
            return;
        }
        List<String> lines = config.depot().talk();
        if (!lines.isEmpty()) people.say(id, lines.get(talk++ % lines.size()));
        menu(player);
    }

    // ---- the menu ------------------------------------------------------------------------------------------------

    private void menu(Player player) {
        if (tours == null) return;
        Optional<Job> job = tours.of(player);
        List<MenuCard> cards = new ArrayList<>();
        List<MenuButton> buttons = new ArrayList<>();
        Component text;
        if (job.isPresent()) {
            Job j = job.get();
            text = Text.mm("<gray>Esti pe drum: <white>" + j.tour.name() + "</white>, coletul " + (j.stop + 1) + " din " + j.stops.size()
                    + ".\nUrmeaza <white>" + j.next().name() + "</white>, " + j.next().place() + ".");
            buttons.add(new MenuButton(Text.mm("<red>Renunt la tura"), p -> {
                Pages.close(p);
                tours.stop(p);
            }));
        } else {
            boolean here = atDepot(player);
            text = Text.mm(here ? "<gray>Iei coletele in rucsac si urmezi scanteile pana la oameni."
                    : "<gray>Turele pleaca de la standul " + config.brand() + ". Vino acolo si vorbeste cu " + config.depot().name() + ".");
            String unit = PointsBank.find().map(PointsBank::unit).orElse("puncte");
            for (TourType t : config.tours().values()) {
                int left = tours.leftToday(player.getUniqueId(), t);
                Component badge = Text.mm(left > 0 ? "<gold>max " + t.most(config.rules().comboMax()) + " " + unit : "<gray>azi fara puncte");
                cards.add(new MenuCard("courier_" + t.id(), Text.mm(t.name()), Text.mm(t.text()), badge, here, p -> {
                    Pages.close(p);
                    if (atDepot(p)) tours.start(p, t, List.of());
                }));
            }
        }
        buttons.add(new MenuButton(Text.mm("Cei mai rapizi azi"), this::fastest));
        if (config.second() != null && job.isEmpty()) buttons.add(new MenuButton(Text.mm(config.second().label()), p -> {
            Pages.close(p);
            p.performCommand(config.second().command());
        }));
        Pages.open(player, new MenuPage("courier", Text.mm(tours.color("<b>Livrari " + config.brand() + "</b>")), text, cards, buttons, null));
    }

    private void fastest(Player player) {
        StringBuilder b = new StringBuilder();
        for (TourType t : config.tours().values()) {
            b.append(b.isEmpty() ? "" : "\n\n").append(tours.color("<b>" + t.name() + "</b>"));
            List<Best.Entry> list = best.of(t.id(), tours.today());
            if (list.isEmpty()) b.append("\n<gray>Inca nimeni. Poti fi tu!");
            for (int i = 0; i < list.size(); i++) {
                Best.Entry e = list.get(i);
                b.append("\n<white>").append(i + 1).append(". ").append(Text.esc(e.name())).append(String.format(Locale.ROOT,
                        " <gray>%.1f km/h, %d m in %s", e.kmh(), Math.round(e.metres()), Text.clock(e.seconds())));
            }
        }
        Pages.open(player, new MenuPage("courier-best", Text.mm(tours.color("<b>Cei mai rapizi azi</b>")), Text.mm(b.toString()),
                List.of(), List.of(), this::menu));
    }

    private boolean atDepot(Player player) {
        return people.where(People.DEPOT).filter(d -> d.getWorld() == player.getWorld()
                && d.distance(player.getLocation()) <= AT_DEPOT).isPresent();
    }

    // ---- check: can a guest walk there? --------------------------------------------------------------------------

    private record Answer(Route there, Route back, Route gentle) {
    }

    /** Walks from the stand to every address and back on paper, one after the other. {@code to} null: only the log. */
    private void check(CommandSender to) {
        if (tours == null || PathFinder.find().isEmpty()) {
            if (to != null) to.sendMessage("No path finder.");
            return;
        }
        Location depot = people.where(People.DEPOT).orElseThrow();
        Tours mine = tours;
        TourType fragile = config.tours().values().stream().filter(t -> t.fragile() > 0).findFirst().orElse(null);
        List<String> bad = new ArrayList<>();
        Iterator<Address> left = config.addresses().values().iterator();
        long began = System.nanoTime();
        next(mine, depot, fragile, left, bad, to).thenRun(() -> {
            if (mine != tours) return; // reloaded meanwhile
            String line = config.addresses().size() - bad.size() + " of " + config.addresses().size() + " addresses can be walked to and back, "
                    + (System.nanoTime() - began) / 1_000_000 + " ms" + (bad.isEmpty() ? "" : "; not: " + String.join(", ", bad));
            plugin.getLogger().info(line);
            if (to != null) to.sendMessage(Text.mm((bad.isEmpty() ? "<green>" : "<yellow>") + line));
        });
    }

    private CompletableFuture<Void> next(Tours mine, Location depot, TourType fragile, Iterator<Address> left, List<String> bad, CommandSender to) {
        if (!left.hasNext() || mine != tours) return CompletableFuture.completedFuture(null);
        Address a = left.next();
        Location at = mine.where(a);
        return mine.look(depot, at, null).thenCompose(there -> mine.look(at, depot, null)
                .thenCompose(back -> mine.look(depot, at, fragile).thenApply(gentle -> new Answer(there, back, gentle)))).thenCompose(r -> {
            boolean ok = r.there().found() && r.back().found();
            mine.mark(a.id(), ok, r.gentle().found());
            if (!ok) bad.add(a.id());
            if (to != null) {
                String end = !r.there().found() ? "" : String.format(Locale.ROOT, "ends %.1f away, %.1f lower",
                        Planner.distance(a.at(), new Config.Spot(r.there().points().getLast().x(), 0, r.there().points().getLast().z(), 0)),
                        a.at().y() - r.there().points().getLast().y());
                to.sendMessage(Text.mm((ok ? "<green>" : "<red>") + a.id() + " <gray>" + a.place() + ": " + say(r.there()) + ", back " + say(r.back())
                        + ", fragile " + say(r.gentle()) + " <dark_gray>" + end));
            }
            return next(mine, depot, fragile, left, bad, to);
        });
    }

    private static String say(Route r) {
        return r.found() ? Math.round(r.length()) + " m" : "<red>" + r.status().name().toLowerCase(Locale.ROOT) + "</red>";
    }

    // ---- commands ------------------------------------------------------------------------------------------------

    private LiteralArgumentBuilder<CommandSourceStack> tree() {
        SuggestionProvider<CommandSourceStack> addresses = suggest(c -> c.addresses().keySet().stream());
        return Commands.literal("courier")
                .executes(c -> player(c, this::menu))
                .then(Commands.literal("stop").executes(c -> player(c, p -> tours.stop(p))))
                .then(Commands.literal("top").executes(c -> player(c, this::fastest)))
                .then(admin("check").executes(c -> run(c, this::check)))
                .then(admin("list").executes(c -> run(c, to -> config.addresses().values().forEach(a -> to.sendMessage(Text.mm(
                        "<white>" + a.id() + " <gray>" + a.name() + ", " + a.place() + String.format(Locale.ROOT, " <dark_gray>%.1f %.1f %.1f",
                                a.at().x(), a.at().y(), a.at().z())))))))
                .then(admin("reload").executes(c -> run(c, to -> {
                    reload();
                    to.sendMessage(config.addresses().size() + " addresses, problems: " + config.problems());
                })))
                .then(admin("place").then(Commands.argument("id", StringArgumentType.word()).suggests(addresses)
                        .executes(c -> player(c, p -> place(p, "addresses." + c.getArgument("id", String.class))))))
                .then(admin("depot").then(Commands.literal("here").executes(c -> player(c, p -> place(p, "depot")))))
                .then(admin("tp").then(Commands.argument("id", StringArgumentType.word()).suggests(addresses)
                        .executes(c -> player(c, p -> Optional.ofNullable(config.addresses().get(c.getArgument("id", String.class)))
                                .ifPresent(a -> p.teleport(tours.where(a).add(0, 0.2, 0)))))))
                .then(admin("start").then(Commands.argument("tour", StringArgumentType.word()).suggests(suggest(c -> c.tours().keySet().stream()))
                        .executes(c -> player(c, p -> start(p, c.getArgument("tour", String.class), "")))
                        .then(Commands.argument("addresses", StringArgumentType.greedyString())
                                .executes(c -> player(c, p -> start(p, c.getArgument("tour", String.class), c.getArgument("addresses", String.class)))))))
                .then(admin("status").executes(c -> run(c, to -> {
                    if (tours.all().isEmpty()) to.sendMessage("Nobody is on a tour.");
                    for (Job j : tours.all()) to.sendMessage(j.name + " " + j.tour.id() + " " + (j.stop + 1) + "/" + j.stops.size() + " to "
                            + j.next().id() + ", " + Math.round(j.left()) + " m left, bonus " + j.pay.bonus() + (j.away() ? ", away" : "") + " way "
                            + (j.route == null ? "-" : j.route.points().stream().map(q -> String.format(Locale.ROOT, "%.2f,%.2f", q.x(), q.z()))
                            .collect(Collectors.joining(";"))));
                })));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> admin(String name) {
        return Commands.literal(name).requires(s -> s.getSender().hasPermission(ADMIN));
    }

    private void start(Player player, String tour, String ids) {
        TourType t = config.tours().get(tour);
        List<Address> stops = Arrays.stream(ids.split("[ ,]+")).filter(s -> !s.isBlank()).map(config.addresses()::get).toList();
        if (t == null || stops.contains(null)) player.sendMessage("Unknown tour or address.");
        else tours.start(player, t, stops);
    }

    private void place(Player player, String key) {
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file.toFile());
        if (!y.isConfigurationSection(key)) {
            player.sendMessage("No " + key + " in courier.yml. Write its name and lines there first.");
            return;
        }
        Location l = player.getLocation();
        y.set(key + ".at", List.of(Math.round(l.getX() * 2) / 2.0, Math.round(l.getY() * 16) / 16.0, Math.round(l.getZ() * 2) / 2.0, (double) Math.round(l.getYaw())));
        try {
            y.save(file.toFile());
            reload();
            player.sendMessage(Text.mm("<green>" + key + " is here now. <gray>/nebuniru courier check"));
        } catch (IOException e) {
            player.sendMessage("Not saved: " + e.getMessage());
        }
    }

    private interface Act<T> {
        void on(T target);
    }

    private int player(CommandContext<CommandSourceStack> c, Act<Player> act) {
        CommandSender who = Optional.<CommandSender>ofNullable(c.getSource().getExecutor()).orElse(c.getSource().getSender());
        if (tours == null) c.getSource().getSender().sendMessage("The courier module is off.");
        else if (who instanceof Player p) act.on(p);
        else c.getSource().getSender().sendMessage("Only for players.");
        return 1;
    }

    private int run(CommandContext<CommandSourceStack> c, Act<CommandSender> act) {
        act.on(c.getSource().getSender());
        return 1;
    }

    private SuggestionProvider<CommandSourceStack> suggest(Function<Config, Stream<String>> ids) {
        return (c, b) -> {
            if (config != null) ids.apply(config).filter(s -> s.startsWith(b.getRemainingLowerCase())).forEach(b::suggest);
            return b.buildFuture();
        };
    }
}
