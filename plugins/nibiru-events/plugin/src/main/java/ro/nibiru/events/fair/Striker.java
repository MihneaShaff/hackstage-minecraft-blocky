package ro.nibiru.events.fair;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.block.data.Lightable;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ro.nibiru.events.rides.Pose;
import ro.nibiru.events.rides.RideModels;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/**
 * High striker: stop a swinging power meter near the top, three times, and ring the bell. It stands wherever
 * {@code striker.places} in fair.yml says, turned the way its {@code .pad} point looks.
 */
final class Striker extends Fair.Booth {
    /** A blow that never comes ends the round. */
    private static final double PATIENCE = 12;
    private static final int BAR = 24;
    /** The big mallet stands on the end of its handle, this far to the left of the target, and falls on it. */
    private static final double MALLET = 2.1;
    /** The bell is drawn 2.2 blocks tall; on the tall tower it hangs half as big again, down to the top of the puck's run. */
    private static final float BELL_SIZE = 1.6f;

    private final Fair fair;
    private final ConfigurationSection place;
    private final Location pad;
    /** From the tower towards the player, and to the player's left. */
    private final Vector out, side;
    private final double low, high, x, z, slow;
    private TextDisplay meter;
    private ItemDisplay puck, hammer, bell;
    private RideModels.Body mallet, bellBody;
    /** Pairs of lamps on the tower, from the ground up; the players near see them lit. */
    private final List<List<Location>> lamps = new ArrayList<>();
    private int lit;
    /** Round seconds when the bell was hit, -1 = still. */
    private double rang = -1;
    private int blow, score, bells;
    /** When this blow started aiming, and when it was struck (round seconds, -1 = not yet). */
    private double aim, struck;
    private double power;
    private boolean rung;
    private String idle = "";

    Striker(Fair fair, ConfigurationSection settings, ConfigurationSection place) {
        fair.super("striker",place.getString("at","striker"),settings);
        this.fair = fair;
        this.place = place;
        String at = place.getString("at","striker");
        pad = fair.point(at+".pad");
        out = pad.getDirection();
        side = new Vector(-out.getZ(),0,out.getX());
        double[] b = fair.box(at+".track");
        low = b[1]-.8;
        high = b[4]+.6;
        x = (b[0]+b[3]+1)/2-out.getX()*.25;
        z = (b[2]+b[5]+1)/2-out.getZ()*.25;
        slow = Strike.slow(high-low);
    }

    private Location track(double height) {
        return new Location(fair.world,x,low+(high-low)*height,z,pad.getYaw(),0);
    }

    /** A turn in the plane of the tower, seen by the player, on top of the way the tower looks. */
    private Quaternionf facing() {
        return new Quaternionf().rotationY((float)Math.toRadians(180-pad.getYaw()));
    }

    @Override
    void spawn() {
        // Beside the player, on the side away from the mallet.
        attendant(play.clone().subtract(side.clone().multiply(1.8)).subtract(out.clone().multiply(.4)),
                place.contains("attendant") ? place : settings,"Nea Ciocan","coach_1");
        puck = prop(fair.world.spawn(track(0),ItemDisplay.class,d -> d.setTeleportDuration(2)));
        fair.models.attach(place.getString("puck","fair_puck"),puck);
        mallet = body("mallet");
        bellBody = body("bell");
        hammer = prop(fair.world.spawn(pad.clone().add(side.clone().multiply(mallet == null ? .9 : MALLET)).add(0,mallet == null ? 1 : .75,0)
                .setRotation(0,0),ItemDisplay.class,d -> {
            d.setItemStack(mallet == null ? new ItemStack(Material.MACE) : mallet.item());
            if (mallet != null) d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setBrightness(new Display.Brightness(15,15));
        }));
        raise(true);
        bell = bellBody == null ? null : prop(fair.world.spawn(fair.point(place.getString("at")+".bell").setRotation(0,0),ItemDisplay.class,d -> {
            d.setItemStack(bellBody.item());
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setBrightness(new Display.Brightness(15,15));
            d.setInterpolationDuration(2);
            d.setViewRange(2);
            d.setTransformation(bellPose(facing()));
        }));
        findLamps();
        idle = "<b><yellow>"+settings.getString("title","")+"</yellow></b>\n<white>Click dreapta pe ciocanar</white>";
        meter = prop(fair.sign(play.clone().subtract(out.clone().multiply(3)).add(0,2.35,0).setRotation(pad.getYaw(),0),idle,.9f));
    }

