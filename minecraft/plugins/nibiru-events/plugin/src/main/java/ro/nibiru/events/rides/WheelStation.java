package ro.nibiru.events.rides;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ro.nibiru.events.life.NpcSkins;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/**
 * What stands at the foot of the Ferris wheel: the lit boarding zone, the counter, the operator with the control desk
 * and the electric cabinet. Everything is a display or an NPC: no block changes. The desk, cabinet and counter board
 * only appear when BetterModel has them ({@code models/rides/README.md}, "Wheel station").
 */
final class WheelStation {
    /** What the station shows, in lamp colours. */
    enum Light {
        OPEN("lime", "lamp_green", "<green>", Color.fromRGB(0x36e68b)),
        BOARDING("yellow", "lamp_amber", "<gold>", Color.fromRGB(0xffb421)),
        RUNNING("red", "lamp_red", "<red>", Color.fromRGB(0xff394b)),
        STOPPED("red", "lamp_red", "<red>", Color.fromRGB(0xff394b)),
        CLOSED("gray", null, "<gray>", null);

        private final String block, lamp, text;
        private final Color dust;

        Light(String block, String lamp, String text, Color dust) {
            this.block = "minecraft:" + block + "_concrete";
            this.lamp = lamp;
            this.text = text;
            this.dust = dust;
        }

        static Light of(WheelCycle<?> cycle, boolean open) {
            if (!open) return CLOSED;
            if (cycle.halted()) return STOPPED;
            return switch (cycle.phase()) {
                case CRUISE -> cycle.waiting() == 0 ? OPEN : BOARDING;
                case BRAKE, LOAD -> BOARDING;
                case RUN -> RUNNING;
            };
        }

        /** Whether the lamp is lit {@code ms} into the second: amber blinks, an emergency stop blinks fast. */
        boolean lit(long ms) {
            return switch (this) {
                case BOARDING -> ms % 1000 < 500;
                case STOPPED -> ms % 400 < 200;
                case CLOSED -> false;
                default -> true;
            };
        }
    }

    /** The board: one big word or number and a line under it. */
    record Sign(String big, String small) {
        static Sign of(WheelCycle<?> cycle, boolean open, double countdown) {
            if (!open) return new Sign("INCHIS", "Revino mai tarziu");
            if (cycle.halted()) return new Sign("STOP", "Roata sta pe loc cateva momente");
            return switch (cycle.phase()) {
                case CRUISE -> cycle.waiting() == 0 ? new Sign("URCA", "Stai in zona luminata si pornim in " + clock(countdown) + "s")
                        : new Sign(clock(cycle.untilBoarding()), people(cycle.waiting()));
                case BRAKE, LOAD -> new Sign(String.valueOf(cycle.toSeat()), "urca acum, ramai in zona");
                case RUN -> new Sign(clock(cycle.untilBoarding()), "pana la urmatoarea imbarcare");
            };
        }
    }

    /** Seconds as players read them: 45, 1:05. */
    static String clock(double seconds) {
        int s = (int) Math.ceil(seconds - 1e-6);
        return s < 60 ? String.valueOf(Math.max(0, s)) : s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }

    static String people(int count) {
        return count == 1 ? "1 asteapta" : count + " asteapta";
    }

    private static final double NEAR = 40;
    private static final String PANEL = "rides_wheel_panel", CABINET = "rides_wheel_cabinet", COUNTER = "rides_wheel_counter";
    private static final List<String> LAMPS = List.of("lamp_green", "lamp_amber", "lamp_red");

    private final RidesService service;
    private final FerrisWheel ride;
    private final double countdown;
    final Location zone, board, panel, cabinet, counter, operator;
    final double width, depth;
    private final String operatorName, operatorSkin;

    private Scene desk, box, post;
    private Scene.Piece lever, needle, boxLamp, spark;
    private final List<Scene.Piece> lamps = new ArrayList<>();
    private final List<BlockDisplay> edges = new ArrayList<>();
    private TextDisplay floor, number, line, screen;
    private Mannequin npc;
    private Light shown;
    private Sign sign;
    private double push, reading;
    private long checked, sparks;

