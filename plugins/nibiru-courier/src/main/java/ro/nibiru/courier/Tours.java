package ro.nibiru.courier;

import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.Plugin;
import ro.nibiru.core.api.NibiruCoreApi;
import ro.nibiru.core.api.data.PlayerStore;
import ro.nibiru.core.api.path.PathFinder;
import ro.nibiru.core.api.path.Route;
import ro.nibiru.core.api.path.RouteOptions;
import ro.nibiru.core.api.points.PointsBank;
import ro.nibiru.courier.Config.Address;
import ro.nibiru.courier.Config.TourType;

import java.io.IOException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Everybody who is on a tour: hands out parcels, shows the way, notices the delivery and pays at the end. Runs on the
 * main thread, only the routes are looked up elsewhere.
 */
final class Tours implements Listener {

    private static final ZoneId ZONE = ZoneId.of("Europe/Bucharest");
    private static final double CLICK = 4.5, STRAY = 5, GREET = 14, TELEPORT = 8, FLOOR = 2.4;
    private static final int REMEMBER = 6;

    enum End {DONE, STOPPED, CLOCK, BROKEN, TOO_LONG, CLOSED}

    private final Plugin plugin;
    private final NibiruCoreApi api;
    private final Config config;
    private final World world;
    private final People people;
    private final Gear gear;
    private final Best best;
    private final PlayerStore store;
    private final Color trail, light;
    private final Random random = new Random();
    private final Map<UUID, Job> jobs = new HashMap<>();
    private final Set<UUID> starting = new HashSet<>();
    private final Map<UUID, Deque<String>> recent = new HashMap<>();
    /** Filled by the check; until then everybody counts as reachable. */
    private final Set<String> closed = new HashSet<>(), rough = new HashSet<>();
    private long now;

    Tours(Plugin plugin, NibiruCoreApi api, Config config, World world, People people, Gear gear, Best best) {
        this.plugin = plugin;
        this.api = api;
        this.config = config;
        this.world = world;
        this.people = people;
        this.gear = gear;
        this.best = best;
        this.store = api.playerData().namespace("courier");
        this.trail = paint(config.trail(), 0xff7a1a);
        this.light = paint(config.trailLight(), 0xffe14a);
    }

    private static Color paint(String hex, int otherwise) {
        TextColor c = TextColor.fromHexString(hex);
        return Color.fromRGB(c == null ? otherwise : c.value());
    }

    // ---- starting -------------------------------------------------------------------------------------------------

    Optional<Job> of(Player player) {
        return Optional.ofNullable(jobs.get(player.getUniqueId()));
    }

    Collection<Job> all() {
        return List.copyOf(jobs.values());
    }

    int leftToday(UUID player, TourType tour) {
        return Math.max(0, tour.daily() - doneToday(player, tour));
    }

    private int doneToday(UUID player, TourType tour) {
        String[] v = store.getString(player, "daily." + tour.id(), "").split("/");
        return v.length == 2 && v[0].equals(today().toString()) ? Integer.parseInt(v[1]) : 0;
    }

    LocalDate today() {
        return api.clock().now().atZone(ZONE).toLocalDate();
    }

    void mark(String address, boolean reachable, boolean gentle) {
        if (reachable) closed.remove(address);
        else closed.add(address);
        if (gentle) rough.remove(address);
        else rough.add(address);
    }

    /** @param only addresses to visit in this order, for tests; empty to let the game choose */
    void start(Player player, TourType tour, List<Address> only) {
        UUID id = player.getUniqueId();
        if (jobs.containsKey(id)) {
            tell(player, "<gray>Ai deja o tura. Termina intai coletele din rucsac!");
            return;
        }
        if (player.getWorld() != world || PathFinder.find().isEmpty()) {
            tell(player, "<gray>Azi nu se livreaza nimic. Incearca mai tarziu.");
            return;
        }
        if (!starting.add(id)) return;
        player.sendActionBar(Text.mm("<gray>Se incarca rucsacul..."));
        plan(player, tour, only, 4, Set.of()).thenAccept(plan -> {
            starting.remove(id);
            if (!player.isOnline() || jobs.containsKey(id) || !plugin.isEnabled()) return;
            if (plan == null) {
                tell(player, "<gray>Nimeni nu asteapta un colet acum. Incearca peste un minut.");
                return;
            }
            begin(player, tour, plan);
        });
    }

