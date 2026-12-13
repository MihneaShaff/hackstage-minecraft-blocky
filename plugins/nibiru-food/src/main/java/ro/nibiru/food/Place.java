package ro.nibiru.food;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;

/**
 * One open restaurant: its orders, staff, guests, chairs and everything on the tables. Orders go on while nobody is
 * near; people and props exist only while a player is.
 */
final class Place {

    enum What { KIOSK, STAND, PASS, TABLE, SEAT }

    /** Something a player can click. */
    record Hit(What what, Layout.Table table, int seat) {}

    private static final class Job {
        final Order order;
        final boolean clear;
        int stage;
        double until;

        Job(Order order, boolean clear) {
            this.order = order;
            this.clear = clear;
        }
    }

    private static final class Worker {
        final Npc npc;
        final Layout.Spot home;
        Job job;

        Worker(Npc npc, Layout.Spot home) {
            this.npc = npc;
            this.home = home;
        }
    }

    private static final class Meal {
        Prop tray, locator;
        final List<TextDisplay> labels = new ArrayList<>(2);
        final List<Prop> dishes = new ArrayList<>();
    }

    private static final class Guest {
        Npc npc;
        int stage, bites;
        double until;
        Layout.Table table;
        int seat;
        Order order;
        Layout.Spot kiosk;
    }

    private record Sitter(UUID player, ItemDisplay chair, Layout.Table table, int seat) {}

    static final Prop.Shape TRAY = new Prop.Shape(.7, .62, .8, .4, false), DISH = new Prop.Shape(.8, .36, .36, .2, true),
            LOCATOR = new Prop.Shape(.75, .42, .42, .21, true);

    final FoodModule m;
    final Menu.Restaurant r;
    final Layout.Site site;
    final World world;
    final Grid grid;
    final List<Order> orders = new ArrayList<>();
    List<Player> people = List.of();
    boolean active;

    private final Map<Order, Meal> meals = new HashMap<>();
    private final List<Worker> staff = new ArrayList<>();
    private final List<Guest> guests = new ArrayList<>();
    private final Map<UUID, Hit> hits = new HashMap<>();
    private final Map<Layout.Table, List<UUID>> tableHits = new HashMap<>();
    /** Players who hold a dish: click boxes are hidden from them. */
    private final java.util.Set<UUID> eaters = new java.util.HashSet<>();
    private final Map<UUID, Sitter> sitters = new HashMap<>();
    private final Map<Long, List<Double>> furniture = new HashMap<>();
    private final Map<Layout.Table, Double> avoid = new HashMap<>();
    private final List<TextDisplay> signs = new ArrayList<>();
    private TextDisplay board;
    private String boardText = "";
    private int number = ThreadLocalRandom.current().nextInt(10, 60);
    private double nextSlow, nextForget, nextGuest;

    Place(FoodModule m, Menu.Restaurant r, Layout.Site site, World world) {
        this.m = m;
        this.r = r;
        this.site = site;
        this.world = world;
        this.grid = new Grid(new WorldSpace(world, false));
        for (Layout.Table t : site.tables()) {
            for (double ox : new double[]{-.35, .35}) for (double oz : new double[]{-.35, .35})
                furniture(t.at().x() + ox, t.at().y() - 1, t.at().z() + oz);
            for (Layout.Spot s : t.seats()) furniture(s.x(), Math.floor(s.y() + .01), s.z());
        }
    }

    private void furniture(double x, double floor, double z) {
        furniture.computeIfAbsent(key((int) Math.floor(x), (int) Math.floor(z)), k -> new ArrayList<>()).add(floor);
    }

    private static long key(int x, int z) {
        return (long) x << 32 ^ z & 0xffffffffL;
    }

    static boolean doorway(Material type) {
        return type.name().endsWith("_DOOR") || type.name().endsWith("_FENCE_GATE");
    }

    /** Never over tables and chairs, rather around people. */
    Grid.Cost cost(Npc who) {
        return (x, h, z) -> {
            var floors = furniture.get(key(x, z));
            if (floors != null) for (double f : floors) if (Math.abs(f - h) < 1.3) return Double.POSITIVE_INFINITY;
            double cost = 0;
            if (who == null) return cost;
            for (Player p : people) {
                var at = p.getLocation();
                if (at.getBlockX() == x && at.getBlockZ() == z && Math.abs(at.getY() - h) < 1.5) cost += 6;
            }
            for (Worker w : staff) cost += standing(w.npc, who, x, h, z);
            for (Guest g : guests) cost += standing(g.npc, who, x, h, z);
            return cost;
        };
    }

    private static double standing(Npc npc, Npc who, int x, double h, int z) {
        return npc != who && !npc.walking() && Math.floor(npc.x) == x && Math.floor(npc.z) == z && Math.abs(npc.y - h) < 1.5 ? 4 : 0;
    }

    Location at(Layout.Spot s) {
        return new Location(world, s.x(), s.y(), s.z(), s.yaw(), 0);
    }

    // ------------------------------------------------------------------ every tick

