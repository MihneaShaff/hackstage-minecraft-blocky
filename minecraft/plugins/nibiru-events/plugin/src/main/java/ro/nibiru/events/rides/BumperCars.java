package ro.nibiru.events.rides;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.joml.Vector3f;
import ro.nibiru.events.util.Text;

/**
 * Bumper cars ({@code Fun.bumperCars}): the rider drives a car with W/S (throttle) and A/D (steering), read from
 * the player's input ({@code Player#getCurrentInput}); SPACE honks. Cars bounce off the arena walls, ey's parked
 * block cars and each other. With few drivers, NPC cars join and chase. Walking players in the arena get knocked.
 */
final class BumperCars extends Ride {
    private static final String[] COLOURS = {"red", "blue", "lime", "orange", "magenta", "cyan", "yellow", "purple"};
    private static final List<String> MODELS = List.of("rides_bumper_car", "rides_bumper_car_ice", "rides_bumper_car_gold",
            "rides_bumper_car_mint", "rides_bumper_car_pink");
    private static final Vector3f BODY = new Vector3f(1.15f, .5f, 1.6f);

    private final BumperPhysics physics;
    private final Map<Player, BumperPhysics.Car> driven = new LinkedHashMap<>();
    private final Map<Player, Instant> started = new HashMap<>();
    private final Set<BumperPhysics.Car> npcs = new LinkedHashSet<>();
    /** What an NPC car looks like: a block display, or a model (which a driver's car has too). */
    private final Map<BumperPhysics.Car, BlockDisplay> blocks = new HashMap<>();
    private final Map<BumperPhysics.Car, Scene.Piece> bodies = new HashMap<>();
    private final Map<BumperPhysics.Car, double[]> targets = new HashMap<>();
    private final Map<Player, Long> honked = new HashMap<>(), knocked = new HashMap<>();
    private final int maxDrivers, npcCars;
    private final double session;
    private int colour;