    WheelStation(RidesService service, FerrisWheel ride, ConfigurationSection cfg, double countdown) {
        this.service = service;
        this.ride = ride;
        this.countdown = countdown;
        zone = ride.at("zone", 0, 0, -11.5);
        var size = cfg.getDoubleList("zone-size");
        width = size.size() == 2 ? size.get(0) : 10;
        depth = size.size() == 2 ? size.get(1) : 6.5;
        board = ride.at("board", 0, 6.5, -7);
        panel = placed(cfg, "panel", -6, -6.5);
        cabinet = placed(cfg, "cabinet", -8, -6.5);
        counter = placed(cfg, "counter", 6.5, -6.5);
        // The operator stands in front of the desk and looks at it, with the wheel behind it.
        var front = Pose.facing(panel.getYaw()).apply(new Vector3f(-.1f, 0, -1.25f));
        operator = panel.clone().add(front.x, 0, front.z);
        operator.setYaw(panel.getYaw() + 180);
        operatorName = cfg.getString("operator.name", "Nea Volt");
        operatorSkin = cfg.getString("operator.skin", "staff_1");
    }

    /** {@code [x, y, z, yaw]} from the anchor; the front of the model looks towards the yaw. */
    private Location placed(ConfigurationSection cfg, String key, double x, double z) {
        var list = cfg.getDoubleList(key);
        boolean set = list.size() >= 3;
        var at = ride.anchor.clone().add(set ? list.get(0) : x, set ? list.get(1) : 0, set ? list.get(2) : z);
        at.setYaw(list.size() == 4 ? list.get(3).floatValue() : 180);
        at.setPitch(0);
        return at;
    }

    boolean inZone(Location at) {
        return at.getWorld() == zone.getWorld() && Math.abs(at.getX() - zone.getX()) <= width / 2
                && Math.abs(at.getZ() - zone.getZ()) <= depth / 2 && at.getY() > zone.getY() - 1 && at.getY() < zone.getY() + 2.5;
    }

    boolean hasDesk() {
        return desk != null;
    }

    // ------------------------------------------------------------------ every tick

    void tick(Instant now, double dt, WheelCycle<?> cycle) {
        long ms = now.toEpochMilli();
        var light = Light.of(cycle, ride.open);
        if (Math.abs(ms - checked) >= 500) {
            checked = ms;
            presence(light);
        }
        var next = Sign.of(cycle, ride.open, countdown);
        if (light != shown || !next.equals(sign)) {
            if (light != shown) for (var edge : edges) edge.setBlock(org.bukkit.Bukkit.createBlockData(light.block));
            shown = light;
            sign = next;
            write();
        }
        if (desk != null) {
            var base = Pose.facing(panel.getYaw());
            boolean run = ride.open && !cycle.halted() && (cycle.phase() == WheelCycle.Phase.CRUISE || cycle.phase() == WheelCycle.Phase.RUN);
            push += Math.clamp((run ? 60 : 0) - push, -200 * dt, 200 * dt);
            lever.move(pivot(panel, base, 7, 17, -3), Pose.of(new Quaternionf(base.turn()).rotateX((float) Math.toRadians(push))));
            // The gauge follows the wheel with a little inertia.
            reading += (cycle.speed() - reading) * Math.min(1, dt * 5);
            needle.move(pivot(panel, base, -8.5, 20, 3.25),
                    Pose.of(new Quaternionf(base.turn()).rotateZ((float) (Math.PI * Math.round(reading * 90) / 90))));
            for (int i = 0; i < LAMPS.size(); i++) lamps.get(i).show(LAMPS.get(i).equals(light.lamp) && light.lit(ms));
        }
        if (box != null) {
            // The clip "idle" of the cabinet, 6 s: the lamp blinks twice, one spark.
            long at = ms % 6000;
            boxLamp.show(!(at >= 1050 && at < 1350 || at >= 4050 && at < 4350));
            boolean flash = at >= 4050 && at < 4200 || ms < sparks && ms % 200 < 100;
            if (flash && !sparking) crackle(false);
            sparking = flash;
            spark.show(flash);
        }
    }

    private boolean sparking;

    /** Sparks at the desk and the cabinet after somebody touched the buttons. */
    void zap(Instant now) {
        sparks = now.toEpochMilli() + 1200;
        crackle(true);
    }

    private void crackle(boolean desk) {
        var at = (desk ? panel : cabinet).clone().add(0, 1.2, -.4);
        for (Player p : Props.playersNear(at, 16)) {
            p.spawnParticle(Particle.ELECTRIC_SPARK, at, desk ? 14 : 4, .3, .2, .15, .05);
            if (desk) p.playSound(at, "minecraft:block.redstone_torch.burnout", .5f, 1.4f);
        }
    }

