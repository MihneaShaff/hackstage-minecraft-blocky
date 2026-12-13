package ro.nibiru.events.rides;

import io.papermc.paper.entity.TeleportFlag;
import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.title.Title;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ro.nibiru.events.grounds.Limit;
import ro.nibiru.events.life.NpcSkins;
import ro.nibiru.events.util.Attendant;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/**
 * "Busculada": the bumper car game in the big arena ({@code gen/resort/lunapark/BumperArena}). Eight cars, NPC drivers in
 * the empty ones, tourists on the floor. Ramming scores, see {@link Smash}; the round runs by {@link SmashRound}. The cars
 * are the ones of {@link BumperCars}, with {@link BumperPhysics} and {@link Seat}. It all exists only while somebody is
 * near. Docs: docs/BUMPER-GAME.md.
 */
final class Busculada extends Ride {
    private static final List<String> CARS = List.of("rides_bumper_car", "rides_bumper_car_ice", "rides_bumper_car_gold",
            "rides_bumper_car_mint", "rides_bumper_car_pink");
    private static final String[] BLOCKS = {"red", "light_blue", "yellow", "lime", "pink"};
    private static final String[] DRIVERS = {"parent_1", "artist_1", "parent_2", "coach_1", "artist_2", "staff_1", "waiter_2", "staff_2"};
    private static final Vector3f BODY = new Vector3f(1.15f, .5f, 1.6f);
    private static final double RADIUS = BumperPhysics.RADIUS;
    private static final double SLICK = 1.35, SLICK_LASTS = 12, HORN = 7, SPRING_LASTS = 10;
    /** Where the power-ups float, blocks from the anchor. */
    private static final double[][] SPOTS = {{0, 0}, {-11, -6}, {11, -6}, {-11, 6}, {11, 6}, {0, -8}, {0, 8}};

    private enum Power {
        HORN("busc_horn", "Claxon urias"), SPRING("busc_arc", "Bara cu arc"), OIL("busc_ulei", "Balta de ulei");
        final String model, title;

        Power(String model, String title) {
            this.model = model;
            this.title = title;
        }
    }

    /** One car with whoever drives it. */
    private final class Racer {
        final BumperPhysics.Car car = new BumperPhysics.Car(0, 0, 0, true);
        final int slot;
        final String npcName;
        final Smash.Combo combo = new Smash.Combo();
        final Smash.Boost boost = new Smash.Boost();
        Player player;
        Mannequin npc;
        BlockDisplay mount;
        Scene.Piece body, spring;
        Power power;
        int score;
        double springUntil, oilUntil, stuck, reverse;
        double[] target;
        boolean jumping;
        BossBar bar;
        String flash = "";
        double flashUntil;

        Racer(int slot) {
            this.slot = slot;
            List<String> names = cfg.getStringList("npc");
            npcName = names.isEmpty() ? "Sofer " + (slot + 1) : names.get(slot % names.size());
        }

        String name() {
            return player != null ? player.getName() : npcName;
        }

        void clean() {
            score = 0;
            power = null;
            springUntil = oilUntil = stuck = reverse = 0;
            target = null;
            combo.reset();
            boost.reset();
            car.speed = car.knockX = car.knockZ = car.slip = 0;
            car.power = car.push = car.agility = 1;
            if (spring != null) spring.remove();
            spring = null;
        }

        void flash(String text) {
            flash = text;
            flashUntil = clock + 1.4;
        }
    }

    private record Outfit(String skin, String model, String hand, String hat) {}

    private static final Outfit[] OUTFITS = {
            new Outfit("parent_1", "busc_floatie_duck", "nibiru:food/gelato", "nibiru:merch_sunglasses"),
            new Outfit("artist_2", "busc_camera", "nibiru:food/smoothie", "nibiru:merch_bucket_hat"),
            new Outfit("parent_2", "busc_floatie_flamingo", "nibiru:food/gelato", "nibiru:merch_star_visor"),
            new Outfit("artist_1", "busc_floatie_colac", "nibiru:food/langos", "nibiru:merch_cap"),
            new Outfit("staff_1", "busc_camera", "nibiru:food/gelato", "nibiru:merch_sunglasses"),
            new Outfit("coach_1", "busc_floatie_duck", "nibiru:food/kurtos", "nibiru:merch_bucket_hat")};
    private static final Outfit GOLDEN = new Outfit("parent_1", "busc_floatie_aur", "nibiru:food/gelato", null);

    /** A tourist in the world: a mannequin, with the floatie or the camera riding on it so the two never part. */
    private final class Walker {
        final Tourist body;
        final boolean golden;
        final double until;
        final Mannequin who;
        final ItemDisplay gear;
        final RideModels.Body model;
        final boolean ring;
        private Tourist.State shown;

        Walker(Outfit outfit, boolean golden, double until) {
            this.golden = golden;
            this.until = until;
            var random = ThreadLocalRandom.current();
            body = new Tourist(physics.minX, physics.minZ, physics.maxX, physics.maxZ,
                    random.nextDouble(physics.minX + 2, physics.maxX - 2), random.nextDouble(physics.minZ + 2, physics.maxZ - 2));
            ring = outfit.model.contains("floatie");
            model = service.models().body(outfit.model);
            who = person(at(), outfit.skin);
            var worn = who.getEquipment();
            worn.setItemInMainHand(item(Material.PAPER, outfit.hand));
            if (golden) {
                worn.setHelmet(new ItemStack(Material.GOLDEN_HELMET));
                worn.setChestplate(new ItemStack(Material.GOLDEN_CHESTPLATE));
                worn.setLeggings(new ItemStack(Material.GOLDEN_LEGGINGS));
                worn.setBoots(new ItemStack(Material.GOLDEN_BOOTS));
            } else if (outfit.hat != null) worn.setHelmet(item(Material.PAPER, outfit.hat));
            gear = model == null ? null : who.getWorld().spawn(at(), ItemDisplay.class, d -> {
                Props.tag(d, Seat.TAG);
                d.setVisibleByDefault(false);
                d.setItemStack(model.item());
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                d.setInterpolationDuration(2);
                d.setBrightness(new Display.Brightness(15, 15));
            });
            if (gear != null) who.addPassenger(gear);
            pose();
        }

        Location at() {
            var l = anchor.clone().add(body.x, body.y, body.z);
            l.setYaw((float) body.yaw);
            return l;
        }

