package ro.nibiru.events.activation;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import ro.nibiru.events.api.analytics.AnalyticsService;
import ro.nibiru.events.api.campaign.ObjectiveType;
import ro.nibiru.events.api.zone.ZoneService;
import ro.nibiru.events.campaign.SimpleCampaignService;
import ro.nibiru.events.life.LifeService;
import ro.nibiru.events.fixture.model.FixtureModels;
import ro.nibiru.events.screen.ScreenService;
import ro.nibiru.events.screen.Slides;
import ro.nibiru.events.points.PointsService;
import ro.nibiru.events.util.EventClock;
import ro.nibiru.events.util.Frames;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/**
 * Brand activations: stands with a mini-game that pays points. A stand (prop, sign, click area) appears while
 * players are near; clicking it starts a game for that player, others can watch. Paid plays are limited per player
 * (cooldown and a daily limit) and the points have a daily cap ({@link PointsService}). A finished game also counts
 * as campaign progress ({@code INTERACT}, target = activation id). Format: docs/ACTIVATIONS.md.
 */
public final class ActivationService implements Listener {

    static final String OWNER = "activation";
    private static final String LEFT = "ai plecat de la stand";
    private static final String QUIT = "ai iesit";
    /** A player this close to a stand counts as a visitor (impression, then dwell time when leaving). */
    private static final double VISIT_RADIUS = 10;
    private final Map<String, Map<UUID, Instant>> visitors = new HashMap<>();

    static final java.util.Set<String> BOOTHS = java.util.Set.of(
            "demo-bulbuc", "demo-transilvampira", "demo-emagie", "demo-ladita", "demo-opa");
    private final FixtureModels booths;
    private final ScreenService screens;
    private final Plugin plugin;
    private final Logger logger;
    private final ZoneService zones;
    private final PointsService points;
    private final SimpleCampaignService campaigns;
    private final AnalyticsService analytics;
    private final ZoneId timezone;
    private final Map<String, Activation> activations = new LinkedHashMap<>();
    private final Map<String, Stand> stands = new HashMap<>();
    private final List<Game> results = new ArrayList<>();
    private final Map<String, Game> running = new HashMap<>();
    private final Map<UUID, Route> routes = new HashMap<>();
    private final Map<String, Map<UUID, Plays>> plays = new HashMap<>();
    private Function<String, Optional<String[]>> brands = id -> Optional.empty();
    private File playsFile;
    private double viewDistance = 48;
    private double leaveDistance = 12;
    private boolean dirty;
    private BukkitTask task;
    private long ticks;
    private final BrandQuest quest;
    private final Map<String, TextDisplay> signs = new HashMap<>();

    void privateView(Player player, Entity entity) {
        entity.setVisibleByDefault(false);
        player.showEntity(plugin, entity);
    }

    String name(String id) { return brands.apply(id).map(b -> b[0]).orElse(id); }

    public int menu(org.bukkit.command.CommandSender sender, boolean stats) {
        return quest.menu(sender, stats, all(), zones, this);
    }

    private void wayfinder(Activation a, Location base) {
        String anchor = a.string("sign", "");
        if (anchor.isBlank()) return;
        Location at = zones.anchor(anchor).orElse(null);
        TextDisplay old = signs.get(a.id());
        if (at == null || at.getWorld() != base.getWorld() || !Props.loaded(at) || !Props.anyPlayerNear(at, viewDistance)) {
            if (old != null) {
                signs.remove(a.id()).remove();
                booths.remove(anchor);
            }
            return;
        }
        if (old != null && old.isValid()) return;
        booths.place(anchor, "route_" + a.brand().substring(5), at);
        int dx = base.getBlockX() - at.getBlockX(), dz = base.getBlockZ() - at.getBlockZ();
        String route = (dx == 0 ? "" : Math.abs(dx) + (dx > 0 ? " E " : " V "))
                + (dz == 0 ? "" : Math.abs(dz) + (dz > 0 ? " S" : " N"));
        signs.put(a.id(), at.getWorld().spawn(at.clone().add(0, 3.15, 0), TextDisplay.class, d -> {
            d.text(Text.mm("<gold>" + name(a.brand()) + " <white>" + route + "\n<aqua>" + a.name() + " • /ne brands"));
            d.setBillboard(Display.Billboard.VERTICAL);
            d.setTransformation(Game.scaled(.7f));
            Props.tag(d, OWNER);
        }));
    }

