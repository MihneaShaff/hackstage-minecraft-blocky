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
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;
import ro.nibiru.core.api.NibiruCoreApi;
import ro.nibiru.core.api.clock.WallTask;
import ro.nibiru.core.api.module.NibiruModule;
import ro.nibiru.ui.Action.Verb;
import ro.nibiru.ui.Festival.Place;
import ro.nibiru.ui.Schedule.Slot;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

/** Connects the screens to the game: clicks, commands, travel, the event bar, stamps and reminders. */
final class UiModule implements NibiruModule, Listener {

    static final String BACKSTAGE = "nibiru.ui.backstage";
    private static final String USE = "nibiru.ui.use", TRAVEL = "nibiru.ui.travel";
    private static final Duration SECOND = Duration.ofSeconds(1), FIVE_MINUTES = Duration.ofMinutes(5);
    private static final long CLICK_GAP_MILLIS = 120, TOUR_LOOK_AROUND_TICKS = 80;
    /** The light desk, as a core point: {@code /nibiru ui desk} sets it, {@code /wp} lists and deletes it. */
    private static final String DESK_POINT = "showdesk";
    private static final double DESK_REACH = 2;
    private static final int DESK_LOOK = 6, LATE_START_SECONDS = 30;

    private final JavaPlugin plugin;
    private final Glyphs glyphs = new Glyphs();
    private final Map<UUID, Long> lastClick = new HashMap<>();
    private final Map<UUID, BossBar> bars = new HashMap<>();
    private final Map<UUID, Instant> welcomeBy = new HashMap<>();
    /** Counts travels per player, so a tour window that is still waiting is dropped once they go elsewhere. */
    private final Map<UUID, Integer> journey = new HashMap<>();
    /** Programme runs that already had their stage show. */
    private final Set<String> launched = new HashSet<>();