        void show(double dt) {
            double yaw = body.yaw;
            var state = body.state();
            // Shake it off.
            if (state == Tourist.State.SHAKE) yaw += 38 * Math.sin(body.time() * 26) * (1 - body.time() / Tourist.SHAKE);
            var l = at();
            l.setYaw((float) yaw);
            who.teleport(l, TeleportFlag.EntityState.RETAIN_PASSENGERS);
            if (state != shown) pose();
            dress(yaw, state);
            if (state == Tourist.State.DOWN || state == Tourist.State.SHAKE) stars();
            else if (golden && ThreadLocalRandom.current().nextDouble() < dt * 6)
                effect(l.add(0, 1.2, 0), p -> p.spawnParticle(Particle.WAX_ON, l, 2, .35, .5, .35, 0));
        }

        private void pose() {
            shown = body.state();
            who.setPose(switch (shown) {
                case FLY -> org.bukkit.entity.Pose.SWIMMING;
                case DOWN -> org.bukkit.entity.Pose.SLEEPING;
                default -> org.bukkit.entity.Pose.STANDING;
            }, shown == Tourist.State.FLY || shown == Tourist.State.DOWN);
        }

        /** The display sits on top of whoever carries it, so it is drawn lower: around the waist, or along a lying body. */
        private void dress(double yaw, Tourist.State state) {
            if (gear == null) return;
            boolean lying = state == Tourist.State.FLY || state == Tourist.State.DOWN;
            var turn = new Quaternionf().rotationY((float) (Math.PI - Math.toRadians(yaw)));
            if (lying) turn.rotateX((float) (-Math.PI / 2));
            float drop = lying ? -.3f : ring ? -.95f : -.42f;
            var t = Pose.of(turn).transformation(model.pivot(), model.scale());
            gear.setInterpolationDelay(0);
            gear.setTransformation(new Transformation(t.getTranslation().add(0, drop, 0), t.getLeftRotation(), t.getScale(), t.getRightRotation()));
        }

        private void stars() {
            double a = clock * 7;
            var head = at().add(0, body.state() == Tourist.State.DOWN ? .7 : 2.1, 0);
            effect(head, p -> {
                for (int i = 0; i < 3; i++) p.spawnParticle(Particle.WAX_ON,
                        head.getX() + Math.cos(a + i * 2.1) * .45, head.getY(), head.getZ() + Math.sin(a + i * 2.1) * .45, 1, 0, 0, 0, 0);
            });
        }

        void remove() {
            if (gear != null) gear.remove();
            who.remove();
        }
    }

    private static final class Pickup {
        final Power power;
        final double x, z;
        final Scene.Piece piece;

        Pickup(Power power, double x, double z, Scene.Piece piece) {
            this.power = power;
            this.x = x;
            this.z = z;
            this.piece = piece;
        }
    }

    private static final class Slick {
        final Racer owner;
        final double x, z, from;
        final Scene.Piece piece;
        final Set<Racer> fooled = new LinkedHashSet<>();

        Slick(Racer owner, double x, double z, double from, Scene.Piece piece) {
            this.owner = owner;
            this.x = x;
            this.z = z;
            this.from = from;
            this.piece = piece;
        }
    }

    private final RideLayout layout;
    private final BumperPhysics physics;
    private final SmashRound round;
    private final List<Racer> racers = new ArrayList<>();
    private final List<Walker> walkers = new ArrayList<>();
    private final List<Pickup> pickups = new ArrayList<>();
    private final List<Slick> slicks = new ArrayList<>();
    private final List<Entity> stage = new ArrayList<>();
    private final List<TextDisplay> boards = new ArrayList<>();
    private final Set<UUID> waiting = new LinkedHashSet<>();
    private final Map<Player, Double> shoved = new HashMap<>(), inside = new HashMap<>();
    /** When a pair last scored, so leaning on somebody pays once. */
    private final Map<Long, Double> paid = new HashMap<>();
    private final double audience;
    private final int tourists;
    private final Limit limits;
    private boolean awake, modelled;
    private Mannequin attendant;
    /** Seconds of arena time; it only grows while the arena is awake. */
    private double clock, nextPower, nextGolden, nextText;
    private int ticks, beat;
    private String best = "";
    private int bestScore;

    Busculada(RidesService service, String id, ConfigurationSection cfg, RideLayout layout, org.bukkit.World world, File data) throws Exception {
        super(service, id, cfg, layout.at(world, "busculada.centre"));
        this.layout = layout;
        double[] f = layout.box("busculada.floor");
        physics = new BumperPhysics(f[0] - anchor.getX(), f[2] - anchor.getZ(), f[3] + 1 - anchor.getX(), f[5] + 1 - anchor.getZ(),
                Set.of(), cfg.getDouble("max-speed", 8.5));
        round = new SmashRound(cfg.getDouble("lobby", 12), cfg.getDouble("round", 90), cfg.getDouble("podium", 10));
        audience = cfg.getDouble("audience", 60);
        tourists = Math.clamp(cfg.getInt("tourists", 7), 0, 16);
        limits = new Limit(new File(data, "busculada-limits.yml"), service.zone());
        int cars = Math.clamp(cfg.getInt("cars", 8), 2, 12);
        for (int i = 0; i < cars; i++) racers.add(new Racer(i));
    }

    // ------------------------------------------------------------------ places

    /** Only where the arena has been pasted: the scoreboard panels are blue. */
    private boolean built() {
        var board = layout.at(anchor.getWorld(), "busculada.board.north");
        return Props.loaded(board) && board.clone().subtract(0, 0, 1).getBlock().getType() == Material.BLUE_CONCRETE;
    }

    @Override
    Location exit() {
        return layout.at(anchor.getWorld(), "busculada.exit");
    }

    /** Nobody clicks an invisible spot: Nea Busca at the gate lets people in ({@link #attendant}). */
    @Override
    List<Button> buttons() {
        return List.of();
    }

    @Override
    boolean attends(Entity entity) {
        return attendant != null && attendant.equals(entity);
    }

    private Location floor(double x, double y, double z) {
        return anchor.clone().add(x, y, z);
    }

    private Location seat(Racer r) {
        var at = floor(r.car.x, .5, r.car.z);
        at.setYaw((float) r.car.yaw);
        return at;
    }