    private record Route(Game game, String target, String activation) {
    }

    static final class Stand {
        final List<Entity> entities = new ArrayList<>();
        /** How many entities the stand was built with: 2 with a host NPC (no click box of its own), 3 without. */
        int built;
        Location base;
        TextDisplay sign;

        /**
         * Build the stand again only when it is wanted and missing, or when one of its own entities is gone. Comparing
         * with a fixed 3 rebuilt every stand that has a host each second, and the booth model flickered for everyone.
         */
        static boolean rebuild(boolean wanted, int alive, int built) {
            return wanted && (built == 0 || alive < built);
        }
    }

    /** Paid plays of one player at one activation. */
    static final class Plays {
        Instant lastPaid;
        LocalDate day;
        int today;
    }

    public ActivationService(Plugin plugin, ZoneService zones, PointsService points, SimpleCampaignService campaigns,
                             AnalyticsService analytics, ZoneId timezone, FixtureModels booths, ScreenService screens) {
        quest = new BrandQuest(new File(plugin.getDataFolder(), "data/brands"), timezone);
        this.booths = booths;
        this.screens = screens;
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.zones = zones;
        this.points = points;
        this.campaigns = campaigns;
        this.analytics = analytics;
        this.timezone = timezone;
    }

    /** Brand lookup: name and colour ({@code #RRGGBB}). */
    public void setBrands(Function<String, Optional<String[]>> brands) {
        this.brands = brands;
    }

    // ------------------------------------------------------------------ load / save

    public void load(YamlConfiguration yaml, File playsFile) {
        flushVisits();
        stopAll();
        activations.clear();
        ConfigurationSection settings = yaml.getConfigurationSection("settings");
        if (settings != null) {
            viewDistance = settings.getDouble("view-distance", 48);
            leaveDistance = settings.getDouble("leave-distance", 12);
        }
        ConfigurationSection root = yaml.getConfigurationSection("activations");
        if (root != null) {
            for (String id : root.getKeys(false)) {
                try {
                    Activation a = Activation.parse(id, root.getConfigurationSection(id));
                    if (!Games.TYPES.contains(a.type())) {
                        throw new IllegalArgumentException("tip necunoscut '" + a.type() + "' (" + String.join(", ", Games.TYPES) + ")");
                    }
                    activations.put(id, a);
                } catch (RuntimeException e) {
                    logger.severe("Activarea '" + id + "' din activations.yml e invalida: " + e.getMessage());
                }
            }
        }
        if (this.playsFile == null || !this.playsFile.equals(playsFile)) {
            this.playsFile = playsFile;
            loadPlays();
        }
        logger.info("Activari de brand: " + activations.size());
    }

    private void loadPlays() {
        plays.clear();
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(playsFile);
        ConfigurationSection root = yaml.getConfigurationSection("plays");
        if (root == null) {
            return;
        }
        for (String activation : root.getKeys(false)) {
            ConfigurationSection a = root.getConfigurationSection(activation);
            if (a == null) {
                continue;
            }
            Map<UUID, Plays> map = new HashMap<>();
            for (String player : a.getKeys(false)) {
                try {
                    Plays p = new Plays();
                    String last = a.getString(player + ".last");
                    String day = a.getString(player + ".day");
                    p.lastPaid = last == null ? null : Instant.parse(last);
                    p.day = day == null ? null : LocalDate.parse(day);
                    p.today = a.getInt(player + ".today");
                    map.put(UUID.fromString(player), p);
                } catch (RuntimeException ignored) {
                    // skip bad entries
                }
            }
            plays.put(activation, map);
        }
    }

    public void save() {
        if (!dirty || playsFile == null) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        plays.forEach((activation, map) -> map.forEach((player, p) -> {
            String base = "plays." + activation + "." + player;
            yaml.set(base + ".last", p.lastPaid == null ? null : p.lastPaid.toString());
            yaml.set(base + ".day", p.day == null ? null : p.day.toString());
            yaml.set(base + ".today", p.today);
        }));
        try {
            yaml.save(playsFile);
            dirty = false;
        } catch (IOException e) {
            logger.log(Level.WARNING, "Nu am putut salva " + playsFile.getName(), e);
        }
    }

