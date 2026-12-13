package ro.nibiru.events.fair;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import ro.nibiru.events.util.EventClock;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/** Balloon gallery: throw darts at swaying balloons for half a minute. A burst balloon is back after a moment. */
final class Balloons extends Fair.Booth {
    private static final int READY = 3;
    private static final String[] MODELS = {"pink","cyan","orange"};
    private static final Color[] COLOURS = {Color.fromRGB(0xff5fb0),Color.fromRGB(0x43e0ff),Color.fromRGB(0xff8a3d)};
    private static final Color GOLD = Color.fromRGB(0xf5b014);

    private final Fair fair;
    private final BalloonField field;
    private final int length, plain, gold;
    private final ItemDisplay[] balloons = new ItemDisplay[BalloonField.COUNT];
    private final double[] back = new double[BalloonField.COUNT];
    private int score, burst, beep;

    Balloons(Fair fair, ConfigurationSection settings) {
        fair.super("balloons","balloons",settings);
        this.fair = fair;
        double[] b = fair.box("balloons.air");
        field = new BalloonField(b[0]+.2,b[1]+.8,b[2]+.9,b[3]+.8);
        length = settings.getInt("seconds",30);
        plain = settings.getInt("points",1);
        gold = settings.getInt("gold",3);
    }

    /** The balloons never stop, so a round starts in the middle of their dance. */
    private static double clock() {
        return EventClock.now().toEpochMilli()%3_600_000/1000.0;
    }

    private Location at(int i, double t) {
        var p = field.at(i,t);
        return new Location(fair.world,p.x(),p.y(),p.z(),0,0);
    }

    @Override
    void spawn() {
        button(new Location(fair.world,play.getX(),play.getY(),play.getZ()-3),3,1.25f);
        prop(fair.sign(play.clone().add(0,6.02,.55).setRotation(0,0),
                "<b><white>"+settings.getString("title","")+"</white></b>",2.6f));
    }

    @Override
    void begin() {
        score = burst = 0;
        beep = READY+1;
    }

    @Override
    void tick(double seconds) {
        double t = clock();
        for (int i=0; i<balloons.length; i++) {
            var b = balloons[i];
            if (b != null && b.isValid()) {
                b.teleport(at(i,t));
                continue;
            }
            if (t < back[i] && back[i]-t < 10) continue;
            balloons[i] = prop(fair.world.spawn(at(i,t),ItemDisplay.class,d -> d.setTeleportDuration(2)));
            fair.models.attach("fair_balloon_"+(i == BalloonField.GOLD ? "gold" : MODELS[i%3]),balloons[i]);
        }
        if (player == null) return;
        double left = READY+length-seconds;
        if (seconds < READY) {
            int n = READY-(int)seconds;
            if (n < beep) sound("minecraft:block.note_block.hat",1);
            beep = n;
            player.sendActionBar(Text.mm("<yellow><b>"+n+"</b></yellow> <white>Pregateste sagetile!</white>"));
        } else if (left <= 0) {
            finish(score,"<light_purple>Ai spart <white>"+burst+"</white> baloane.</light_purple>");
        } else {
            player.sendActionBar(Text.mm("<light_purple>Baloane <white><b>"+burst+"</b></white></light_purple> <gray>|</gray> <yellow>"
                    +(int)Math.ceil(left)+" s</yellow>"));
        }
    }

    @Override
    void swing(double seconds) {
        if (seconds < READY) return;
        var eye = player.getEyeLocation();
        var dir = eye.getDirection();
        int i = field.hit(eye.getX(),eye.getY(),eye.getZ(),dir.getX(),dir.getY(),dir.getZ(),clock()-lag(),
                n -> balloons[n] != null && balloons[n].isValid());
        double reach = i < 0 ? 9 : balloons[i].getLocation().distance(eye);
        var watching = Props.playersNear(play,32);
        for (Player p : watching) {
            for (double d=1; d<reach; d+=.5) p.spawnParticle(Particle.CRIT,eye.clone().add(dir.clone().multiply(d)).subtract(0,.15,0),1,0,0,0,0);
            p.playSound(eye,"minecraft:entity.arrow.shoot",.4f,1.7f);
        }
        if (i < 0) return;
        boolean golden = i == BalloonField.GOLD;
        var where = balloons[i].getLocation();
        props.remove(balloons[i]);
        balloons[i].remove();
        balloons[i] = null;
        back[i] = clock()+(golden ? 5 : 1.5);
        burst++;
        score += golden ? gold : plain;
        for (Player p : watching) {
            p.spawnParticle(Particle.DUST,where,24,.3,.3,.3,0,new Particle.DustOptions(golden ? GOLD : COLOURS[i%3],1.4f));
            p.playSound(where,"minecraft:entity.firework_rocket.blast",1,golden ? 1.8f : 1.3f);
        }
        if (golden) player.playSound(player,"minecraft:entity.player.levelup",.7f,1.6f);
    }
}