    /** The grid before a round: an oval, everybody looks at the planet in the middle. */
    private void line(Racer r) {
        double a = 2 * Math.PI * (r.slot + .5) / racers.size();
        double cx = (physics.minX + physics.maxX) / 2, cz = (physics.minZ + physics.maxZ) / 2;
        r.car.x = cx + Math.cos(a) * (physics.maxX - physics.minX) * .36;
        r.car.z = cz + Math.sin(a) * (physics.maxZ - physics.minZ) * .34;
        r.car.yaw = RideMath.yaw(cx - r.car.x, cz - r.car.z);
    }

    // ------------------------------------------------------------------ people and things

    private Mannequin person(Location at, String skin) {
        return at.getWorld().spawn(at, Mannequin.class, m -> {
            Props.tag(m, Seat.TAG);
            m.setVisibleByDefault(false);
            m.setGravity(false);
            m.setInvulnerable(true);
            m.setSilent(true);
            m.setCollidable(false);
            m.setRemoveWhenFarAway(false);
            m.setDescription(null);
            NpcSkins.apply(m, skin, NpcSkins.slim(skin), service.plugin().getLogger());
        });
    }

    private static ItemStack item(Material material, String model) {
        var stack = new ItemStack(material);
        stack.editMeta(meta -> meta.setItemModel(NamespacedKey.fromString(model)));
        return stack;
    }

    private String block(Racer r) {
        return modelled ? null : "minecraft:" + BLOCKS[r.slot % BLOCKS.length] + "_concrete";
    }

    private static Vector3f blockOffset() {
        return new Vector3f(-BODY.x / 2, -.55f, -BODY.z / 2);
    }

    private void hireNpc(Racer r) {
        if (r.mount != null) return;
        r.mount = Seat.spawn(seat(r), block(r), BODY, blockOffset());
        r.npc = person(seat(r), DRIVERS[r.slot % DRIVERS.length]);
        r.npc.customName(Text.mm("<gray>" + Text.escape(r.npcName)));
        r.npc.setCustomNameVisible(true);
        r.mount.addPassenger(r.npc);
    }

    private void fireNpc(Racer r) {
        if (r.npc != null) r.npc.remove();
        if (r.mount != null) r.mount.remove();
        r.npc = null;
        r.mount = null;
    }

    private void wake() {
        awake = true;
        modelled = service.models().has(CARS.getFirst());
        scene = new Scene(service.models(), true);
        for (Racer r : racers) {
            r.clean();
            line(r);
            r.body = scene.add(CARS.get(r.slot % CARS.size()), floor(r.car.x, 0, r.car.z), Pose.facing(r.car.yaw));
            hireNpc(r);
        }
        for (String b : List.of("north", "west")) boards.add(text(layout.at(anchor.getWorld(), "busculada.board." + b), 2.3f, ""));
        text(layout.at(anchor.getWorld(), "busculada.title"), 2.6f, "<b><yellow>INTRARE</yellow></b>");
        attendant = Attendant.spawn(layout.at(anchor.getWorld(), "busculada.attendant"), layout.at(anchor.getWorld(), "busculada.entrance"),
                Seat.TAG, cfg.getString("attendant.skin", "staff_1"), cfg.getString("attendant.name", "Nea Busca"),
                open ? "Click dreapta: intra in masina" : "<red>Inchis momentan", service.plugin().getLogger());
        nextPower = clock + 2;
        nextGolden = clock + 8;
        nextText = 0;
        service.showProps(this);
    }

    private TextDisplay text(Location at, float scale, String text) {
        var d = at.getWorld().spawn(at, TextDisplay.class, t -> {
            Props.tag(t, Seat.TAG);
            t.setVisibleByDefault(false);
            t.text(Text.mm(text));
            t.setBillboard(Display.Billboard.FIXED);
            t.setBrightness(new Display.Brightness(15, 15));
            t.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            t.setShadowed(true);
            t.setLineWidth(400);
            var size = t.getTransformation();
            size.getScale().set(scale);
            t.setTransformation(size);
        });
        stage.add(d);
        return d;
    }

    private void sleep() {
        awake = false;
        round.reset();
        for (Racer r : racers) {
            fireNpc(r);
            r.clean();
            r.body = null;
        }
        walkers.forEach(Walker::remove);
        walkers.clear();
        pickups.clear();
        slicks.clear();
        stage.forEach(Entity::remove);
        stage.clear();
        if (attendant != null) attendant.remove();
        attendant = null;
        boards.clear();
        waiting.clear();
        paid.clear();
        if (scene != null) scene.close();
        scene = null;
    }

    private void sweep() {
        for (Pickup p : pickups) p.piece.remove();
        pickups.clear();
        for (Slick s : slicks) s.piece.remove();
        slicks.clear();
        paid.clear();
    }

    @Override
    void undress() {
        sleep();
    }

    @Override
    Collection<Display> props() {
        List<Display> all = new ArrayList<>(super.props());
        if (scene != null) all.addAll(scene.displays());
        for (Racer r : racers) if (r.mount != null) all.add(r.mount);
        for (Walker w : walkers) if (w.gear != null) all.add(w.gear);
        for (Entity e : stage) if (e instanceof Display d) all.add(d);
        return all;
    }

    @Override
    Collection<Mannequin> people() {
        List<Mannequin> all = new ArrayList<>();
        for (Racer r : racers) if (r.npc != null) all.add(r.npc);
        for (Walker w : walkers) all.add(w.who);
        for (Entity e : stage) if (e instanceof Mannequin m) all.add(m);
        return all;
    }

    // ------------------------------------------------------------------ getting in and out

    @Override
    String click(Player player, String button, Instant now) {
        if (!awake) return "Pista se pregateste. Mai incearca o data.";
        if (round.open() && board(player)) return null;
        if (!waiting.add(player.getUniqueId())) {
            waiting.remove(player.getUniqueId());
            return "Nu mai esti pe lista.";
        }
        return "Esti al " + waiting.size() + "-lea pe lista. Runda noua in " + (int) Math.ceil(round.wait(now)) + " s, ramai aproape.";
    }