    private RideModels.Body body(String part) {
        String model = place.getString(part);
        return model == null ? null : fair.bodies.body(model);
    }

    /** Lamps two blocks left and right of the track, on the face of the tower. The small tower has none. */
    private void findLamps() {
        lamps.clear();
        lit = 0;
        for (int y=(int)low; y<=high+1; y++) {
            var pair = new ArrayList<Location>();
            for (int s : new int[]{-2,2}) {
                var at = new Location(fair.world,x,y,z).add(side.clone().multiply(s)).subtract(out.clone().multiply(.75));
                if (at.getBlock().getType() == Material.REDSTONE_LAMP) pair.add(at.toBlockLocation());
            }
            if (!pair.isEmpty()) lamps.add(pair);
        }
    }

    /** Lights the lamps below the puck, only for the people near; the blocks in the world stay dark. */
    private void light(int count, double radius) {
        if (count == lit || lamps.isEmpty()) return;
        var on = (Lightable)Material.REDSTONE_LAMP.createBlockData();
        on.setLit(true);
        var off = Material.REDSTONE_LAMP.createBlockData();
        var near = Props.playersNear(play,radius);
        // One by one: a batch of changes did not reach the client on the test rig.
        for (int i=Math.min(lit,count); i<Math.max(lit,count); i++) for (Location at : lamps.get(i))
            for (Player p : near) p.sendBlockChange(at,i < count ? on : off);
        lit = count;
    }

    private Transformation bellPose(Quaternionf turn) {
        var t = Pose.of(turn).transformation(bellBody.pivot(),bellBody.scale());
        return new Transformation(t.getTranslation().mul(BELL_SIZE),t.getLeftRotation(),t.getScale().mul(BELL_SIZE),t.getRightRotation());
    }

    private void ring(double seconds) {
        if (bell == null || rang < 0) return;
        double t = seconds-rang;
        bell.setInterpolationDelay(0);
        bell.setTransformation(bellPose(facing().rotateX((float)(.55*Math.exp(-t*1.3)*Math.sin(t*9)))));
    }

    private void raise(boolean up) {
        var turn = facing().rotateZ((float)Math.toRadians(up ? -20 : mallet == null ? 75 : 88));
        hammer.setInterpolationDelay(0);
        hammer.setInterpolationDuration(up ? 8 : 2);
        if (mallet != null) hammer.setTransformation(Pose.of(turn).transformation(mallet.pivot(),mallet.scale()));
        else hammer.setTransformation(new Transformation(turn.transform(new Vector3f(0,.7f,0)),turn,new Vector3f(1.5f),new Quaternionf()));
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
        ring(seconds);
        if (struck < 0) {
            if (seconds-aim > PATIENCE) {
                finish(score,"<gray>Ai lasat ciocanul jos.</gray>");
                return;
            }
            meter.text(Text.mm("<white>Lovitura <b>"+(blow+1)+"</b> din "+Strike.SWING.length+"</white>\n"+bar(Strike.power(blow,seconds-aim))));
            return;
        }
        double t = (seconds-struck)/slow, height = Strike.height(power,t);
        puck.teleport(track(height));
        // The bell sets the whole tower flashing.
        boolean flash = rung && power >= Strike.BELL;
        light(flash ? (int)(seconds*8)%2 == 0 ? lamps.size() : 0 : (int)Math.ceil(height*lamps.size()-.02),48);
        if (!rung && t >= Strike.rise(power)) {
            rung = true;
            if (power >= Strike.BELL) rang = seconds;
            top();
        }
        if (t < 2*Strike.rise(power)+.5) return;
        light(0,48);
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
            p.spawnParticle(Particle.FIREWORK,track(1).add(0,.5,0).add(out.clone().multiply(.5)),40,.6,.4,.3,.12);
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
        light(0,80);
        rang = -1;
        if (bell != null && bell.isValid()) bell.setTransformation(bellPose(facing()));
        if (puck != null && puck.isValid()) puck.teleport(track(0));
        if (hammer != null && hammer.isValid()) raise(true);
        if (meter != null && meter.isValid()) meter.text(Text.mm(idle));
    }
}
