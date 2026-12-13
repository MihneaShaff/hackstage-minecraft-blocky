package ro.nibiru.events.programme;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.logging.Logger;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Pose;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import ro.nibiru.events.cinematic.CrowdLayout;
import ro.nibiru.events.life.LifeService;
import ro.nibiru.events.life.NpcSkins;
import ro.nibiru.events.util.Frames;
import ro.nibiru.events.util.Props;

/** The crowd of an act: NPCs that walk up to the stage, dance on the beat, jump on the hooks, cheer and go home. */
public final class Fans {

    static final String OWNER = "programme";
    private static final String[] SKINS = {"teen_1", "teen_2", "teen_3", "teen_4", "parent_1", "parent_2", "kid_1", "kid_2", "artist_2", "waiter_2"};
    private static final double WALK = 3.4 / 20;           // blocks a tick

    private static final class Fan {
        Mannequin npc;
        Location from;
        Location to;
        double walked;
        double length;
        int style;
        boolean low;
        boolean leaving;
        boolean carries;     // somebody sits on their shoulders: no hops, they would drop them
        boolean rides;
    }

    private final List<Fan> fans = new ArrayList<>();
    private final boolean stays;
    private double lastBeat = Double.NaN;

    /**
     * The crowd that lives in front of a stage: already in place, it stays when an act or a show ends ({@link #leave()} and
     * {@link #remove()} only calm it down); {@link #dispose()} takes it away.
     *
     * @param spots  where they stand
     * @param items  what some of them hold up, one in {@code every} of them
     * @param riders how many sit on somebody's shoulders
     */
    public static Fans standing(List<Location> spots, Location face, List<ItemStack> items, int every, int riders, long seed, Logger logger) {
        return new Fans(spots, face, items, every, riders, seed, logger);
    }

    private Fans(List<Location> spots, Location face, List<ItemStack> items, int every, int riders, long seed, Logger logger) {
        stays = true;
        SplittableRandom random = new SplittableRandom(seed);
        for (int i = 0; i < spots.size(); i++) {
            Fan fan = new Fan();
            fan.to = Frames.lookingAt(spots.get(i), face);
            fan.to.setPitch(-8);
            fan.from = fan.to.clone();
            fan.length = 0.1;
            fan.walked = fan.length;
            fan.style = random.nextInt(4);
            fan.npc = mannequin(fan.to, SKINS[random.nextInt(SKINS.length)], logger);
            if (!items.isEmpty() && every > 0 && i % every == 1) fan.npc.getEquipment().setItemInMainHand(items.get(random.nextInt(items.size())).clone());
            fans.add(fan);
        }
        // Shoulders: the ones furthest back, so nobody's view is blocked.
        for (int i = fans.size() - 1, made = 0; i >= 0 && made < riders; i -= 3, made++) {
            Fan carrier = fans.get(i);
            carrier.carries = true;
            carrier.style = 3;
            Fan rider = new Fan();
            rider.to = carrier.to.clone();
            rider.from = rider.to;
            rider.length = 0.1;
            rider.walked = rider.length;
            rider.rides = true;
            rider.style = 2;
            rider.npc = mannequin(carrier.to, SKINS[random.nextInt(SKINS.length)], logger);
            if (!items.isEmpty()) rider.npc.getEquipment().setItemInMainHand(items.get(random.nextInt(items.size())).clone());
            carrier.npc.addPassenger(rider.npc);
            fans.add(rider);
        }
    }

    /** @param face what they look at */
    public Fans(ProgrammeSpec.Stage stage, Location anchor, Location face, String hold, long seed, Logger logger) {
        stays = false;
        SplittableRandom random = new SplittableRandom(seed);
        List<Location> spots = spots(stage, anchor, random);
        ItemStack item = LifeService.item(hold).orElse(null);
        for (int i = 0; i < spots.size(); i++) {
            Fan fan = new Fan();
            fan.to = Frames.lookingAt(spots.get(i), face);
            fan.to.setPitch(-8);
            Vector away = Frames.forward(anchor.getYaw()).multiply(9 + random.nextDouble() * 7).add(Frames.right(anchor.getYaw()).multiply(random.nextDouble() * 6 - 3));
            fan.from = ground(fan.to.clone().add(away));
            if (fan.from == null) fan.from = fan.to.clone();
            fan.from.setYaw(fan.to.getYaw());
            fan.length = Math.max(0.1, fan.from.distance(fan.to));
            fan.style = random.nextInt(4);
            fan.npc = mannequin(fan.from, SKINS[random.nextInt(SKINS.length)], logger);
            if (item != null && i % 2 == 0) fan.npc.getEquipment().setItemInMainHand(item.clone());
            fans.add(fan);
        }
    }

    private static List<Location> spots(ProgrammeSpec.Stage stage, Location anchor, SplittableRandom random) {
        List<Location> out = new ArrayList<>();
        if (stage.crowd().isEmpty()) return out;
        for (int i = 0; i < stage.fans() * 12 && out.size() < stage.fans(); i++) {
            ProgrammeSpec.Block b = stage.crowd().get(i % stage.crowd().size());
            // Denser in front: the square pulls people towards the stage.
            double deep = random.nextDouble() * random.nextDouble();
            Location at = ground(Frames.offset(anchor, b.right0() + random.nextDouble() * (b.right1() - b.right0()), stage.crowdUp(),
                    b.forward0() + deep * (b.forward1() - b.forward0())));
            if (at != null && out.stream().noneMatch(o -> o.distanceSquared(at) < 1.1)) out.add(at);
        }
        return out;
    }