    void tick(double now, double dt) {
        people = world.getPlayers().stream().filter(p -> {
            var l = p.getLocation();
            return site.near(l.getX(), l.getY(), l.getZ(), 5);
        }).toList();
        boolean slow = now >= nextSlow;
        if (slow) {
            nextSlow = now + .5;
            presence(now);
            if (now > nextForget) {
                nextForget = now + 20;
                grid.forget();
            }
        }
        for (Order o : List.copyOf(orders)) progress(o, now, slow);
        if (!active) return;
        for (Worker w : staff) {
            w.npc.tick(now, dt);
            work(w, now);
        }
        for (Guest g : List.copyOf(guests)) {
            g.npc.tick(now, dt);
            visit(g, now);
        }
        if (slow) {
            hits();
            board();
            meals.values().forEach(meal -> {
                if (meal.tray != null) meal.tray.refresh();
                if (meal.locator != null) meal.locator.refresh();
                meal.dishes.forEach(Prop::refresh);
            });
            staff.forEach(w -> w.npc.carrying.forEach(Prop::refresh));
        }
    }

    private void presence(double now) {
        double view = m.menu().settings().view();
        boolean wanted = world.getPlayers().stream().anyMatch(p -> {
            var l = p.getLocation();
            return site.near(l.getX(), l.getY(), l.getZ(), active ? view + 6 : view);
        }) && world.isChunkLoaded((int) Math.floor(site.pass().x()) >> 4, (int) Math.floor(site.pass().z()) >> 4);
        if (wanted && !active) open(now);
        else if (!wanted && active) shut();
        if (!active) return;
        for (int i = 0; i < staff.size(); i++) if (!staff.get(i).npc.valid()) {   // removed by /kill or a chunk reload
            var old = staff.get(i);
            old.npc.remove();
            if (old.job != null && !old.job.clear && old.job.order.step() == Order.Step.SERVING) old.job.order.to(Order.Step.READY);
            staff.set(i, worker(i));
        }
        for (Guest g : List.copyOf(guests)) if (!g.npc.valid()) leave(g);
        if (now > nextGuest && guests.size() < m.menu().settings().guests()) {
            nextGuest = now + ThreadLocalRandom.current().nextDouble(5, 11);
            welcome(now, false);
        }
    }

    private void open(double now) {
        active = true;
        grid.forget();
        for (int i = 0; i < site.staff().size(); i++) staff.add(worker(i));
        for (Layout.Spot k : site.kiosks()) {
            hit(m.thing(k, "food_kiosk"), 1.05f, 2.3f, new Hit(What.KIOSK, null, 0));
            signs.add(sign(m.thing(k, "food_kiosk").up(2.75), "<" + r.ink() + "><b>COMANDA AICI</b>", .7f, true));
        }
        if (site.locators() != null) {
            var stand = m.thing(site.locators(), "food_numbers");
            hit(stand.up(site.locators().y() - stand.y()), 1.1f, 2, new Hit(What.STAND, null, 0));
        }
        // No click box over the pass: the staff hand the tray over (FoodModule), or a click on the counter block.
        board = sign(site.screen() != null ? site.screen() : site.pass().up(2.5), "", site.screen() != null ? 1 : .8f, site.screen() == null);
        boardText = "";
        for (Order o : orders) if (o.table != null) locator(o);
        int seated = Math.max(1, m.menu().settings().guests() / 2);
        for (int i = 0; i < seated && i < m.menu().settings().guests(); i++) welcome(now, true);
        nextGuest = now + 1;
    }

    private Worker worker(int i) {
        Layout.Spot home = site.staff().get(i);
        var skins = r.staff().isEmpty() ? List.of("waiter_1") : r.staff();
        var npc = new Npc(m, this, skins.get(i % skins.size()), home, null);
        npc.uniform(r.color());
        return new Worker(npc, home);
    }

    /** Nobody is near: people and things go, unserved orders stay. */
    void shut() {
        active = false;
        for (Guest g : List.copyOf(guests)) leave(g);
        for (Worker w : staff) {
            if (w.job != null && !w.job.clear && w.job.order.step() == Order.Step.SERVING) w.job.order.to(Order.Step.READY);
            w.npc.remove();
        }
        staff.clear();
        for (UUID id : List.copyOf(sitters.keySet())) stand(id);
        for (Order o : List.copyOf(orders)) if (!o.owed()) purge(o);
        meals.values().forEach(Place::remove);
        meals.clear();
        for (UUID id : hits.keySet()) {
            var e = world.getEntity(id);
            if (e != null) e.remove();
        }
        hits.clear();
        tableHits.clear();
        eaters.clear();
        signs.forEach(TextDisplay::remove);
        signs.clear();
        if (board != null) board.remove();
        board = null;
    }

    // ------------------------------------------------------------------ orders

    Order accept(Player p, List<Order.Line> lines, int price, boolean free, double now) {
        var s = m.menu().settings();
        double cook = ThreadLocalRandom.current().nextDouble(s.cookMin(), s.cookMax() + .01);
        number = number % 99 + 1;
        var order = new Order(number, r, p == null ? null : p.getUniqueId(), p == null ? "" : p.getName(), lines, price, free, now, now + cook);
        orders.add(order);
        return order;
    }

    boolean full() {
        return orders.stream().filter(o -> o.player != null && o.owed()).count() >= m.menu().settings().maxOrders();
    }