    private boolean board(Player player) {
        var free = new ArrayList<>(racers.stream().filter(r -> r.player == null).toList());
        if (free.isEmpty()) return false;
        Racer r = free.get(ThreadLocalRandom.current().nextInt(free.size()));
        // The first one in stops the demo and lines the cars up.
        if (round.phase() == SmashRound.Phase.IDLE && seats.isEmpty()) {
            sweep();
            for (Racer other : racers) {
                other.clean();
                line(other);
            }
            place();
        }
        fireNpc(r);
        Seat seat = new Seat(seat(r), block(r), BODY, blockOffset());
        if (!seat.mount(service, player)) {
            seat.remove();
            hireNpc(r);
            return false;
        }
        player.setRotation((float) r.car.yaw, 5);
        r.player = player;
        r.clean();
        line(r);
        r.bar = BossBar.bossBar(Text.mm(""), 1, BossBar.Color.PINK, BossBar.Overlay.PROGRESS);
        player.showBossBar(r.bar);
        seats.put(player, seat);
        waiting.remove(player.getUniqueId());
        player.sendMessage(Text.prefixed("<aqua>W/S/A/D:</aqua> conduci incotro te uiti. <aqua>SPACE:</aqua> boost. <aqua>Click stanga:</aqua> folosesti puterea. <aqua>SHIFT:</aqua> cobori."));
        player.sendMessage(Text.prefixed("<gray>Loveste masini si turisti. Din lateral si in viteza valoreaza mai mult.</gray>"));
        player.playSound(player.getLocation(), "minecraft:block.note_block.bit", .8f, 1.4f);
        service.showProps(this);
        return true;
    }

    private Racer racer(Player player) {
        for (Racer r : racers) if (r.player == player) return r;
        return null;
    }

    @Override
    void left(Player player) {
        Racer r = racer(player);
        if (r == null) return;
        r.player = null;
        if (r.bar != null) player.hideBossBar(r.bar);
        r.bar = null;
        player.clearTitle();
        // An NPC takes the car over and starts from nothing.
        r.clean();
        if (awake) {
            hireNpc(r);
            service.showProps(this);
        }
    }

    @Override
    void stop() {
        super.stop();
        sleep();
    }

    // ------------------------------------------------------------------ the round

    @Override
    void tick(Instant now, double dt) {
        ticks++;
        if (ticks % 10 == 0 || !awake) {
            boolean near = open && Props.loaded(anchor) && Props.anyPlayerNear(anchor, audience) && built();
            if (awake && !near && seats.isEmpty()) sleep();
            if (!awake && near) wake();
        }
        if (!awake) return;
        clock += dt;
        for (var e : List.copyOf(seats.entrySet())) if (!e.getValue().seated()) service.leaveLater(this, e.getKey());
        if (round.update(now, seats.size(), racers.size())) enter(now);
        if (round.phase() == SmashRound.Phase.IDLE && !waiting.isEmpty()) callWaiting();
        countdown(now, dt);
        boolean play = round.phase() == SmashRound.Phase.PLAY, demo = round.phase() == SmashRound.Phase.IDLE;
        for (Racer r : racers) drive(r, dt, play, demo);
        if (play || demo) {
            for (var bump : physics.step(racers.stream().map(r -> r.car).toList(), dt)) crash(bump);
            for (Racer r : racers) {
                ram(r);
                powers(r);
            }
        }
        for (Walker w : walkers) if (w.body.step(dt, ThreadLocalRandom.current()))
            sound(w.at(), "minecraft:block.slime_block.fall", .8f, 1.3f);
        crowd(play);
        things(play);
        place();
        for (Walker w : walkers) w.show(dt);
        if (play) music();
        sparks(play || demo);
        guard(dt);
        if (clock >= nextText) {
            nextText = clock + .5;
            hud(now);
            ranking(now);
        }
        if (ticks % 4 == 0) bars();
    }

    private void enter(Instant now) {
        switch (round.phase()) {
            case IDLE, LOBBY -> {
            }
            case COUNTDOWN -> {
                sweep();
                for (Racer r : racers) {
                    r.clean();
                    line(r);
                }
            }
            case PLAY -> {
                for (Player p : seats.keySet()) title(p, "<green><b>START!", "<white>Busculeste tot ce misca", 900);
                sound(anchor, "minecraft:event.raid.horn", 2, 1.4f);
                nextPower = clock + 4;
                nextGolden = clock + cfg.getDouble("golden.every", 18) / 2;
            }
            case PODIUM -> finish(now);
        }
    }

    private void countdown(Instant now, double dt) {
        var phase = round.phase();
        double left = round.left(now);
        boolean second = Math.ceil(left) != Math.ceil(left + dt);
        if (phase == SmashRound.Phase.COUNTDOWN && second) {
            int n = (int) Math.ceil(left);
            for (Player p : seats.keySet()) title(p, "<yellow><b>" + Math.max(1, n), "<white>Pregatiti masinutele", 700);
            sound(anchor, "minecraft:block.note_block.hat", 2, 1);
        }
        if (phase == SmashRound.Phase.PLAY && second && left <= 5) sound(anchor, "minecraft:block.note_block.bit", 2, 1.6f);
    }

    private void callWaiting() {
        for (UUID id : List.copyOf(waiting)) {
            waiting.remove(id);
            Player p = org.bukkit.Bukkit.getPlayer(id);
            if (p == null || p.isDead() || p.isInsideVehicle() || p.getGameMode() == GameMode.SPECTATOR || service.busy(p)
                    || p.getWorld() != anchor.getWorld() || p.getLocation().distanceSquared(anchor) > audience * audience) continue;
            if (!board(p)) return;
            service.boarded(this, p);
        }
    }

    /** The end: everybody gets out, the first three climb the podium, the others stand in front of it. */
    private void finish(Instant now) {
        var order = ranked();
        podium = order.stream().map(r -> r.name() + "\n" + r.score).toList();
        sweep();
        for (int i = 0; i < order.size(); i++) {
            Racer r = order.get(i);
            int place = i + 1, score = r.score;
            Player p = r.player;
            if (score > bestScore) {
                bestScore = score;
                best = r.name();
            }
            if (p != null) {
                leave(p);
                if (place <= 3) p.teleport(layout.at(anchor.getWorld(), "busculada.podium." + place));
                title(p, place == 1 ? "<gold><b>LOCUL 1!" : "<yellow><b>Locul " + place, "<white>Scor " + score, 3500);
                pay(p, score, place, now);
            } else if (place <= 3) {
                var npc = person(layout.at(anchor.getWorld(), "busculada.podium." + place), DRIVERS[r.slot % DRIVERS.length]);
                npc.customName(Text.mm("<gold>" + place + ". <white>" + Text.escape(r.npcName)));
                npc.setCustomNameVisible(true);
                stage.add(npc);
            }
        }
        racers.forEach(Racer::clean);
        var steps = layout.at(anchor.getWorld(), "busculada.podium.1");
        for (Player p : service.audience(anchor, audience)) {
            p.playSound(steps, "minecraft:ui.toast.challenge_complete", 1, 1);
            p.spawnParticle(Particle.FIREWORK, steps.clone().add(0, 2.5, 0), 60, 2.5, 1, .5, .12);
        }
        service.showProps(this);
    }

