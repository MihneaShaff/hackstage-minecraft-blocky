package ro.nibiru.circus;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;

import java.util.concurrent.ThreadLocalRandom;

/** The hammer tower: stop the running marker in the golden zone. Every bell in a row makes it faster and pays more. */
final class Hammer implements Game {

    static final int DAILY = 15;
    /** The animations: the mallet hits, the puck is at the top, the tower is ready again. */
    private static final double TOP = .75, READY = 1.7;
    private static final String TITLE = "<b><#ffd166>CIOCANUL</#ffd166></b>\n<white>Click pe tinta, apoi opreste-l in auriu</white>";

    private final Stage stage;
    private final Cast cast;
    private final Purse purse;
    private final Scene.Prop model;
    private final Location spot;
    private TextDisplay sign;
    private Player player;
    private double since, zone, struck = -1;
    private int strength, streak;
    private boolean rung;

    Hammer(Stage stage, Cast cast, Purse purse, Scene.Prop model, Layout layout) {
        this.stage = stage;
        this.cast = cast;
        this.purse = purse;
        this.model = model;
        this.spot = stage.at(layout.point("hammer.spot"));
    }

    void show() {
        stage.box(spot.clone().add(0, -.75, 0), 2, 2.2f, this::hit);
        sign = stage.sign(spot.clone().add(-.6, 2.5, 0), TITLE, .9f);
    }

    void hide() {
        sign = null;
    }

    @Override
    public Player player() {
        return player;
    }

    private void hit(Player p) {
        if (player == null) {
            player = p;
            streak = 0;
            aim();
        } else if (player == p) click();
        else Text.bar(p, "<gold>Asteapta-ti randul la ciocan.</gold>");
    }

    private void aim() {
        since = stage.now();
        struck = -1;
        rung = false;
        zone = ThreadLocalRandom.current().nextDouble(.35, .9);
        stage.sound(spot, 16, "item.mace.smash_air", .5f, 1.4f);
    }

    @Override
    public void click() {
        double t = stage.now() - since;
        if (struck >= 0 || t < .4) return;
        // What the player saw when the finger came down.
        strength = Swing.strength(Swing.marker(streak, t - Math.min(.25, player.getPing() / 1000.0)), zone);
        struck = stage.now();
        player.swingMainHand();
        if (model.model() != null) model.model().play("hit_" + strength);
        stage.later(9, () -> {
            stage.sound(spot, 32, "block.anvil.land", .5f, 1.5f);
            stage.sound(spot, 32, "entity.iron_golem.attack", .8f, .9f);
            stage.particle(spot, Particle.CRIT, 12, .3, .25);
        });
    }

    @Override
    public void tick(double now) {
        if (player == null) return;
        if (!player.isOnline() || player.isDead() || player.getWorld() != stage.world || player.getLocation().distanceSquared(spot) > 30 || now - since > 14) {
            stop();
            return;
        }
        if (struck < 0) {
            Text.bar(player, meter(Swing.marker(streak, now - since)));
            return;
        }
        double t = now - struck;
        if (!rung && t >= TOP) top();
        if (t < READY) return;
        if (strength == 3) aim();
        else stop();
    }

    private void top() {
        rung = true;
        int points = Swing.hammerPoints(strength, streak);
        if (strength == 3) {
            streak++;
            Location bell = spot.clone().add(0, 5, 0);
            stage.sound(spot, 40, "block.bell.use", 1, 1.2f);
            stage.sound(spot, 40, "entity.firework_rocket.twinkle", .8f, 1.2f);
            stage.particle(bell, Particle.FIREWORK, 35, .4, .12);
            Text.title(player, "<b><#ffd166>CLOPOTUL!</#ffd166></b>", "<white>+" + points + (streak > 1 ? " · " + streak + " la rand" : "") + "</white>", 900);
            cast.say("hammer", streak > 2 ? "Opriti-va, imi stricati turnul!" : "Asta da brat! Inca una, mai repede!");
        } else {
            stage.sound(spot, 24, "block.note_block.bass", 1, strength == 2 ? 1 : .6f);
            Text.title(player, "", strength == 2 ? "<white>Aproape! <#7dff7a>+1</#7dff7a></white>" : "<#ff8a5c>Ai gadilat tinta.</#ff8a5c>", 1000);
            cast.say("hammer", strength == 2 ? "Bunica mea bate mai tare. Dar putin!" : "A fost un tantar? Mai incearca!");
        }
        purse.pay(player, "hammer", points, DAILY, "Ciocanul");
    }

    private String meter(double marker) {
        int cells = 32, at = (int) Math.min(cells - 1, marker * cells);
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < cells; i++) {
            int level = Swing.strength((i + .5) / cells, zone);
            s.append(i == at ? "<white>█" : level == 3 ? "<#ffd166>▌" : level == 2 ? "<#ff4fd8>▌" : "<#4a3560>▌");
        }
        return s + "  <white>CLICK!</white>";
    }

    @Override
    public void stop() {
        player = null;
        streak = 0;
        struck = -1;
    }
}
