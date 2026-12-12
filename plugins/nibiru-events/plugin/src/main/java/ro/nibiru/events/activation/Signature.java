package ro.nibiru.events.activation;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.title.Title;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import ro.nibiru.events.util.EventClock;
import ro.nibiru.events.util.Text;

/**
 * The brand signature games (docs/BRAND-EXPERIENCES.md): a 3 s countdown, then a 40 s round on a private playfield in
 * front of the booth (only the player sees its props). Time comes from the clock, so it keeps running through lag.
 * The result is score / goal, capped at 1, and points scale with it.
 * <ul>
 *   <li>{@link Conveyor} Bulbuc Cola: catch full bottles in the middle of the belt, let the empty ones pass.</li>
 *   <li>{@link Vault} Transilvampira: grab gold, bank it before the fangs strike or lose the bag (push your luck).</li>
 *   <li>{@link Dispatch} eMagie: send each parcel to the bin of its colour, streaks pay double.</li>
 *   <li>{@link Stack} Ladita: drop swinging crates onto the tower, five high for a bonus.</li>
 *   <li>{@link Studio} OPA!: strike the asked pose when the flash fires.</li>
 * </ul>
 */
abstract class Signature extends Game {
    static final int LENGTH = 40_000;
    private Instant start;
    private int countdown = 4;
    boolean completed;
    int score;
    final int goal;
    TextDisplay prompt;
    String hint = "";

    Signature(ActivationService s, Activation a, Player p, Location b, int goal) {
        super(s, a, p, b);
        this.goal = goal;
    }

    @Override final void begin() {
        start = EventClock.now().plusSeconds(3);
        prompt = label(at(0, 2.45, .8), "", .78f);
        setup();
        for (var entity : temp) service.privateView(player, entity);
        tick();
    }

    static double ratio(int score, int goal) {
        return goal <= 0 ? 0 : Math.min(1, Math.max(0, (double) score / goal));
    }

    int elapsed() {
        return (int) Duration.between(start, EventClock.now()).toMillis();
    }

    @Override final void tick() {
        int ms = elapsed();
        if (ms < 0) {
            int n = (999 - ms) / 1000;
            if (n != countdown) {
                countdown = n;
                player.showTitle(Title.title(Text.mm("<gold>" + n), Text.mm(activation.name()),
                        Title.Times.times(Duration.ZERO, Duration.ofMillis(750), Duration.ofMillis(150))));
                sound("minecraft:block.note_block.pling", 1.65f - n * .25f);
            }
            return;
        }
        if (ms >= LENGTH) {
            completed = true;
            end(ratio(score, goal), score + " / " + goal + " • " + activation.name());
            return;
        }
        frame(ms);
        actionbar("<yellow>" + ((LENGTH - ms + 999) / 1000) + "s   <white>" + hint
                + "   <green>" + score + "/" + goal + " " + bar(score, goal, 12));
    }

    @Override final void click(String target, boolean left) {
        int ms = elapsed();
        if (ms >= 0 && ms < LENGTH && !target.equals("station")) input(ms, target, left);
    }

    abstract void setup();
    abstract void frame(int ms);
    void input(int ms, String target, boolean left) {}

    ItemDisplay prop(Material material, double x, double y, float size) {
        var d = item(at(x, y, .8), new ItemStack(material), size);
        d.setTeleportDuration(2);
        return d;
    }

    void feedback(int value) {
        score = Math.max(0, score + value);
        sound(value > 0 ? "minecraft:entity.experience_orb.pickup" : "minecraft:block.note_block.bass",
                value > 0 ? 1.4f : .65f);
        player.spawnParticle(value > 0 ? Particle.HAPPY_VILLAGER : Particle.SMOKE, at(0, 2, 1), 8, .45, .25, .1, .01);
    }

    static final class Conveyor extends Signature {
        ItemDisplay bottle;
        int wave = -1;
        boolean empty, taken;

        Conveyor(ActivationService s, Activation a, Player p, Location b) { super(s,a,p,b,12); }

        void setup() {
            bottle = prop(Material.HONEY_BOTTLE, 0, 1.6, .68f);
            button("belt", at(0, 1.1, .82), 1.1f, 1.1f);
            label(at(0, 1.04, .85), "<aqua>▶   PRINDE   ◀", .6f);
            for (double x : new double[]{-.49, .49}) prop(Material.PRISMARINE_CRYSTALS, x, 1.6, .24f);
        }

        /** Bottle position on the belt, -1.6 to 1.6 blocks, one pass every two seconds. */
        static double position(int ms) { return 3.2 * ((ms % 2000) / 2000.0 - .5); }