    /** The results on the board while the podium stands: "name newline score", best first. */
    private List<String> podium = List.of();

    private void pay(Player p, int score, int place, Instant now) {
        p.sendMessage(Text.prefixed("<gold>Busculada: locul <white>" + place + "</white> cu scorul <white>" + score + "</white>.</gold>"));
        int points = Smash.bank(score, place, cfg.getInt("points.score-per-point", 25), cfg.getInt("points.max", 15));
        if (points <= 0) return;
        int perDay = cfg.getInt("points.per-day", 3), wait = cfg.getInt("points.cooldown", 300);
        if (!limits.available("busculada", p.getUniqueId(), now, perDay, wait)) {
            p.sendMessage(Text.prefixed("<gray>Runda de distractie: punctele se dau de " + perDay + " ori pe zi, la " + wait / 60 + " minute distanta.</gray>"));
            return;
        }
        try {
            limits.mark("busculada", p.getUniqueId(), now);
        } catch (IOException ex) {
            service.plugin().getLogger().log(Level.SEVERE, "busculada-limits.yml", ex);
            return;
        }
        service.plugin().points().award(p, points, "fair.busculada", name);
    }

    private List<Racer> ranked() {
        return racers.stream().sorted(Comparator.comparingInt((Racer r) -> -r.score).thenComparingInt(r -> r.player == null ? 1 : 0)).toList();
    }

    // ------------------------------------------------------------------ driving

    private void drive(Racer r, double dt, boolean play, boolean demo) {
        r.boost.step(dt);
        r.car.agility = 2.2;
        r.car.push = clock < r.springUntil ? 2.1 : 1;
        r.car.power = r.boost.power() * (demo ? cfg.getDouble("idle-speed", .45) : 1);
        if (r.player != null) {
            var input = r.player.getCurrentInput();
            boolean jump = input.isJump();
            if (jump && !r.jumping && play && r.boost.press()) {
                r.car.power = r.boost.power();
                sound(seat(r), "minecraft:entity.firework_rocket.launch", 1, 1.2f);
            }
            r.jumping = jump;
            if (!play) return;
            steer(r, input.isForward(), input.isBackward(), input.isLeft(), input.isRight(), dt);
        } else if (play || demo) npc(r, dt, play);
    }

    /** The keys work like walking: they say where to go, seen from the camera, and the car swings round to it. */
    private void steer(Racer r, boolean w, boolean s, boolean a, boolean d, double dt) {
        Double want = heading(w, s, a, d);
        if (want == null) {
            physics.drive(r.car, 0, 0, dt);
            return;
        }
        double target = r.player.getLocation().getYaw() + want;
        // S alone backs up, with the nose still pointing where you look.
        boolean back = s && !w && !a && !d;
        if (back) target += 180;
        double diff = BumperPhysics.wrap(target - r.car.yaw);
        double wheel = Math.clamp(diff / 14, -1, 1);
        physics.drive(r.car, back ? -1 : 1, back && r.car.speed < -.05 ? -wheel : wheel, dt);
    }

    /** Degrees from the camera for the keys held, or null for none. */
    static Double heading(boolean w, boolean s, boolean a, boolean d) {
        int forward = (w ? 1 : 0) - (s ? 1 : 0), right = (d ? 1 : 0) - (a ? 1 : 0);
        if (forward == 0 && right == 0) return null;
        return Math.toDegrees(Math.atan2(right, forward));
    }

    private void npc(Racer r, double dt, boolean play) {
        var random = ThreadLocalRandom.current();
        var car = r.car;
        if (r.reverse > 0) {
            r.reverse -= dt;
            physics.drive(car, -1, .7, dt);
            return;
        }
        r.stuck = Math.abs(car.speed) < .9 ? r.stuck + dt : 0;
        if (r.stuck > .8) {
            r.stuck = 0;
            r.reverse = .7;
            r.target = null;
        }
        if (r.target == null || clock > r.target[2] || Math.hypot(r.target[0] - car.x, r.target[1] - car.z) < 1.5) {
            double choice = random.nextDouble();
            if (choice < .35) {
                var victim = racers.get(random.nextInt(racers.size()));
                r.target = new double[]{victim.car.x, victim.car.z, clock + 2};
            } else if (choice < .7 && !walkers.isEmpty()) {
                var w = walkers.get(random.nextInt(walkers.size()));
                r.target = new double[]{w.body.x, w.body.z, clock + 2};
            } else r.target = new double[]{random.nextDouble(physics.minX + 1.5, physics.maxX - 1.5),
                    random.nextDouble(physics.minZ + 1.5, physics.maxZ - 1.5), clock + 3};
        }
        // A little slower than people, and they only boost and use their powers now and then.
        if (play) {
            car.power = r.boost.power() * .82;
            if (random.nextDouble() < dt * .12) r.boost.press();
            if (r.power != null && random.nextDouble() < dt * .4) use(r);
        }
        double want = RideMath.yaw(r.target[0] - car.x, r.target[1] - car.z);
        physics.drive(car, 1, Math.clamp(BumperPhysics.wrap(want - car.yaw) / 25, -.7, .7), dt);
    }

    /** Sends the cars to where the physics put them. */
    private void place() {
        for (Racer r : racers) {
            var at = seat(r);
            if (r.player != null) {
                Seat seat = seats.get(r.player);
                if (seat != null) seat.move(at);
            } else if (r.mount != null) r.mount.teleport(at, TeleportFlag.EntityState.RETAIN_PASSENGERS);
            if (r.npc != null) r.npc.setRotation((float) r.car.yaw, 0);
            r.body.move(floor(r.car.x, 0, r.car.z), Pose.facing(r.car.yaw));
            boolean springy = clock < r.springUntil;
            if (springy && r.spring == null) {
                r.spring = scene.add(Power.SPRING.model, nose(r), Pose.facing(r.car.yaw));
                service.showProps(this);
            } else if (!springy && r.spring != null) {
                r.spring.remove();
                r.spring = null;
            }
            if (r.spring != null) r.spring.move(nose(r), Pose.facing(r.car.yaw));
        }
    }

    private Location nose(Racer r) {
        double a = Math.toRadians(r.car.yaw);
        return floor(r.car.x - Math.sin(a) * 1.15, .45, r.car.z + Math.cos(a) * 1.15);
    }