    private record Plan(List<Address> stops, List<Route> legs) {
    }

    /** Chooses the stops and walks the whole tour on paper, so nobody is sent where they can't get. Null if it fails. */
    private CompletableFuture<Plan> plan(Player player, TourType tour, List<Address> only, int tries, Set<String> not) {
        List<Address> stops = only;
        if (only.isEmpty()) {
            List<Address> open = config.addresses().values().stream().filter(a -> !closed.contains(a.id()) && !not.contains(a.id())
                    && (tour.fragile() == 0 || !rough.contains(a.id()))).toList();
            Location l = player.getLocation();
            stops = Planner.pick(tour, new Config.Spot(l.getX(), l.getY(), l.getZ(), 0), open,
                    recent.getOrDefault(player.getUniqueId(), new ArrayDeque<>()), random);
            if (stops.size() < tour.parcels()) return CompletableFuture.completedFuture(null);
        }
        List<Address> chosen = stops;
        List<CompletableFuture<Route>> legs = new ArrayList<>();
        Location from = player.getLocation();
        for (Address a : chosen) {
            Location to = where(a);
            legs.add(look(from, to, tour));
            from = to;
        }
        return CompletableFuture.allOf(legs.toArray(CompletableFuture[]::new)).thenCompose(x -> {
            List<Route> routes = legs.stream().map(CompletableFuture::join).toList();
            for (int i = 0; i < routes.size(); i++) {
                if (routes.get(i).found()) continue;
                Address bad = chosen.get(i);
                plugin.getLogger().info("No way to " + bad.id() + " for " + tour.id() + " (" + routes.get(i).status() + ")");
                if (tries <= 1 || !only.isEmpty()) return CompletableFuture.completedFuture(null);
                Set<String> skip = new HashSet<>(not);
                skip.add(bad.id());
                return plan(player, tour, only, tries - 1, skip);
            }
            return CompletableFuture.completedFuture(new Plan(chosen, routes));
        });
    }

    CompletableFuture<Route> look(Location from, Location to, TourType tour) {
        RouteOptions options = RouteOptions.DEFAULT.withReach(2.2).withGentle(tour != null && tour.fragile() > 0);
        return PathFinder.find().map(p -> p.route(from, to, options)).orElseGet(() ->
                CompletableFuture.completedFuture(new Route(Route.Status.TIMED_OUT, List.of(), 0, Duration.ZERO)));
    }

    Location where(Address a) {
        return new Location(world, a.at().x(), a.at().y(), a.at().z());
    }

    private void begin(Player player, TourType tour, Plan plan) {
        double metres = plan.legs().stream().mapToDouble(Route::length).sum();
        long clock = tour.express() ? Math.round(20 * (metres / tour.clockSpeed() + tour.clockSpare() * plan.stops().size())) : 0;
        Job job = new Job(player.getUniqueId(), player.getName(), tour, plan.stops(),
                new Pay(tour, config.rules().walkSpeed(), config.rules().comboMax()), clock, now);
        jobs.put(job.player, job);
        gear.wear(player);
        adopt(job, plan.legs().getFirst());
        marker(player, job);

        tell(player, color("<b>" + tour.name() + "</b>") + " <gray>• " + Text.parcels(tour.parcels()) + ", cam " + Math.round(metres) + " m");
        if (tour.express()) tell(player, "<gray>Ai <white>" + Text.clock(clock / 20.0) + "</white> pentru toate. Alearga!");
        if (tour.fragile() > 0) tell(player, "<gray>Fara sarituri si fara cazaturi: la <white>" + tour.fragile() + " lovituri</white> se sparge.");
        if (leftToday(job.player, tour) == 0) tell(player, "<gray>Ai luat deja punctele de azi la tura asta. Acum livrezi de placere.");
        else tell(player, "<gray>Mers repede = bacsis si combo. Teleportul si zborul anuleaza bacsisul.");
        title(player, color("Livreaza!"), "<gray>Urmeaza scanteile pana la <white>" + job.next().name(), 40);
        sound(player, "item.armor.equip_leather", 1, 0.9f);
        sound(player, "block.note_block.pling", 0.6f, 1.4f);
        api.telemetry().track("courier.start", job.player, Map.of("tour", tour.id(), "metres", Math.round(metres)));
    }