    // ------------------------------------------------------------------ lifecycle

    public void start() {
        Props.removeAll(OWNER);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 2L);
    }

    public void shutdown() {
        if (task != null) {
            task.cancel();
        }
        flushVisits();
        stopAll();
        save();
    }

    private void stopAll() {
        for (Game game : List.copyOf(running.values())) {
            game.over = true;
            game.cleanup();
        }
        running.clear();
        results.forEach(Game::cleanup);
        results.clear();
        for (Stand stand : stands.values()) {
            stand.entities.forEach(e -> {
                forget(e);
                e.remove();
            });
        }
        stands.clear();
        signs.values().forEach(Entity::remove);
        signs.clear();
        booths.closeAll();
    }

    private void tick() {
        ticks += 2;
        if (ticks % 20 == 0) {
            for (Activation a : activations.values()) {
                presence(a);
            }
        }
        for (Game game : List.copyOf(running.values())) {
            if (game.over) {
                continue;
            }
            if (!game.player.isOnline() || game.player.getWorld() != game.base.getWorld()
                    || game.player.getLocation().distance(game.base) > leaveDistance) {
                game.end(0, LEFT);
                continue;
            }
            game.ticks += 2;
            game.tick();
        }
    }

    private void presence(Activation a) {
        Optional<Location> anchor = zones.anchor(a.anchor());
        Stand stand = stands.get(a.id());
        if (anchor.isEmpty()) {
            return;
        }
        Location base = Frames.offset(anchor.get(), a.offset());
        visits(a, base);
        if (BOOTHS.contains(a.brand())) wayfinder(a, base);
        boolean wanted = Props.anyPlayerNear(base, viewDistance) && Props.loaded(base);
        if (stand != null) {
            stand.entities.removeIf(e -> !e.isValid());
        }
        if (Stand.rebuild(wanted, stand == null ? 0 : stand.entities.size(), stand == null ? 0 : stand.built)) {
            if (stand != null) {
                despawn(a.id());
            }
            stands.put(a.id(), spawnStand(a, base));
        } else if (!wanted && stand != null && !running.containsKey(a.id())) {
            despawn(a.id());
        }
    }

    /**
     * Impressions and dwell time: a player who comes within {@link #VISIT_RADIUS} of a stand counts as an impression
     * ({@code activare.impresie}); when they leave, {@code activare.vizita} records the seconds they stayed.
     */
    private void visits(Activation a, Location base) {
        Map<UUID, Instant> here = visitors.computeIfAbsent(a.id(), k -> new HashMap<>());
        Instant now = EventClock.now();
        java.util.Set<UUID> near = new java.util.HashSet<>();
        for (Player p : Props.playersNear(base, VISIT_RADIUS)) {
            if (p.getGameMode() == org.bukkit.GameMode.SPECTATOR) continue;
            near.add(p.getUniqueId());
            if (here.putIfAbsent(p.getUniqueId(), now) == null) {
                analytics.track("activare.impresie", p.getUniqueId(), Map.of("activare", a.id(), "brand", a.brand()));
            }
        }
        here.entrySet().removeIf(e -> {
            if (near.contains(e.getKey())) return false;
            visit(a, e.getKey(), e.getValue(), now);
            return true;
        });
    }

    private void visit(Activation a, UUID player, Instant since, Instant now) {
        analytics.track("activare.vizita", player, Map.of("activare", a.id(), "brand", a.brand(),
                "secunde", Math.max(0, Duration.between(since, now).toSeconds())));
    }

    private void flushVisits() {
        Instant now = EventClock.now();
        visitors.forEach((id, map) -> {
            Activation a = activations.get(id);
            if (a != null) map.forEach((player, since) -> visit(a, player, since, now));
        });
        visitors.clear();
    }

    /** The brand corner promoters in life.yml ({@code corner-<brand>}): the one standing there runs the stand's game. */
    static final java.util.List<String> HOSTS = List.of("promoter", "banker", "courier", "cashier", "photographer");
    private static final Map<String, String> HOST_LINES = Map.of(
            "demo-bulbuc", "Banda porneste! Prinde sticlele pline!",
            "demo-transilvampira", "Seiful e deschis. Grabeste-te, vin coltii!",
            "demo-emagie", "Coletele pleaca! Pe culori, te rog!",
            "demo-ladita", "Lista e gata. Umple cosul!",
            "demo-opa", "Zambeste! Studioul e al tau!");

    /** The area of the corner promoter of a stand, if one stands there. */
    private Optional<String> hostArea(Activation a) {
        if (!(plugin instanceof ro.nibiru.events.NibiruEventsPlugin events) || !a.brand().startsWith("demo-")) return Optional.empty();
        String area = "corner-" + a.brand().substring(5);
        return events.life().get(area).filter(spec -> spec.npcs().keySet().stream().anyMatch(HOSTS::contains)).map(spec -> area);
    }

    /** A click on the promoter: the same as the old click on the stand. True when the game (or the menu) started. */
    private boolean host(Player player, String activationId) {
        Activation a = activations.get(activationId);
        if (a == null) return false;
        Game game = running.get(a.id());
        if (game != null) {
            if (!game.player.equals(player))
                player.sendActionBar(Text.mm("<gray>Ocupat: joaca <white>" + game.player.getName() + "</white>. Urmezi tu!</gray>"));
            return false;
        }
        if (runCommand(player, a)) return true;
        Optional<String> refused = start(player, a);
        refused.ifPresent(reason -> player.sendActionBar(Text.mm("<gold>" + Text.escape(reason) + "</gold>")));
        return refused.isEmpty();
    }

    private Stand spawnStand(Activation a, Location base) {
        Stand stand = new Stand();
        stand.base = base;
        Optional<String> host = hostArea(a);
        host.ifPresent(area -> {
            var events = (ro.nibiru.events.NibiruEventsPlugin) plugin;
            for (String id : HOSTS) events.life().duty(area, id, ro.nibiru.events.life.Duty.of(p -> host(p, a.id()))
                    .says(HOST_LINES.getOrDefault(a.brand(), "")));
        });
        if (BOOTHS.contains(a.brand())) {
            booths.place(a.id(), "stand_" + a.brand().substring(5), base);
        }
        String brandName = brands.apply(a.brand()).map(b -> b[0]).orElse("");
        String color = brands.apply(a.brand()).map(b -> b[1]).orElse("#ff5fb0");
        StringBuilder text = new StringBuilder();
        if (!brandName.isEmpty()) {
            text.append("<color:").append(color).append("><b>").append(Text.escape(brandName)).append("</b></color>\n");
        }
        text.append("<white>").append(hasCommand(a) ? a.string("command-title", a.name()) : a.name()).append("</white>\n<gray>")
                .append(hasCommand(a) ? a.string("command-hint", host.isPresent() ? "Click pe gazda standului" : "Click pe stand")
                        : host.isPresent() ? "Click pe gazda standului ca sa joci" : "Click pe stand ca sa joci").append("</gray>");
        if (a.points() > 0 && !hasCommand(a)) {
            text.append("\n<gold>pana la ").append(a.points()).append(" ").append(points.unit()).append("</gold>");
        }
        stand.sign = base.getWorld().spawn(Frames.offset(base, 0, 0.19, 0.56), TextDisplay.class, d -> {
            d.text(Text.mm(text.toString()));
            d.setBillboard(Display.Billboard.VERTICAL);
            d.setBackgroundColor(Color.fromARGB(180, 18, 10, 31));
            d.setShadowed(true);
            d.setLineWidth(200);
            d.setTransformation(Game.scaled(0.65f));
            Props.tag(d, OWNER);
        });
        stand.entities.add(stand.sign);
        ItemStack propItem = LifeService.item(a.prop()).orElse(new ItemStack(Material.JUKEBOX));
        ItemDisplay prop = base.getWorld().spawn(base.clone().add(0, 1.41, 0), ItemDisplay.class, d -> {
            d.setItemStack(propItem);
            d.setTransformation(Game.scaled(0.75f));
            d.setBrightness(new Display.Brightness(15, 15));
            Props.tag(d, OWNER);
        });
        stand.entities.add(prop);
        // Without a promoter by the stand, the stand itself still answers a click.
        if (host.isEmpty()) {
            Interaction hit = base.getWorld().spawn(base, Interaction.class, i -> {
                i.setInteractionWidth(1.4f);
                i.setInteractionHeight(2.2f);
                i.setResponsive(true);
                Props.tag(i, OWNER);
            });
            stand.entities.add(hit);
            routes.put(hit.getUniqueId(), new Route(null, "station", a.id()));
        }
        stand.built = stand.entities.size();
        return stand;
    }

    private void despawn(String activationId) {
        booths.remove(activationId);
        Stand stand = stands.remove(activationId);
        if (stand != null) {
            stand.entities.forEach(e -> {
                forget(e);
                e.remove();
            });
        }
    }

    // ------------------------------------------------------------------ playing

    void route(Interaction hit, Game game, String target) {
        routes.put(hit.getUniqueId(), new Route(game, target, game.activation.id()));
    }

    void forget(Entity entity) {
        routes.remove(entity.getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onRightClick(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (handle(event.getPlayer(), event.getRightClicked(), false)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLeftClick(PrePlayerAttackEntityEvent event) {
        if (handle(event.getPlayer(), event.getAttacked(), true)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        for (Game game : List.copyOf(running.values())) {
            if (game.player.equals(event.getPlayer())) {
                game.end(0, QUIT);
            }
        }
    }

    private boolean handle(Player player, Entity clicked, boolean left) {
        Route route = routes.get(clicked.getUniqueId());
        if (route == null) {
            return false;
        }
        Game game = running.get(route.activation());
        if (game != null) {
            if (!game.player.equals(player)) {
                player.sendActionBar(Text.mm("<gray>Ocupat: joaca <white>" + game.player.getName() + "</white>. Urmezi tu!</gray>"));
                return true;
            }
            game.click(route.target(), left);
            return true;
        }
        if (route.target().equals("station")) {
            Activation a = activations.get(route.activation());
            if (a != null && !runCommand(player, a)) {
                start(player, a);
            }
        }
        return true;
    }

    /** A stand can open another plugin's menu instead of its game ({@code command}), while that plugin is there. */
    private static boolean runCommand(Player player, Activation a) {
        return hasCommand(a) && player.performCommand(a.string("command", ""));
    }

    private static boolean hasCommand(Activation a) {
        String needs = a.string("command-plugin", "");
        return !a.string("command", "").isBlank() && (needs.isBlank() || Bukkit.getPluginManager().isPluginEnabled(needs));
    }

    /** {@code /ne play}: the game of a stand the player is standing at. Returns a reason when it can't. */
    public Optional<String> play(Player player, String id) {
        Activation a = activations.get(id);
        Location base = a == null ? null : zones.anchor(a.anchor()).map(l -> Frames.offset(l, a.offset())).orElse(null);
        if (base == null) return Optional.of("nu exista jocul asta");
        if (base.getWorld() != player.getWorld() || base.distance(player.getLocation()) > leaveDistance) {
            return Optional.of("vino langa stand");
        }
        return start(player, a);
    }

    /** Starts a game for a player (also {@code /ne activation test}). Returns a reason when it can't. */
    public Optional<String> start(Player player, Activation a) {
        if (running.containsKey(a.id())) {
            return Optional.of("ocupat");
        }
        for (Game other : running.values()) {
            if (other.player.equals(player)) {
                return Optional.of("joci deja la " + other.activation.name());
            }
        }
        Stand stand = stands.get(a.id());
        Location base = stand != null ? stand.base
                : zones.anchor(a.anchor()).map(l -> Frames.offset(l, a.offset())).orElse(null);
        if (base == null) {
            return Optional.of("ancora '" + a.anchor() + "' nu exista");
        }
        Game game = Games.create(a.type(), this, a, player, base);
        if (game == null) {
            return Optional.of("tip necunoscut");
        }
        results.removeIf(previous -> {
            if (!previous.activation.id().equals(a.id())) return false;
            previous.cleanup();
            return true;
        });
        running.put(a.id(), game);
        // Keep the large start target out of the way of the dials and products.
        if (stand != null && !a.type().equals("clicker") && !a.type().equals("reaction")) {
            for (Entity entity : stand.entities) {
                if (game instanceof Signature || entity instanceof Interaction || entity instanceof ItemDisplay)
                    player.hideEntity(plugin, entity);
            }
        }
        if (!a.howTo().isEmpty()) {
            a.howTo().forEach(line -> player.sendMessage(Text.prefixed(line)));
        }
        String paid = paidStatus(player.getUniqueId(), a).orElse(null);
        if (paid != null) {
            player.sendMessage(Text.prefixed("<gray>" + paid + " Poti juca, dar fara puncte.</gray>"));
        }
        if (game instanceof Signature && BOOTHS.contains(a.brand())) {
            screens.takeOver("brand-" + a.brand().substring(5), new Slides.Slide("color",
                    Map.of("color", brands.apply(a.brand()).map(b -> b[1]).orElse("#ff5fb0")), Duration.ofSeconds(1)));
            game.sound("minecraft:ui.toast.in", 1.15f);
            spark(game);
        }
        game.begin();
        analytics.track("activare.start", player.getUniqueId(), Map.of("activare", a.id(), "brand", a.brand()));
        return Optional.empty();
    }

    /** Why the next play would not be paid (cooldown or daily limit); empty when it would be. */
    Optional<String> paidStatus(UUID player, Activation a) {
        Plays p = plays.getOrDefault(a.id(), Map.of()).get(player);
        if (p == null) {
            return Optional.empty();
        }
        LocalDate today = EventClock.now().atZone(timezone).toLocalDate();
        if (a.dailyLimit() > 0 && today.equals(p.day) && p.today >= a.dailyLimit()) {
            return Optional.of("Ai luat deja punctele de azi aici (" + a.dailyLimit() + " jocuri).");
        }
        if (p.lastPaid != null) {
            Duration left = Duration.between(EventClock.now(), p.lastPaid.plus(a.cooldown()));
            if (!left.isNegative() && !left.isZero()) {
                return Optional.of("Mai ai de asteptat " + Math.max(1, left.toMinutes()) + " min pentru puncte aici.");
            }
        }
        return Optional.empty();
    }

    void finish(Game game, double score, String summary) {
        running.remove(game.activation.id());
        Activation a = game.activation;
        Player player = game.player;
        int earned = 0;
        if (player.isOnline()) {
            Stand stand = stands.get(a.id());
            if (stand != null) stand.entities.forEach(entity -> player.showEntity(plugin, entity));
            boolean paid = paidStatus(player.getUniqueId(), a).isEmpty();
            int worth = a.pointsFor(score);
            player.showTitle(net.kyori.adventure.title.Title.title(
                    Text.mm(score >= 1 ? "<gold><b>Bravo!</b></gold>" : score > 0 ? "<yellow>Aproape!</yellow>" : "<red>Data viitoare</red>"),
                    Text.mm("<gray>" + Text.escape(summary) + "</gray>")));
            if (paid && worth > 0) {
                earned = points.award(player, worth, "activare:" + a.id(), a.name());
                if (earned > 0) {
                    Plays p = plays.computeIfAbsent(a.id(), k -> new HashMap<>()).computeIfAbsent(player.getUniqueId(), k -> new Plays());
                    LocalDate today = EventClock.now().atZone(timezone).toLocalDate();
                    if (!today.equals(p.day)) {
                        p.day = today;
                        p.today = 0;
                    }
                    p.today++;
                    p.lastPaid = EventClock.now();
                    dirty = true;
                    save();
                }
            }
            if (score > 0) {
                campaigns.progress(player, ObjectiveType.INTERACT, a.id());
                if (!(game instanceof Signature) && (score >= 1 || a.type().equals("safe")) && BOOTHS.contains(a.brand())) {
                    String key = a.brand().substring(5);
                    screens.takeOver("brand-" + key, new Slides.Slide("image",
                            Map.of("file", "brands/" + key + "-3.png"), Duration.ofSeconds(3)));
                }
            }
        }
        if (game instanceof Signature round && round.completed && player.isOnline() && BOOTHS.contains(a.brand())) {
            spark(game);
            game.sound("minecraft:ui.toast.challenge_complete", 1.3f);
            screens.takeOver("brand-" + a.brand().substring(5), new Slides.Slide("image",
                    Map.of("file", "brands/" + a.brand().substring(5) + (score > 0 ? "-3.png" : "-0.png")), Duration.ofSeconds(3)));
            try {
                if (quest.report(game, score, earned, points)) {
                    analytics.track("brand.quest", player.getUniqueId(), Map.of("brand", a.brand(), "activare", a.id(),
                            "nume", player.getName()));
                }
            } catch (Exception ex) {
                logger.log(Level.SEVERE, "Brand report", ex);
            }
        }
        boolean left = summary.equals(LEFT) || summary.equals(QUIT);
        boolean complete = !left && (!(game instanceof Signature round) || round.completed);
        long seconds = Math.max(0, Duration.between(game.started, EventClock.now()).toSeconds());
        analytics.track("activare.final", player.getUniqueId(), Map.of("activare", a.id(), "brand", a.brand(),
                "scor", Math.round(score * 100) / 100.0, "puncte", earned, "secunde", seconds, "complet", complete,
                "nume", player.getName()));
        // Leave the result on screen for a moment, then clear the game's props.
        results.add(game);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (results.remove(game)) game.cleanup();
        }, 40L);
    }

    private void spark(Game g) {
        var dust = new org.bukkit.Particle.DustOptions(brandColor(g.activation.brand()), 1.6f);
        for (Player p : Props.playersNear(g.base, 18)) {
            for (int side : new int[]{-1, 1})
                p.spawnParticle(org.bukkit.Particle.DUST, g.at(side*1.65, 2, .6), 70, .28, 1, .32, 0, dust);
        }
    }

    Color brandColor(String brandId) {
        String hex = brands.apply(brandId).map(b -> b[1]).orElse("#ff5fb0").replace("#", "");
        try {
            return Color.fromRGB(Integer.parseInt(hex, 16));
        } catch (NumberFormatException e) {
            return Color.FUCHSIA;
        }
    }

    // ------------------------------------------------------------------ info / admin

    public Collection<Activation> all() {
        return Collections.unmodifiableCollection(activations.values());
    }

    public Optional<Activation> get(String id) {
        return Optional.ofNullable(activations.get(id));
    }

    /** The activation of a brand: {@code bulbuc}, {@code demo-bulbuc} or the activation id. */
    public Optional<Activation> forBrand(String key) {
        String k = key.toLowerCase(java.util.Locale.ROOT);
        return activations.values().stream().filter(a -> a.id().equals(k) || a.brand().equals(k)
                || a.brand().equals("demo-" + k)).findFirst();
    }

    /** Where the stand stands (anchor + offset), if its anchor exists. */
    public Optional<Location> base(Activation a) {
        return zones.anchor(a.anchor()).map(l -> Frames.offset(l, a.offset()));
    }

    /** Checks a stand on the live world: footprint, game area, crowd space and the walk from its route sign. */
    public Optional<StandCheck.Report> check(Activation a) {
        String sign = a.string("sign", "");
        return base(a).map(base -> StandCheck.check(base, sign.isBlank() ? null : zones.anchor(sign).orElse(null)));
    }

    /** Takes the stand and its route sign down; the next presence check builds them at the anchor's current place. */
    public void rebuild(Activation a) {
        Game game = running.get(a.id());
        if (game != null) game.end(0, LEFT);
        despawn(a.id());
        TextDisplay sign = signs.remove(a.id());
        if (sign != null) {
            sign.remove();
            booths.remove(a.string("sign", ""));
        }
        screens.respawnAt(a.anchor());
    }

    public boolean isStandUp(String id) {
        return stands.containsKey(id);
    }

    public Optional<String> playerOf(String id) {
        Game game = running.get(id);
        return game == null ? Optional.empty() : Optional.of(game.player.getName());
    }

    /** Clears a player's cooldowns and daily counts (all activations). */
    public int resetPlays(UUID player) {
        int cleared = 0;
        for (Map<UUID, Plays> map : plays.values()) {
            if (map.remove(player) != null) {
                cleared++;
            }
        }
        dirty |= cleared > 0;
        return cleared;
    }
}
