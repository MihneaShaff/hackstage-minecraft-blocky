package ro.nibiru.ui;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.connection.PlayerGameConnection;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.event.player.PlayerCustomClickEvent;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import ro.nibiru.core.api.NibiruCoreApi;
import ro.nibiru.core.api.clock.WallTask;
import ro.nibiru.core.api.menu.MenuPage;
import ro.nibiru.core.api.menu.Menus;
import ro.nibiru.core.api.module.NibiruModule;
import ro.nibiru.core.api.pack.PackContribution;
import ro.nibiru.core.api.pack.ResourcePackMode;
import ro.nibiru.ui.Action.Verb;
import ro.nibiru.ui.Festival.Place;
import ro.nibiru.ui.Schedule.Slot;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.IntStream;
import java.util.zip.ZipFile;

/** Connects the screens to the game: clicks, commands, travel, the event bar, stamps and reminders. */
final class UiModule implements NibiruModule, Listener {

    static final String BACKSTAGE = "nibiru.ui.backstage";
    private static final String USE = "nibiru.ui.use", TRAVEL = "nibiru.ui.travel";
    private static final Duration SECOND = Duration.ofSeconds(1), FIVE_MINUTES = Duration.ofMinutes(5);
    private static final long CLICK_GAP_MILLIS = 120, TOUR_LOOK_AROUND_TICKS = 80;

    private final JavaPlugin plugin;
    private final Glyphs glyphs = new Glyphs();
    private final Text hudText = new Text(glyphs);
    private final Cards cards = new Cards();
    private final ModuleMenus menus = new ModuleMenus(this);
    private final Map<UUID, Long> lastClick = new HashMap<>();
    private final Map<UUID, BossBar> bars = new HashMap<>();
    private final Map<UUID, Instant> welcomeBy = new HashMap<>();
    /** Counts travels per player, so a tour window that is still waiting is dropped once they go elsewhere. */
    private final Map<UUID, Integer> journey = new HashMap<>();

    /** Places without ground under them. Looked up now and then, because buildings are pasted while the server runs. */
    private final Set<String> unbuilt = new HashSet<>();

    private NibiruCoreApi api;
    private Path folder;
    private Guests guests;
    private Content content;
    private Schedule schedule;
    private Screens screens;
    private Pages pages;
    private Canvas canvas;
    private WallTask pulse;
    private PackHost packHost;
    private Instant lastPulse;

    UiModule(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return Action.NAMESPACE;
    }

