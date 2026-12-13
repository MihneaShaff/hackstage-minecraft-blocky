package ro.nibiru.skate;

import io.papermc.paper.datacomponent.item.ResolvableProfile;
import net.kyori.adventure.key.Key;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Everybody who works or skates in the park without being a player: one skater per path, the clerk, the score board. */
final class Crew {

    private static final double SEE = 72;
    private static final String[] NAMES = {"Vlad Trotuar", "Mara Rotila", "Radu Balustrada", "Ilinca Rampa"};
    private static final String[] SKINS = {"teen_1", "teen_2", "teen_3", "teen_4"};
    private static final String[] BOARDS = {"skate_board_viper", "skate_board_kiss", "skate_board_bolt", "skate_board_tide"};

    private record Skater(Line line, Figure figure) {
    }

    private final SkateModule module;
    private final World world;
    private final List<Skater> skaters = new ArrayList<>();
    private final List<Entity> staff = new ArrayList<>();
    private final Collection<Player> audience = new java.util.HashSet<>();
    private TextDisplay scores;
    private TextDisplay bubble;
    private double wait, bubbleLeft;
    private int line;
    private static final String[] LINES = {"Alege-ti placa si protectiile!", "Casca intai, apoi trucurile!",
            "Placa noua? Am exact ce-ti trebuie.", "Rotile sunt unse, tu esti gata?"};

    Crew(SkateModule module, World world) {
        this.module = module;
        this.world = world;
    }

    /** Nothing exists while nobody is near the park. */
    void tick(double dt, boolean npcs) {
        wait -= dt;
        if (wait <= 0) {
            wait = .5;
            double[] b = module.park().boxes.get("skate.park");
            Collection<Player> near = new ArrayList<>();
            for (Player p : world.getPlayers()) {
                Location l = p.getLocation();
                double dx = Math.max(0, Math.max(b[0] - l.getX(), l.getX() - b[3])), dz = Math.max(0, Math.max(b[2] - l.getZ(), l.getZ() - b[5]));
                if (Math.hypot(dx, dz) < SEE / 2 && Math.abs(l.getY() - b[1]) < SEE) near.add(p);
            }
            if (near.isEmpty()) {
                remove();
                return;
            }
            if (staff.isEmpty() || staff.stream().anyMatch(e -> !e.isValid())) staff();
            face(near);
            if (npcs && (skaters.isEmpty() || skaters.stream().anyMatch(s -> !s.figure.valid()))) skaters();
            show(near);
            for (Skater s : skaters) s.figure.audience(near.stream().filter(p -> p.getLocation().distance(at(s)) < SEE).toList());
        }
        for (Skater s : skaters) {
            s.line.advance(dt);
            s.figure.move(s.line.x, s.line.y, s.line.z, s.line.stance);
            if (s.line.popped || s.line.landed) {
                for (Player p : s.figure.viewers())
                    if (p.getLocation().distance(at(s)) < 18) p.playSound(at(s), s.line.popped ? "minecraft:block.wood.hit" : "minecraft:block.wood.place",
                            org.bukkit.SoundCategory.NEUTRAL, .4f, s.line.popped ? 1.5f : .8f);
            }
        }
    }

    private Location at(Skater s) {
        return new Location(world, s.line.x, s.line.y, s.line.z);
    }

    private void skaters() {
        skaters.forEach(s -> s.figure.remove());
        skaters.clear();
        int i = 0;
        for (Map.Entry<String, double[][]> path : new TreeMap<>(module.park().paths).entrySet()) {
            Line line = new Line(module.park(), path.getValue(), 5.4 + i * .4, ThreadLocalRandom.current());
            Skin skin = new Skin(Skin.bundled(SKINS[i % SKINS.length]), i % 2 == 1, true);
            Figure figure = new Figure(module.plugin(), module.api().audiences(), new Location(world, line.x, line.y, line.z),
                    "nibiru:skate/" + BOARDS[i % BOARDS.length], skin, i % 3 != 1, line.stance);
            figure.label(Texts.mm("<#f5b014>" + NAMES[i % NAMES.length]), null);
            skaters.add(new Skater(line, figure));
            i++;
        }
    }

