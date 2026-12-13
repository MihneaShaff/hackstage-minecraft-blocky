package ro.nibiru.events.venue;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.plugin.Plugin;
import ro.nibiru.events.util.*;

final class LandmarkShow {
    private final Plugin plugin;
    private final Location anchor;
    private final List<VenuePlan.Pos> lamps;
    private final List<BlockDisplay> blocks=new ArrayList<>();
    private TextDisplay sign;
    private Long start;
    private int level=-1, lastCue=-1;

    LandmarkShow(Plugin plugin, Location anchor, VenuePlan plan) {
        this.plugin=plugin;
        this.anchor=anchor;
        lamps=plan.lamps;
        lights(14);
    }

    void face(Location seat) {
        var aim=Frames.lookingAt(seat,Frames.offset(anchor,0,lamps.isEmpty()?1:6,lamps.isEmpty()?1:4));
        seat.setYaw(aim.getYaw());
        seat.setPitch(aim.getPitch());
    }

    void tick() {
        var viewers=Props.playersNear(anchor,lamps.isEmpty()?26:11);
        if (!lamps.isEmpty()) viewers.removeIf(p -> {
            Location d=p.getLocation().subtract(anchor);
            return !Sky.inside(d.getX(),d.getY(),d.getZ());
        });
        if (viewers.isEmpty() || !Props.loaded(anchor)) {
            close();
            return;
        }
        if (lamps.isEmpty()) club(viewers);
        else project(viewers);
    }

    private void project(List<Player> viewers) {
        long now=EventClock.now().toEpochMilli();
        if (start==null || start>now) start=now;
        var frame=Sky.at(now-start);
        lights(frame.light());
        cubes(viewers,frame.body());
        for (var p : viewers) {
            p.sendActionBar(Text.mm("<#bdeaff>"+frame.line()+"</#bdeaff>"));
            if (frame.cue()!=lastCue && frame.cue()!=12) {
                p.playSound(anchor,"minecraft:block.amethyst_block.chime",.55f,.65f+frame.cue()%4*.1f);
                p.playSound(anchor,"minecraft:block.beacon.ambient",.35f,.7f);
            }
        }
        lastCue=frame.cue();
        for (var s : frame.sparks()) {
            Location at=Frames.offset(anchor,s.x(),s.y(),s.z());
            var dust=new Particle.DustOptions(Color.fromRGB(s.rgb()),s.size());
            for (var p : viewers) p.spawnParticle(Particle.DUST,at,1,0,0,0,0,dust);
        }
    }

    private void lights(int value) {
        if (level==value || lamps.isEmpty()) return;
        level=value;
        for (var pos : lamps) {
            var b=anchor.getWorld().getBlockAt(pos.x(),pos.y(),pos.z());
            if (b.getType()==Material.LIGHT) b.setBlockData(Bukkit.createBlockData("light[level="+value+"]"),false);
        }
    }

    private void club(List<Player> viewers) {
        if (sign==null || !sign.isValid()) {
            sign=anchor.getWorld().spawn(Frames.offset(anchor,0,5,-3),TextDisplay.class,d -> {
                Props.tag(d,"fool");
                d.setVisibleByDefault(false);
                d.setBrightness(new Display.Brightness(15,15));
                d.setBillboard(Display.Billboard.VERTICAL);
                d.setBackgroundColor(Color.fromARGB(235,65,11,30));
                d.text(Text.mm("<gold><bold>THE FOOL</bold> - comedy</gold>"));
                var transform=d.getTransformation();
                transform.getScale().set(1.7f);
                d.setTransformation(transform);
            });
        }
        Props.audience(plugin,sign,viewers);
        cubes(viewers,List.of(new Sky.Cube(.76,1.37,1,.65,.16,.17,"BLACK_CONCRETE"),
                new Sky.Cube(.4,1.37,1,.23,.23,.23,"IRON_BLOCK")));
        double a=EventClock.now().toEpochMilli()*.001;
        for (int i=0;i<9;i++) {
            double r=.2+i*.14;
            var at=Frames.offset(anchor,r*Math.sin(i*2.4+a),4.8-i*.56,1+r*Math.cos(i*2.4+a));
            for (var p : viewers) p.spawnParticle(Particle.END_ROD,at,1,.04,.04,.04,0);
        }
    }

    private void cubes(List<Player> viewers,List<Sky.Cube> cubes) {
        if (blocks.size()!=cubes.size() || blocks.stream().anyMatch(b -> !b.isValid())) {
            blocks.forEach(Entity::remove);
            blocks.clear();
        }
        for (int i=0;i<cubes.size();i++) {
            var c=cubes.get(i);
            Location at=Frames.offset(anchor,c.x(),c.y(),c.z());
            at.setYaw(0);
            at.subtract(c.width()/2,c.height()/2,c.depth()/2);
            if (i==blocks.size()) {
                blocks.add(at.getWorld().spawn(at,BlockDisplay.class,d -> {
                    Props.tag(d,lamps.isEmpty()?"fool":"spacetheatre");
                    d.setVisibleByDefault(false);
                    d.setBlock(Material.valueOf(c.material()).createBlockData());
                    d.setBrightness(new Display.Brightness(15,15));
                    d.setTeleportDuration(5);
                    var transform=d.getTransformation();
                    transform.getScale().set((float)c.width(),(float)c.height(),(float)c.depth());
                    d.setTransformation(transform);
                }));
            } else if (!lamps.isEmpty()) blocks.get(i).teleport(at);
            Props.audience(plugin,blocks.get(i),viewers);
        }
    }

    void close() {
        lights(14);
        start=null;
        lastCue=-1;
        if (sign!=null) sign.remove();
        sign=null;
        blocks.forEach(Entity::remove);
        blocks.clear();
    }
}