    private void progress(Order o, double now, boolean slow) {
        Player p = o.player == null ? null : org.bukkit.Bukkit.getPlayer(o.player);
        switch (o.step()) {
            case COOKING -> {
                if (p != null && slow) stand(o, p);
                if (now < o.readyAt) return;
                o.to(Order.Step.READY);
                o.readySince = now;
                if (active) sound(site.pass(), Sound.BLOCK_NOTE_BLOCK_BELL, .7f, 1.4f, 14);
                if (p != null && o.table == null) m.tell(p, r, "ready_counter", "n", o.number);
                blink(o, true);
            }
            case READY -> {
                if (p != null && slow) stand(o, p);
                if (o.player != null && now - o.readySince > m.menu().settings().waitSeconds()) m.cancel(this, o, "expired");
            }
            case SERVED -> {
                if (!slow || o.player == null) return;
                boolean there = p != null && p.getWorld() == world && p.getLocation().distanceSquared(at(o.table.at())) < 14 * 14;
                if (there) o.awaySince = now;
                boolean done = o.eaten >= o.lines.size() && now - o.doneAt > (sitters.containsKey(o.player) ? 10 : 2);
                if (!done && now - o.servedAt < m.menu().settings().eatSeconds() && now - o.awaySince < 20) return;
                if (!done && p != null) m.tell(p, r, "left_food");
                o.to(Order.Step.CLEARING);
                if (!active) purge(o);
            }
            default -> { }
        }
    }

    /** The number waits on the stand until its owner walks by, and again if they lost it. */
    private void stand(Order o, Player p) {
        if (o.locator == Order.Locator.HAND && !m.items().holds(p, o)) o.locator = Order.Locator.STAND;
        if (o.locator != Order.Locator.STAND || p.getWorld() != world || p.isDead()) return;
        Layout.Spot s = site.locators();
        if (s != null && (Math.abs(p.getLocation().getY() - s.y()) > 2.5 || s.flat(p.getLocation().getX(), p.getLocation().getZ()) > 2.4)) {
            if (active && p.getLocation().distanceSquared(at(s)) < 900)
                p.spawnParticle(Particle.HAPPY_VILLAGER, at(m.thing(s, "food_numbers")).add(0, .8, 0), 3, .25, .25, .25, 0);
            return;
        }
        giveLocator(o, p);
    }