    // ---- the way --------------------------------------------------------------------------------------------------

    private void adopt(Job job, Route route) {
        job.route = route;
        job.at = 0;
        job.strayedAt = 0;
        job.lost = false;
        job.routedAt = now;
        if (job.legMetres <= 0) {
            job.legMetres = route.length();
            job.metres += route.length();
        }
    }

    /** Looks for the way from where the player is now. The old trail stays until the new one is there. */
    private void seek(Player player, Job job) {
        if (job.seeking) return;
        job.seeking = true;
        job.routedAt = now;
        int stop = job.stop;
        Location from = player.getLocation(), to = where(job.next());
        // A fragile parcel may have ended up where every way out has a step: then any way is better than none.
        look(from, to, job.tour).thenCompose(r -> r.found() || job.tour.fragile() == 0
                ? CompletableFuture.completedFuture(r) : look(from, to, null)).thenAccept(route -> {
            job.seeking = false;
            if (jobs.get(job.player) != job || job.stop != stop) return;
            if (route.found()) adopt(job, route);
            else {
                // In the air, in the pool, on a ride: keep what there is and ask again in a moment.
                job.lost = job.route == null || job.strayedAt > 0;
            }
        });
    }

    /** Near the line, and on the same floor: upstairs the way may run right under one's feet. */
    static boolean on(Route route, Route.Spot spot, double y) {
        return spot.offset() <= STRAY && Math.abs(route.at(spot.at()).y() - y) <= FLOOR;
    }

    private void follow(Player player, Job job) {
        Location l = player.getLocation();
        if (job.route == null) {
            if (now - job.routedAt > 30) seek(player, job);
            return;
        }
        Route.Spot spot = job.route.nearest(l.getX(), l.getY(), l.getZ(), job.at - 4, job.at + 14);
        if (!on(job.route, spot, l.getY())) spot = job.route.nearest(l.getX(), l.getY(), l.getZ());
        if (on(job.route, spot, l.getY())) {
            job.at = spot.at();
            job.strayedAt = 0;
            job.lost = false;
            // Doors, crowds and building sites change: look again now and then on a long way.
            if (now - job.routedAt > 900) seek(player, job);
        } else {
            if (job.strayedAt == 0) job.strayedAt = now;
            if (now - job.strayedAt > 14 && now - job.routedAt > 50) seek(player, job);
        }
    }

    // ---- every two ticks -----------------------------------------------------------------------------------------

    void tick() {
        now += 2;
        for (Job job : all()) {
            Player player = Bukkit.getPlayer(job.player);
            if (job.away() || player == null) {
                if (job.away() && now - job.awaySince > config.rules().reconnectMinutes() * 1200L) end(job, End.STOPPED);
                continue;
            }
            if (player.getGameMode() == GameMode.SPECTATOR) {
                hold(player, job);
                continue;
            }
            if (now - job.startedAt > config.rules().tourMinutes() * 1200L) {
                end(job, End.TOO_LONG);
                continue;
            }
            if (job.clock > 0 && now - job.startedAt >= job.clock) {
                end(job, End.CLOCK);
                continue;
            }
            if (player.isDead()) continue;
            if (player.getWorld() != world) {
                if (now % 40 == 0) player.sendActionBar(Text.mm("<gray>Coletele se livreaza doar in statiune. Intoarce-te!"));
                continue;
            }
            if (flying(player, job)) cancelBonus(player, job, "Curierii merg pe jos! Fara bacsis la tura asta.");
            if (job.tour.fragile() > 0 && fell(player, job)) continue;
            double near = player.getLocation().distance(where(job.next()));
            if (near <= config.rules().deliverDistance()) {
                deliver(player, job);
                continue;
            }
            if (!job.greeted && near < GREET) {
                job.greeted = true;
                people.say(job.next().id(), job.next().call());
            }
            if (now % 4 == 0) follow(player, job);
            if (now % Trail.BEAT == 0 && job.route != null) Trail.draw(player, job.route, job.at, now / Trail.BEAT, trail, light);
            if (now % 10 == 0) {
                marker(player, job);
                bar(player, job);
            }
            if (now % 40 == 0) gear.wear(player);
        }
    }

