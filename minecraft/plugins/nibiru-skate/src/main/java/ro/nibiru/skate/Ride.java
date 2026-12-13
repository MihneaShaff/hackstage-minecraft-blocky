package ro.nibiru.skate;

import io.papermc.paper.math.Angle;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** One player on a board: keys in, physics, figure, score and the line above the hotbar. */
final class Ride {

    private final SkateModule module;
    final Player player;
    final Board board;
    final Figure figure;
    private final World world;
    private final Stance stance = new Stance();
    private final Combo combo = new Combo();
    private boolean forward, back, left, right, jump, sprint, jumpLatch;
    private double airStart, grabbed, rollSound;
    private String note = "", shown = "";
    private double noteLeft;
    boolean ending;

    // the 60 second run
    private boolean armed;
    private double runLeft = -1;
    private int runScore;
    private final List<String> markers = new ArrayList<>();

    Ride(SkateModule module, Player player, Board board, World world, Skin skin) {
        this.module = module;
        this.player = player;
        this.board = board;
        this.world = world;
        var gear = module.gear();
        var id = player.getUniqueId();
        board.helmet = gear.wears(id, Gear.Item.HELMET);
        board.pads = gear.wears(id, Gear.Item.PADS);
        stance.from(board, 1);
        figure = new Figure(module.plugin(), module.api().audiences(), new Location(world, board.x, board.y, board.z),
                "nibiru:skate/" + gear.board(id).art, skin, board.helmet, stance);
        figure.label(Component.text(player.getName()), player);
        figure.audience(List.of(player));
        figure.mount.addPassenger(player);
        player.setInvisible(true);
        armed = module.atStart(board.x, board.y, board.z);
        if (armed) say("<#f5b014>Cursa: pleaca de pe semn si ai " + module.runSeconds() + " de secunde", 6);
    }

    boolean seated() {
        return player.isOnline() && !player.isDead() && figure.valid() && figure.mount.equals(player.getVehicle());
    }

    void keys(Input in) {
        if (in.isJump() && !jump) jumpLatch = true;
        forward = in.isForward();
        back = in.isBackward();
        left = in.isLeft();
        right = in.isRight();
        jump = in.isJump();
        sprint = in.isSprint();
    }

    void tick(double dt) {
        var mode = board.mode;
        // A tap shorter than a tick still counts as a press.
        var events = board.advance(dt, new Controls(forward, back, left, right, jump || jumpLatch, sprint, player.getLocation().getYaw()));
        jumpLatch = false;
        player.setFallDistance(0);
        if (!player.isInvisible()) player.setInvisible(true);

        for (Board.Event e : events) handle(e);
        double points = 0;
        if (board.mode == Board.Mode.GRIND) points = 160 * dt;
        else if (board.manual) points = 120 * dt;
        else if (board.grab != null) points = 200 * dt;
        combo.hold(points);
        int banked = combo.tick(dt, board.mode == Board.Mode.GROUND && !board.manual);
        if (banked > 0) bank(banked);
        run(dt);

        double turn = board.takeTurn();
        if (module.cameraFollows() && Math.abs(turn) > .05 && mode == Board.Mode.GROUND)
            player.setRotation(Angle.relative((float) turn), Angle.relative(0));
        stance.from(board, dt);
        double y = board.drawY();
        figure.move(board.x, y, board.z, stance);
        noise(dt);
        hud(dt);
    }

    // ------------------------------------------------------------------ what happened

