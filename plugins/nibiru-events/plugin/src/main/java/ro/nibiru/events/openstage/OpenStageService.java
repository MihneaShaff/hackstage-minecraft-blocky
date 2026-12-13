package ro.nibiru.events.openstage;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.net.URLConnection;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Level;
import javax.imageio.ImageIO;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.scheduler.BukkitTask;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.api.music.Track;
import ro.nibiru.events.points.PointsService;
import ro.nibiru.events.programme.ProgrammeService;
import ro.nibiru.events.programme.ProgrammeSpec;
import ro.nibiru.events.screen.FacePoster;
import ro.nibiru.events.util.EventClock;
import ro.nibiru.events.util.Text;

/**
 * "Show-ul tau": players buy the main stage for one song with points. This keeps the queue, the pages and the money;
 * {@link PlayerShow} is what happens on stage. docs/YOUR-SHOW.md.
 */
public final class OpenStageService implements Listener {

    /** The area of our stage manager in LifeService. */
    private static final String MANAGER = "yourshow";
    private static final String POSTERS = "yourshow";

    private final NibiruEventsPlugin plugin;
    private final ZoneId zone;
    private final Wardrobe wardrobe;
    private final Map<UUID, Ticket> queue = new LinkedHashMap<>();
    /** Players who left the server from the deck: they come back between the people. */
    private final Set<UUID> leftTheDeck = new HashSet<>();
    /** Asked for the best shows while still on stage. */
    private UUID topAfter;
    private Pages pages = Pages.CHAT;
    private ShowSpec spec;
    private ShowBook book;
    private PlayerShow show;
    private BukkitTask task;

    public OpenStageService(NibiruEventsPlugin plugin, ZoneId zone) {
        this.plugin = plugin;
        this.zone = zone;
        wardrobe = new Wardrobe(new File(plugin.getDataFolder(), "data/yourshow-things"), plugin.getLogger());
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public void load(File file) {
        stopAll("repornire");
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        try {
            spec = ShowSpec.parse(yaml);
        } catch (RuntimeException e) {
            spec = null;
            plugin.getLogger().severe("yourshow.yml e gresit, nimeni nu poate urca pe scena: " + e.getMessage());
        }
        book = new ShowBook(new File(plugin.getDataFolder(), "data/yourshow.yml"), plugin.getLogger());
        book.owed().forEach((id, o) -> refund(id, "repornire")); // the server went down before their show
        File[] old = new File(plugin.getDataFolder(), "screens/" + POSTERS).listFiles();
        if (old != null) for (File f : old) f.delete();
        if (yaml.isConfigurationSection("manager")) plugin.life().venue(MANAGER, yaml.getConfigurationSection("manager"));
        Bukkit.getOnlinePlayers().forEach(wardrobe::restore);
        if (task == null) task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 60L, 1L);
        if (spec != null) plugin.getLogger().info("Show-ul tau: " + spec.songs().size() + " piese, " + spec.instruments().size() + " instrumente, "
                + spec.price() + " " + plugin.points().unit() + (enabled() ? "" : " (oprit)"));
    }

    public void shutdown() {
        if (task != null) task.cancel();
        stopAll("oprirea serverului");
    }

    private void stopAll(String why) {
        if (show != null) show.close(why);
        for (UUID id : List.copyOf(queue.keySet())) refund(id, why);
        queue.clear();
    }

    /** Full-screen pages while the core is connected; null goes back to chat. */
    public void setPages(Pages better) {
        pages = better == null ? Pages.CHAT : better;
    }

    private boolean enabled() {
        return spec != null && (book.enabled() == null ? spec.enabled() : book.enabled());
    }

    private LocalDate today() {
        return LocalDate.ofInstant(EventClock.now(), zone);
    }

    // ------------------------------------------------------------------ the loop