        static boolean emptyWave(int wave) { return wave % 4 == 2 || wave % 7 == 6; }

        /** +1 for a full bottle caught in the middle window, -1 for an empty one or a miss. */
        static int catchScore(int ms, boolean empty) { return !empty && Math.abs(position(ms)) <= .55 ? 1 : -1; }

        void frame(int ms) {
            if (ms / 2000 != wave) {
                wave = ms / 2000;
                taken = false;
                empty = emptyWave(wave);
                bottle.setItemStack(new ItemStack(empty ? Material.GLASS_BOTTLE : Material.HONEY_BOTTLE));
                prompt.text(Text.mm(empty ? "<red>GOALA • las-o!" : "<aqua>Prinde sticla plina!"));
            }
            bottle.teleport(at(position(ms), 1.6, .8));
            if (!taken && !empty) player.spawnParticle(Particle.END_ROD, bottle.getLocation(), 1, .05, .13, .05, .01);
            hint = "Click in centru • evita sticla goala";
        }

        void input(int ms, String target, boolean left) {
            if (taken || wave != ms / 2000) return;
            taken = true;
            boolean ok = catchScore(ms, empty) > 0;
            feedback(catchScore(ms, empty));
            bottle.setItemStack(new ItemStack(Material.AIR));
            prompt.text(Text.mm(ok ? "<aqua>FSSS! +1" : "<red>Varsata! -1"));
        }
    }

    static final class Vault extends Signature {
        int due, bag, next;
        ItemDisplay guardian;

        Vault(ActivationService s, Activation a, Player p, Location b) { super(s,a,p,b,38); }

        void setup() {
            prop(Material.GOLD_INGOT, .72, 1.55, .65f);
            prop(Material.ENDER_CHEST, -.72, 1.55, .7f);
            guardian = prop(Material.WITHER_SKELETON_SKULL, 0, 2, .4f);
            for (int i : new int[]{1,-1}) {
                button(i == 1 ? "gold" : "bank", at(i*.72, 1, .8), 1, 1.1f);
                label(at(i*.72, 1, .8), i == 1 ? "<gold>IA AUR" : "<light_purple>DEPUNE", .62f);
            }
            due = 4400;
        }

        void frame(int ms) {
            if (ms >= due) {
                if (bag > 0) feedback(0);
                bag = 0;
                due = ms + ThreadLocalRandom.current().nextInt(3400, 5900);
                sound("minecraft:entity.bat.takeoff", .75f);
            }
            boolean danger = due - ms <= 1300;
            guardian.teleport(at(0, danger ? 1.5 : 2, .8));
            guardian.setGlowing(danger);
            prompt.text(Text.mm((danger ? "<red>COLTI! DEPUNE! " : "<gold>Aur in mana • ") + bag));
            hint = "Ia aur • depune inainte de atac";
        }

        void input(int ms, String target, boolean left) {
            if (ms < next || ms >= due) return;
            next = ms + 350;
            if (target.equals("gold")) {
                bag++;
                sound("minecraft:block.chain.place", 1.6f);
            } else if (bag > 0) {
                feedback(bag);
                bag = 0;
            }
        }
    }

    static final class Dispatch extends Signature {
        static final Material[] BINS = {Material.RED_SHULKER_BOX, Material.YELLOW_SHULKER_BOX, Material.BLUE_SHULKER_BOX};
        static final String[] NAMES = {"<red>ROSU", "<yellow>GALBEN", "<aqua>ALBASTRU"};
        int parcel, sent, streak;
        ItemDisplay drone;

        Dispatch(ActivationService s, Activation a, Player p, Location b) { super(s,a,p,b,25); }

        void setup() {
            drone = prop(Material.CHEST, 0, 2, .55f);
            for (int i = 0; i < 3; i++) {
                prop(BINS[i], i-1, 1.35, .63f);
                label(at(i-1, .93, .8), NAMES[i], .48f);
                button(""+i, at(i-1, .95, .8), .86f, .8f);
            }
            order(0);
        }

        void order(int ms) {
            sent = ms;
            parcel = (parcel + ThreadLocalRandom.current().nextInt(1,3)) % 3;
            drone.setItemStack(new ItemStack(BINS[parcel]));
            prompt.text(Text.mm("<white>EXPEDIAZA • " + NAMES[parcel]));
        }

        void frame(int ms) {
            if (ms - sent >= 2300) {
                streak = 0;
                order(ms);
            }
            drone.teleport(at(1.45 - Math.min(1, (ms-sent)/450.0)*1.45, 2.05, .8));
            hint = "Click pe cutia potrivita • serie " + streak;
        }