    /** The floor within three blocks up or down; null where nobody can stand (water, walls, void). */
    public static Location ground(Location at) {
        World world = at.getWorld();
        if (!Props.loaded(at)) return null;
        for (int dy : new int[]{0, 1, -1, 2, -2, 3, -3}) {
            Block feet = world.getBlockAt(at.getBlockX(), at.getBlockY() + dy, at.getBlockZ());
            if (feet.getRelative(0, -1, 0).isSolid() && feet.isPassable() && !feet.isLiquid() && feet.getRelative(0, 1, 0).isPassable()) {
                Location out = at.clone();
                double top = feet.getRelative(0, -1, 0).getBoundingBox().getMaxY();
                out.setY(top > feet.getY() - 1 ? top : feet.getY());
                return out;
            }
        }
        return null;
    }

    static Mannequin mannequin(Location at, String skin, Logger logger) {
        return at.getWorld().spawn(at, Mannequin.class, m -> {
            NpcSkins.apply(m, skin, NpcSkins.slim(skin), logger);
            m.setDescription(null);
            m.setInvulnerable(true);
            m.setSilent(true);
            m.setCollidable(false);
            m.setGravity(false);
            Props.tag(m, OWNER);
        });
    }

    /** Every tick. {@code beat} counts beats of the song; NaN between songs. {@code energy} 0..1. */
    public void tick(double beat, double energy) {
        boolean onBeat = !Double.isNaN(beat) && !Double.isNaN(lastBeat) && CrowdLayout.crossed(lastBeat, beat) > 0;
        int count = Double.isNaN(beat) ? 0 : (int) Math.floor(beat);
        lastBeat = beat;
        for (int i = fans.size() - 1; i >= 0; i--) {
            Fan fan = fans.get(i);
            if (!fan.npc.isValid()) {
                fans.remove(i);
                continue;
            }
            if (fan.walked < fan.length) {
                walk(fan);
                if (fan.leaving && fan.walked >= fan.length) {
                    fan.npc.remove();
                    fans.remove(i);
                }
            } else if (onBeat) {
                dance(fan, count + i % 2, energy);
            } else if (fan.low && Double.isNaN(beat)) {
                stand(fan);
            }
        }
    }

    private void walk(Fan fan) {
        fan.walked = Math.min(fan.length, fan.walked + WALK * (fan.leaving ? 1 : 1.2));
        double t = fan.walked / fan.length;
        Location at = fan.from.clone().add(fan.to.toVector().subtract(fan.from.toVector()).multiply(t));
        at.setYaw(fan.to.getYaw());
        fan.npc.teleport(at);
    }

    private static void dance(Fan fan, int beat, double energy) {
        switch (fan.style) {
            case 0 -> {
                if (energy > 0.6 || beat % 2 == 0) hop(fan, 0.18 + 0.2 * energy);
            }
            case 1 -> {
                fan.low = !fan.low;
                fan.npc.setPose(fan.low ? Pose.SNEAKING : Pose.STANDING, true);
            }
            case 2 -> {
                if (beat % 2 == 0 || energy > 0.8) fan.npc.swingMainHand();
                if (energy > 0.8) hop(fan, 0.3);
            }
            default -> fan.npc.setRotation(fan.to.getYaw() + (beat % 2 == 0 ? 16 : -16), fan.to.getPitch());
        }
    }

    private static void hop(Fan fan, double power) {
        if (fan.carries || fan.rides) {
            fan.npc.swingMainHand();
            return;
        }
        // No gravity on them, so a hop is a short visit upwards and back.
        Location up = fan.to.clone().add(0, power, 0);
        fan.npc.teleport(up);
        org.bukkit.Bukkit.getScheduler().runTaskLater(org.bukkit.plugin.java.JavaPlugin.getProvidingPlugin(Fans.class), () -> {
            if (fan.npc.isValid() && !fan.leaving) fan.npc.teleport(fan.to);
        }, 3L);
    }

    private static void stand(Fan fan) {
        if (fan.rides) return;
        fan.low = false;
        fan.npc.setPose(Pose.STANDING, false);
    }

    /** Arms and jumps, not all at once. */
    public void cheer() {
        for (int i = 0; i < fans.size(); i++) {
            Fan fan = fans.get(i);
            if (fan.walked < fan.length || !fan.npc.isValid()) continue;
            if (i % 3 != 0) hop(fan, 0.4);
            if (i % 3 != 1) fan.npc.swingMainHand();
            else fan.npc.swingOffHand();
        }
    }

    /** Everybody walks off the way they came and disappears; a crowd that {@link #standing stays} only stops dancing. */
    public void leave() {
        if (stays) {
            fans.forEach(Fans::stand);
            return;
        }
        for (Fan fan : fans) {
            if (fan.leaving) continue;
            stand(fan);
            Location here = fan.npc.getLocation();
            fan.to = fan.from.clone();
            fan.from = here;
            fan.to.setYaw(here.getYaw() + 180);
            fan.length = Math.max(0.1, here.distance(fan.to));
            fan.walked = 0;
            fan.leaving = true;
        }
    }

    /** Nobody left to wait for: a crowd that stays never has to walk home. */
    public boolean isEmpty() {
        return stays || fans.isEmpty();
    }

    public void remove() {
        if (stays) {
            fans.forEach(Fans::stand);
            return;
        }
        dispose();
    }

    /** Takes them all away, also a crowd that stays. */
    public void dispose() {
        fans.forEach(f -> f.npc.remove());
        fans.clear();
    }

    public int size() {
        return fans.size();
    }
}
