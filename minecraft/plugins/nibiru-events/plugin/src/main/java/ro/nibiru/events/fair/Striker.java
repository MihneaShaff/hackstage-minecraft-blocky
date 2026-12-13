package ro.nibiru.events.fair;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/** High striker: stop a swinging power meter near the top, three times, and ring the bell. */
final class Striker extends Fair.Booth {
    /** A blow that never comes ends the round. */
    private static final double PATIENCE = 12;
    private static final int BAR = 24;

    private final Fair fair;
    private final double low, high;
    private TextDisplay meter;
    private ItemDisplay puck, hammer;
    private int blow, score, bells;
    /** When this blow started aiming, and when it was struck (round seconds, -1 = not yet). */
    private double aim, struck;
    private double power;
    private boolean rung;
    private String idle = "";

    Striker(Fair fair, ConfigurationSection settings) {
        fair.super("striker",settings);
        this.fair = fair;
        double[] b = fair.box("striker.track");
        low = b[1]-.8;
        high = b[4]+.6;
    }

    private Location track(double height) {
        return new Location(fair.world,play.getX(),low+(high-low)*height,play.getZ()+4.25,180,0);
    }

    @Override
    void spawn() {
        var pad = fair.point("striker.pad");
        button(pad,1.5f,1.4f);
        puck = prop(fair.world.spawn(track(0),ItemDisplay.class,d -> d.setTeleportDuration(2)));
        fair.models.attach("fair_puck",puck);
        hammer = prop(fair.world.spawn(pad.clone().add(.9,1,0),ItemDisplay.class,d -> {
            d.setItemStack(new ItemStack(Material.MACE));
            d.setBrightness(new Display.Brightness(15,15));
        }));
        raise(true);
        idle = "<b><yellow>"+settings.getString("title","")+"</yellow></b>\n<white>Click dreapta pe tinta</white>";
        meter = prop(fair.sign(play.clone().add(0,2.35,3).setRotation(180,0),idle,.9f));
    }

    private void raise(boolean up) {
        var turn = new Quaternionf().rotateZ((float)Math.toRadians(up ? -20 : 75));
        hammer.setInterpolationDelay(0);
        hammer.setInterpolationDuration(up ? 8 : 2);
        hammer.setTransformation(new Transformation(turn.transform(new Vector3f(0,.7f,0)),turn,new Vector3f(1.5f),new Quaternionf()));
    }

    @Override
    void begin() {
        blow = score = bells = 0;
        next(0);
    }

    private void next(double now) {
        aim = now+.6;
        struck = -1;
        rung = false;
        raise(true);
    }

    @Override
    void tick(double seconds) {
        if (player == null) return;
        if (struck < 0) {
            if (seconds-aim > PATIENCE) {
                finish(score,"<gray>Ai lasat ciocanul jos.</gray>");
                return;
            }
            meter.text(Text.mm("<white>Lovitura <b>"+(blow+1)+"</b> din "+Strike.SWING.length+"</white>\n"+bar(Strike.power(blow,seconds-aim))));
            return;
        }
        double t = seconds-struck;
        puck.teleport(track(Strike.height(power,t)));
        if (!rung && t >= Strike.rise(power)) {
            rung = true;
            top();
        }
        if (t < 2*Strike.rise(power)+.5) return;
        if (++blow < Strike.SWING.length) next(seconds);
        else finish(score,"<gold>Trei lovituri: <white>"+score+"</white> puncte, clopotul de <white>"+bells+"</white> ori.</gold>");
    }

    private void top() {
        boolean bell = power >= Strike.BELL;
        score += Strike.points(power);
        if (bell) bells++;
        meter.text(Text.mm(bell ? "<b><gold>CLOPOTUL!</gold></b>\n<yellow>+5</yellow>"
                : "<white>Putere <b>"+(int)(power*100)+"%</b></white>\n<yellow>+"+Strike.points(power)+"</yellow>"));
        if (!bell) {
            sound("minecraft:block.note_block.bass",.8f+(float)power);
            return;
        }
        sound("minecraft:block.bell.use",1);
        sound("minecraft:entity.firework_rocket.twinkle",1.2f);
        for (Player p : Props.playersNear(play,48))
            p.spawnParticle(Particle.FIREWORK,track(1).add(0,.5,-.5),40,.6,.4,.3,.12);
    }

    /** The meter: the green end is the bell. */
    private static String bar(double power) {
        int at = Math.min(BAR-1,(int)(power*BAR));
        var s = new StringBuilder();
        for (int i=0; i<BAR; i++) s.append(i == at ? "<white>" : i >= BAR*Strike.BELL-1 ? "<green>" : i >= BAR*.75 ? "<gold>"
                : i >= BAR*.5 ? "<#c44235>" : "<#5b2a4a>").append(i == at ? "█" : "▌");
        return s.toString();
    }

    @Override
    void swing(double seconds) {
        if (struck >= 0 || seconds < aim) return;
        power = Strike.power(blow,Math.max(0,seconds-lag()-aim));
        struck = seconds;
        raise(false);
        sound("minecraft:entity.iron_golem.attack",.8f);
        sound("minecraft:block.wood.place",.6f);
    }

    @Override
    void end() {
        if (puck != null && puck.isValid()) puck.teleport(track(0));
        if (hammer != null && hammer.isValid()) raise(true);
        if (meter != null && meter.isValid()) meter.text(Text.mm(idle));
    }
}