    /** A zone intro or a cinematic flies the player around: the clocks stop and the tour waits where it was. */
    private void hold(Player player, Job job) {
        if (now - job.heldAt > 4) {
            gear.takeOff(player);
            unmark(job);
        }
        job.heldAt = now;
        job.startedAt += 2;
        job.legSince += 2;
        job.flewAt = 0;
        job.peak = Double.NEGATIVE_INFINITY;
    }

    private void bar(Player player, Job job) {
        double left = job.left();
        String way = job.lost ? "<yellow>intoarce-te pe alee" : left < 0 ? "<gray>..." : "<white>" + Math.round(left) + " m";
        String time;
        if (job.clock > 0) {
            double s = (job.clock - (now - job.startedAt)) / 20.0;
            time = (s < 15 ? "<red>" : "<white>") + Text.clock(s);
        } else time = "<white>" + Text.clock((now - job.legSince) / 20.0);
        StringBuilder b = new StringBuilder(color("<b>" + job.next().name() + "</b>")).append(" <dark_gray>• ").append(way)
                .append(" <dark_gray>• ").append(time).append(" <dark_gray>• <gray>colet <white>").append(job.stop + 1).append("</white>/")
                .append(job.stops.size());
        if (job.pay.combo > 1) b.append(" <dark_gray>• <gold>combo x").append(job.pay.combo);
        if (job.tour.fragile() > 0) b.append(" <dark_gray>• <aqua>").append("♥".repeat(job.tour.fragile() - job.knocks))
                .append("<dark_gray>").append("♥".repeat(job.knocks));
        player.sendActionBar(Text.mm(b.toString()));
    }