    private NibiruCoreApi api;
    private Path folder;
    private Guests guests;
    private Content content;
    private Schedule schedule;
    private Screens screens;
    private Pages pages;
    private Canvas canvas;
    private ShowControl control;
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
        control = new ShowControl(plugin, api.clock(), p -> guests.settings(p).effects(), this::headline);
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
            c.register(menuCommand("program", "programme"), "Festival programme", List.of("programme"));
            c.register(menuCommand("harta", "map"), "Festival map", List.of("map"));
            c.register(menuCommand("pasaport", "passport"), "Festival passport", List.of("passport"));
        });
        api.commands().register(id(), adminCommand());
        canvas = new Canvas(plugin, new Canvas.Listen() {
            @Override
            public void pressed(Player player, Action action) {
                if (guests.settings(player).effects()) click(player);
                UiModule.this.click(player, action, null);
            }

            @Override
            public void closed(Player player) {
                if (player.isOnline() && plugin.isEnabled()) updateBar(player);
            }

            private void click(Player player) {
                player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.MASTER, 0.3f, 1.2f), Sound.Emitter.self());
            }
        });
        for (Player p : Bukkit.getOnlinePlayers()) arrive(p);
        control.pulse();
        lastPulse = api.clock().now();
        pulse = api.clock().every(plugin, lastPulse, SECOND, this::pulse);
    }

    @Override
    public void disable() {
        HandlerList.unregisterAll(this);
        if (pulse != null) pulse.cancel();
        if (control != null) control.close();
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
        Content loaded = Content.load(folder, glyphs);
        Schedule fresh = new Schedule(loaded.festival().shows().values(), api.clock().zone());
        Content.loadChanges(folder, fresh);
        fresh.forgetOld(api.clock().now());
        content = loaded;
        schedule = fresh;
        screens = new Screens(loaded.festival(), fresh, loaded.lang(), glyphs, api.clock().zone(), loaded.desk(), control::state);
        control.use(loaded.desk());
        pages = new Pages(loaded.festival(), loaded.lang(), glyphs, screens);
        guests.artAllowed(!loaded.config().getString("art", "auto").equals("never"));
        if (packHost != null) packHost.close();
        packHost = null;
        if (loaded.config().getBoolean("pack-host.enabled")) {
            int port = loaded.config().getInt("pack-host.port");
            packHost = new PackHost(port, api.plugin().getDataPath().resolve("resourcepack/build/nibiru-pack.zip"));
            plugin.getLogger().info("Serving the resource pack on port " + port);
        }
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
                int pick = ThreadLocalRandom.current().nextInt(content.festival().foods().size());
                show(player, Optional.of(screens.roulette(pick, v)));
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
            case START -> {
                boolean started = schedule.startNow(arg, v.now());
                // The programme moves either way. If the stage was busy or has no such show, say so.
                if (started) launch(v.now()).ifPresent(a -> player.sendActionBar(answer(a, v.romanian())));
                change(player, arg, started);
            }
            case STOP -> {
                boolean stopped = schedule.stopNow(arg, v.now());
                Stage.Running on = control.state().running();
                if (stopped && on != null && schedule.show(arg).filter(s -> on.id().equals(s.stage())).isPresent()) control.stop();
                change(player, arg, stopped);
            }
            case LATER -> change(player, arg, schedule.shift(arg, FIVE_MINUTES, v.now()));
            case EARLIER -> change(player, arg, schedule.shift(arg, FIVE_MINUTES.negated(), v.now()));
            case RESET -> change(player, arg, schedule.reset(arg));
            case ANNOUNCE -> {
                String message = answers == null ? null : answers.getText("message");
                if (!arg.equals("send")) show(player, Optional.of(screens.announce(v)));
                else if (message != null && !message.isBlank()) announce(player, message.strip());
            }
            case PICK, PLAY, HALT, BLACKOUT, PRESS, COLOR, PATTERN, SCREENS -> desk(player, v, action);
        }
    }

    // ------------------------------------------------------------------ show control

    /** One press on the show control page. The argument only ever picks an entry of desk.yml or a loaded show. */
    private void desk(Player player, Viewer v, Action action) {
        String arg = action.arg();
        switch (action.verb()) {
            case PICK -> control.pick(arg);
            case PLAY -> {
                ShowControl.Answer answer = control.play(arg);
                player.sendActionBar(answer(answer, v.romanian()));
                if (answer == ShowControl.Answer.OK) plugin.getLogger().info(player.getName() + " started the show '" + control.state().running().id() + "'");
            }
            case HALT -> {
                control.stop();
                plugin.getLogger().info(player.getName() + " stopped the stage");
            }
            case BLACKOUT -> control.blackout();
            case PRESS -> control.press(arg);
            case COLOR -> control.color(arg);
            case PATTERN -> control.pattern(arg);
            case SCREENS -> control.screens(arg);
            default -> { }
        }
        if ("control".equals(canvas.page(player))) refresh(player);
        else show(player, screens.open("control", v));
    }

    /** A programme entry with a {@code show:} brings it along when it goes live, once, whether by the clock or by hand. */
    private Optional<ShowControl.Answer> launch(Instant now) {
        ShowControl.Answer answer = null;
        for (Slot s : schedule.live(now)) {
            String stage = s.show().stage();
            if (stage == null || Duration.between(s.start(), now).toSeconds() > LATE_START_SECONDS || !launched.add(s.changeKey() + "/" + s.start())) continue;
            answer = control.play(stage);
            plugin.getLogger().info("'" + s.show().id() + "' is live, its show '" + stage + "': " + answer);
        }
        return Optional.ofNullable(answer);
    }

    private Component answer(ShowControl.Answer answer, boolean romanian) {
        return content.lang().get(romanian, "control.answer." + answer.name().toLowerCase(Locale.ROOT));
    }

    private void headline(Collection<? extends Player> to, Words title, Words subtitle, double staySeconds) {
        Title.Times times = Title.Times.times(Duration.ofMillis(400), Duration.ofMillis((long) (staySeconds * 1000)), Duration.ofMillis(700));
        for (Player p : to) {
            Viewer v = guests.viewer(p);
            // Over an open menu a title would only cover the buttons.
            if (!v.settings().effects() || canvas.isOpen(p)) continue;
            p.showTitle(Title.title(Lang.parse(title.in(v.romanian())), Lang.parse(subtitle.in(v.romanian())), times));
        }
    }

    /** Right-click on the light desk. Sneak to build there as usual. */
    @EventHandler
    public void onDesk(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (!event.getAction().isRightClick() || event.getClickedBlock() == null || event.getHand() != EquipmentSlot.HAND
                || player.isSneaking() || !player.hasPermission(BACKSTAGE)) return;
        Location at = event.getClickedBlock().getLocation().toCenterLocation(), desk = api.points().location(DESK_POINT).orElse(null);
        if (desk == null || desk.getWorld() != at.getWorld() || desk.distance(at) > DESK_REACH) return;
        event.setCancelled(true);
        show(player, screens.open("control", guests.viewer(player)));
    }

    private void show(Player player, Optional<Screen> screen) {
        if (screen.isEmpty()) {
            close(player);
            say(player, guests.viewer(player), "error.gone");
            return;
        }
        Viewer v = guests.viewer(player);
        if (v.art() && Pages.fits(screen.get())) {
            if (!canvas.isOpen(player)) {
                player.closeDialog();
                canvas.show(player, pages.page(screen.get(), v));
                updateBar(player);
            } else {
                canvas.show(player, pages.page(screen.get(), v));
            }
        } else {
            canvas.close(player);
            player.showDialog(Dialogs.build(screen.get()));
        }
        api.telemetry().track("ui.screen", player.getUniqueId(), Map.of("screen", screen.get().id()));
    }

    private void close(Player player) {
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
        control.pulse();
        launch(now);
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
        String page = canvas.page(player);
        if (page == null || !page.equals("hub") && !page.equals("programme") && !page.equals("control")) return;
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
        Slot slot = content.config().getBoolean("hud.enabled") && v.settings().hud() && !canvas.isOpen(player)
                ? screens.headline(v.now(), content.config().getInt("hud.next-within-minutes")).orElse(null) : null;
        if (slot == null) {
            BossBar old = bars.remove(id);
            if (old != null) player.hideBossBar(old);
            return;
        }
        Component name = screens.headline(slot, v);
        if (v.art()) name = Component.text().append(glyphs.icon(slot.live(v.now()) ? "live" : slot.show().icon()), glyphs.space(4), name).build();
        float progress = progress(slot, v.now());
        BossBar bar = bars.get(id);
        if (bar == null) {
            // The pack restyles the pink bar; without the pack it's the vanilla pink one.
            bar = BossBar.bossBar(name, progress, BossBar.Color.PINK, BossBar.Overlay.PROGRESS);
            bars.put(id, bar);
            player.showBossBar(bar);
        } else {
            bar.name(name);
            bar.progress(progress);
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

    /** /nibiru ui check | reload | desk | show [id] | stop | screens &lt;animation&gt; | open &lt;player&gt; &lt;screen&gt; */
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
                .then(Commands.literal("desk").executes(ctx -> {
                    CommandSender to = ctx.getSource().getSender();
                    Block block = ctx.getSource().getExecutor() instanceof Player p ? p.getTargetBlockExact(DESK_LOOK) : null;
                    if (block == null) to.sendMessage(Component.text("Look at the light desk (a solid block or a barrier) from close by.", NamedTextColor.RED));
                    else {
                        api.points().set(DESK_POINT, block.getLocation().toCenterLocation(), to.getName());
                        to.sendMessage(Component.text("Light desk set at " + block.getX() + " " + block.getY() + " " + block.getZ() + ". Right-click it to open show control.", NamedTextColor.GREEN));
                    }
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("show").executes(ctx -> play(ctx.getSource().getSender(), ""))
                        .then(Commands.argument("id", StringArgumentType.word()).suggests((ctx, b) -> {
                            control.state().shows().forEach(s -> b.suggest(s.id()));
                            return b.buildFuture();
                        }).executes(ctx -> play(ctx.getSource().getSender(), StringArgumentType.getString(ctx, "id")))))
                .then(Commands.literal("stop").executes(ctx -> {
                    control.stop();
                    ctx.getSource().getSender().sendMessage(Component.text("The stage is off.", NamedTextColor.GREEN));
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("screens").then(Commands.argument("animation", StringArgumentType.word()).suggests((ctx, b) -> {
                    Desk.SCREENS.forEach(b::suggest);
                    return b.buildFuture();
                }).executes(ctx -> {
                    control.screens(StringArgumentType.getString(ctx, "animation"));
                    ctx.getSource().getSender().sendMessage(Component.text(control.screenCount() + " LED screen(s) play " + control.state().screens() + ".", NamedTextColor.GRAY));
                    return Command.SINGLE_SUCCESS;
                })))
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

    private int play(CommandSender to, String id) {
        ShowControl.Answer answer = control.play(id);
        to.sendMessage(answer(answer, false));
        return answer == ShowControl.Answer.OK ? Command.SINGLE_SUCCESS : 0;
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
        for (Place p : content.festival().places().values()) {
            if (p.point() != null && api.points().location(p.point()).isEmpty()) notes.add("place " + p.id() + ": no point '" + p.point() + "', using the position from festival.yml");
            Location at = locate(p).orElseThrow();
            if (!at.getBlock().isPassable() || !at.clone().add(0, 1, 0).getBlock().isPassable()) notes.add("place " + p.id() + ": blocked by " + at.getBlock().getType());
            if (at.clone().add(0, -1, 0).getBlock().isPassable()) notes.add("place " + p.id() + ": no floor");
        }
        if (!control.state().ready()) notes.add("show control: NibiruEvents is not running");
        else {
            List<String> wanted = new ArrayList<>(content.desk().shows().keySet());
            wanted.addAll(content.desk().looks().keySet());
            content.festival().shows().values().stream().map(Schedule.Show::stage).filter(Objects::nonNull).forEach(wanted::add);
            wanted.stream().distinct().filter(id -> !control.knows(id)).forEach(id -> notes.add("show control: NibiruEvents has no show '" + id + "'"));
            if (control.screenCount() == 0) notes.add("show control: no LED screens (BetterModel models stage_screen_*) are up");
            if (api.points().location(DESK_POINT).isEmpty()) notes.add("show control: no light desk yet, look at it and run /nibiru ui desk");
        }
        if (api.resourcePack().sha1().isEmpty() || api.resourcePack().url().isEmpty()) notes.add("pack: resource-pack.url/sha1 not set in NibiruCore, so everyone gets the plain text menus");
        to.sendMessage(Component.text("UI check: " + built + " screens built, " + notes.size() + " note(s)", notes.isEmpty() ? NamedTextColor.GREEN : NamedTextColor.YELLOW));
        notes.forEach(n -> to.sendMessage(Component.text("- " + n, NamedTextColor.GRAY)));
    }
}