    // ------------------------------------------------------------------ what exists while players are near

    private void presence(Light light) {
        models();
        boolean near = Props.loaded(zone) && Props.anyPlayerNear(zone, NEAR);
        if (!near) {
            clear();
            return;
        }
        if (edges.isEmpty() || edges.stream().anyMatch(e -> !e.isValid())) outline(light);
        if (gone(floor)) {
            floor = text(zone.clone().add(0, .04, 0), 180, 2.2f, Display.Billboard.FIXED, new Quaternionf().rotationX((float) (-Math.PI / 2)));
            sign = null;
        }
        if (gone(number)) {
            number = text(board, 0, 6, Display.Billboard.VERTICAL, new Quaternionf());
            line = text(board.clone().add(0, -.7, 0), 0, 1.8f, Display.Billboard.VERTICAL, new Quaternionf());
            sign = null;
        }
        if (post != null && gone(screen)) {
            var glass = pivot(counter, Pose.facing(counter.getYaw()), 0, 40, -3.25);
            screen = text(glass, counter.getYaw(), 4, Display.Billboard.FIXED, new Quaternionf());
            sign = null;
        }
        if (desk != null && gone(npc)) operator();
        var viewers = Props.playersNear(zone, NEAR);
        var all = new ArrayList<Entity>(edges);
        all.addAll(List.of(floor, number, line));
        if (screen != null) all.add(screen);
        if (npc != null) all.add(npc);
        for (Entity e : all) if (e.isValid()) Props.audience(service.plugin(), e, viewers);
        if (light.dust != null) glitter(light, viewers);
    }

    private static boolean gone(Entity e) {
        return e == null || !e.isValid();
    }

    /** The desk, cabinet and counter are furniture: they stay, like the ride's own models. */
    private void models() {
        var models = service.models();
        if (desk == null && models.has(PANEL)) {
            var base = Pose.facing(panel.getYaw());
            desk = new Scene(models);
            desk.add(PANEL, panel, base);
            lever = desk.add(PANEL, "lever", pivot(panel, base, 7, 17, -3), base);
            needle = desk.add(PANEL, "needle", pivot(panel, base, -8.5, 20, 3.25), base);
            lamps.clear();
            for (int i = 0; i < LAMPS.size(); i++) {
                var lamp = desk.add(PANEL, LAMPS.get(i), pivot(panel, base, 9 - 5.5 * i, 20.25, 4), base);
                lamp.show(false);
                lamps.add(lamp);
            }
        }
        if (box == null && models.has(CABINET)) {
            var base = Pose.facing(cabinet.getYaw());
            box = new Scene(models);
            box.add(CABINET, cabinet, base);
            box.add(CABINET, "cabinet_coil", pivot(cabinet, base, -4, 13, -3), base);
            boxLamp = box.add(CABINET, "cabinet_lamp", pivot(cabinet, base, -5, 30, -4.5), base);
            spark = box.add(CABINET, "cabinet_spark", pivot(cabinet, base, -4, 19, -4.5), base);
            spark.show(false);
        }
        if (post == null && models.has(COUNTER)) {
            post = new Scene(models);
            post.add(COUNTER, counter, Pose.facing(counter.getYaw()));
        }
        for (Scene scene : scenes()) scene.keep();
    }

    private List<Scene> scenes() {
        return java.util.stream.Stream.of(desk, box, post).filter(java.util.Objects::nonNull).toList();
    }

    /** New items after BetterModel reloaded. */
    void refresh() {
        scenes().forEach(Scene::refresh);
    }

    /** A point of a model, in sixteenths as it was drawn. */
    private static Location pivot(Location foot, Pose base, double x, double y, double z) {
        var p = base.apply(new Vector3f((float) (x / 16), (float) (y / 16), (float) (z / 16)));
        return foot.clone().add(p.x, p.y, p.z);
    }