    BumperCars(RidesService service, String id, ConfigurationSection cfg, Location anchor) {
        super(service, id, cfg, anchor);
        List<Integer> arena = cfg.getIntegerList("arena");
        int x0 = arena.size() == 4 ? arena.get(0) : -8, z0 = arena.size() == 4 ? arena.get(1) : -5;
        int x1 = arena.size() == 4 ? arena.get(2) : 8, z1 = arena.size() == 4 ? arena.get(3) : 5;
        Set<Long> blocked = new HashSet<>();
        // Solid blocks on the floor (ey's parked cars) are obstacles; scanned once from the live world.
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            var block = anchor.clone().add(x, 0, z).getBlock();
            if (!block.isPassable()) blocked.add(BumperPhysics.cell(x, z));
        }
        physics = new BumperPhysics(x0 - .5, z0 - .5, x1 + .5, z1 + .5, blocked, cfg.getDouble("max-speed", 7));
        maxDrivers = cfg.getInt("drivers", 8);
        npcCars = cfg.getInt("npc-cars", 4);
        session = cfg.getDouble("session", 120);
    }

    private Location place(BumperPhysics.Car car) {
        var at = anchor.clone().add(car.x, .5, car.z);
        at.setYaw((float) car.yaw);
        return at;
    }

    /** A free spot: not in a block, not on another car. */
    private double[] free() {
        var random = ThreadLocalRandom.current();
        for (int i = 0; i < 60; i++) {
            double x = random.nextDouble(physics.minX + 1, physics.maxX - 1);
            double z = random.nextDouble(physics.minZ + 1, physics.maxZ - 1);
            if (physics.blocked.contains(BumperPhysics.cell((int) Math.round(x), (int) Math.round(z)))) continue;
            boolean clear = true;
            for (var car : cars()) if (Math.hypot(car.x - x, car.z - z) < 2.2) clear = false;
            if (clear) return new double[]{x, z};
        }
        return null;
    }

    private List<BumperPhysics.Car> cars() {
        List<BumperPhysics.Car> all = new ArrayList<>(driven.values());
        all.addAll(npcs);
        return all;
    }

    @Override
    List<String> models() {
        return MODELS;
    }

    /** With models the NPC cars stay in the hall between sessions, parked in a row along the south wall. */
    @Override
    void build() {
        for (int i = 0; i < npcCars; i++) {
            double x = physics.minX + (physics.maxX - physics.minX) * (i + .5) / npcCars, z = physics.maxZ - 1.2;
            if (!physics.blocked.contains(BumperPhysics.cell((int) Math.round(x), (int) Math.round(z))))
                addNpc(new BumperPhysics.Car(x, z, 180, true));
        }
    }

    @Override
    void undress() {
        clearNpcs();
        super.undress();
    }

    private void addNpc(BumperPhysics.Car car) {
        npcs.add(car);
        body(car);
        if (scene != null) return;
        blocks.put(car, Seat.spawn(place(car), nextColour(), BODY, bodyOffset()));
        service.showProps(this);
    }

    private void removeNpc(BumperPhysics.Car car) {
        npcs.remove(car);
        targets.remove(car);
        var block = blocks.remove(car);
        if (block != null) block.remove();
        var body = bodies.remove(car);
        if (body != null) body.remove();
    }

    private void body(BumperPhysics.Car car) {
        if (scene != null) bodies.put(car, scene.add(MODELS.get(colour++ % MODELS.size()), floor(car), Pose.facing(car.yaw)));
    }

    private Location floor(BumperPhysics.Car car) {
        return anchor.clone().add(car.x, 0, car.z);
    }

    private void moveBodies() {
        bodies.forEach((car, body) -> body.move(floor(car), Pose.facing(car.yaw)));
    }

    private String nextColour() {
        return "minecraft:" + COLOURS[colour++ % COLOURS.length] + "_concrete";
    }

    private static Vector3f bodyOffset() {
        return new Vector3f(-BODY.x / 2, -.55f, -BODY.z / 2);
    }

    private void pole(Seat seat, Location at) {
        seat.part(at, "minecraft:end_rod[facing=up]", new Vector3f(1, 4.3f, 1), new Vector3f(-.5f, -.1f, -1.15f));
    }

    @Override
    String click(Player player, String button, Instant now) {
        if (driven.size() >= maxDrivers) return "Toate masinutele sunt ocupate. Revino imediat.";
        double[] spot = free();
        if (spot == null) return "Pista e plina. Revino imediat.";
        var car = new BumperPhysics.Car(spot[0], spot[1], ThreadLocalRandom.current().nextDouble(-180, 180), false);
        Location at = place(car);
        var seat = scene != null ? bare(at) : new Seat(at, nextColour(), BODY, bodyOffset());
        if (scene == null) pole(seat, at);
        if (!seat.mount(service, player)) {
            seat.remove();
            return "Nu te-am putut aseza. Mai incearca o data.";
        }
        if (scene != null) player.setRotation((float) car.yaw, 0);
        body(car);
        seats.put(player, seat);
        driven.put(player, car);
        started.put(player, now);
        service.showProps(this);
        player.sendActionBar(Text.mm("<aqua>W/S: accelerezi • A/D: virezi • SPACE: claxon • SHIFT: cobori</aqua>"));
        player.playSound(player.getLocation(), "minecraft:block.note_block.bit", .8f, 1.4f);
        return null;
    }

    @Override
    void left(Player player) {
        var car = driven.remove(player);
        var body = bodies.remove(car);
        if (body != null && npcs.size() + driven.size() < npcCars) {
            // An NPC car made room for this driver: theirs stays in the hall instead.
            var parked = new BumperPhysics.Car(car.x, car.z, car.yaw, true);
            parked.speed = car.speed;
            npcs.add(parked);
            bodies.put(parked, body);
        } else if (body != null) body.remove();
        started.remove(player);
        honked.remove(player);
    }

    @Override
    void tick(Instant now, double dt) {
        for (var entry : List.copyOf(seats.entrySet()))
            if (!entry.getValue().seated()) service.leaveLater(this, entry.getKey());
        if (driven.isEmpty()) {
            if (scene == null) clearNpcs();
            else if (npcs.stream().anyMatch(c -> Math.hypot(c.vx(), c.vz()) > .02)) {
                // The last driver left: the cars roll to a stop where they are.
                for (var car : npcs) physics.drive(car, 0, 0, dt);
                physics.step(cars(), dt);
                moveBodies();
            }
            return;
        }
        long ms = now.toEpochMilli();
        for (var entry : List.copyOf(driven.entrySet())) {
            Player p = entry.getKey();
            double used = seconds(started.get(p), now);
            if (used >= session) {
                leave(p);
                p.sendActionBar(Text.mm("<green>Timpul s-a terminat. Multumim pentru cursa!</green>"));
                continue;
            }
            var input = p.getCurrentInput();
            int throttle = input.isForward() ? 1 : input.isBackward() ? -1 : 0;
            int steer = input.isLeft() ? -1 : input.isRight() ? 1 : 0;
            physics.drive(entry.getValue(), throttle, steer, dt);
            if (input.isJump() && ms - honked.getOrDefault(p, 0L) > 1500) {
                honked.put(p, ms);
                for (Player l : service.audience(p.getLocation(), 24))
                    l.playSound(p.getLocation(), "minecraft:block.note_block.didgeridoo", 1, 1.2f);
            }
            if ((long) (used * 2) != (long) ((used - dt) * 2) && session - used <= 10)
                p.sendActionBar(Text.mm("<yellow>Mai ai " + (int) Math.ceil(session - used) + "s</yellow>"));
        }
        topUpNpcs();
        for (var car : npcs) npc(car, ms, dt);
        var bumps = physics.step(cars(), dt);
        for (var bump : bumps) {
            var at = anchor.clone().add(bump.x(), .8, bump.z());
            float volume = (float) Math.min(1, .35 + bump.strength() / 6);
            for (Player l : service.audience(at, 24)) {
                l.playSound(at, "minecraft:entity.player.attack.knockback", volume, .9f);
                l.playSound(at, "minecraft:block.note_block.basedrum", volume * .8f, .8f);
                l.spawnParticle(Particle.CRIT, at, 8, .2, .2, .2, .25);
            }
        }
        for (var entry : driven.entrySet()) {
            Seat seat = seats.get(entry.getKey());
            if (seat == null) continue;
            Location at = place(entry.getValue());
            seat.move(at);
            for (var part : seat.parts) Seat.move(part, at);
        }
        blocks.forEach((car, block) -> Seat.move(block, place(car)));
        moveBodies();
        knockWalkers(ms);
    }

    private void topUpNpcs() {
        int wanted = Math.max(0, npcCars - driven.size());
        while (npcs.size() > wanted) {
            removeNpc(npcs.iterator().next());
        }
        while (npcs.size() < wanted) {
            double[] spot = free();
            if (spot == null) return;
            addNpc(new BumperPhysics.Car(spot[0], spot[1], ThreadLocalRandom.current().nextDouble(-180, 180), true));
        }
    }

    /** NPC cars wander to random points and sometimes chase a driver. */
    private void npc(BumperPhysics.Car car, long ms, double dt) {
        double[] target = targets.get(car);
        if (target == null || ms > target[2] || Math.hypot(target[0] - car.x, target[1] - car.z) < 1.2) {
            var random = ThreadLocalRandom.current();
            if (random.nextDouble() < .45 && !driven.isEmpty()) {
                var victim = new ArrayList<>(driven.values()).get(random.nextInt(driven.size()));
                target = new double[]{victim.x, victim.z, ms + 2500};
            } else {
                target = new double[]{random.nextDouble(physics.minX + 1, physics.maxX - 1),
                        random.nextDouble(physics.minZ + 1, physics.maxZ - 1), ms + 4000};
            }
            targets.put(car, target);
        }
        int steer = BumperPhysics.steerToward(car, target[0], target[1]);
        physics.drive(car, 1, steer, dt);
        // NPCs drive at three quarters of the top speed.
        car.speed = Math.min(car.speed, physics.maxSpeed * .75);
    }

    /** Players walking in the arena get pushed out of the way by moving cars. */
    private void knockWalkers(long ms) {
        for (Player p : anchor.getWorld().getPlayers()) {
            if (p.isInsideVehicle() || ms - knocked.getOrDefault(p, 0L) < 800) continue;
            var l = p.getLocation();
            double x = l.getX() - anchor.getX(), z = l.getZ() - anchor.getZ();
            if (x < physics.minX || x > physics.maxX || z < physics.minZ || z > physics.maxZ
                    || Math.abs(l.getY() - anchor.getY()) > 2) continue;
            for (var car : cars()) {
                double dx = x - car.x, dz = z - car.z, d = Math.hypot(dx, dz);
                double speed = Math.hypot(car.vx(), car.vz());
                if (d > 1.1 || speed < 1.5) continue;
                double nx = d < 1e-3 ? 1 : dx / d, nz = d < 1e-3 ? 0 : dz / d;
                p.setVelocity(new Vector(nx * (.4 + speed * .08), .32, nz * (.4 + speed * .08)));
                p.playSound(l, "minecraft:entity.player.attack.knockback", .8f, 1.1f);
                knocked.put(p, ms);
                break;
            }
        }
        knocked.values().removeIf(t -> ms - t > 5000);
    }

    private void clearNpcs() {
        for (var car : List.copyOf(npcs)) removeNpc(car);
    }

    @Override
    void stop() {
        super.stop();
        if (scene == null) clearNpcs();
    }

    @Override
    Collection<Display> props() {
        var all = new ArrayList<>(super.props());
        all.addAll(blocks.values());
        return all;
    }

    @Override
    String state() {
        return driven.isEmpty() ? "libera" : driven.size() + " soferi, " + npcs.size() + " masini NPC";
    }
}