    private void handle(Board.Event e) {
        switch (e.what()) {
            case POP -> {
                airStart = board.y;
                sound("minecraft:block.wood.hit", .7f, 1.5f);
                combo.add(Trick.OLLIE.label, Trick.OLLIE.base);
            }
            case LAUNCH -> airStart = board.y;
            case FLIP -> {
                combo.add(e.trick().label, e.trick().base);
                sound("minecraft:entity.player.attack.sweep", .35f, 1.7f);
            }
            case GRAB -> {
                combo.add(e.trick().label, e.trick().base);
                sound("minecraft:item.armor.equip_leather", .7f, 1.3f);
            }
            case GRIND -> {
                combo.add(e.trick().label, e.trick().base);
                sound("minecraft:block.anvil.land", .18f, 1.9f);
            }
            case MANUAL -> combo.add(e.trick().label, e.trick().base);
            case LAND -> {
                int half = (int) Math.round(Math.abs(board.spun) / Math.PI);
                if (half >= 1) combo.add((half * 180) + (switchSide(half) ? " Fakie" : ""), Trick.SPIN.base * half);
                if (board.airTime > 1.05) combo.add(Trick.BIG_AIR.label, Trick.BIG_AIR.base * board.airTime);
                if (!combo.empty() && e.text() != null && board.airTime > .3) combo.hold(50);
                sound("minecraft:block.wood.place", (float) Math.min(1, .3 + e.value() / 9), .8f);
                dust(6);
            }
            case BUMP -> {
                sound("minecraft:block.wood.hit", .8f, .7f);
            }
            case BAIL -> {
                int lost = combo.lose();
                sound("minecraft:entity.player.small_fall", 1, .8f);
                sound("minecraft:block.wood.break", .8f, 1.1f);
                say("<#ff5f5f>" + e.text() + (lost > 0 ? " <gray>Ai pierdut " + Texts.number(lost) : ""), 2.6);
                dust(14);
            }
            case RESPAWN -> sound("minecraft:item.armor.equip_generic", .8f, 1.2f);
        }
    }

    private static boolean switchSide(int half) {
        return half % 2 == 1;
    }

    private void bank(int score) {
        say("<#91e84e>+" + Texts.number(score) + " <white>" + (score >= 5000 ? "Incredibil!" : score >= 2000 ? "Ce combo!" : "Aterizat!"), 1.8);
        player.playSound(Sound.sound(Key.key("minecraft:block.note_block.chime"), Sound.Source.PLAYER, .7f, score >= 2000 ? 1.8f : 1.3f));
        if (runLeft >= 0) runScore += score;
        module.banked(this, score);
    }

    // ------------------------------------------------------------------ the run

    private void run(double dt) {
        boolean start = module.atStart(board.x, board.y, board.z);
        if (runLeft < 0) {
            if (start && board.mode == Board.Mode.GROUND) armed = true;
            else if (armed && !start && board.mode != Board.Mode.BAIL) {
                armed = false;
                runLeft = module.runSeconds();
                runScore = 0;
                markers.clear();
                markers.add(module.startMarker());
                player.playSound(Sound.sound(Key.key("minecraft:block.note_block.pling"), Sound.Source.PLAYER, 1, 2));
                say("<#f5b014>START! <white>Treci si peste semnele cu sageti", 3);
            }
            return;
        }
        int second = (int) Math.ceil(runLeft);
        runLeft -= dt;
        if (runLeft < 5 && (int) Math.ceil(runLeft) < second)
            player.playSound(Sound.sound(Key.key("minecraft:block.note_block.hat"), Sound.Source.PLAYER, 1, 1.4f));
        String marker = module.markerAt(board.x, board.y, board.z);
        if (marker != null && !markers.contains(marker)) {
            markers.add(marker);
            runScore += module.markerScore();
            player.playSound(Sound.sound(Key.key("minecraft:entity.experience_orb.pickup"), Sound.Source.PLAYER, .8f, 1.4f));
            say("<#f5b014>Semn " + (markers.size() - 1) + " din " + (module.markerCount() - 1) + " <white>+" + module.markerScore(), 1.6);
        }
        // The clock waits for a combo that is still alive, like in every skate game.
        if (runLeft > 0 || runLeft > -6 && !combo.empty()) return;
        runLeft = -1;
        module.finished(this, runScore);
    }

    // ------------------------------------------------------------------ sounds, sparks, text