    private void staff() {
        staff.forEach(Entity::remove);
        staff.clear();
        audience.clear();
        var audiences = module.api().audiences();
        Location shop = location("skate.shop");
        staff.add(audiences.spawnFor(module.plugin(), shop, Mannequin.class, List.of(), m -> {
            m.setProfile(ResolvableProfile.resolvableProfile().uuid(UUID.nameUUIDFromBytes("nibiru-skate-clerk".getBytes()))
                    .skinPatch(p -> p.body(Key.key("nibiru:entity/npc/artist_1"))).build());
            m.setDescription(null);
            m.customName(Texts.mm("<#43e0ff>Bogdan de la placi"));
            m.setCustomNameVisible(true);
            m.setInvulnerable(true);
            m.setSilent(true);
            m.setCollidable(false);
            m.setImmovable(true);
            m.setRemoveWhenFarAway(false);
        }));
        // Bogdan himself takes the click (no invisible box over the counter): docs/ZONE-LIFE.md, operators.
        Vector3f front = new Vector3f((float) -Math.sin(Math.toRadians(shop.getYaw())), 0, (float) Math.cos(Math.toRadians(shop.getYaw())));
        staff.add(text(shop.clone().add(front.x * 1.6, 2.35, front.z * 1.6), shop.getYaw(), .8f, "<white>Click pe Bogdan: <#f5b014>placi si protectii", true));
        Location judge = location("skate.judge");
        Vector3f out = new Vector3f((float) -Math.sin(Math.toRadians(judge.getYaw())), 0, (float) Math.cos(Math.toRadians(judge.getYaw())));
        scores = text(judge.clone().add(out.x * 2.2, 1.6, out.z * 2.2), judge.getYaw(), 1.7f, module.board(), false);
        staff.add(scores);
        Location start = location(module.startMarker());
        staff.add(text(start.clone().add(0, 2.1, 0), start.getYaw(), .9f,
                "<#f5b014><b>CURSA DE " + module.runSeconds() + " DE SECUNDE</b>\n<white>Urca pe placa aici si da-i drumul", true));
    }

    private TextDisplay text(Location at, float yaw, float size, String text, boolean billboard) {
        at.setYaw(yaw);
        at.setPitch(0);
        return module.api().audiences().spawnFor(module.plugin(), at, TextDisplay.class, List.of(), d -> {
            d.text(Texts.mm(text));
            d.setBillboard(billboard ? Display.Billboard.VERTICAL : Display.Billboard.FIXED);
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(size), new Quaternionf()));
            d.setBackgroundColor(org.bukkit.Color.fromARGB(0xd02a1548));
            d.setLineWidth(400);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setViewRange(billboard ? .4f : 1);
        });
    }

    private Location location(String point) {
        double[] p = module.park().point(point);
        return new Location(world, p[0], p[1], p[2], (float) p[3], 0);
    }

    private void show(Collection<Player> near) {
        audience.removeIf(p -> {
            if (near.contains(p)) return false;
            if (p.isOnline()) for (Entity e : staff) module.api().audiences().hide(module.plugin(), e, List.of(p));
            return true;
        });
        for (Player p : near) {
            if (!audience.add(p)) continue;
            for (Entity e : staff) module.api().audiences().show(module.plugin(), e, List.of(p));
        }
    }

    void scores(String text) {
        if (scores != null && scores.isValid()) scores.text(Texts.mm(text));
    }

    boolean isCounter(Entity e) {
        return !staff.isEmpty() && e.equals(staff.getFirst());
    }

    /** Bogdan turns to the nearest guest at the counter. */
    private void face(Collection<Player> near) {
        if (staff.isEmpty() || !(staff.getFirst() instanceof Mannequin clerk) || !clerk.isValid()) return;
        Location eye = clerk.getEyeLocation();
        near.stream().filter(p -> p.getWorld() == world && p.getLocation().distanceSquared(eye) < 25)
                .min(java.util.Comparator.comparingDouble(p -> p.getLocation().distanceSquared(eye))).ifPresent(p -> {
                    var d = p.getEyeLocation().toVector().subtract(eye.toVector());
                    float yaw = (float) Math.toDegrees(Math.atan2(-d.getX(), d.getZ()));
                    float pitch = (float) Math.toDegrees(-Math.atan2(d.getY(), Math.hypot(d.getX(), d.getZ())));
                    clerk.setRotation(yaw, Math.clamp(pitch, -30f, 30f));
                });
        if (bubble != null && (bubbleLeft -= .5) <= 0) {
            bubble.remove();
            bubble = null;
        }
    }

    /** A short line over Bogdan's head when a player opens the shop. */
    void greet(Player player) {
        if (staff.isEmpty() || !(staff.getFirst() instanceof Mannequin clerk) || !clerk.isValid()) return;
        clerk.swingMainHand();
        String text = "<white>" + LINES[line++ % LINES.length];
        if (bubble == null || !bubble.isValid()) {
            Location at = clerk.getLocation().add(0, 2.62, 0);
            bubble = text(at, 0, .62f, text, true);
            module.api().audiences().show(module.plugin(), bubble, audience);
        } else bubble.text(Texts.mm(text));
        bubbleLeft = 3.5;
    }

    String state() {
        return skaters.size() + " skateri, " + staff.size() + " obiecte";
    }

    void remove() {
        if (bubble != null) bubble.remove();
        bubble = null;
        skaters.forEach(s -> s.figure.remove());
        skaters.clear();
        staff.forEach(Entity::remove);
        staff.clear();
        audience.clear();
    }
}