    @Override
    public void enable(NibiruCoreApi api) {
        this.api = api;
        folder = api.moduleDataFolder(id());
        guests = new Guests(api, id());
        try {
            api.resourcePack().contribute(id(), Content.extractPack(folder));
            load();
        } catch (IOException | Festival.Invalid e) {
            throw new IllegalStateException("NibiruUI files: " + e.getMessage(), e);
        }
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            Commands c = event.registrar();
            c.register(menuCommand("menu", "hub"), "NEBUNIRU menu", List.of("meniu"));
            c.register(warpCommand(), "Go to a place in NEBUNIRU", List.of("destinatii"));
            c.register(menuCommand("program", "programme"), "NEBUNIRU programme", List.of("programme"));
            c.register(menuCommand("harta", "map"), "NEBUNIRU map", List.of("map"));
            c.register(menuCommand("pasaport", "passport"), "NEBUNIRU passport", List.of("passport"));
        });
        api.commands().register(id(), adminCommand());
        Bukkit.getServicesManager().register(Menus.class, menus, plugin, ServicePriority.Normal);
        canvas = new Canvas(plugin, new Canvas.Listen() {
            @Override
            public void pressed(Player player, Action action) {
                if (guests.settings(player).effects()) click(player);
                UiModule.this.click(player, action, null);
            }

            @Override
            public void closed(Player player) {
                menus.forget(player);
                if (player.isOnline() && plugin.isEnabled()) updateBar(player);
            }

            private void click(Player player) {
                player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.MASTER, 0.3f, 1.2f), Sound.Emitter.self());
            }
        });
        for (Player p : Bukkit.getOnlinePlayers()) arrive(p);
        lastPulse = api.clock().now();
        pulse = api.clock().every(plugin, lastPulse, SECOND, this::pulse);
    }

    @Override
    public void disable() {
        HandlerList.unregisterAll(this);
        Bukkit.getServicesManager().unregister(Menus.class, menus);
        if (pulse != null) pulse.cancel();
        if (packHost != null) packHost.close();
        if (canvas != null) canvas.shutdown();
        bars.forEach((id, bar) -> {
            Player p = Bukkit.getPlayer(id);
            if (p != null) p.hideBossBar(bar);
        });
        bars.clear();
    }

    @Override
    public void reload() {
        try {
            load();
        } catch (IOException | Festival.Invalid e) {
            plugin.getLogger().warning("Reload rejected, the previous menus stay active: " + e.getMessage());
        }
    }

    private void load() throws IOException, Festival.Invalid {
        Content loaded = Content.load(folder, glyphs, plugin.getLogger()::info);
        Schedule fresh = new Schedule(loaded.festival().shows().values(), api.clock().zone());
        Content.loadChanges(folder, fresh);
        fresh.forgetOld(api.clock().now());
        content = loaded;
        schedule = fresh;
        screens = new Screens(loaded.festival(), fresh, loaded.lang(), glyphs, api.clock().zone(), p -> !unbuilt.contains(p.id()));
        pages = new Pages(loaded.festival(), loaded.lang(), glyphs, screens, cards);
        lookForGround();
        scanCards();
        guests.artAllowed(!loaded.config().getString("art", "auto").equals("never"));
        if (packHost != null) packHost.close();
        packHost = null;
        if (loaded.config().getBoolean("pack-host.enabled")) {
            int port = loaded.config().getInt("pack-host.port");
            packHost = new PackHost(port, api.plugin().getDataPath().resolve("resourcepack/build/nibiru-pack.zip"));
            plugin.getLogger().info("Serving the resource pack on port " + port);
        }
    }

    private void lookForGround() {
        for (Place p : content.festival().places().values()) {
            Location at = locate(p).orElseThrow();
            at.getWorld().getChunkAtAsync(at, false).thenAccept(chunk -> {
                if (chunk != null && ground(at)) unbuilt.remove(p.id());
                else unbuilt.add(p.id());
            });
        }
    }

    private static boolean ground(Location feet) {
        return !feet.clone().subtract(0, 0.5, 0).getBlock().isPassable() || !feet.clone().subtract(0, 1.5, 0).getBlock().isPassable();
    }

    /** Pictures come from every module's pack folder, so look again once all plugins are there. */
    @EventHandler
    public void onServerLoad(ServerLoadEvent event) {
        try {
            scanCards();
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "Could not read the pictures of other modules", e);
        }
        if (!cards.notes().isEmpty()) plugin.getLogger().info(cards.notes().size() + " card picture(s) not usable yet, see /nebuniru ui check");
    }

    private void scanCards() throws IOException {
        Path ours = folder.resolve("pack"), zip = api.plugin().getDataPath().resolve("resourcepack/build/nibiru-pack.zip");
        List<Path> folders = new ArrayList<>(List.of(ours));
        for (PackContribution c : api.resourcePack().contributions()) if (!c.moduleId().equals(id())) folders.add(c.folder());
        folders.add(api.plugin().getDataPath().resolve("resourcepack/base"));
        if (api.resourcePack().mode() != ResourcePackMode.CORE || !Files.isRegularFile(zip)) {
            cards.scan(folders, ours, file -> true);
            return;
        }
        try (ZipFile built = new ZipFile(zip.toFile())) {
            Predicate<String> packed = file -> built.getEntry(file) != null;
            cards.scan(folders, ours, packed);
        }
    }

    // ------------------------------------------------------------------ what ModuleMenus needs

    Logger logger() {
        return plugin.getLogger();
    }

    boolean fullScreen(Player player) {
        return canvas.isOpen(player);
    }

    /** Id of one of our own pages on the player's screen, or null. */
    String ownPage(Player player) {
        return canvas.page(player);
    }

    void draw(Player player, MenuPage page, int part, int serial, String balance) {
        Viewer v = guests.viewer(player);
        if (v.art()) display(player, pages.module(page, part, serial, balance, v));
        else display(player, pages.moduleDialog(page, serial, balance, v));
    }

    void opened(Player player, String screen) {
        api.telemetry().track("ui.screen", player.getUniqueId(), Map.of("screen", screen));
    }

    private void display(Player player, Sheet sheet) {
        boolean fresh = !canvas.isOpen(player);
        if (fresh) player.closeDialog();
        canvas.show(player, sheet);
        if (fresh) updateBar(player);
    }

    private void display(Player player, Screen dialog) {
        canvas.close(player);
        player.showDialog(Dialogs.build(dialog));
    }

    // ------------------------------------------------------------------ clicks

    @EventHandler
    public void onClick(PlayerCustomClickEvent event) {
        if (!event.getIdentifier().namespace().equals(Action.NAMESPACE)) return;
        if (!(event.getCommonConnection() instanceof PlayerGameConnection connection)) return;
        Player player = connection.getPlayer();
        Action.parse(event.getIdentifier().value()).ifPresent(action -> {
            DialogResponseView answers = event.getDialogResponseView();
            if (Bukkit.isPrimaryThread()) click(player, action, answers);
            else Bukkit.getScheduler().runTask(plugin, () -> click(player, action, answers));
        });
    }

    private void click(Player player, Action action, DialogResponseView answers) {
        if (!player.isOnline() || !player.hasPermission(USE)) return;
        if (action.verb().backstage() && !player.hasPermission(BACKSTAGE)) return;
        long now = System.currentTimeMillis();
        Long last = lastClick.put(player.getUniqueId(), now);
        if (last != null && now - last < CLICK_GAP_MILLIS) return;
        Viewer v = guests.viewer(player);
        String arg = action.arg();
        switch (action.verb()) {
            case CLOSE -> close(player);
            case MENU -> menus.click(player, arg);
            case OPEN -> show(player, screens.open(arg, v));
            case PLACE -> show(player, screens.place(arg, v));
            case SHOW -> show(player, screens.show(arg, v));
            case GO -> {
                Place place = content.festival().places().get(arg);
                if (place == null) show(player, Optional.empty());
                else travel(player, place, () -> { });
            }
            case REMIND -> {
                schedule.show(arg).ifPresent(s -> {
                    boolean on = guests.toggleReminder(player, arg);
                    say(player, v, on ? "remind.on" : "remind.off", Placeholder.component("title", Lang.parse(s.title().in(v.romanian()))),
                            Placeholder.unparsed("minutes", String.valueOf(content.config().getInt("reminders.minutes-before"))));
                    api.telemetry().track("ui.reminder", player.getUniqueId(), Map.of("show", arg, "on", on));
                });
                show(player, screens.show(arg, guests.viewer(player)));
            }
            case ROULETTE -> {
                var foods = content.festival().foods();
                int[] open = IntStream.range(0, foods.size()).filter(i -> screens.built(foods.get(i).place())).toArray();
                if (open.length > 0) show(player, Optional.of(screens.roulette(open[ThreadLocalRandom.current().nextInt(open.length)], v)));
            }
            case TOUR -> tour(player, v, arg);
            case SAVE -> {
                if (answers == null) return;
                String language = answers.getText("language");
                guests.save(player, new Viewer.Settings(!Boolean.FALSE.equals(answers.getBoolean("hud")), !Boolean.FALSE.equals(answers.getBoolean("effects")),
                        language != null && List.of("ro", "en").contains(language) ? language : "auto"));
                Viewer saved = guests.viewer(player);
                player.sendActionBar(content.lang().get(saved.romanian(), "settings.saved"));
                updateBar(player);
                show(player, screens.open("hub", saved));
            }
            case SET -> {
                Viewer.Settings old = v.settings();
                guests.save(player, switch (arg) {
                    case "hud-on", "hud-off" -> new Viewer.Settings(arg.endsWith("on"), old.effects(), old.language());
                    case "effects-on", "effects-off" -> new Viewer.Settings(old.hud(), arg.endsWith("on"), old.language());
                    case "language-auto", "language-ro", "language-en" -> new Viewer.Settings(old.hud(), old.effects(), arg.substring(9));
                    default -> old;
                });
                show(player, screens.open("settings", guests.viewer(player)));
            }
            case MANAGE -> show(player, screens.manage(arg, v));
            case START -> change(player, arg, schedule.startNow(arg, v.now()));
            case STOP -> change(player, arg, schedule.stopNow(arg, v.now()));
            case LATER -> change(player, arg, schedule.shift(arg, FIVE_MINUTES, v.now()));
            case EARLIER -> change(player, arg, schedule.shift(arg, FIVE_MINUTES.negated(), v.now()));
            case RESET -> change(player, arg, schedule.reset(arg));
            case ANNOUNCE -> {
                String message = answers == null ? null : answers.getText("message");
                if (!arg.equals("send")) show(player, Optional.of(screens.announce(v)));
                else if (message != null && !message.isBlank()) announce(player, message.strip());
            }
        }
    }

    private void show(Player player, Optional<Screen> screen) {
        if (screen.isEmpty()) {
            close(player);
            say(player, guests.viewer(player), "error.gone");
            return;
        }
        menus.forget(player);
        Viewer v = guests.viewer(player);
        if (v.art() && Pages.fits(screen.get())) display(player, pages.page(screen.get(), v));
        else display(player, screen.get());
        opened(player, screen.get().id());
    }

    void close(Player player) {
        menus.forget(player);
        canvas.close(player);
        player.closeDialog();
    }

    private void change(Player organiser, String show, boolean changed) {
        if (changed) {
            try {
                Content.saveChanges(folder, schedule);
            } catch (IOException e) {
                plugin.getLogger().log(Level.WARNING, "Could not save state.yml; the change is lost on restart", e);
            }
            plugin.getLogger().info(organiser.getName() + " changed the show '" + show + "'");
            Bukkit.getOnlinePlayers().forEach(this::updateBar);
        }
        show(organiser, screens.manage(show, guests.viewer(organiser)));
    }

    private void announce(Player organiser, String message) {
        close(organiser);
        plugin.getLogger().info(organiser.getName() + " announced: " + message);
        Component text = Component.text(message, NamedTextColor.YELLOW);
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendMessage(Lang.parse("<gradient:#ff5fb0:#f5b014><b>NEBUNIRU</b></gradient> <dark_gray>»</dark_gray> ").append(text));
            if (!guests.settings(p).effects()) continue;
            p.showTitle(Title.title(Component.empty(), text));
            chime(p, "block.note_block.bell", 1f);
        }
    }

    // ------------------------------------------------------------------ travel and tour

    private Optional<Location> locate(Place p) {
        Optional<Location> point = p.point() == null ? Optional.empty() : api.points().location(p.point());
        return point.or(() -> Optional.of(new Location(Bukkit.getWorlds().getFirst(), p.x(), p.y(), p.z(), p.yaw(), 0)));
    }

    private void travel(Player player, Place place, Runnable arrived) {
        close(player);
        Viewer v = guests.viewer(player);
        Location to = locate(place).orElse(null);
        if (to == null || !player.hasPermission(TRAVEL)) {
            say(player, v, "error.travel");
            return;
        }
        if (!screens.built(place.id())) {
            say(player, v, "error.unbuilt");
            return;
        }
        journey.merge(player.getUniqueId(), 1, Integer::sum);
        player.teleportAsync(to).thenAccept(ok -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) return;
            if (!ok) {
                say(player, v, "error.travel");
                return;
            }
            if (v.settings().effects()) {
                player.showTitle(Title.title(screens.name(place, v), content.lang().get(v.romanian(), "place.travel"),
                        Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(1600), Duration.ofMillis(400))));
                chime(player, "entity.enderman.teleport", 1.4f);
            }
            api.telemetry().track("ui.travel", player.getUniqueId(), Map.of("place", place.id()));
            arrived.run();
        }));
    }

    private void tour(Player player, Viewer v, String arg) {
        List<String> stops = content.festival().tour();
        if (!arg.matches("\\d{1,2}") || Integer.parseInt(arg) >= stops.size()) {
            close(player);
            if (arg.equals("done")) {
                say(player, v, "tour.done");
                api.telemetry().track("ui.tour_done", player.getUniqueId(), Map.of());
            }
            return;
        }
        int stop = Integer.parseInt(arg);
        travel(player, content.festival().places().get(stops.get(stop)), () -> {
            int trip = journey.get(player.getUniqueId());
            player.sendActionBar(content.lang().get(v.romanian(), "tour.hint"));
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline() && Integer.valueOf(trip).equals(journey.get(player.getUniqueId()))) {
                    show(player, Optional.of(screens.tour(stop, guests.viewer(player))));
                }
            }, TOUR_LOOK_AROUND_TICKS);
        });
    }

    // ------------------------------------------------------------------ joining

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        arrive(event.getPlayer());
    }

    private void arrive(Player player) {
        String when = content.config().getString("welcome.show", "first");
        if (when.equals("always") || when.equals("first") && !guests.welcomed(player)) {
            welcomeBy.put(player.getUniqueId(), api.clock().now().plusSeconds(content.config().getInt("welcome.max-wait-seconds")));
        }
    }

    @EventHandler
    public void onPack(PlayerResourcePackStatusEvent event) {
        guests.packStatus(event.getPlayer(), event.getID(), event.getStatus());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        guests.forget(event.getPlayer());
        menus.forget(event.getPlayer());
        lastClick.remove(id);
        bars.remove(id);
        welcomeBy.remove(id);
        journey.remove(id);
    }

    // ------------------------------------------------------------------ once a second

    private void pulse() {
        Instant now = api.clock().now(), since = lastPulse;
        lastPulse = now;
        // After a long stall or a clock change, skip instead of sending a pile of stale reminders.
        boolean steady = now.isAfter(since) && Duration.between(since, now).toSeconds() < 60;
        Duration lead = Duration.ofMinutes(content.config().getInt("reminders.minutes-before"));
        List<Slot> soon = steady ? schedule.starting(since, now, lead) : List.of();
        List<Slot> starting = steady ? schedule.starting(since, now, Duration.ZERO) : List.of();
        if (now.getEpochSecond() / 60 != since.getEpochSecond() / 60) lookForGround();
        for (Player p : Bukkit.getOnlinePlayers()) {
            updateBar(p);
            refresh(p);
            stamp(p);
            soon.forEach(s -> remind(p, s, "remind.soon", lead));
            starting.forEach(s -> remind(p, s, "remind.now", Duration.ZERO));
            welcome(p, now);
        }
    }

    /** Pages with a clock on them stay current while they are open. Only what changed is sent. */
    private void refresh(Player player) {
        if (menus.isOpen(player)) {
            menus.refresh(player);
            return;
        }
        String page = canvas.page(player);
        if (page == null || !page.equals("hub") && !page.equals("programme")) return;
        Viewer v = guests.viewer(player);
        screens.open(page, v).ifPresent(s -> canvas.show(player, pages.page(s, v)));
    }

    private void welcome(Player player, Instant now) {
        Instant latest = welcomeBy.get(player.getUniqueId());
        if (latest == null || !guests.packSettled(player) && now.isBefore(latest)) return;
        welcomeBy.remove(player.getUniqueId());
        if (!player.hasPermission(USE)) return;
        guests.markWelcomed(player);
        show(player, screens.open("welcome", guests.viewer(player)));
    }

    private void updateBar(Player player) {
        UUID id = player.getUniqueId();
        Viewer v = guests.viewer(player);
        Slot slot = content.config().getBoolean("hud.enabled") && v.settings().hud()
                ? screens.headline(v.now(), content.config().getInt("hud.next-within-minutes")).orElse(null) : null;
        if (slot == null) {
            BossBar old = bars.remove(id);
            if (old != null) player.hideBossBar(old);
            return;
        }
        if (canvas.isOpen(player)) {
            // Blank while a menu covers the screen, but keep the bar: it keeps its place among the HUD lines.
            BossBar bar = bars.get(id);
            if (bar != null && !Component.empty().equals(bar.name())) bar.name(Component.empty());
            return;
        }
        Component name = screens.headline(slot, v);
        if (v.art()) name = Component.text().append(glyphs.icon(slot.live(v.now()) ? "live" : slot.show().icon()), glyphs.space(4), name).build();
        float progress = progress(slot, v.now());
        // With the pack the bar is a line of the top-left HUD under the NibiruEvents panel (docs/HUD.md): a WHITE bar,
        // which the pack draws invisible, named with a zero-width line in HUD colours. Without the pack: the pink bar.
        BossBar.Color color = v.art() ? BossBar.Color.WHITE : BossBar.Color.PINK;
        if (v.art()) name = HudLine.of(hudText.marked(name), progress);
        BossBar bar = bars.get(id);
        if (bar == null) {
            bar = BossBar.bossBar(name, progress, color, BossBar.Overlay.PROGRESS);
            bars.put(id, bar);
            player.showBossBar(bar);
        } else {
            if (!name.equals(bar.name())) bar.name(name);      // the same text again sends nothing
            if (bar.progress() != progress) bar.progress(progress);
            if (bar.color() != color) bar.color(color);
        }
    }

    /** Live: how much has passed. Upcoming: fills up during the last hour. Whole percents, so most seconds send nothing. */
    private static float progress(Slot s, Instant now) {
        double part = s.live(now) ? (double) Duration.between(s.start(), now).toSeconds() / Math.max(1, Duration.between(s.start(), s.end()).toSeconds())
                : 1 - Duration.between(now, s.start()).toSeconds() / 3600.0;
        return Math.round(Math.clamp(part, 0, 1) * 100) / 100f;
    }

    private void stamp(Player player) {
        if (player.getGameMode() == GameMode.SPECTATOR) return;
        Location at = player.getLocation();
        double radius = content.config().getDouble("passport.radius");
        for (Place p : content.festival().stampPlaces()) {
            Location place = locate(p).orElse(null);
            if (place == null || place.getWorld() != at.getWorld() || Math.hypot(place.getX() - at.getX(), place.getZ() - at.getZ()) > radius
                    || guests.hasStamp(player, p.id())) continue;
            guests.addStamp(player, p.id());
            Viewer v = guests.viewer(player);
            int total = content.festival().stampPlaces().size();
            long got = content.festival().stampPlaces().stream().filter(s -> v.stamps().contains(s.id())).count();
            say(player, v, "passport.new", Placeholder.component("place", screens.name(p, v)), Placeholder.unparsed("stamps", String.valueOf(got)),
                    Placeholder.unparsed("total", String.valueOf(total)));
            if (v.settings().effects()) chime(player, "entity.experience_orb.pickup", 0.8f);
            api.telemetry().track("ui.stamp", player.getUniqueId(), Map.of("place", p.id(), "collected", got));
            if (got == total) {
                say(player, v, "passport.complete");
                if (v.settings().effects()) chime(player, "ui.toast.challenge_complete", 1f);
            }
        }
    }

    private void remind(Player player, Slot slot, String key, Duration lead) {
        Viewer v = guests.viewer(player);
        if (!v.reminders().contains(slot.show().id())) return;
        Component text = content.lang().get(v.romanian(), key, Placeholder.component("title", Lang.parse(slot.show().title().in(v.romanian()))),
                Placeholder.component("place", screens.name(content.festival().places().get(slot.show().place()), v)),
                Placeholder.unparsed("minutes", String.valueOf(lead.toMinutes())));
        player.sendMessage(text.clickEvent(ClickEvent.custom(Action.of(Verb.SHOW, slot.show().id()).key())));
        if (v.settings().effects()) chime(player, "block.note_block.bell", 1.2f);
    }

    private void say(Player player, Viewer v, String key, TagResolver... tags) {
        player.sendMessage(content.lang().get(v.romanian(), key, tags));
    }

    private static void chime(Player player, String sound, float pitch) {
        player.playSound(Sound.sound(Key.key(sound), Sound.Source.MASTER, 0.6f, pitch), Sound.Emitter.self());
    }

    // ------------------------------------------------------------------ commands

    private com.mojang.brigadier.tree.LiteralCommandNode<CommandSourceStack> menuCommand(String name, String screen) {
        return Commands.literal(name)
                .requires(src -> src.getExecutor() instanceof Player && src.getSender().hasPermission(USE))
                .executes(ctx -> {
                    if (ctx.getSource().getExecutor() instanceof Player p) show(p, screens.open(screen, guests.viewer(p)));
                    return Command.SINGLE_SUCCESS;
                }).build();
    }

    /** /warp opens the page, /warp &lt;place&gt; goes straight there. */
    private com.mojang.brigadier.tree.LiteralCommandNode<CommandSourceStack> warpCommand() {
        return Commands.literal("warp")
                .requires(src -> src.getExecutor() instanceof Player && src.getSender().hasPermission(USE))
                .executes(ctx -> {
                    if (ctx.getSource().getExecutor() instanceof Player p) show(p, screens.open("warp", guests.viewer(p)));
                    return Command.SINGLE_SUCCESS;
                })
                .then(Commands.argument("place", StringArgumentType.word()).suggests((ctx, b) -> {
                    screens.destinations().forEach(a -> a.places().stream().map(Place::id).filter(id -> id.startsWith(b.getRemainingLowerCase())).forEach(b::suggest));
                    return b.buildFuture();
                }).executes(ctx -> {
                    if (!(ctx.getSource().getExecutor() instanceof Player p)) return 0;
                    Place place = content.festival().places().get(StringArgumentType.getString(ctx, "place"));
                    if (place == null) say(p, guests.viewer(p), "error.gone");
                    else travel(p, place, () -> { });
                    return Command.SINGLE_SUCCESS;
                })).build();
    }

    /** /nebuniru ui check | reload | open &lt;player&gt; &lt;screen&gt; */
    private LiteralArgumentBuilder<CommandSourceStack> adminCommand() {
        return Commands.literal("ui")
                .requires(src -> src.getSender().hasPermission(BACKSTAGE))
                .then(Commands.literal("check").executes(ctx -> {
                    check(ctx.getSource().getSender());
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("reload").executes(ctx -> {
                    CommandSender to = ctx.getSource().getSender();
                    try {
                        load();
                        to.sendMessage(Component.text("NEBUNIRU UI reloaded.", NamedTextColor.GREEN));
                    } catch (IOException | Festival.Invalid e) {
                        to.sendMessage(Component.text("Rejected, the previous menus stay active:", NamedTextColor.RED));
                        List<String> problems = e instanceof Festival.Invalid i ? i.problems : List.of(String.valueOf(e.getMessage()));
                        problems.forEach(p -> to.sendMessage(Component.text("- " + p, NamedTextColor.GRAY)));
                    }
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("demo").executes(ctx -> {
                    if (ctx.getSource().getExecutor() instanceof Player p) new Demo().open(p);
                    else ctx.getSource().getSender().sendMessage(Component.text("Only a player can look at it.", NamedTextColor.RED));
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("open").then(Commands.argument("player", StringArgumentType.word()).suggests((ctx, b) -> {
                    Bukkit.getOnlinePlayers().forEach(p -> b.suggest(p.getName()));
                    return b.buildFuture();
                }).then(Commands.argument("screen", StringArgumentType.word()).suggests((ctx, b) -> {
                    content.festival().menus().keySet().forEach(b::suggest);
                    Festival.BUILT_IN.forEach(b::suggest);
                    return b.buildFuture();
                }).executes(ctx -> {
                    Player p = Bukkit.getPlayerExact(StringArgumentType.getString(ctx, "player"));
                    Optional<Screen> screen = p == null ? Optional.empty() : screens.open(StringArgumentType.getString(ctx, "screen"), guests.viewer(p));
                    if (screen.isEmpty()) ctx.getSource().getSender().sendMessage(Component.text("No such player or screen.", NamedTextColor.RED));
                    else show(p, screen);
                    return Command.SINGLE_SUCCESS;
                }))));
    }

    /** Builds every screen in every variant as a page and as a real dialog and checks that each place is somewhere you can stand. */
    private void check(CommandSender to) {
        List<String> notes = new ArrayList<>();
        int built = 0;
        Viewer sample = new Viewer("Nebunul", true, true, true, 0, 0, Set.of(), Set.of(), Viewer.Settings.DEFAULT, api.clock().now());
        for (Screen s : screens.everyScreen(api.clock().now())) {
            try {
                Dialogs.build(s);
                if (Pages.fits(s)) pages.page(s, sample);
                built++;
            } catch (RuntimeException e) {
                notes.add("screen " + s.id() + ": " + e.getMessage());
            }
        }
        List<String> hidden = new ArrayList<>();
        for (Place p : content.festival().places().values()) {
            if (p.point() != null && api.points().location(p.point()).isEmpty()) notes.add("place " + p.id() + ": no point '" + p.point() + "', using the position from festival.yml");
            Location at = locate(p).orElseThrow();
            if (!ground(at)) {
                hidden.add(p.id());
                unbuilt.add(p.id());
                continue;
            }
            unbuilt.remove(p.id());
            if (!at.getBlock().isPassable() || !at.clone().add(0, 1, 0).getBlock().isPassable()) notes.add("place " + p.id() + ": blocked by " + at.getBlock().getType());
        }
        notes.addAll(cards.notes());
        if (api.resourcePack().sha1().isEmpty() || api.resourcePack().url().isEmpty()) notes.add("pack: resource-pack.url/sha1 not set in NibiruCore, so everyone gets the plain text menus");
        to.sendMessage(Component.text("UI check: " + built + " screens built, " + notes.size() + " note(s)", notes.isEmpty() ? NamedTextColor.GREEN : NamedTextColor.YELLOW));
        if (!hidden.isEmpty()) to.sendMessage(Component.text("Hidden until there is ground to stand on: " + String.join(", ", hidden), NamedTextColor.AQUA));
        notes.forEach(n -> to.sendMessage(Component.text("- " + n, NamedTextColor.GRAY)));
    }
}