    private void noise(double dt) {
        double speed = board.speed;
        boolean grind = board.mode == Board.Mode.GRIND;
        if (grind) {
            module.api().audiences().particle(figure.viewers(), Particle.ELECTRIC_SPARK, new Location(world, board.x, board.y + .05, board.z),
                    3, .08, .02, .08, .15, null);
        }
        if (board.mode != Board.Mode.GROUND && !grind || speed < .6) return;
        rollSound -= dt * Math.max(2, speed);
        if (rollSound > 0) return;
        rollSound = grind ? 1.1 : 1.5;
        if (grind) sound("minecraft:block.chain.step", .6f, 1.5f);
        else sound("minecraft:block.stone.step", (float) Math.min(.28, .05 + speed * .02), (float) (1.3 + speed * .04));
    }

    private void sound(String key, float volume, float pitch) {
        Sound s = Sound.sound(Key.key(key), Sound.Source.PLAYER, volume, pitch);
        for (Player p : figure.viewers()) {
            if (p == player) p.playSound(s);
            else if (p.getLocation().distanceSquared(new Location(world, board.x, board.y, board.z)) < 24 * 24)
                p.playSound(s, board.x, board.y, board.z);
        }
    }

    private void dust(int count) {
        module.api().audiences().particle(figure.viewers(), Particle.POOF, new Location(world, board.x, board.y + .1, board.z), count / 2,
                .25, .02, .25, .02, null);
    }

    private void say(String text, double seconds) {
        note = text;
        noteLeft = seconds;
    }

    private double hudClock;

    private void hud(double dt) {
        noteLeft -= dt;
        hudClock -= dt;
        boolean balancing = board.mode == Board.Mode.GRIND || board.manual;
        String text;
        if (noteLeft > 0 && combo.empty()) text = note;
        else if (!combo.empty()) text = "<white>" + combo.text(3) + "  <#f5b014><b>" + Texts.number(combo.points())
                + "</b> <#43e0ff>x" + combo.multiplier() + (balancing ? "  " + Texts.balance(board.balance) : "");
        else text = runLeft > 0 ? "<gray>Scor cursa <white>" + Texts.number(runScore)
                : "<gray>" + Math.round(board.speed * 3.6) + " km/h" + module.bestToday();
        if (runLeft > 0) text = "<#ff5fb0><b>" + (int) Math.ceil(runLeft) + "s</b>  " + text;
        if (text.equals(shown) && hudClock > 0) return;
        shown = text;
        hudClock = 1;
        player.sendActionBar(Texts.mm(text));
    }

    /** The real player is invisible under the figure; armour would still float there, so the others don't get it. */
    void conceal(Player viewer) {
        if (viewer == player) return;
        Map<EquipmentSlot, ItemStack> nothing = new HashMap<>();
        for (EquipmentSlot s : List.of(EquipmentSlot.HAND, EquipmentSlot.OFF_HAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET))
            nothing.put(s, ItemStack.empty());
        viewer.sendEquipmentChange(player, nothing);
    }

    /** Ends the ride and leaves the player standing where the board was, unless something took them elsewhere. */
    void end() {
        ending = true;
        module.banked(this, combo.bank());
        boolean nearby = player.isOnline() && player.getWorld() == world
                && player.getLocation().distanceSquared(new Location(world, board.x, board.y, board.z)) < 64;
        var viewers = List.copyOf(figure.viewers());
        if (figure.mount.equals(player.getVehicle())) player.leaveVehicle();
        figure.remove();
        player.setInvisible(false);
        player.setFallDistance(0);
        if (nearby) {
            Location out = new Location(world, board.x, module.park().height(board.x, board.z) + .05, board.z, player.getYaw(), 0);
            player.teleport(out);
        }
        for (Player v : viewers) {
            if (v == player || !v.isOnline()) continue;
            Map<EquipmentSlot, ItemStack> real = new HashMap<>();
            for (EquipmentSlot s : List.of(EquipmentSlot.HAND, EquipmentSlot.OFF_HAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET))
                real.put(s, player.getInventory().getItem(s));
            v.sendEquipmentChange(player, real);
        }
        if (player.isOnline()) player.sendActionBar(Component.empty());
    }

    static Board board(Park park, double x, double z, double yaw) {
        return new Board(park, ThreadLocalRandom.current(), x, z, yaw);
    }
}