    // ------------------------------------------------------------------ hits

    private Racer of(BumperPhysics.Car car) {
        for (Racer r : racers) if (r.car == car) return r;
        throw new IllegalStateException();
    }

    private void crash(BumperPhysics.Bump bump) {
        var at = floor(bump.x(), .8, bump.z());
        float loud = (float) Math.min(1, .3 + bump.strength() / 9);
        sound(at, "minecraft:entity.player.attack.knockback", loud, .9f);
        sound(at, "minecraft:block.note_block.basedrum", loud * .8f, .8f);
        int sparks = (int) Math.min(26, 6 + bump.strength() * 1.5);
        effect(at, p -> p.spawnParticle(Particle.CRIT, at, sparks, .25, .25, .25, .35));
        if (round.phase() != SmashRound.Phase.PLAY) return;
        Racer a = of(bump.a()), b = of(bump.b());
        hitCar(a, b, bump.byA(), bump.byB(), bump.nx(), bump.nz());
        hitCar(b, a, bump.byB(), bump.byA(), -bump.nx(), -bump.nz());
    }

    private void hitCar(Racer hitter, Racer other, double own, double theirs, double nx, double nz) {
        if (!Smash.rammed(own, theirs)) return;
        long pair = (long) hitter.slot << 8 | other.slot;
        if (clock - paid.getOrDefault(pair, -9.0) < .8) return;
        paid.put(pair, clock);
        double angle = Math.abs(BumperPhysics.wrap(RideMath.yaw(nx, nz) - other.car.yaw));
        int points = Smash.car(own, angle);
        if (clock < hitter.springUntil) {
            points = points * 3 / 2;
            sound(seat(hitter), "minecraft:block.slime_block.place", 1, .6f);
        }
        score(hitter, points, angle > 50 && angle < 130 ? "Din lateral!" : angle >= 130 ? "Cap in cap!" : "Din spate!");
        if (other.player != null) other.flash("<red>Te-a lovit " + Text.escape(hitter.name()) + "!");
    }

    /** A car against the people on the floor. */
    private void ram(Racer r) {
        double vx = r.car.vx(), vz = r.car.vz(), speed = Math.hypot(vx, vz);
        if (speed < Smash.NUDGE) return;
        for (Walker w : walkers) {
            double dx = w.body.x - r.car.x, dz = w.body.z - r.car.z, d = Math.hypot(dx, dz);
            if (d > RADIUS + Tourist.RADIUS || d > .1 && (vx * dx + vz * dz) / d < Smash.NUDGE) continue;
            if (!launch(w, vx, vz)) continue;
            r.car.speed *= .85;
            if (round.phase() == SmashRound.Phase.PLAY)
                score(r, Smash.tourist(speed, w.golden), w.golden ? "TURISTUL DE AUR!" : "Turist in aer!");
        }
    }

    private boolean launch(Walker w, double vx, double vz) {
        if (!w.body.launch(vx, vz, ThreadLocalRandom.current().nextDouble(-.35, .35))) return false;
        var at = w.at().add(0, 1, 0);
        sound(at, "minecraft:entity.puffer_fish.blow_up", 1, 1.8f);
        sound(at, "minecraft:entity.dolphin.play", .9f, 1.9f);
        effect(at, p -> {
            p.spawnParticle(Particle.CLOUD, at, 8, .2, .3, .2, .08);
            p.spawnParticle(Particle.CRIT, at, 14, .3, .4, .3, .4);
            if (w.golden) p.spawnParticle(Particle.FIREWORK, at, 24, .3, .4, .3, .15);
        });
        return true;
    }

    private void score(Racer r, int points, String why) {
        if (points <= 0) return;
        int times = r.combo.hit(clock);
        r.score += points * times;
        if (r.player == null) return;
        r.flash("<yellow><b>+" + points * times + "</b></yellow> <white>" + why + "</white>" + (times > 1 ? " <light_purple><b>COMBO x" + times : ""));
        r.player.playSound(r.player, "minecraft:entity.experience_orb.pickup", .6f, .9f + .18f * times);
    }

    // ------------------------------------------------------------------ power-ups

    private void things(boolean play) {
        pickups.removeIf(p -> {
            if (play) {
                p.piece.move(floor(p.x, .95 + .12 * Math.sin(clock * 3 + p.x), p.z), Pose.spin(clock * 2));
                return false;
            }
            p.piece.remove();
            return true;
        });
        slicks.removeIf(s -> {
            if (clock - s.from < SLICK_LASTS) return false;
            s.piece.remove();
            return true;
        });
        if (!play || clock < nextPower) return;
        nextPower = clock + cfg.getDouble("powerups.every", 7);
        if (pickups.size() >= cfg.getInt("powerups.most", 3)) return;
        var random = ThreadLocalRandom.current();
        double[] spot = SPOTS[random.nextInt(SPOTS.length)];
        double x = spot[0] + (physics.minX + physics.maxX) / 2, z = spot[1];
        if (pickups.stream().anyMatch(p -> p.x == x && p.z == z)) return;
        Power power = Power.values()[random.nextInt(Power.values().length)];
        pickups.add(new Pickup(power, x, z, scene.add(power.model, floor(x, .95, z), Pose.REST)));
        sound(floor(x, 1, z), "minecraft:block.amethyst_block.chime", 1, 1.2f);
        service.showProps(this);
    }

    private void powers(Racer r) {
        for (Pickup p : List.copyOf(pickups)) {
            if (r.power != null || Math.hypot(p.x - r.car.x, p.z - r.car.z) > RADIUS + .6) continue;
            pickups.remove(p);
            p.piece.remove();
            r.power = p.power;
            sound(seat(r), "minecraft:entity.item.pickup", 1, .8f);
            if (r.player != null) r.flash("<aqua><b>" + p.power.title + "</b></aqua> <white>click stanga ca sa o folosesti");
        }
        for (Slick s : slicks) {
            if (s.owner == r && clock - s.from < 2 || s.fooled.contains(r) || Math.hypot(s.x - r.car.x, s.z - r.car.z) > SLICK) continue;
            s.fooled.add(r);
            r.car.slip = 1.3;
            sound(seat(r), "minecraft:entity.slime.squish", 1, .7f);
            if (r.player != null) r.flash("<red>Ai alunecat pe ulei!");
            if (s.owner != r && round.phase() == SmashRound.Phase.PLAY) score(s.owner, 12, "Alunecus!");
        }
    }