        /** A wrong bin costs one point and breaks the streak; every fourth right parcel in a row is worth two. */
        static int reward(int streak) { return streak == 0 ? -1 : streak % 4 == 0 ? 2 : 1; }

        void input(int ms, String target, boolean left) {
            if (ms-sent < 450 || ms-sent >= 2300) return;
            streak = target.equals(""+parcel) ? streak + 1 : 0;
            feedback(reward(streak));
            order(ms);
        }
    }

    static final class Stack extends Signature {
        ItemDisplay crate;
        final ItemDisplay[] tower = new ItemDisplay[5];
        int level, sent;
        double centre;

        Stack(ActivationService s, Activation a, Player p, Location b) { super(s,a,p,b,15); }

        void setup() {
            crate = prop(Material.COMPOSTER, 0, 2.18, .38f);
            for (int i = 0; i < tower.length; i++) tower[i] = prop(Material.AIR, 0, .6, .38f);
            prop(Material.OAK_SLAB, 0, .55, .65f);
            button("drop", at(0, .5, .8), 1.4f, 1.95f);
            prompt.text(Text.mm("<green>Click • lasa lada pe turn"));
        }

        /** The crate swings faster with every level of the tower. */
        static double sway(int sinceDrop, int level) {
            return 1.18 * Math.sin(sinceDrop * (.0025 + level*.00035) - Math.PI/2);
        }

        static boolean aligned(double offset, double top) { return Math.abs(offset - top) <= .31; }

        double x(int ms) {
            return sway(ms-sent, level);
        }

        void frame(int ms) {
            crate.teleport(at(x(ms), 2.24, .8));
            hint = "Aliniaza cu varful • " + level + "/5";
        }

        void input(int ms, String target, boolean left) {
            if (ms-sent < 260) return;
            double offset = x(ms);
            sent = ms;
            if (aligned(offset, centre)) {
                centre = offset;
                tower[level].teleport(at(offset, .83 + level*.28, .8));
                tower[level++].setItemStack(new ItemStack(Material.COMPOSTER));
                feedback(level == 5 ? 3 : 1);
                if (level < 5) return;
                sound("minecraft:entity.player.levelup", 1.2f);
            } else feedback(0);
            for (var d : tower) d.setItemStack(new ItemStack(Material.AIR));
            centre = level = 0;
        }
    }

    static final class Studio extends Signature {
        static final String[] POSES = {"STAI DREPT", "TINE SHIFT", "PRIVESTE CERUL"};
        int pose, shot = -1;
        boolean flashed;
        ItemDisplay lens;

        Studio(ActivationService s, Activation a, Player p, Location b) { super(s,a,p,b,8); }

        /** Poses: 0 stand straight, 1 crouch (hold Shift), 2 look at the sky. Pitch is negative when looking up. */
        static int request(float pitch, boolean sneaking, int choice) {
            int current = pitch < -45 ? 2 : sneaking ? 1 : 0;
            return (current + choice + 1) % 3;
        }

        static boolean inFrame(int pose, float pitch, boolean sneaking) {
            return pose == 2 ? pitch < -45 : pitch >= -45 && sneaking == (pose == 1);
        }

        void setup() {
            lens = prop(Material.SPYGLASS, 0, 1.6, .8f);
            for (int i : new int[]{-1,1}) label(at(i, 1.5, .8), "<light_purple>" + (i > 0 ? "[ " : " ]"), 2);
        }

        void frame(int ms) {
            if (ms/4000 != shot) {
                shot = ms/4000;
                pose = request(player.getLocation().getPitch(), player.isSneaking(),
                        ThreadLocalRandom.current().nextInt(2));
                flashed = false;
                lens.setGlowing(false);
                prompt.text(Text.mm("<light_purple>" + POSES[pose]));
            }
            int left = 3000 - ms%4000;
            hint = flashed ? "OPA!" : POSES[pose] + " • Flash in " + (left+999)/1000;
            if (!flashed && left <= 0) {
                flashed = true;
                boolean right = inFrame(pose, player.getLocation().getPitch(), player.isSneaking());
                feedback(right ? 1 : 0);
                lens.setGlowing(true);
                player.spawnParticle(Particle.FLASH, at(0,1.8,1), 1);
                prompt.text(Text.mm(right ? "<green>IN CADRU! +1" : "<red>Miscat!"));
                sound("minecraft:block.piston.contract", 1.7f);
            }
        }
    }
}
