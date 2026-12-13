package ro.nibiru.plaza;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.event.player.PlayerArmSwingEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import ro.nibiru.core.api.NibiruCoreApi;
import ro.nibiru.core.api.menu.MenuButton;
import ro.nibiru.core.api.menu.MenuCard;
import ro.nibiru.core.api.menu.MenuPage;
import ro.nibiru.core.api.module.NibiruModule;
import ro.nibiru.core.api.points.PointsBank;
import ro.nibiru.events.api.NibiruEvents;
import ro.nibiru.events.api.screen.ScreenBoard;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The plaza games as the core module {@code plaza}: wakes the courts people come close to, the menu and the commands. */
final class PlazaModule implements NibiruModule, Listener {

    private static final String ADMIN = "nibiru.plaza.admin";

    private final JavaPlugin plugin;
    private final NamespacedKey key;
    private NibiruCoreApi api;
    private Path file;
    private Config config;
    private World world;
    private Hosts hosts;
    private Drops drops;
    private final Map<String, Booth> booths = new LinkedHashMap<>();
    private BukkitTask pulse, ticker;
    private long ticks;

    PlazaModule(JavaPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "plaza");
    }

    @Override
    public String id() {
        return "plaza";
    }

    @Override
    public void enable(NibiruCoreApi api) {
        this.api = api;
        this.file = api.moduleDataFolder(id()).resolve("plaza.yml");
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
        YamlConfiguration brands;
        Map<String, double[]> points = new HashMap<>();
        try {
            if (Files.notExists(file)) {
                try (InputStream in = plugin.getResource("plaza.yml")) {
                    Files.createDirectories(file.getParent());
                    Files.copy(in, file);
                }
            }
            try (var in = new InputStreamReader(plugin.getResource("brands.yml"), StandardCharsets.UTF_8);
                 var layout = new InputStreamReader(plugin.getResource("brands.json"), StandardCharsets.UTF_8)) {
                brands = YamlConfiguration.loadConfiguration(in);
                JsonObject json = new Gson().fromJson(layout, JsonObject.class).getAsJsonObject("points");
                json.entrySet().forEach(e -> points.put(e.getKey(), new Gson().fromJson(e.getValue(), double[].class)));
            }
        } catch (IOException e) {
            throw new IllegalStateException(file + ": " + e, e);
        }
        config = Config.read(YamlConfiguration.loadConfiguration(file.toFile()), brands, points);
        config.problems().forEach(p -> plugin.getLogger().warning("plaza.yml: " + p));
        world = Bukkit.getWorld(config.world());
        if (world == null) throw new IllegalStateException("No world '" + config.world() + "'");
        hosts = new Hosts(plugin, key);
        hosts.sweep();
        drops = models();
        Best best = new Best(file.resolveSibling("best.yml"), config.bestSize(), Booth.today(api.clock().now()));
        Booth.Screen screen = screens();
        for (Config.Booth b : config.booths().values()) {
            LiveCourt court = new LiveCourt(plugin, key, world, b.court(), b.sound(), b.foil());
            Board board = new Board(b.ink(), b.signature(), b.foil(), logo(b.id()), (area, text, argb, scale) -> pen().write(area, text, argb, scale));
            Booth booth = new Booth(b, config, world, court, api, best, board, screen, drops, line -> hosts.say(b.id(), line));
            booths.put(b.id(), booth);
            hosts.add(b.id(), b.host(), b.skin(), booth.color("<b>" + b.title()) + "\n<white>Click pe mine ca sa joci", b.signature(), world, b.desk());
        }
        pulse = Bukkit.getScheduler().runTaskTimer(plugin, this::pulse, 20, 20);
        plugin.getLogger().info(booths.size() + " plaza games");
    }

    private void shut() {
        if (pulse != null) pulse.cancel();
        if (ticker != null) ticker.cancel();
        pulse = ticker = null;
        booths.values().forEach(Booth::sleep);
        booths.clear();
        if (hosts != null) hosts.close();
        if (drops != null) drops.close();
        hosts = null;
    }

    private Drops models() {
        if (!Bukkit.getPluginManager().isPluginEnabled("BetterModel")) return Drops.NONE;
        try {
            return new ModelDrops(plugin);
        } catch (LinkageError e) {
            plugin.getLogger().warning("BetterModel doesn't fit, playing without the brand props: " + e);
            return Drops.NONE;
        }
    }

    private BufferedImage logo(String id) {
        try (InputStream in = plugin.getResource("logos/" + id + "-32.png")) {
            return in == null ? null : ImageIO.read(in);
        } catch (IOException e) {
            return null;
        }
    }

    // ---- the LED walls, through NibiruEvents ------------------------------------------------------------------------

    private ScreenBoard board() {
        if (!Bukkit.getPluginManager().isPluginEnabled("NibiruEvents")) return ScreenBoard.NONE;
        try {
            return NibiruEvents.api().screens();
        } catch (LinkageError | RuntimeException e) {
            return ScreenBoard.NONE; // NibiruEvents older than 0.8.2
        }
    }

    private Board.Pen pen() {
        ScreenBoard b = board();
        return b::write;
    }

    private Booth.Screen screens() {
        return new Booth.Screen() {
            @Override
            public void show(String screen, BufferedImage picture) {
                board().show(screen, picture, Duration.ofSeconds(4));
            }

            @Override
            public void release(String screen) {
                board().release(screen);
            }
        };
    }

    // ---- who is near ------------------------------------------------------------------------------------------------

    /** Once a second: is anybody close to a pavilion? Only then the courts run, every tick. */
    private void pulse() {
        boolean any = false;
        for (Booth b : booths.values()) {
            boolean near = world.getPlayers().stream().anyMatch(p -> b.distance(p.getLocation()) <= config.near());
            if (!near) b.sleep();
            any |= near;
        }
        if (any && ticker == null) ticker = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
        if (!any && ticker != null) {
            ticker.cancel();
            ticker = null;
            hosts.hideAll();
        }
    }

    private void tick() {
        Instant now = api.clock().now();
        List<Player> people = world.getPlayers();
        for (Booth b : booths.values()) {
            List<Player> near = new ArrayList<>();
            for (Player p : people) if (b.distance(p.getLocation()) <= config.near()) near.add(p);
            if (!near.isEmpty()) b.tick(now, near);
        }
        if (++ticks % 2 == 0) hosts.tick();
    }

    // ---- input ------------------------------------------------------------------------------------------------------

    @EventHandler
    public void onSwing(PlayerArmSwingEvent event) {
        if (event.getHand() == EquipmentSlot.HAND) click(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onUse(PlayerInteractEvent event) {
        if (event.getHand() == EquipmentSlot.HAND && (event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK))
            click(event.getPlayer());
    }

    private void click(Player player) {
        Instant now = api.clock().now();
        for (Booth b : booths.values()) b.round.click(player.getUniqueId(), now);
    }

    @EventHandler
    public void onHost(PlayerInteractEntityEvent event) {
        if (hosts == null) return;
        hosts.clicked(event.getRightClicked()).ifPresent(id -> {
            event.setCancelled(true);
            if (event.getHand() == EquipmentSlot.HAND) host(event.getPlayer(), id);
        });
    }

    @EventHandler
    public void onHit(PrePlayerAttackEntityEvent event) {
        if (hosts == null) return;
        hosts.clicked(event.getAttacked()).ifPresent(id -> {
            event.setCancelled(true);
            host(event.getPlayer(), id);
        });
    }

    private void host(Player player, String id) {
        Booth b = booths.get(id);
        if (b == null) return;
        List<String> lines = b.spec.lines();
        if (!lines.isEmpty()) hosts.say(id, lines.get((int) (Math.random() * lines.size())));
        hosts.cheer(id, true);
        if (!b.round.join(player.getUniqueId(), api.clock().now())) {
            player.sendMessage(Text.mm("<gray>E o runda in joc. Mai ai <white>" + Text.clock(b.round.left(api.clock().now())) + "</white>, apoi e randul tau."));
            return;
        }
        player.sendMessage(Text.mm(b.color("<b>" + b.spec.title()) + " <gray>" + b.spec.how() + ". Intra pe teren, incepem in cateva secunde!"));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        booths.values().forEach(b -> b.round.quit(event.getPlayer().getUniqueId()));
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent event) {
        booths.values().forEach(b -> b.round.quit(event.getPlayer().getUniqueId()));
    }

    // ---- menu -------------------------------------------------------------------------------------------------------

    private void menu(Player player) {
        List<MenuCard> cards = new ArrayList<>();
        String unit = PointsBank.find().map(PointsBank::unit).orElse("puncte");
        Instant now = api.clock().now();
        for (Booth b : booths.values()) {
            Config.Booth s = b.spec;
            int left = b.leftToday(player.getUniqueId(), now);
            cards.add(new MenuCard(s.art(), Text.mm(s.title()), Text.mm(s.brand() + ". " + s.how() + "."),
                    Text.mm(left > 0 ? "<gold>max " + s.pay().most() + " " + unit : "<gray>azi de placere"), true, p -> game(p, b)));
        }
        Pages.open(player, new MenuPage("plaza", Text.mm("<#ff8a3d><b>Piata de branduri"),
                Text.mm("<gray>Zece pavilioane, zece jocuri de un minut. Vorbesti cu gazda si intri pe teren. Merge si singur, merge si in opt."),
                cards, List.of(new MenuButton(Text.mm("Du-ma in piata"), p -> {
                    Pages.close(p);
                    p.performCommand("warp brandplaza");
                })), null));
    }

    private void game(Player player, Booth b) {
        StringBuilder text = new StringBuilder("<white>" + b.spec.how() + ".\n\n" + b.color("<b>Cei mai buni azi"));
        List<Best.Entry> top = config == null ? List.of() : new Best(file.resolveSibling("best.yml"), config.bestSize(), Booth.today(api.clock().now()))
                .of(b.spec.id(), Booth.today(api.clock().now()));
        if (top.isEmpty()) text.append("\n<gray>Inca nimeni. Poti fi tu!");
        for (int i = 0; i < top.size(); i++) text.append("\n<white>").append(i + 1).append(". ").append(Text.esc(top.get(i).name())).append(" <gray>").append(top.get(i).score());
        Pages.open(player, new MenuPage("plaza-" + b.spec.id(), Text.mm(b.color("<b>" + b.spec.title())), Text.mm(text.toString()), List.of(),
                List.of(new MenuButton(Text.mm("Du-ma in piata"), p -> {
                    Pages.close(p);
                    p.performCommand("warp brandplaza");
                })), this::menu));
    }

    // ---- commands ---------------------------------------------------------------------------------------------------

    private LiteralArgumentBuilder<CommandSourceStack> tree() {
        SuggestionProvider<CommandSourceStack> games = (c, b) -> {
            booths.keySet().stream().filter(s -> s.startsWith(b.getRemainingLowerCase())).forEach(b::suggest);
            return b.buildFuture();
        };
        return Commands.literal("plaza")
                .executes(c -> player(c, this::menu))
                .then(admin("tp").then(Commands.argument("game", StringArgumentType.word()).suggests(games)
                        .executes(c -> player(c, p -> booth(c).ifPresent(b -> {
                            Location l = b.court.at(0, 0.1, -3.5);
                            l.setYaw((float) b.spec.court().yaw());
                            p.teleport(l);
                        })))))
                .then(admin("stop").then(Commands.argument("game", StringArgumentType.word()).suggests(games)
                        .executes(c -> run(c, to -> booth(c).ifPresent(b -> b.round.stop())))))
                .then(admin("status").executes(c -> run(c, to -> booths.values().forEach(b -> to.sendMessage(b.spec.id() + ": "
                        + b.round.phase() + " " + b.round.names() + ", " + b.court.size() + " things")))))
                .then(admin("reload").executes(c -> run(c, to -> {
                    reload();
                    to.sendMessage(booths.size() + " plaza games, problems: " + config.problems());
                })));
    }

    private Optional<Booth> booth(CommandContext<CommandSourceStack> c) {
        return Optional.ofNullable(booths.get(c.getArgument("game", String.class)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> admin(String name) {
        return Commands.literal(name).requires(s -> s.getSender().hasPermission(ADMIN));
    }

    private interface Act<T> {
        void on(T target);
    }

    private int player(CommandContext<CommandSourceStack> c, Act<Player> act) {
        CommandSender who = Optional.<CommandSender>ofNullable(c.getSource().getExecutor()).orElse(c.getSource().getSender());
        if (who instanceof Player p) act.on(p);
        else c.getSource().getSender().sendMessage("Only for players.");
        return 1;
    }

    private int run(CommandContext<CommandSourceStack> c, Act<CommandSender> act) {
        act.on(c.getSource().getSender());
        return 1;
    }
}