    @Override
    void swing(Player player) {
        Racer r = racer(player);
        if (r != null && round.phase() == SmashRound.Phase.PLAY) use(r);
    }

    private void use(Racer r) {
        if (r.power == null) return;
        var power = r.power;
        r.power = null;
        double a = Math.toRadians(r.car.yaw);
        switch (power) {
            case HORN -> {
                var at = seat(r).add(0, .6, 0);
                sound(at, "minecraft:event.raid.horn", 3, 1.9f);
                effect(at, p -> {
                    for (int i = 0; i < 28; i++) {
                        double t = Math.PI * 2 * i / 28;
                        p.spawnParticle(Particle.CLOUD, at, 0, Math.cos(t), .02, Math.sin(t), .55);
                        p.spawnParticle(Particle.NOTE, at.getX() + Math.cos(t) * 2, at.getY() + .6, at.getZ() + Math.sin(t) * 2, 1);
                    }
                });
                // One blast is one hit for the combo, however many it blows away.
                int blown = 0;
                for (Racer o : racers) {
                    double dx = o.car.x - r.car.x, dz = o.car.z - r.car.z, d = Math.hypot(dx, dz);
                    if (o == r || d > HORN || d < .01) continue;
                    double push = 10 * (1.2 - d / HORN);
                    o.car.knockX += dx / d * push;
                    o.car.knockZ += dz / d * push;
                    blown++;
                }
                for (Walker w : walkers) {
                    double dx = w.body.x - r.car.x, dz = w.body.z - r.car.z, d = Math.hypot(dx, dz);
                    if (d < HORN && d > .01 && launch(w, dx / d * 7, dz / d * 7)) blown++;
                }
                score(r, 8 * blown, "Claxonat!");
            }
            case SPRING -> {
                r.springUntil = clock + SPRING_LASTS;
                sound(seat(r), "minecraft:block.piston.extend", 1, 1.5f);
            }
            case OIL -> {
                // Behind the car, and never under the rail.
                double x = Math.clamp(r.car.x + Math.sin(a) * 2, physics.minX + 1.3, physics.maxX - 1.3);
                double z = Math.clamp(r.car.z - Math.cos(a) * 2, physics.minZ + 1.3, physics.maxZ - 1.3);
                slicks.add(new Slick(r, x, z, clock, scene.add("busc_balta", floor(x, .02, z), Pose.spin(clock))));
                sound(seat(r), "minecraft:item.bucket.empty_lava", 1, 1.2f);
                service.showProps(this);
            }
        }
        if (r.player != null && power != Power.HORN) r.flash("<aqua><b>" + power.title + "!</b>");
    }

    // ------------------------------------------------------------------ the crowd on the floor

    private void crowd(boolean play) {
        boolean changed = walkers.removeIf(w -> {
            if (!w.golden || clock < w.until && play || w.body.state() != Tourist.State.WALK) return false;
            effect(w.at().add(0, 1, 0), p -> p.spawnParticle(Particle.CLOUD, w.at().add(0, 1, 0), 14, .2, .5, .2, .04));
            w.remove();
            return true;
        });
        long plain = walkers.stream().filter(w -> !w.golden).count();
        if (plain < tourists) {
            walkers.add(new Walker(OUTFITS[(int) plain % OUTFITS.length], false, Double.MAX_VALUE));
            changed = true;
        }
        if (play && clock >= nextGolden) {
            nextGolden = clock + cfg.getDouble("golden.every", 18);
            var w = new Walker(GOLDEN, true, clock + cfg.getDouble("golden.lasts", 12));
            walkers.add(w);
            sound(w.at(), "minecraft:block.bell.use", 1.5f, 1.8f);
            for (Player p : seats.keySet()) racer(p).flash("<gold><b>A aparut turistul de aur!");
            changed = true;
        }
        if (changed) service.showProps(this);
    }

    /** Somebody on foot on the floor is pushed over the nearest rail, and put outside if that does not work. */
    private void guard(double dt) {
        if (ticks % 4 != 0) return;
        for (Player p : anchor.getWorld().getPlayers()) {
            var l = p.getLocation();
            double x = l.getX() - anchor.getX(), y = l.getY() - anchor.getY(), z = l.getZ() - anchor.getZ();
            if (p.isInsideVehicle() || p.isFlying() || p.getGameMode() == GameMode.SPECTATOR || y < -1 || y > 4.5
                    || x < physics.minX || x > physics.maxX || z < physics.minZ || z > physics.maxZ) {
                inside.remove(p);
                continue;
            }
            double since = inside.merge(p, dt * 4, Double::sum);
            if (since > 4) {
                inside.remove(p);
                service.land(p, exit());
                p.sendActionBar(Text.mm("<gold>Pe pista stau doar masinutele. Intrarea e la poarta verde.</gold>"));
                continue;
            }
            if (clock - shoved.getOrDefault(p, -9.0) < .7) continue;
            shoved.put(p, clock);
            double west = x - physics.minX, east = physics.maxX - x, north = z - physics.minZ, south = physics.maxZ - z;
            double least = Math.min(Math.min(west, east), Math.min(north, south));
            var out = least == south ? new Vector(0, 0, 1) : least == north ? new Vector(0, 0, -1) : least == west ? new Vector(-1, 0, 0) : new Vector(1, 0, 0);
            p.setVelocity(out.multiply(.75).setY(.62));
            p.playSound(l, "minecraft:block.slime_block.hit", .8f, 1.2f);
            p.sendActionBar(Text.mm("<gold>Hopa! Pe pista stau doar masinutele.</gold>"));
        }
        shoved.keySet().removeIf(p -> !p.isOnline());
        inside.keySet().removeIf(p -> !p.isOnline());
    }

    // ------------------------------------------------------------------ what people see and hear

    private void effect(Location at, java.util.function.Consumer<Player> each) {
        service.audience(at, 48).forEach(each);
    }

    private void sound(Location at, String sound, float volume, float pitch) {
        // While nobody plays the arena only murmurs.
        float v = round.phase() == SmashRound.Phase.IDLE ? volume * .35f : volume;
        for (Player p : service.audience(at, 40)) p.playSound(at, sound, v, pitch);
    }

    private static void title(Player p, String title, String sub, long stay) {
        p.showTitle(Title.title(Text.mm(title), Text.mm(sub), Title.Times.times(java.time.Duration.ZERO,
                java.time.Duration.ofMillis(stay), java.time.Duration.ofMillis(200))));
    }