    void giveLocator(Order o, Player p) {
        if (o.locator != Order.Locator.STAND) return;
        m.items().takeLocators(p);
        if (!Items.hand(p, m.items().locator(o))) {
            m.hint(p, r, "no_space");
            return;
        }
        o.locator = Order.Locator.HAND;
        p.playSound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_GENERIC, .8f, 1.4f);
        m.tell(p, r, "locator", "n", o.number);
    }

    /** Puts the number on a table; false with a word to the player when that can't be. */
    boolean put(Order o, Player p, Layout.Table table) {
        Sitter sits = sitters.get(p.getUniqueId());
        int seat = sits != null && sits.table == table ? sits.seat : free(table, null);
        if (seat < 0 || orders.stream().anyMatch(other -> other != o && other.table == table && other.seat == seat)) {
            m.hint(p, r, "table_taken");
            return false;
        }
        o.table = table;
        o.seat = seat;
        o.locator = Order.Locator.TABLE;
        m.items().takeLocators(p);
        locator(o);
        sound(table.at(), Sound.BLOCK_WOOD_PLACE, .8f, 1.5f, 12);
        if (sits == null) m.tell(p, r, "placed");
        return true;
    }

    /** A seat nobody uses: no player, no guest, no order in front of it. -1 when the table is full. */
    int free(Layout.Table t, UUID except) {
        for (int i = 0; i < t.seats().size(); i++) {
            int seat = i;
            if (orders.stream().noneMatch(o -> o.table == t && o.seat == seat && (except == null || !except.equals(o.player)))
                    && sitters.values().stream().noneMatch(s -> s.table == t && s.seat == seat)
                    && guests.stream().noneMatch(g -> g.table == t && g.seat == seat)) return i;
        }
        return -1;
    }

    boolean anyFree() {
        return site.tables().stream().anyMatch(t -> free(t, null) >= 0);
    }

    /** A place on the table straight in front of the seat: towards whoever sits there, and to their side. */
    private Location onTable(Order o, double towards, double side, double up) {
        var t = o.table.at();
        var s = o.table.seats().get(o.seat);
        double fx = -Math.sin(Math.toRadians(s.yaw())), fz = Math.cos(Math.toRadians(s.yaw()));
        double ahead = (t.x() - s.x()) * fx + (t.z() - s.z()) * fz;
        double x = s.x() + fx * ahead, z = s.z() + fz * ahead;
        if (ahead < .4) {   // the seat looks elsewhere: aim from the middle of the table
            double d = Math.max(.01, Math.hypot(t.x() - s.x(), t.z() - s.z()));
            fx = (t.x() - s.x()) / d;
            fz = (t.z() - s.z()) / d;
            x = t.x();
            z = t.z();
        }
        return new Location(world, x - fx * towards + fz * side, t.y() + up, z - fz * towards - fx * side, (float) Math.toDegrees(Math.atan2(fx, -fz)), 0);
    }

    private void locator(Order o) {
        if (!active) return;
        var meal = meals.computeIfAbsent(o, k -> new Meal());
        if (meal.locator != null) return;
        var at = onTable(o, .24, 0, 0);
        meal.locator = Prop.at(m, "food_locator", Items.sprite("locator"), LOCATOR, at);
        var spot = new Layout.Spot(at.getX(), at.getY(), at.getZ(), at.getYaw());
        if (meal.locator.modelled()) for (int turn : new int[]{0, 180}) {
            // on the little screen of the model, front and back
            var face = new Layout.Spot(spot.x(), spot.y() + .35, spot.z(), spot.yaw() + turn).forward(.055);
            var label = sign(face, "<#ffcb4d>" + o.number, 1.3f, false);
            label.setBackgroundColor(Color.fromRGB(0x201630));
            meal.labels.add(label);
        }
        else meal.labels.add(sign(spot.up(.5), "<#25d6c8><b>" + o.number, .55f, true));
        blink(o, o.step() == Order.Step.READY);
    }

    private void blink(Order o, boolean on) {
        var meal = meals.get(o);
        if (meal != null && meal.locator != null) meal.locator.blink(on);
    }

    private void meal(Order o) {
        var meal = meals.computeIfAbsent(o, k -> new Meal());
        if (meal.locator != null) meal.locator.remove();
        meal.labels.forEach(TextDisplay::remove);
        meal.locator = null;
        meal.labels.clear();
        meal.tray = tray(onTable(o, .24, 0, 0));
        int n = o.lines.size();
        double gap = n < 2 ? 0 : Math.min(.22, .44 / (n - 1));
        for (int i = 0; i < n; i++)
            meal.dishes.add(dish(o.lines.get(i).dish(), onTable(o, .2 + (i % 2) * .08, (i - (n - 1) / 2.0) * gap, .08)));
    }

    private Prop tray(Location at) {
        return Prop.at(m, "food_tray", new ItemStack(Material.HEAVY_WEIGHTED_PRESSURE_PLATE), TRAY, at);
    }

    private Prop dish(Menu.Dish d, Location at) {
        return Prop.at(m, "food_" + d.id(), Items.sprite(d.id()), DISH, at);
    }

    private static void remove(Meal meal) {
        if (meal.tray != null) meal.tray.remove();
        if (meal.locator != null) meal.locator.remove();
        meal.labels.forEach(TextDisplay::remove);
        meal.dishes.forEach(Prop::remove);
    }

    /** The order is over: nothing of it stays. */
    void purge(Order o) {
        o.to(Order.Step.CLOSED);
        orders.remove(o);
        var meal = meals.remove(o);
        if (meal != null) remove(meal);
    }

    /** Next dish from the tray into the hand. */
    void take(Order o, Player p) {
        var meal = meals.get(o);
        if (o.step() != Order.Step.SERVED || o.taken >= o.lines.size() || meal == null) return;
        if (m.items().dish(p.getInventory().getItemInMainHand()) != null) return;
        if (!Items.hand(p, m.items().dish(o.lines.get(o.taken), r))) {
            m.hint(p, r, "no_space");
            return;
        }
        o.taken++;
        if (!meal.dishes.isEmpty()) meal.dishes.removeFirst().remove();
        p.playSound(p.getLocation(), Sound.ENTITY_ITEM_PICKUP, .5f, 1.2f);
        hits();
    }

    /** At the counter: everything at once, to go. */
    boolean takeAway(Order o, Player p) {
        if (o.step() != Order.Step.READY || o.table != null) return false;
        var inv = p.getInventory();
        int slots = 0;
        for (ItemStack s : inv.getStorageContents()) if (s == null || s.isEmpty() || m.items().isLocator(s)) slots++;
        if (slots < o.lines.size()) {
            m.hint(p, r, "no_space");
            return true;
        }
        m.items().takeLocators(p);
        Items.hand(p, m.items().dish(o.lines.getFirst(), r));
        for (int i = 1; i < o.lines.size(); i++) inv.addItem(m.items().dish(o.lines.get(i), r));
        o.to(Order.Step.SERVED);
        m.served(o, "counter");
        m.tell(p, r, "takeaway");
        sound(site.pass(), Sound.ENTITY_VILLAGER_YES, .7f, 1.2f, 12);
        purge(o);
        return true;
    }

    // ------------------------------------------------------------------ staff

    private void work(Worker w, double now) {
        Npc npc = w.npc;
        if (w.job == null) {
            w.job = nextJob();
            if (w.job == null) {
                idle(w);
                return;
            }
        }
        Job job = w.job;
        Order o = job.order;
        if (npc.walking() || now < job.until) {
            if (!job.clear && job.stage <= 3 && o.step() != Order.Step.SERVING) dropJob(w);   // cancelled on the way
            return;
        }
        if (job.clear) clear(w, job, o, now);
        else serve(w, job, o, now);
    }

    /** Trays first, players before guests; but the table a player left is not kept dirty by a queue of guests. */
    private Job nextJob() {
        Order best = null;
        for (Order o : orders)
            if (o.step() == Order.Step.READY && o.table != null && (best == null || best.player == null && o.player != null)) best = o;
        Order dirty = null;
        for (Order o : orders)
            if (o.step() == Order.Step.CLEARING && staff.stream().noneMatch(w -> w.job != null && w.job.order == o)
                    && (dirty == null || dirty.player == null && o.player != null)) dirty = o;
        if (dirty != null && (best == null || dirty.player != null && best.player == null)) return new Job(dirty, true);
        return best != null && best.to(Order.Step.SERVING) ? new Job(best, false) : null;
    }

    private void dropJob(Worker w) {
        w.npc.drop();
        w.npc.hold(null);
        w.npc.stop();
        w.job = null;
    }

    private void idle(Worker w) {
        if (w.npc.walking()) return;
        if (w.npc.distance(w.home) > .3) {
            if (!w.npc.go(w.home, 0)) {   // walled off: start again at home
                w.npc.x = w.home.x();
                w.npc.y = w.home.y();
                w.npc.z = w.home.z();
                w.npc.body.teleport(at(w.home));
            }
        } else w.npc.face(w.home.yaw());
    }

    private void serve(Worker w, Job job, Order o, double now) {
        Npc npc = w.npc;
        if (job.stage < 4 && o.step() != Order.Step.SERVING) {
            dropJob(w);
            return;
        }
        switch (job.stage++) {
            case 0 -> toPass(npc);   // no way to the pass: they load the tray where they are
            case 1 -> {
                npc.face(site.pass().x(), site.pass().z());
                npc.body.swingMainHand();
                job.until = now + .8;
            }
            case 2 -> {
                npc.carrying = List.of(tray(npc.location()), dish(o.lines.getFirst().dish(), npc.location()));
                npc.carry();
                if (!toTable(npc, o.table)) unreachable(w, o);
            }
            case 3 -> {
                if (npc.lost) {
                    unreachable(w, o);
                    return;
                }
                npc.face(o.table.at().x(), o.table.at().z());
                npc.body.swingMainHand();
                npc.drop();
                npc.hold(Items.sprite("locator"));
                meal(o);
                o.to(Order.Step.SERVED);
                o.servedAt = o.awaySince = now;
                sound(o.table.at(), Sound.BLOCK_WOOD_PLACE, .8f, 1.1f, 14);
                var lines = r.lines();
                if (!lines.isEmpty() && (o.player != null || !people.isEmpty()))
                    npc.say(Look.fill(lines.get(ThreadLocalRandom.current().nextInt(lines.size())), "n", o.number,
                            "dish", o.lines.getFirst().dish().name(), "name", o.name, "misname", Look.misspell(o.name)), now);
                if (o.player != null) {
                    m.served(o, o.table.area().name().toLowerCase(java.util.Locale.ROOT));
                    var p = org.bukkit.Bukkit.getPlayer(o.player);
                    if (p != null) m.tell(p, r, "served");
                }
                job.until = now + 1.8;
            }
            case 4 -> npc.go(w.home, 0);
            default -> {
                npc.hold(null);
                w.job = null;
            }
        }
    }

    private void clear(Worker w, Job job, Order o, double now) {
        Npc npc = w.npc;
        switch (job.stage++) {
            case 0 -> {
                if (!toTable(npc, o.table)) job.stage = 1;   // can't get there: it vanishes below
            }
            case 1 -> {
                npc.face(o.table.at().x(), o.table.at().z());
                npc.body.swingMainHand();
                if (o.player != null) npc.say(m.text("clear_line"), now);
                purge(o);
                npc.carrying = List.of(tray(npc.location()));
                npc.carry();
                job.until = now + .8;
            }
            case 2 -> toPass(npc);
            default -> {
                npc.drop();
                w.job = null;
            }
        }
    }

    /** {@code reach} grows for big tables; chairs and people are never stood on. */
    private boolean toTable(Npc npc, Layout.Table t) {
        for (double reach : new double[]{1.5, 2.1, 2.9})
            if (npc.go(t.at().x(), t.at().y() - 1, t.at().z(), reach)) return true;
        return npc.ask();
    }

    /** The pass may be given on the floor or on top of the counter. */
    private void toPass(Npc npc) {
        var p = site.pass();
        if (!npc.go(p, 1.6)) npc.go(p.x(), p.y() - 1, p.z(), 1.6);
    }

    private void unreachable(Worker w, Order o) {
        dropJob(w);
        o.to(Order.Step.READY);
        avoid.put(o.table, m.seconds() + 60);
        var meal = meals.remove(o);
        if (meal != null) remove(meal);
        o.table = null;
        o.locator = Order.Locator.STAND;
        var p = o.player == null ? null : org.bukkit.Bukkit.getPlayer(o.player);
        if (p != null) m.tell(p, r, "blocked", "n", o.number);
        m.log("food10.blocked", o, Map.of("restaurant", r.id()));
    }

    // ------------------------------------------------------------------ guests

    private static final String[] SKINS = {"teen_1", "teen_2", "teen_3", "teen_4", "parent_1", "parent_2", "kid_1", "kid_2",
            "artist_1", "artist_2", "coach_1"};

    /** A new guest; {@code inside}: already eating when the player comes near, so the place never looks empty. */
    private void welcome(double now, boolean inside) {
        var g = new Guest();
        var random = ThreadLocalRandom.current();
        pickTable(g);
        if (inside) {
            if (g.table == null) return;
            g.npc = guest(g.table.seats().get(g.seat), random);
            guests.add(g);
            order(g, now);
            g.order.to(Order.Step.READY);
            g.order.to(Order.Step.SERVING);
            g.order.to(Order.Step.SERVED);
            g.order.servedAt = now;
            sit(g);
            meal(g.order);
            g.stage = 3;
            g.until = now + random.nextDouble(2, 6);
            return;
        }
        if (site.door() == null) return;
        g.npc = guest(site.door(), random);
        g.table = null;   // chosen after the queue
        guests.add(g);
        queue(g);
        if (g.kiosk == null || !g.npc.go(g.kiosk, 0)) leave(g);
    }

    private Npc guest(Layout.Spot at, ThreadLocalRandom random) {
        return new Npc(m, this, SKINS[random.nextInt(SKINS.length)], at, null);
    }

    /** The last kiosk first, behind whoever stands there; the first kiosk belongs to the players. */
    private void queue(Guest g) {
        g.kiosk = null;
        for (int i = site.kiosks().size() - 1; i >= Math.min(1, site.kiosks().size() - 1); i--) {
            Layout.Spot k = site.kiosks().get(i);
            for (int back = 0; back < 3; back++) {
                Layout.Spot s = k.forward(-1.15 * back);
                double f = grid.floor((int) Math.floor(s.x()), (int) Math.floor(s.z()), k.y());
                if (Double.isNaN(f) || Math.abs(f - k.y()) > .6) break;
                boolean taken = guests.stream().anyMatch(o -> o != g && o.kiosk != null && o.kiosk.flat(s.x(), s.z()) < .7)
                        || people.stream().anyMatch(p -> s.flat(p.getLocation().getX(), p.getLocation().getZ()) < 1);
                if (!taken) {
                    g.kiosk = s;
                    return;
                }
            }
        }
    }

    private void pickTable(Guest g) {
        g.table = null;
        var open = new ArrayList<Layout.Table>();
        for (var area : Layout.Area.values()) {
            var empty = site.tables().stream().filter(t -> t.area() == area && orders.stream().noneMatch(o -> o.table == t)
                    && guests.stream().noneMatch(o -> o != g && o.table == t) && sitters.values().stream().noneMatch(s -> s.table == t)
                    && avoid.getOrDefault(t, 0.0) < m.seconds() && !t.seats().isEmpty()).toList();
            if (empty.size() > m.menu().settings().freeTables()) {
                open.addAll(empty);
                if (area == Layout.Area.INSIDE) open.addAll(empty);   // most people like it inside
            }
        }
        if (open.isEmpty()) return;
        g.table = open.get(ThreadLocalRandom.current().nextInt(open.size()));
        g.seat = ThreadLocalRandom.current().nextInt(g.table.seats().size());
    }

    private void order(Guest g, double now) {
        var random = ThreadLocalRandom.current();
        var lines = new ArrayList<Order.Line>();
        for (int i = random.nextInt(1, 4); i > 0; i--) {
            var d = r.dishes().get(random.nextInt(r.dishes().size()));
            lines.add(new Order.Line(d, List.of(), d.price()));
        }
        g.order = accept(null, lines, 0, true, now);
        g.order.table = g.table;
        g.order.seat = g.seat;
        g.order.locator = Order.Locator.TABLE;
    }

    private void sit(Guest g) {
        var s = g.table.seats().get(g.seat);
        g.npc.sit(s, top(s), g.table.at().x(), g.table.at().z());
    }

    private void visit(Guest g, double now) {
        var random = ThreadLocalRandom.current();
        if (g.npc.walking() || now < g.until) return;
        switch (g.stage) {
            case 0 -> {   // in front of the kiosk, or behind somebody
                if (g.npc.lost) {
                    leave(g);
                    return;
                }
                g.npc.face(g.kiosk.yaw());
                g.until = now + random.nextDouble(3, 7);
                g.npc.body.swingMainHand();
                g.stage = 1;
            }
            case 1 -> {
                pickTable(g);
                g.kiosk = null;
                if (g.table == null) {
                    chatter(g, now, 1);
                    goHome(g);
                    return;
                }
                g.npc.hold(Items.sprite("locator"));
                var s = g.table.seats().get(g.seat);
                double floor = Math.floor(s.y() + .01);
                g.stage = 2;
                if (!g.npc.go(s.x(), floor, s.z(), 1.6)) {
                    avoid.put(g.table, now + 60);
                    g.table = null;
                    goHome(g);
                }
            }
            case 2 -> {
                if (g.npc.lost) {
                    g.table = null;
                    goHome(g);
                    return;
                }
                g.npc.hold(null);
                sit(g);
                order(g, now);
                locator(g.order);
                g.stage = 3;
                g.until = now + 2;
            }
            case 3 -> {
                if (g.order == null || g.order.closed() || g.order.table == null) {
                    goHome(g);
                    return;
                }
                if (g.order.step() != Order.Step.SERVED) {
                    g.until = now + 4;
                    chatter(g, now, .12);
                    return;
                }
                var meal = meals.get(g.order);
                g.npc.hold(Items.sprite(g.order.lines.get(Math.min(g.order.eaten, g.order.lines.size() - 1)).dish().id()));
                bite(g);
                if (++g.bites % 4 == 0) {
                    if (meal != null && !meal.dishes.isEmpty()) meal.dishes.removeFirst().remove();
                    g.order.eaten++;
                    g.npc.hold(null);
                    chatter(g, now, .25);
                }
                g.until = now + random.nextDouble(2.5, 5);
                if (g.order.eaten >= g.order.lines.size()) {
                    g.order.to(Order.Step.CLEARING);
                    goHome(g);
                }
            }
            default -> leave(g);
        }
    }

    private void goHome(Guest g) {
        g.stage = 4;
        g.npc.hold(null);
        if (site.door() == null || !g.npc.go(site.door(), 1)) leave(g);
        g.table = null;
    }

    private void leave(Guest g) {
        guests.remove(g);
        g.npc.remove();
        if (g.order != null && !g.order.closed() && g.order.step() != Order.Step.CLEARING) purge(g.order);
    }

    private void bite(Guest g) {
        g.npc.body.swingMainHand();
        var mouth = g.npc.location().add(0, .95, 0);
        for (Player p : m.near(mouth, 9)) p.playSound(mouth, Sound.ENTITY_GENERIC_EAT, .35f, 1);
    }

    private void chatter(Guest g, double now, double chance) {
        var lines = m.menu().guestLines();
        if (lines.isEmpty() || Math.random() > chance || m.near(g.npc.location(), 9).isEmpty()) return;
        g.npc.say(lines.get(ThreadLocalRandom.current().nextInt(lines.size())), now);
    }

    // ------------------------------------------------------------------ chairs

    /** Height of the cushion: the stair or slab in that block, or half a block over the floor for a model. */
    double top(Layout.Spot s) {
        double best = 9;
        int x = (int) Math.floor(s.x()), z = (int) Math.floor(s.z());
        for (int y = (int) Math.floor(s.y() + .75); y >= (int) Math.floor(s.y()) - 1; y--)
            for (double[] b : new WorldSpace(world, false).boxes(x, y, z)) {
                double t = y + b[4];
                if (Math.abs(t - s.y()) < .06 && s.y() % 1 > .1) return s.y();
                if (t > s.y() + .2 && t < s.y() + .8) best = Math.min(best, t);
            }
        if (best < 9) return best;
        return s.y() - Math.floor(s.y() + .01) > .2 ? s.y() : s.y() + .5;
    }

    boolean sits(Player p, Layout.Table t) {
        Sitter s = sitters.get(p.getUniqueId());
        return s != null && s.table == t;
    }

    boolean sits(Player p) {
        return sitters.containsKey(p.getUniqueId());
    }

    void sit(Player p, Layout.Table t, int seat) {
        if (p.isInsideVehicle() || p.isSneaking()) return;
        Order own = orders.stream().filter(o -> p.getUniqueId().equals(o.player) && o.table == t).findFirst().orElse(null);
        boolean taken = sitters.values().stream().anyMatch(s -> s.table == t && s.seat == seat)
                || guests.stream().anyMatch(g -> g.table == t && g.seat == seat)
                || orders.stream().anyMatch(o -> o != own && o.table == t && o.seat == seat);
        if (taken) {
            m.hint(p, r, "table_taken");
            return;
        }
        var s = t.seats().get(seat);
        var at = new Location(world, s.x(), top(s), s.z(), s.towards(t.at().x(), t.at().z()), 0);
        var chair = Npc.chair(m, world, at);
        if (!chair.addPassenger(p)) {
            chair.remove();
            return;
        }
        sitters.put(p.getUniqueId(), new Sitter(p.getUniqueId(), chair, t, seat));
    }

    /** Off the chair and next to it, also when the player leaves the game. */
    void stand(UUID id) {
        Sitter s = sitters.remove(id);
        if (s == null) return;
        Player p = org.bukkit.Bukkit.getPlayer(id);
        var seat = s.table.seats().get(s.seat);
        s.chair.eject();
        s.chair.remove();
        if (p == null || p.isDead()) return;
        double[] to = grid.beside(new double[]{seat.x(), Math.floor(seat.y() + .01), seat.z()}, cost(null));
        if (to == null || p.getLocation().distanceSquared(at(seat)) > 16) return;
        var look = p.getLocation();
        p.teleport(new Location(world, to[0], to[1], to[2], look.getYaw(), look.getPitch()));
    }

    boolean chair(org.bukkit.entity.Entity e, UUID rider) {
        Sitter s = sitters.get(rider);
        return s != null && s.chair.equals(e);
    }

    // ------------------------------------------------------------------ clicks

    /** Click boxes of the tables exist only near players, and all of them step aside for a player who holds a dish. */
    private void hits() {
        boolean fresh = false;
        for (Layout.Table t : site.tables()) {
            boolean near = people.stream().anyMatch(p -> Math.abs(p.getLocation().getY() - t.at().y()) < 4
                    && t.at().flat(p.getLocation().getX(), p.getLocation().getZ()) < 7);
            var ids = tableHits.get(t);
            if (near && ids == null) {
                ids = new ArrayList<>();
                ids.add(hit(t.at().up(-1), 1.08f, 1.35f, new Hit(What.TABLE, t, 0)));
                for (int i = 0; i < t.seats().size(); i++) {
                    var s = t.seats().get(i);
                    ids.add(hit(new Layout.Spot(s.x(), top(s) - .5, s.z(), 0), .95f, 1.05f, new Hit(What.SEAT, t, i)));
                }
                tableHits.put(t, ids);
                fresh = true;
            } else if (!near && ids != null) {
                for (UUID id : ids) {
                    hits.remove(id);
                    var e = world.getEntity(id);
                    if (e != null) e.remove();
                }
                tableHits.remove(t);
            }
        }
        for (Player p : people) {
            boolean eats = m.items().dish(p.getInventory().getItemInMainHand()) != null;
            if (eats ? !eaters.add(p.getUniqueId()) && !fresh : !eaters.contains(p.getUniqueId())) continue;
            for (UUID id : hits.keySet()) {
                var e = world.getEntity(id);
                if (e == null) continue;
                if (eats) p.hideEntity(m.plugin(), e);
                else p.showEntity(m.plugin(), e);
            }
            if (!eats) eaters.remove(p.getUniqueId());
        }
    }

    private UUID hit(Layout.Spot at, float width, float height, Hit what) {
        var e = world.spawn(at(at), Interaction.class, i -> {
            m.tag(i);
            i.setInteractionWidth(width);
            i.setInteractionHeight(height);
            i.setResponsive(true);
        });
        hits.put(e.getUniqueId(), what);
        return e.getUniqueId();
    }

    Hit hit(UUID entity) {
        return hits.get(entity);
    }

    /** The same things when they are real blocks and the click lands on the block. */
    Hit hit(org.bukkit.block.Block b) {
        double x = b.getX() + .5, y = b.getY(), z = b.getZ() + .5;
        for (var t : site.tables()) {
            for (int i = 0; i < t.seats().size(); i++) {
                var s = t.seats().get(i);
                if (Math.abs(s.x() - x) < .51 && Math.abs(s.z() - z) < .51 && Math.abs(Math.floor(s.y() + .01) - y) < .6) return new Hit(What.SEAT, t, i);
            }
            if (Math.abs(t.at().x() - x) < .8 && Math.abs(t.at().z() - z) < .8 && t.at().y() - y > -.1 && t.at().y() - y < 1.4)
                return new Hit(What.TABLE, t, 0);
        }
        for (var k : site.kiosks()) if (m.thing(k, "food_kiosk").flat(x, z) < .75 && y >= k.y() - .1 && y < k.y() + 2.5) return new Hit(What.KIOSK, null, 0);
        if (site.locators() != null && m.thing(site.locators(), "food_numbers").flat(x, z) < .75 && Math.abs(site.locators().y() - y) < 2) return new Hit(What.STAND, null, 0);
        if (site.pass().flat(x, z) < 1.1 && Math.abs(site.pass().y() - y) < 2) return new Hit(What.PASS, null, 0);
        return null;
    }

    boolean staff(UUID entity, double now) {
        for (Worker w : staff) if (w.npc.body.getUniqueId().equals(entity)) {
            if (w.job == null && !r.lines().isEmpty()) w.npc.say("<" + r.ink() + ">" + r.text(), now);
            return true;
        }
        return false;
    }

    boolean guest(UUID entity, double now) {
        for (Guest g : guests) if (g.npc.body.getUniqueId().equals(entity)) {
            chatter(g, now, 1);
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ signs and sounds

    private TextDisplay sign(Layout.Spot at, String text, float size, boolean faces) {
        return world.spawn(at(at), TextDisplay.class, d -> {
            m.tag(d);
            d.text(Look.mm(text));
            d.setBillboard(faces ? Display.Billboard.VERTICAL : Display.Billboard.FIXED);
            d.setBackgroundColor(Color.fromARGB(faces ? 120 : 210, 16, 14, 26));
            d.setLineWidth(220);
            d.setViewRange(.4f);
            d.setBrightness(new Display.Brightness(15, 15));
            var t = d.getTransformation();
            t.getScale().set(size);
            d.setTransformation(t);
        });
    }

    private void board() {
        if (board == null) return;
        var cooking = new ArrayList<String>();
        var ready = new ArrayList<String>();
        for (Order o : orders) {
            if (o.step() == Order.Step.COOKING) cooking.add(String.valueOf(o.number));
            else if (o.step() == Order.Step.READY || o.step() == Order.Step.SERVING) ready.add(String.valueOf(o.number));
        }
        var special = r.special(m.day());
        String text = "<" + r.ink() + "><b>" + r.name() + "</b>\n<gray>Se pregateste</gray>\n<white>" + row(cooking)
                + "\n<#7dff9a><b>GATA</b> " + row(ready) + "\n<gold>Azi: " + special.name() + " -" + m.menu().settings().discount() + "%";
        if (text.equals(boardText)) return;
        boardText = text;
        board.text(Look.mm(text));
    }

    private static String row(List<String> numbers) {
        return numbers.isEmpty() ? "-" : String.join("  ", numbers.subList(0, Math.min(6, numbers.size())));
    }

    private void sound(Layout.Spot at, Sound sound, float volume, float pitch, double radius) {
        var l = at(at);
        for (Player p : m.near(l, radius)) p.playSound(l, sound, volume, pitch);
    }

    /** For {@code /nebuniru food10 status}. */
    String status() {
        return (active ? "<green>activ</green>" : "adormit") + " <gray>comenzi " + orders.stream().filter(o -> o.player != null).map(o -> o.number + " " + o.step()).toList()
                + ", clienti " + guests.size() + ", personal " + staff.size() + ", la masa " + sitters.size();
    }

    /** What is missing or can't be reached, for {@code /nebuniru food10 check}. Loads the chunks it needs. */
    List<String> check() {
        var out = new ArrayList<>(site.missing());
        if (!site.open()) return out;
        var g = new Grid(new WorldSpace(world, true));
        var from = site.pass();
        double[] pass = {from.x(), from.y(), from.z()};
        double[] start = null;
        for (var s : site.staff()) {
            double[] home = {s.x(), s.y(), s.z()};
            if (g.path(home, pass, 1.6, cost(null)) == null && g.path(home, new double[]{pass[0], pass[1] - 1, pass[2]}, 1.6, cost(null)) == null) out.add("no way from " + r.id() + ".staff to " + r.id() + ".pass");
            else start = home;
        }
        if (start == null) return out;
        for (var t : site.tables()) if (g.path(start, new double[]{t.at().x(), t.at().y() - 1, t.at().z()}, 2.9, cost(null)) == null)
            out.add("no way for the waiter to " + r.id() + ".table." + t.number());
        if (site.door() != null) {
            double[] door = {site.door().x(), site.door().y(), site.door().z()};
            for (int i = 0; i < site.kiosks().size(); i++) {
                var k = site.kiosks().get(i);
                if (g.path(door, new double[]{k.x(), k.y(), k.z()}, 0, cost(null)) == null)
                    out.add("no way from the door to " + r.id() + ".kiosk." + (i + 1));
            }
        }
        return out;
    }

    void forget(Player p) {
        meals.values().forEach(meal -> {
            if (meal.tray != null) meal.tray.leave(p);
            if (meal.locator != null) meal.locator.leave(p);
            meal.dishes.forEach(d -> d.leave(p));
        });
    }
}