    private void outline(Light light) {
        edges.forEach(Entity::remove);
        edges.clear();
        float w = (float) width, d = (float) depth, t = .16f, h = .12f;
        for (int s : new int[]{-1, 1}) {
            edges.add(Seat.spawn(flat(zone), light.block, new Vector3f(w, h, t), new Vector3f(-w / 2, 0, s * d / 2 - t / 2)));
            edges.add(Seat.spawn(flat(zone), light.block, new Vector3f(t, h - .004f, d), new Vector3f(s * w / 2 - t / 2, 0, -d / 2)));
            for (int c : new int[]{-1, 1})
                edges.add(Seat.spawn(flat(zone), light.block, new Vector3f(.34f, .5f, .34f),
                        new Vector3f(s * w / 2 - .17f, 0, c * d / 2 - .17f)));
        }
    }

    private static Location flat(Location at) {
        return new Location(at.getWorld(), at.getX(), at.getY(), at.getZ());
    }

    /** A few motes of light over the edge, for players close enough to care. */
    private void glitter(Light light, List<Player> viewers) {
        var random = ThreadLocalRandom.current();
        var dust = new Particle.DustOptions(light.dust, 1);
        for (int i = 0; i < 5; i++) {
            boolean side = random.nextDouble() < depth / (width + depth);
            double x = side ? (random.nextBoolean() ? .5 : -.5) : random.nextDouble() - .5;
            double z = side ? random.nextDouble() - .5 : (random.nextBoolean() ? .5 : -.5);
            var at = zone.clone().add(x * width, .3 + random.nextDouble() * .7, z * depth);
            for (Player p : viewers)
                if (p.getLocation().distanceSquared(zone) < 24 * 24) p.spawnParticle(Particle.DUST, at, 1, 0, 0, 0, 0, dust);
        }
    }

    private TextDisplay text(Location at, float yaw, float scale, Display.Billboard billboard, Quaternionf turn) {
        var spot = flat(at);
        spot.setYaw(yaw);
        return spot.getWorld().spawn(spot, TextDisplay.class, d -> {
            Props.tag(d, Seat.TAG);
            d.setVisibleByDefault(false);
            d.setBillboard(billboard);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            d.setShadowed(billboard == Display.Billboard.VERTICAL);
            d.setViewRange(2);
            size(d, scale, turn);
        });
    }

    /** Text grows up from its entity; this keeps it centred there at any size. */
    private static void size(TextDisplay d, float scale, Quaternionf turn) {
        d.setTransformation(new Transformation(turn.transform(new Vector3f(0, -.125f * scale, 0)), new Quaternionf(turn),
                new Vector3f(scale), new Quaternionf()));
    }

    private void write() {
        if (gone(number) || gone(floor)) return;
        String color = shown.text;
        number.text(Text.mm(color + "<bold>" + sign.big()));
        size(number, sign.big().length() > 3 ? 4.5f : 6, new Quaternionf());
        line.text(Text.mm("<white>" + sign.small()));
        floor.text(Text.mm(color + "<bold>ZONA DE IMBARCARE"));
        if (gone(screen)) return;
        screen.text(Text.mm(color + sign.big()));
        // The free glass is 2 x 1.125 blocks; a digit is 0.15 wide at size 1.
        size(screen, Math.min(5, 1.85f / (.15f * sign.big().length())), new Quaternionf());
    }

    private void operator() {
        npc = operator.getWorld().spawn(operator, Mannequin.class, m -> {
            Props.tag(m, Seat.TAG);
            m.setVisibleByDefault(false);
            m.setGravity(false);
            m.setInvulnerable(true);
            m.setSilent(true);
            m.setCollidable(false);
            m.setRemoveWhenFarAway(false);
            m.setDescription(null);
            m.customName(Text.mm("<gold>" + operatorName));
            m.setCustomNameVisible(true);
            NpcSkins.apply(m, operatorSkin, NpcSkins.slim(operatorSkin), service.plugin().getLogger());
        });
        service.listen(npc, ride, FerrisWheel.PANEL);
    }

    /** The operator pulls the lever. */
    void pull() {
        if (!gone(npc)) npc.swingMainHand();
    }

    private void clear() {
        edges.forEach(Entity::remove);
        edges.clear();
        for (Entity e : new Entity[]{floor, number, line, screen, npc}) if (e != null) e.remove();
        if (npc != null) service.forget(npc);
        floor = number = line = screen = null;
        npc = null;
        sign = null;
    }

    void close() {
        clear();
        scenes().forEach(Scene::close);
        desk = box = post = null;
        lamps.clear();
    }
}