    private void sparks(boolean moving) {
        if (!moving || ticks % 3 != 0) return;
        Racer r = racers.get(ThreadLocalRandom.current().nextInt(racers.size()));
        double a = Math.toRadians(r.car.yaw);
        // The mast stands half a block behind the driver.
        var tip = floor(r.car.x + Math.sin(a) * .55, 4.85, r.car.z - Math.cos(a) * .55);
        int n = r.boost.on() ? 10 : 3;
        effect(tip, p -> p.spawnParticle(Particle.ELECTRIC_SPARK, tip, n, .12, .05, .12, .25));
    }

    /** A fairground "oom-pah" on note blocks, 150 beats a minute, from the clock. */
    private void music() {
        int now = (int) (clock * 5);
        if (now == beat) return;
        beat = now;
        int[] melody = {12, 16, 19, 16, 14, 17, 21, 17, 12, 16, 19, 24, 23, 19, 17, 14};
        int bar = now / 4 % 4, step = now % 2;
        int root = new int[]{0, 5, 7, 0}[bar];
        for (Player p : service.audience(anchor, 40)) {
            if (step == 0) p.playSound(anchor, "minecraft:block.note_block." + (now % 4 == 0 ? "bass" : "bit"), 1.2f, pitch(now % 4 == 0 ? root + 5 : root + 12));
            p.playSound(anchor, "minecraft:block.note_block.flute", .8f, pitch(melody[now % melody.length] - 4));
        }
    }

    private static float pitch(int semitone) {
        return (float) Math.pow(2, (Math.clamp(semitone, 0, 24) - 12) / 12.0);
    }

    private void bars() {
        for (Racer r : racers) {
            if (r.player == null) continue;
            if (clock < r.flashUntil) {
                r.player.sendActionBar(Text.mm(r.flash));
                continue;
            }
            int full = (int) Math.round(r.boost.charge() * 10);
            r.player.sendActionBar(Text.mm("<white>Boost " + (full == 10 ? "<green>" : "<gold>") + "▮".repeat(full) + "<dark_gray>" + "▮".repeat(10 - full)
                    + "</dark_gray> <gray>|</gray> " + (r.power == null ? "<gray>fara putere" : "<aqua>" + r.power.title + " <white>(click stanga)")));
        }
    }

    private static String time(double seconds) {
        int s = (int) Math.ceil(seconds);
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }

    private void hud(Instant now) {
        var order = ranked();
        double left = round.left(now);
        for (int i = 0; i < order.size(); i++) {
            Racer r = order.get(i);
            if (r.bar == null) continue;
            switch (round.phase()) {
                case LOBBY -> {
                    r.bar.name(Text.mm("<yellow><b>BUSCULADA</b></yellow> <white>pornim in " + (int) Math.ceil(left) + " s, " + seats.size() + " jucatori"));
                    r.bar.progress((float) Math.clamp(left / cfg.getDouble("lobby", 12), 0, 1));
                }
                case PLAY -> {
                    int combo = r.combo.alive(clock);
                    r.bar.name(Text.mm("<yellow><b>Locul " + (i + 1) + "</b></yellow> <gray>|</gray> <white>scor <b>" + r.score + "</b> <gray>|</gray> "
                            + (left <= 10 ? "<red>" : "<aqua>") + time(left) + "<reset>" + (combo > 1 ? " <light_purple><b>x" + combo : "")));
                    r.bar.progress((float) Math.clamp(left / cfg.getDouble("round", 90), 0, 1));
                }
                default -> r.bar.name(Text.mm("<yellow><b>Pregatiti masinutele!"));
            }
        }
    }

    private void ranking(Instant now) {
        var s = new StringBuilder();
        switch (round.phase()) {
            case IDLE -> {
                s.append("<b><yellow>BUSCULADA</yellow></b>\n<white>Intra pe la poarta verde\n<light_purple>Loveste masini si turisti");
                if (bestScore > 0) s.append("\n<gold>Campion: <white>").append(Text.escape(best)).append(" <yellow>").append(bestScore);
            }
            case LOBBY, COUNTDOWN -> s.append("<b><yellow>BUSCULADA</yellow></b>\n<white>Pornim in <b>").append((int) Math.ceil(round.left(now)))
                    .append("</b> s\n<aqua>Jucatori: ").append(seats.size()).append(" din ").append(racers.size()).append("\n<gray>Mai e loc la poarta verde");
            case PLAY -> {
                s.append("<b><yellow>").append(time(round.left(now))).append("</yellow></b>");
                var order = ranked();
                for (int i = 0; i < Math.min(5, order.size()); i++) row(s, i, order.get(i).name(), order.get(i).score, order.get(i).player != null);
            }
            case PODIUM -> {
                s.append("<b><gold>PODIUM</gold></b>");
                for (int i = 0; i < Math.min(5, podium.size()); i++) {
                    String[] p = podium.get(i).split("\n");
                    row(s, i, p[0], Integer.parseInt(p[1]), false);
                }
            }
        }
        var text = Text.mm(s.toString());
        for (TextDisplay b : boards) if (b.isValid()) b.text(text);
        if (round.phase() != SmashRound.Phase.PODIUM && stage.removeIf(e -> e instanceof Mannequin && removed(e))) service.showProps(this);
    }

    private static boolean removed(Entity e) {
        e.remove();
        return true;
    }

    private static void row(StringBuilder s, int i, String name, int score, boolean player) {
        s.append('\n').append(i == 0 ? "<gold>" : i == 1 ? "<white>" : i == 2 ? "<#e08a5a>" : "<gray>").append(i + 1).append(". ")
                .append(player ? "<b>" : "").append(Text.escape(name)).append(player ? "</b>" : "").append(" <yellow>").append(score).append("</yellow>");
    }

    @Override
    String state() {
        if (!Props.loaded(layout.at(anchor.getWorld(), "busculada.board.north"))) return "doarme (nu e nimeni aproape)";
        if (!built()) return "neconstruita (/nebuniru gen busculada paste)";
        return !awake ? "doarme (nu e nimeni aproape)" : switch (round.phase()) {
            case IDLE -> "libera";
            case LOBBY -> "se aduna jucatorii, " + seats.size();
            case COUNTDOWN -> "numaratoare";
            case PLAY -> "runda in curs, " + seats.size() + " jucatori, " + walkers.size() + " turisti";
            case PODIUM -> "podium";
        } + (waiting.isEmpty() ? "" : ", " + waiting.size() + " la rand");
    }
}