    private void tick() {
        if (show != null) {
            PlayerShow now = show;
            try {
                if (plugin.programme().organiserShow()) {
                    now.player.sendMessage(Text.prefixed("<yellow>Incepe un show al organizatorilor pe scena. Iti dam punctele inapoi.</yellow>"));
                    now.close("show de organizator");
                } else {
                    now.tick();
                }
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.WARNING, "Show-ul lui " + now.player.getName() + " s-a oprit", e);
                now.close("eroare");
            }
            return;
        }
        if (queue.isEmpty() || Bukkit.getCurrentTick() % 20 != 0 || !enabled() || busy() != null) return;
        UUID id = queue.keySet().iterator().next();
        Ticket ticket = queue.remove(id);
        Player player = Bukkit.getPlayer(id);
        Track track = plugin.music().track(ticket.song().track()).orElse(null);
        ProgrammeSpec.Stage stage = plugin.programme().stage(ProgrammeService.MAIN).orElse(null);
        Location anchor = stage == null ? null : plugin.zones().anchor(stage.anchor()).orElse(null);
        if (player == null || track == null || anchor == null) {
            refund(id, "scena nu e gata");
            return;
        }
        show = new PlayerShow(plugin, this, spec, stage, anchor, player, ticket, track);
        int place = 1;
        for (UUID next : queue.keySet()) {
            Player p = Bukkit.getPlayer(next);
            if (p != null) p.sendActionBar(Text.mm("<white>Show-ul tau: esti pe locul <#ffd05a>" + place + "</#ffd05a> la rand."));
            place++;
        }
    }

    /** Why nobody can go on now; null when the stage is free. */
    private String busy() {
        ProgrammeService programme = plugin.programme();
        if (show != null) return "Acum e pe scena " + show.player.getName() + ".";
        if (programme.organiserShow()) return "Acum e un show al organizatorilor.";
        if (plugin.moments().running()) return "Acum e un moment cu premii pe scena.";
        if (programme.booked(ProgrammeService.MAIN, Duration.ofSeconds(spec.marginSeconds()))) {
            return programme.on(ProgrammeService.MAIN).map(p -> "Acum canta " + p.act().name() + ".").orElse("Urmeaza un artist din program.") + " Publicul intra dupa el.";
        }
        return programme.held(ProgrammeService.MAIN) ? "Scena e ocupata acum." : null;
    }

    // ------------------------------------------------------------------ pages

    /** {@code /scena}, and a click on the stage manager. */
    public void open(Player player) {
        if (!enabled()) {
            player.sendMessage(Text.prefixed("<yellow>Scena e inchisa pentru public acum. Revino mai tarziu.</yellow>"));
            return;
        }
        if (show != null && show.player == player) {
            if (show.phase() != PlayerShow.Phase.CALL) return;
            show(player, new Pages.Page("show", "E randul tau!", "Scena Arena A te asteapta.", List.of(), List.of(
                    new Pages.Button("Urca pe scena", p -> {
                        pages.close(p);
                        climb(p);
                    })), null));
            return;
        }
        String busy = busy();
        if (queue.containsKey(player.getUniqueId())) {
            int place = List.copyOf(queue.keySet()).indexOf(player.getUniqueId()) + 1;
            Ticket t = queue.get(player.getUniqueId());
            show(player, new Pages.Page("show", "Esti pe locul " + place, "<white>" + t.instrument().name() + ", " + Text.escape(title(t.song())) + "\n<gray>"
                    + (busy == null ? "Te chemam imediat." : Text.escape(busy)), List.of(), List.of(new Pages.Button("Renunt", p -> {
                leaveQueue(p);
                open(p);
            }), new Pages.Button("Topul zilei", this::top)), null));
            return;
        }
        List<Pages.Card> cards = new ArrayList<>();
        for (ShowSpec.Instrument i : spec.instruments().values()) {
            cards.add(new Pages.Card(i.art(), i.name(), i.text(), spec.price() + " " + plugin.points().unit(), true, p -> songs(p, i)));
        }
        show(player, new Pages.Page("show", "Show-ul tau", "O piesa pe scena Arena A. Focul, luminile si publicul sunt ale tale.\n<gray>Ai <#ffd05a>"
                + plugin.points().balance(player.getUniqueId()) + "</#ffd05a> " + plugin.points().unit() + ". "
                + (queue.isEmpty() ? busy == null ? "Scena e libera." : Text.escape(busy) : "La rand: " + queue.size() + "."), cards,
                List.of(new Pages.Button("Topul zilei", this::top), new Pages.Button("Cum merge", this::help)), null));
    }

    private void songs(Player player, ShowSpec.Instrument instrument) {
        List<Pages.Card> cards = new ArrayList<>();
        for (ShowSpec.Song song : spec.songs().values()) {
            Track track = plugin.music().track(song.track()).orElse(null);
            if (track == null) continue;
            cards.add(new Pages.Card(art(song), Text.escape(track.name()), plugin.music().artist(song.track()).map(Text::escape).orElse("") + "\n<gray>"
                    + Math.round(track.grid().bpm()) + " BPM, " + track.lengthMillis() / 1000 + " de secunde", song.level(), true, p -> buy(p, instrument, song)));
        }
        show(player, new Pages.Page("show-songs", instrument.name(), "Alege piesa. Cu cat e mai rapida, cu atat e mai greu de nimerit bataia.\n<gray>Click pe piesa = "
                + spec.price() + " " + plugin.points().unit(), cards, List.of(new Pages.Button("Inapoi", this::open)), this::open));
    }

    /** The picture of the act whose song it is ({@code act-tigaia} -> {@code act-tigaia}); pages without it show a star. */
    private static String art(ShowSpec.Song song) {
        return song.track().equals("act-restul") ? "act-50-de-bani" : song.track();
    }

    private String title(ShowSpec.Song song) {
        return plugin.music().track(song.track()).map(Track::name).orElse(song.track());
    }

    private void help(Player player) {
        show(player, new Pages.Page("show-help", "Cum merge", "Patru pasi. Tine mouse-ul pe unul.", List.of(
                step("clock", "1. La rand", "Platesti si intri la rand. Te chemam cand scena e libera."),
                step("show-guitar", "2. Pe bataie", "Slotul 1: click cand se aprinde punctul galben."),
                step("disco", "3. Efecte", "Sloturile 2-8: foc, fum, confetti, lasere, lumini, ecrane, miscari. Pe bataie fac mai mult."),
                step("star", "4. Scorul", "La final: scor, bacsis pana la " + spec.tipMost() + " " + plugin.points().unit() + " si topul zilei.")),
                List.of(new Pages.Button("Inapoi", this::open)), this::open));
    }

    private static Pages.Card step(String art, String title, String text) {
        return new Pages.Card(art, title, text, "", true, null);
    }

    public void top(Player player) {
        if (onStage(player)) { // the walk off the stage would close the page
            topAfter = player.getUniqueId();
            player.sendActionBar(Text.mm("<white>Topul se deschide dupa ce cobori."));
            return;
        }
        List<ShowBook.Best> best = book.best(today(), 10);
        List<Pages.Card> cards = new ArrayList<>();
        for (ShowBook.Best b : best) {
            cards.add(new Pages.Card(b.art(), cards.size() + 1 + ". " + Text.escape(b.name()), "★".repeat(b.stars()) + " <gray>" + Text.escape(b.song()), b.score() + " din 100", true, null));
        }
        show(player, new Pages.Page("show-top", "Topul zilei", best.isEmpty() ? "Inca nimeni azi. Fii primul!" : "Cele mai bune show-uri de azi pe Arena A.", cards,
                List.of(new Pages.Button("Inapoi", this::open)), this::open));
    }

    private void show(Player player, Pages.Page page) {
        if (!pages.open(player, page)) Pages.CHAT.open(player, page);
    }

    // ------------------------------------------------------------------ the queue and the money

    private void buy(Player player, ShowSpec.Instrument instrument, ShowSpec.Song song) {
        UUID id = player.getUniqueId();
        if (!enabled() || queue.containsKey(id) || show != null && show.player == player) {
            open(player);
            return;
        }
        if (queue.size() >= spec.queueMost()) {
            tell(player, "<yellow>Coada e plina (" + queue.size() + "). Mai incearca dupa urmatorul show.</yellow>");
            return;
        }
        Ticket ticket = new Ticket("scena-" + UUID.randomUUID(), spec.price(), instrument, song);
        if (spec.price() > 0) {
            PointsService.Spend paid = plugin.points().spend(id, spec.price(), ticket.order(), "Show pe scena");
            if (paid.status() != PointsService.SpendStatus.OK) {
                long have = plugin.points().balance(id);
                tell(player, "<#ffd05a>Paza scenei:</#ffd05a> <white>Scena costa " + spec.price() + " " + plugin.points().unit() + ". Iti mai trebuie <#ffd05a>"
                        + Math.max(1, spec.price() - have) + "</#ffd05a>. Strangi la jocuri si la standuri.</white>");
                return;
            }
            book.owe(id, player.getName(), spec.price());
        }
        queue(player, ticket);
    }

    private void queue(Player player, Ticket ticket) {
        queue.put(player.getUniqueId(), ticket);
        plugin.analytics().track("scena.bilet", player.getUniqueId(), Map.of("pret", ticket.price(), "instrument", ticket.instrument().id(), "piesa", ticket.song().track()));
        String busy = busy();
        tell(player, "<white>Esti pe lista, locul <#ffd05a>" + queue.size() + "</#ffd05a>. " + (busy == null ? "Te chemam imediat!" : Text.escape(busy))
                + "</white> <gray>Renunti cu /scena iesi.");
    }

    private void tell(Player player, String text) {
        pages.close(player);
        player.sendMessage(Text.prefixed(text));
    }

    private void leaveQueue(Player player) {
        if (queue.remove(player.getUniqueId()) != null) refund(player.getUniqueId(), "renuntare");
    }

    /** Gives back what somebody paid for a show that did not happen; also to players who are gone. */
    private void refund(UUID id, String why) {
        ShowBook.Owed o = book.settle(id);
        if (o == null) return;
        plugin.points().adjust(id, o.name(), o.price(), "refund:scena, " + why);
        Player player = Bukkit.getPlayer(id);
        if (player != null) player.sendMessage(Text.prefixed("<green>Ai primit inapoi " + o.price() + " " + plugin.points().unit() + ".</green>"));
    }

    // ------------------------------------------------------------------ what a running show asks for

    Wardrobe wardrobe() {
        return wardrobe;
    }

    /** From here on the show counts as delivered. */
    void played(PlayerShow s) {
        book.settle(s.player.getUniqueId());
    }

    int record(Player player, ShowScore.Result result, ShowSpec.Song song) {
        return book.add(today(), new ShowBook.Best(player.getUniqueId(), player.getName(), result.score(), result.stars(), title(song), art(song)));
    }

    /** The player's best score of today. */
    int recordOf(Player player) {
        return book.best(today(), Integer.MAX_VALUE).stream().filter(b -> b.player().equals(player.getUniqueId())).mapToInt(ShowBook.Best::score).findFirst().orElse(0);
    }

    void closed(PlayerShow s, String refund) {
        if (show == s) show = null;
        if (s.player.getUniqueId().equals(topAfter) && plugin.isEnabled()) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (s.player.isOnline()) top(s.player);
            }, 20);
        }
        topAfter = null;
        if (refund == null) book.settle(s.player.getUniqueId());
        else refund(s.player.getUniqueId(), refund);
    }

    /** Draws the player's poster off the main thread and hands over its file under screens/, or null without a face. */
    void poster(Player player, String line, Consumer<String> then) {
        String file = POSTERS + "/" + player.getUniqueId() + "-" + line.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z]", "") + ".png";
        File out = new File(plugin.getDataFolder(), "screens/" + file);
        if (out.exists()) {
            then.accept(file);
            return;
        }
        URL url = player.getPlayerProfile().getTextures().getSkin();
        String name = player.getName();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            boolean done = false;
            try {
                BufferedImage poster = FacePoster.draw(skin(url), name, line, 0xFFFF5FB0);
                java.nio.file.Files.createDirectories(out.getParentFile().toPath());
                done = ImageIO.write(poster, "png", out);
            } catch (IOException | RuntimeException e) {
                plugin.getLogger().log(Level.WARNING, "Nu am putut desena afisul lui " + name, e);
            }
            String result = done ? file : null;
            if (plugin.isEnabled()) Bukkit.getScheduler().runTask(plugin, () -> then.accept(result));
        });
    }

    /** The skin from Mojang's texture server, where every client gets it too; null when there is none. */
    private static BufferedImage skin(URL url) {
        if (url == null || !url.getHost().equals("textures.minecraft.net")) return null;
        try {
            URLConnection connection = url.openConnection();
            connection.setConnectTimeout(3000);
            connection.setReadTimeout(3000);
            try (var in = connection.getInputStream()) {
                BufferedImage skin = ImageIO.read(in);
                return skin != null && skin.getWidth() == 64 ? skin : null;
            }
        } catch (IOException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ commands

    /** {@code /scena urca}. */
    public void climb(Player player) {
        if (show != null && show.player == player) show.climb();
        else player.sendMessage(Text.prefixed("<yellow>Nu e randul tau inca. /scena iti arata locul.</yellow>"));
    }

    /** {@code /scena iesi}: out of the queue, or off the stage. */
    public void leave(Player player) {
        if (show != null && show.player == player) {
            boolean before = show.phase() == PlayerShow.Phase.CALL || show.phase() == PlayerShow.Phase.INTRO;
            show.close(before ? "renuntare" : null);
        } else if (queue.containsKey(player.getUniqueId())) {
            leaveQueue(player);
        } else {
            player.sendMessage(Text.prefixed("<yellow>Nu esti la rand.</yellow>"));
        }
    }

    public List<String> status() {
        if (spec == null) return List.of("<red>yourshow.yml e gresit; vezi consola.</red>");
        List<String> out = new ArrayList<>();
        out.add(enabled() ? "<green>Publicul poate urca pe scena.</green>" : "<yellow>Scena e inchisa pentru public.</yellow>");
        String busy = busy();
        out.add(show != null ? "<white>" + Text.escape(show.player.getName()) + "</white> <gray>" + show.phase().name().toLowerCase(java.util.Locale.ROOT) + ", "
                + Text.escape(title(show.ticket.song())) + "</gray>" : busy == null ? "<gray>Scena e libera.</gray>" : "<gray>" + Text.escape(busy) + "</gray>");
        int i = 1;
        for (var e : queue.entrySet()) {
            Player p = Bukkit.getPlayer(e.getKey());
            out.add("<gray>" + i++ + ".</gray> <white>" + (p == null ? e.getKey() : Text.escape(p.getName())) + "</white> <gray>" + e.getValue().instrument().name() + ", "
                    + Text.escape(title(e.getValue().song())) + "</gray>");
        }
        return out;
    }

    public String enable(boolean on) {
        if (spec == null) return "<red>yourshow.yml e gresit; vezi consola.</red>";
        book.enabled(on);
        if (!on) for (UUID id : List.copyOf(queue.keySet())) {
            queue.remove(id);
            refund(id, "scena s-a inchis");
        }
        return on ? "<green>Publicul poate urca din nou pe scena.</green>" : "<yellow>Scena s-a inchis pentru public; cine era la rand si-a primit punctele. Show-ul de acum se termina singur.</yellow>";
    }

    /** Ends the show that is on; the player gets their points back. */
    public String stop() {
        if (show == null) return "<yellow>Nu e niciun jucator pe scena.</yellow>";
        String name = show.player.getName();
        show.close("oprit de organizatori");
        return "<green>Show-ul lui " + Text.escape(name) + " s-a oprit, punctele s-au intors.</green>";
    }

    /** A free turn, as a prize: first in the queue with the first instrument and song, or those named. */
    public String invite(Player player, String song) {
        if (spec == null) return "<red>yourshow.yml e gresit; vezi consola.</red>";
        if (queue.containsKey(player.getUniqueId()) || show != null && show.player == player) return "<yellow>" + Text.escape(player.getName()) + " e deja la rand.</yellow>";
        ShowSpec.Song s = song == null ? spec.songs().values().iterator().next() : spec.songs().get(song);
        if (s == null) return "<red>Piesa necunoscuta. Piese: " + String.join(", ", spec.songs().keySet()) + "</red>";
        queue(player, new Ticket("scena-" + UUID.randomUUID(), 0, spec.instruments().values().iterator().next(), s));
        return "<green>" + Text.escape(player.getName()) + " e la rand, din partea casei.</green>";
    }

    public List<String> songIds() {
        return spec == null ? List.of() : List.copyOf(spec.songs().keySet());
    }

    // ------------------------------------------------------------------ events

    private boolean onStage(Object who) {
        return show != null && show.dressed() && show.player == who;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(PlayerInteractEvent event) {
        if (!onStage(event.getPlayer()) || event.getAction() == Action.PHYSICAL) return;
        event.setCancelled(true);
        if (event.getHand() == EquipmentSlot.HAND) show.use(event.getPlayer().getInventory().getHeldItemSlot());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClickEntity(PlayerInteractEntityEvent event) {
        if (onStage(event.getPlayer())) {
            event.setCancelled(true);
            if (event.getHand() == EquipmentSlot.HAND) show.use(event.getPlayer().getInventory().getHeldItemSlot());
        } else if (event.getHand() == EquipmentSlot.HAND && plugin.life().is(event.getRightClicked(), MANAGER)) {
            event.setCancelled(true);
            if (show != null && show.player == event.getPlayer() && show.phase() == PlayerShow.Phase.CALL) show.climb();
            else open(event.getPlayer());
        }
    }

    /** On the step behind the DJ console the server takes them for flying; a double jump still has to be just a jump. */
    @EventHandler
    public void onFly(PlayerToggleFlightEvent event) {
        if (event.isFlying() && onStage(event.getPlayer()) && event.getPlayer().getGameMode() != org.bukkit.GameMode.CREATIVE) event.setCancelled(true);
    }

    @EventHandler
    public void onSwing(PlayerAnimationEvent event) {
        if (show != null) show.cheer(event.getPlayer());
    }

    private void keep(Object who, Cancellable event) {
        if (onStage(who)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrop(PlayerDropItemEvent event) {
        keep(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        keep(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInventory(InventoryClickEvent event) {
        keep(event.getWhoClicked(), event);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent event) {
        keep(event.getWhoClicked(), event);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPickup(EntityPickupItemEvent event) {
        keep(event.getEntity(), event);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlace(BlockPlaceEvent event) {
        keep(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBreak(BlockBreakEvent event) {
        keep(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDamage(EntityDamageEvent event) {
        boolean kill = event.getCause() == EntityDamageEvent.DamageCause.KILL || event.getCause() == EntityDamageEvent.DamageCause.VOID;
        if (!kill) keep(event.getEntity(), event);
        if (event instanceof EntityDamageByEntityEvent by) keep(by.getDamager(), event);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDeath(PlayerDeathEvent event) {
        if (!onStage(event.getPlayer())) return;
        event.getDrops().clear();
        event.setKeepInventory(true);
        show.close(show.phase() == PlayerShow.Phase.INTRO ? "accident" : null, true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        if (show != null && show.player == player) {
            boolean before = show.phase() == PlayerShow.Phase.CALL || show.phase() == PlayerShow.Phase.INTRO;
            if (show.phase() != PlayerShow.Phase.CALL) leftTheDeck.add(player.getUniqueId());
            show.close(before ? "deconectare" : null, true);
        }
        leaveQueue(player);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        if (spec != null) ShowKit.sweep(event.getPlayer());
        boolean crashed = wardrobe.restore(event.getPlayer());
        if (crashed) Riser.reset(event.getPlayer());
        if (!leftTheDeck.remove(event.getPlayer().getUniqueId()) && !crashed || spec == null) return;
        plugin.programme().stage(ProgrammeService.MAIN).flatMap(stage -> plugin.zones().anchor(stage.anchor()))
                .ifPresent(anchor -> event.getPlayer().teleport(PlayerShow.landing(anchor, spec)));
    }
}
