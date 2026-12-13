package ro.nibiru.circus;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.joml.Quaternionf;

/** The trapeze: hang under the acrobat and push with SPACE or a click at the lowest point to swing higher. */
final class Trapeze implements Game {

    static final int DAILY = 6;
    private static final double SECONDS = 24;
    /** From the pivot under the roof down to the top of the bar in circus_trapeze (89 model pixels). */
    private static final double REACH = 89 / 16.0;
    /** The seat sits this far under the hips, like the cannon seat. */
    private static final double HIPS = -.35;

    private final Stage stage;
    private final Cast cast;
    private final Purse purse;
    private final Scene.Prop model;
    private final Location pivot, below, exit;
    private volatile double angle;
    private Seat seat;
    private double since, height, best, pushedAt;
    private int ticks;

    Trapeze(Stage stage, Cast cast, Purse purse, Scene.Prop model, double deck, Location exit) {
        this.stage = stage;
        this.cast = cast;
        this.purse = purse;
        this.model = model;
        this.pivot = model.at;
        this.below = stage.at(pivot.getX(), deck, pivot.getZ());
        this.exit = exit;
        model.onMade(() -> model.model().turn("circus_trapeze_swing", () -> new Quaternionf().rotateX((float) Math.toRadians(swing()))));
    }


    @Override
    public Player player() {
        return seat == null ? null : seat.rider;
    }

    /** The acrobat was clicked. */
    void board(Player p) {
        if (seat != null) {
            if (seat.rider != p) Text.bar(p, "<gold>Acrobatul are doar doua maini. Asteapta putin.</gold>");
            return;
        }
        angle = 0;
        Location at = pivot.clone().add(0, -REACH + HIPS, 0);
        at.setYaw(0);
        seat = Seat.sit(stage, p, at);
        if (seat == null) return;
        since = stage.now();
        height = best = Swing.START;
        pushedAt = 0;
        stage.sound(pivot, 40, "item.armor.equip_leather", 1, .8f);
        stage.particle(below.clone().add(0, 1, 0), Particle.POOF, 12, .4, .05);
        Text.title(p, "", "<#4fd8ff>SPACE cand treci prin cel mai jos punct</#4fd8ff>", 3000);
    }

    @Override
    public void click() {
        double now = stage.now();
        if (seat == null || now - since < .6 || now - pushedAt < .7) return;
        pushedAt = now;
        boolean good = Swing.push(now - since);
        height = Swing.pushed(height, now - since);
        best = Math.max(best, height);
        seat.rider.playSound(seat.rider, good ? "minecraft:block.note_block.pling" : "minecraft:block.note_block.bass", .7f, (float) (.8 + height / 50));
        if (good) stage.particle(seat.rider.getLocation(), Particle.CLOUD, 6, .2, .03);
    }

    @Override
    public void tick(double now) {
        if (seat == null) return;
        if (!seat.holds()) {
            stop();
            return;
        }
        double t = now - since;
        // The last swing dies down, so nobody is dropped in full flight.
        double calm = Math.clamp((SECONDS - t) / 2.5, 0, 1);
        angle = Swing.angle(height * calm, t);
        double a = Math.toRadians(angle);
        seat.move(pivot.getX(), pivot.getY() - Math.cos(a) * REACH + HIPS, pivot.getZ() - Math.sin(a) * REACH);
        if (++ticks % 3 == 0) {
            int bars = (int) Math.round((height - Swing.START / 2) / (Swing.TOP - Swing.START / 2) * 10);
            Text.bar(seat.rider, (Swing.push(t) ? "<b><#7dff7a>ACUM!</#7dff7a></b> " : "<gray>.....</gray> ") + "<#4fd8ff>" + "|".repeat(bars)
                    + "</#4fd8ff><dark_gray>" + "|".repeat(10 - bars) + "</dark_gray> <white>" + (int) height + " grade</white>");
        }
        if (ticks % 32 == 0) stage.sound(pivot, 24, "block.chain.step", .6f, .7f);
        if (t < SECONDS) return;
        Player p = seat.rider;
        int points = Swing.trapezePoints(best);
        stop();
        Text.title(p, "<b><#4fd8ff>" + (points == 3 ? "ACROBAT!" : points == 2 ? "Frumos!" : "Ai rezistat!") + "</#4fd8ff></b>",
                "<white>Cel mai sus: " + (int) best + " grade</white>", 1800);
        cast.cheer(points > 1);
        if (points == 3) cast.say("ringmaster", "Il angajez pe " + p.getName() + "! Salariul: popcorn.");
        purse.pay(p, "trapeze", points, DAILY, "Trapezul");
    }

    /** The rider's swing, or a slow idle sway when the bar is free. */
    private double swing() {
        return seat != null ? angle : 10 * Math.sin(stage.now() * Math.PI / 2);
    }

    @Override
    public void stop() {
        Seat was = seat;
        seat = null;
        angle = 0;
        if (was == null) return;
        was.free(exit);
        stage.sound(exit, 24, "entity.slime.squish", .6f, 1.2f);
        stage.particle(exit.clone().add(0, .3, 0), Particle.POOF, 12, .4, .05);
    }
}