    /** The arrow over the person's head, only for this courier, seen through walls. */
    private void marker(Player player, Job job) {
        Location at = where(job.next()).add(0, 3.1, 0);
        double d = player.getLocation().distance(at);
        boolean wanted = d < 120 && at.getWorld().isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4);
        if (job.marker != null && (!wanted || !job.marker.isValid())) unmark(job);
        if (!wanted) return;
        if (job.marker == null) {
            job.marker = world.spawn(at, TextDisplay.class, m -> {
                m.setPersistent(false);
                m.setVisibleByDefault(false);
                m.setBillboard(Display.Billboard.CENTER);
                m.setSeeThrough(true);
                m.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                m.setBrightness(new Display.Brightness(15, 15));
                m.setViewRange(3);
                m.setTeleportDuration(0);
            });
            player.showEntity(plugin, job.marker);
        }
        // Grows with the distance, so it stays readable from far away.
        People.scale(job.marker, (float) Math.clamp(d / 12, 1.1, 6));
        job.marker.text(Text.mm(d < 9 ? color("<b>▼</b>") : "<white>" + job.next().name() + " <gray>" + Math.round(d) + " m\n" + color("<b>▼</b>")));
    }

    private static void unmark(Job job) {
        if (job.marker != null) job.marker.remove();
        job.marker = null;
    }

    // ---- delivering ----------------------------------------------------------------------------------------------

    /** A click on somebody. */
    void clicked(Player player, String person) {
        Job job = jobs.get(player.getUniqueId());
        if (job != null && job.next().id().equals(person) && player.getLocation().distance(where(job.next())) <= CLICK) deliver(player, job);
        else people.say(person, job != null ? "Coletul asta nu e al meu. Urmeaza scanteile!" : "Inca astept coletul. Esti tu curierul?");
    }

    /** Where the parcel is put down: next to the person, on the courier's side but out from under their feet. */
    private static Location beside(Location person, Location courier) {
        var to = courier.toVector().subtract(person.toVector()).setY(0);
        if (to.lengthSquared() < 0.01) to = person.getDirection().setY(0);
        to.normalize();
        for (double turn : new double[] {70, -70, 110, -110}) {
            Location l = person.clone().add(to.clone().rotateAroundY(Math.toRadians(turn)));
            if (l.getBlock().isPassable() && !l.clone().subtract(0, 0.1, 0).getBlock().isPassable()) return l;
        }
        return person.clone().add(to.multiply(0.9));
    }

    private void deliver(Player player, Job job) {
        Address a = job.next();
        double seconds = (now - job.legSince) / 20.0;
        int combo = job.pay.combo;
        int tip = job.pay.deliver(job.legMetres, seconds);
        boolean quick = job.pay.combo > combo;
        people.say(a.id(), quick || !job.pay.bonus() ? a.thanks() : a.late());
        people.cheer(a.id(), quick);
        Location floor = beside(where(a), player.getLocation());
        gear.parcel(job.tour.size(), floor, world.getNearbyPlayers(floor, 48), 60);
        unmark(job);
        job.stop++;
        sound(player, "entity.experience_orb.pickup", 1, 1);
        sound(player, "block.note_block.bell", 0.8f, Math.min(2, 1 + job.pay.combo * 0.15f));
        String extra = (tip > 0 ? " <gold>+" + tip + " bacsis" : "") + (job.pay.combo > 1 ? " <gold>combo x" + job.pay.combo : "");
        tell(player, "<green>Livrat</green> <gray>la <white>" + a.name() + "</white> in " + Text.clock(seconds) + "." + extra);
        api.telemetry().track("courier.delivery", job.player, Map.of("tour", job.tour.id(), "address", a.id(),
                "metres", Math.round(job.legMetres), "seconds", Math.round(seconds)));
        Deque<String> seen = recent.computeIfAbsent(job.player, k -> new ArrayDeque<>());
        seen.addLast(a.id());
        while (seen.size() > REMEMBER) seen.removeFirst();
        if (job.stop >= job.stops.size()) {
            end(job, End.DONE);
            return;
        }
        job.greeted = false;
        job.legSince = now;
        job.route = null;
        job.legMetres = 0;
        job.seeking = false;
        seek(player, job);
        title(player, "<green>Livrat!", color(job.next().name()) + " <gray>• " + job.next().place(), 30);
    }

    void stop(Player player) {
        of(player).ifPresentOrElse(j -> end(j, End.STOPPED), () -> tell(player, "<gray>Nu ai nicio tura acum."));
    }

    private void end(Job job, End how) {
        if (!jobs.remove(job.player, job)) return;
        unmark(job);
        Player player = Bukkit.getPlayer(job.player);
        int worth = job.pay.total(), paid = 0;
        boolean free = leftToday(job.player, job.tour) == 0;
        if (job.pay.delivered > 0 && !free) {
            store.set(job.player, "daily." + job.tour.id(), today() + "/" + (doneToday(job.player, job.tour) + 1));
            if (player == null) store.increment(job.player, "owed", worth);
            else paid = pay(player, worth, job.tour);
        }
        double seconds = (now - job.startedAt) / 20.0;
        api.telemetry().track("courier.finish", job.player, Map.of("tour", job.tour.id(), "end", how.name().toLowerCase(java.util.Locale.ROOT),
                "delivered", job.pay.delivered, "points", paid, "seconds", Math.round(seconds), "on_foot", job.pay.bonus()));
        if (player == null) return;
        gear.takeOff(player);
        player.sendActionBar(Text.mm(""));
        // Titles are huge on a small screen: one or two short words.
        String title = switch (how) {
            case DONE -> "<green>Livrat!";
            case STOPPED, TOO_LONG, CLOSED -> "<gray>Gata!";
            case CLOCK -> "<red>Prea tarziu!";
            case BROKEN -> "<red>Cling!";
        };
        String line = switch (how) {
            case DONE -> "<green><b>Tura gata!</b></green>";
            case STOPPED -> "<gray>Ai renuntat la tura.";
            case CLOCK -> "<red>A expirat cronometrul!</red>";
            case BROKEN -> "<red>Coletul fragil s-a spart.</red>";
            case TOO_LONG -> "<gray>S-a terminat programul de azi.";
            case CLOSED -> "<gray>Depozitul face o pauza scurta.";
        };
        String count = "<gray>Colete livrate: <white>" + job.pay.delivered + " din " + job.stops.size() + "</white>";
        tell(player, line + " " + count + (how == End.DONE ? ", " + Math.round(job.metres) + " m in " + Text.clock(seconds) : ""));
        String unit = PointsBank.find().map(PointsBank::unit).orElse("puncte");
        if (paid > 0) tell(player, "<gold>+" + paid + " " + unit + "</gold>" + (job.pay.tips + job.pay.comboPoints > 0
                ? " <gray>(din care " + job.pay.tips + " bacsis, " + job.pay.comboPoints + " combo)" : ""));
        else if (job.pay.delivered > 0) tell(player, free ? "<gray>Punctele de azi la tura asta sunt luate. Revino maine!"
                : "<gray>Ai atins limita de puncte pe azi.");
        title(player, title, paid > 0 ? "<gold>+" + paid + " " + unit : count, 50);
        sound(player, how == End.DONE ? "ui.toast.challenge_complete" : how == End.BROKEN ? "block.glass.break" : "block.note_block.bass",
                how == End.DONE ? 0.5f : 1, 1);
        if (how == End.DONE && job.pay.bonus()) record(player, job, seconds);
    }

    private int pay(Player player, int worth, TourType tour) {
        return PointsBank.find().map(b -> b.award(player, worth, "courier." + tour.id(), "Livrari " + config.brand())).orElse(0);
    }

    private void record(Player player, Job job, double seconds) {
        try {
            Best.Entry e = new Best.Entry(job.player.toString(), job.name, seconds, job.metres);
            int place = best.add(job.tour.id(), e, today());
            if (place > 0) tell(player, color("Locul " + place + " azi") + " <gray>la " + job.tour.name() + ": <white>"
                    + String.format(java.util.Locale.ROOT, "%.1f", e.kmh()) + " km/h");
        } catch (IOException e) {
            plugin.getLogger().warning("Best times not saved: " + e);
        }
    }

    void close() {
        for (Job job : all()) end(job, End.CLOSED);
        for (Player p : Bukkit.getOnlinePlayers()) gear.takeOff(p);
    }

    // ---- what can go wrong on the way ------------------------------------------------------------------------------

    private void cancelBonus(Player player, Job job, String why) {
        if (!job.pay.cancelBonus()) return;
        tell(player, "<yellow>" + why);
        plugin.getLogger().info(job.name + " lost the tip (" + job.tour.id() + "): " + why + " flying=" + player.isFlying()
                + " gliding=" + player.isGliding() + " mode=" + player.getGameMode());
    }

    private boolean flying(Player player, Job job) {
        if (!player.isFlying() && !player.isGliding()) {
            job.flewAt = 0;
            return false;
        }
        if (job.flewAt == 0) job.flewAt = now;
        return now - job.flewAt > 20;
    }

    /** Counts hard landings for a fragile parcel. The server has fall damage off, so this looks at the height itself. */
    @SuppressWarnings("deprecation")
    private boolean fell(Player player, Job job) {
        double y = player.getLocation().getY();
        if (!player.isOnGround() && player.getVehicle() == null && !player.isFlying()) {
            job.peak = Math.max(job.peak, y);
            return false;
        }
        double drop = job.peak - y;
        job.peak = y;
        return drop >= 1.6 && knock(player, job, drop >= 3 ? 2 : 1); // a jump is 1.25 high and counted already
    }

    /** @return whether the parcel is broken and the tour over */
    private boolean knock(Player player, Job job, int hits) {
        job.knocks = Math.min(job.tour.fragile(), job.knocks + hits);
        if (job.knocks >= job.tour.fragile()) {
            end(job, End.BROKEN);
            return true;
        }
        sound(player, "block.glass.hit", 1, 0.8f);
        title(player, "", "<yellow>Cling! <gray>Mai tine " + (job.tour.fragile() - job.knocks == 1 ? "o lovitura" : job.tour.fragile() - job.knocks + " lovituri"), 20);
        bar(player, job);
        return false;
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onJump(PlayerJumpEvent event) {
        Job job = jobs.get(event.getPlayer().getUniqueId());
        if (job != null && job.tour.fragile() > 0) knock(event.getPlayer(), job, 1);
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onTeleport(PlayerTeleportEvent event) {
        Job job = jobs.get(event.getPlayer().getUniqueId());
        if (job == null || job.away()) return;
        job.peak = Double.NEGATIVE_INFINITY;
        // The camera of a cinematic, and the way back from it.
        if (event.getPlayer().getGameMode() == GameMode.SPECTATOR || now - job.heldAt < 20) return;
        // UNKNOWN is the server pulling a lagging player back, DISMOUNT the end of a ride: nobody chose those.
        if (event.getCause() == PlayerTeleportEvent.TeleportCause.UNKNOWN || event.getCause() == PlayerTeleportEvent.TeleportCause.DISMOUNT) return;
        if (event.getFrom().getWorld() == event.getTo().getWorld() && event.getFrom().distance(event.getTo()) <= TELEPORT) return;
        cancelBonus(event.getPlayer(), job, "Teleport? Coletul ajunge, dar fara bacsis.");
        later(event.getPlayer(), job);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getPlayer();
        Job job = jobs.get(player.getUniqueId());
        if (job == null) return;
        gear.takeOff(player);
        if (job.tour.fragile() > 0) end(job, End.BROKEN);
        else cancelBonus(player, job, "Ai scapat coletul, dar e intreg. Tura continua fara bacsis.");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        Job job = jobs.get(event.getPlayer().getUniqueId());
        if (job != null) later(event.getPlayer(), job);
    }

    /** Once the player is where they are going: the way from there, and the backpack again. */
    private void later(Player player, Job job) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (jobs.get(job.player) != job || !player.isOnline() || player.getWorld() != world) return;
            job.route = null;
            job.seeking = false;
            gear.takeOff(player);
            gear.wear(player);
            seek(player, job);
        }, 5);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Job job = jobs.get(event.getPlayer().getUniqueId());
        gear.takeOff(event.getPlayer());
        if (job == null) return;
        unmark(job);
        job.awaySince = now;
        job.pay.cancelBonus();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Job job = jobs.get(player.getUniqueId());
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            int owed = store.getInt(player.getUniqueId(), "owed", 0);
            if (owed > 0 && PointsBank.find().isPresent()) {
                store.remove(player.getUniqueId(), "owed");
                int got = PointsBank.find().get().award(player, owed, "courier.owed", "Livrari " + config.brand());
                if (got > 0) tell(player, "<gold>+" + got + "</gold> <gray>pentru coletele livrate data trecuta.");
            }
            if (job == null || jobs.get(job.player) != job) return;
            job.awaySince = 0;
            job.peak = Double.NEGATIVE_INFINITY;
            tell(player, "<gray>Bine ai revenit! Coletele sunt tot in rucsac, bacsisul a plecat.");
            later(player, job);
        }, 40);
    }

    // ---- small helpers -------------------------------------------------------------------------------------------

    String color(String s) {
        return "<" + config.color() + ">" + s + "</" + config.color() + ">";
    }

    void tell(Player player, String line) {
        player.sendMessage(Text.mm(color("<b>" + config.brand() + "</b>") + " <dark_gray>» " + line));
    }

    private static void title(Player player, String title, String sub, int ticks) {
        player.showTitle(Title.title(Text.mm(title), Text.mm(sub),
                Title.Times.times(Duration.ofMillis(150), Duration.ofMillis(ticks * 50L), Duration.ofMillis(400))));
    }

    private static void sound(Player player, String key, float volume, float pitch) {
        player.playSound(player.getLocation(), "minecraft:" + key, volume, pitch);
    }
}
