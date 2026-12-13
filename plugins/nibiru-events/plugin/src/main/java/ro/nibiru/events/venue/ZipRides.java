package ro.nibiru.events.venue;

import io.papermc.paper.entity.TeleportFlag;
import java.time.Instant;
import java.util.*;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ro.nibiru.events.fixture.model.FixtureModels;
import ro.nibiru.events.life.Walkable;
import ro.nibiru.events.util.EventClock;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/**
 * Zipline rides. Trolley, harness and rider are one stack of entities: an empty display is moved along the cable by the
 * clock, the model rides on it, and so does an invisible marker stand that carries the player. The client moves the whole
 * stack as one, so nothing can lag behind (a display is sent every tick and glides; the stand keeps the rider's body along
 * the cable while the head looks around). One rider per line, a cooldown per player, and every way out of a ride (end of
 * line, SHIFT, mode change, quit, crash) lands the player on the end deck. Lines: ziplines.yml. Docs: docs/ZIPLINES.md.
 */
final class ZipRides implements Listener {
    static final int COOLDOWN_SECONDS = 15;
    /** Safety stop: no ride lasts longer than this, whatever happens to the clock. */
    static final int MAX_TICKS = 20 * 60;
    private static final String MODEL = "ride_trolley", OWNER = "ziplines";
    /** Trolleys exist while somebody is this close to the start. */
    private static final double NEAR = 96;

    /** A line of ziplines.yml. {@code venue}: opens with that overlay (empty: always). {@code rope}: we draw the cable. */
    record Spec(Cable cable, String venue, boolean rope) {}

    static List<Spec> read(ConfigurationSection yml) {
        var result=new ArrayList<Spec>();
        var lines=yml.getConfigurationSection("lines");
        if (lines!=null) for (String id : lines.getKeys(false)) {
            var line=lines.getConfigurationSection(id);
            var a=line==null ? List.<Integer>of() : line.getIntegerList("start");
            var b=line==null ? List.<Integer>of() : line.getIntegerList("end");
            double height=line==null ? 0 : line.getDouble("height",1.5);
            if (a.size()!=3 || b.size()!=3 || height<1 || a.get(1)<b.get(1)
                    || Math.hypot(a.get(0)-b.get(0),a.get(2)-b.get(2))<16)
                throw new IllegalArgumentException("ziplines.yml: linia "+id+" are nevoie de start si end [x, y, z], "
                        +"la cel putin 16 blocuri distanta, cu startul mai sus, si height >= 1");
            result.add(new Spec(new Cable(id,a.get(0),a.get(1),a.get(2),b.get(0),b.get(1),b.get(2),height),
                    line.getString("venue",""),line.getBoolean("rope")));
        }
        return result;
    }

    private final Plugin plugin;
    private final FixtureModels models;
    private final NamespacedKey recovery, rush;
    private final List<Line> lines=new ArrayList<>();
    private final Map<UUID,Instant> cooldown=new HashMap<>();
    private final Set<String> venues=new HashSet<>();
    private World world;
    private int ticks;

    ZipRides(Plugin plugin, FixtureModels models) {
        this.plugin=plugin;
        this.models=models;
        recovery=new NamespacedKey(plugin,"zip_landing");
        rush=new NamespacedKey(plugin,"zip_rush");
    }

    void load(World world, java.io.File file) {
        close();
        this.world=world;
        Props.removeAll(OWNER);
        try {
            for (Spec spec : read(YamlConfiguration.loadConfiguration(file))) lines.add(new Line(spec));
        } catch (IllegalArgumentException ex) {
            plugin.getLogger().warning(ex.getMessage());
        }
        // The attendant on each start deck (life.yml, operators: op-zip-<line>) sends players down the line.
        if (plugin instanceof ro.nibiru.events.NibiruEventsPlugin events) for (Line line : lines)
            events.life().duty("op-zip-"+line.cable.id(),"*",ro.nibiru.events.life.Duty.of(p -> board(p,line))
                    .when(() -> world!=null && Props.loaded(location(line.cable,line.cable.seat(line.cable.board()))) && line.open())
                    .label(() -> "<gold><b>TIROLIANA</b></gold>\n<white>Click dreapta: zbori"));
    }

    /** Called when an overlay opens or closes: its lines follow it. */
    void venue(String name, boolean open) {
        if (open) venues.add(name);
        else if (venues.remove(name)) for (Line line : lines) if (line.spec.venue.equals(name)) line.close();
    }

    /** Spectators cannot ride; creative players can (organizers test in creative). */
    private static boolean ignored(Player p) {
        return p.getGameMode()==GameMode.SPECTATOR;
    }

    private Location location(Cable cable, Cable.Point p) {
        return new Location(world,p.x(),p.y(),p.z(),cable.yaw(),0);
    }

    private final class Line {
        final Spec spec;
        final Cable cable;
        final ZipRun run;
        final BlockDisplay[] rope;
        ItemDisplay mount;
        Interaction hit;
        boolean dressed;
        Ride ride;

        Line(Spec spec) {
            this.spec=spec;
            cable=spec.cable;
            run=new ZipRun(cable);
            rope=new BlockDisplay[spec.rope ? (int)Math.ceil(cable.length()/16) : 0];
        }

        boolean open() {
            // Without its tower (not pasted yet) a line of our own has nothing to stand on.
            return (spec.venue.isEmpty() || venues.contains(spec.venue))
                    && world.getBlockAt(cable.x(),cable.y()-1,cable.z()).isSolid();
        }

        /** Keeps the waiting trolley, its click target and our own cables in place while players are around. */
        void presence() {
            for (int i=0;i<rope.length;i++) rope(i);
            if (ride!=null) return;
            var at=location(cable,cable.seat(cable.board()));
            if (!Props.loaded(at) || !Props.anyPlayerNear(at,NEAR) || !open()) {
                clear();
                return;
            }
            if (mount==null || !mount.isValid()) {
                mount=world.spawn(at,ItemDisplay.class,d -> {
                    Props.tag(d,OWNER);
                    d.setTeleportDuration(3);
                });
                dressed=false;
            }
            if (!dressed) dressed=models.attach(MODEL,mount);
            if (hit==null || !hit.isValid()) hit=world.spawn(at.clone().subtract(0,.3,0),Interaction.class,i -> {
                Props.tag(i,OWNER);
                i.setInteractionWidth(1.7f);
                i.setInteractionHeight(2.4f);
                i.setResponsive(true);
            });
        }

        /** One 16 block piece of cable: pieces stay within tracking range of whoever looks at them. */
        private void rope(int i) {
            double length=cable.length()/rope.length;
            Cable.Point a=cable.at(i*length), b=cable.at((i+1)*length);
            var at=new Location(world,a.x(),a.y(),a.z());
            if (!Props.loaded(at) || rope[i]!=null && rope[i].isValid() || !open()) return;
            rope[i]=world.spawn(at,BlockDisplay.class,d -> {
                Props.tag(d,OWNER);
                d.setBlock(Bukkit.createBlockData("minecraft:black_concrete"));
                d.setViewRange(3);
                float w=.08f;
                var turn=new Quaternionf().rotationTo(new Vector3f(0,0,1),
                        new Vector3f((float)(b.x()-a.x()),(float)(b.y()-a.y()),(float)(b.z()-a.z())).normalize());
                d.setTransformation(new Transformation(turn.transform(new Vector3f(-w/2,-w/2,0)),turn,
                        new Vector3f(w,w,(float)length),new Quaternionf()));
            });
        }

        void clear() {
            if (mount!=null) mount.remove();
            if (hit!=null) hit.remove();
            mount=null;
            hit=null;
        }

        void close() {
            if (ride!=null) ride.finish();
            clear();
            for (int i=0;i<rope.length;i++) {
                if (rope[i]!=null) rope[i].remove();
                rope[i]=null;
            }
        }
    }

    private final class Ride {
        final Player rider;
        final Line line;
        final ArmorStand stand;
        final Instant start=EventClock.now();
        double time;
        int ticks;

        Ride(Player rider, Line line) {
            this.rider=rider;
            this.line=line;
            stand=world.spawn(line.mount.getLocation(),ArmorStand.class,a -> {
                Props.tag(a,OWNER);
                a.setVisible(false);
                a.setMarker(true);
                a.setInvulnerable(true);
                a.setSilent(true);
                // The client shows the hearts of a living vehicle: keep it to one.
                var health=a.getAttribute(Attribute.MAX_HEALTH);
                if (health!=null) health.setBaseValue(1);
            });
        }

        boolean mount() {
            rider.setRotation(line.cable.yaw(),line.cable.pitch());
            return line.mount.addPassenger(stand) && stand.addPassenger(rider);
        }

        void advance() {
            time=ZipRun.follow(time,java.time.Duration.between(start,EventClock.now()).toMillis()/1000.0);
            if (!line.mount.isValid() || rider.getVehicle()!=stand || ignored(rider) || ++ticks>MAX_TICKS
                    || time>=line.run.seconds()) {
                finish();
                return;
            }
            double distance=line.run.distance(time);
            var at=location(line.cable,line.cable.seat(distance));
            line.mount.teleport(at,TeleportFlag.EntityState.RETAIN_PASSENGERS);
            rider.setFallDistance(0);
            // One long wind loop for the whole ride (stopped on landing), plus the cable hum as speed builds.
            if (ticks==12) rider.playSound(rider,"minecraft:item.elytra.flying",.5f,1.1f);
            if (ticks%20==15) rider.playSound(rider,"minecraft:block.chain.step",.35f,
                    (float)(.6+line.cable.speed(distance)*.05));
        }

        void finish() {
            line.ride=null;
            cooldown.put(rider.getUniqueId(),EventClock.now().plusSeconds(COOLDOWN_SECONDS));
            stand.remove();
            // The trolley is back at the start with the next presence check.
            line.clear();
            var speed=rider.getAttribute(Attribute.MOVEMENT_SPEED);
            if (speed!=null) speed.removeModifier(rush);
            land(rider,world,line.cable);
        }
    }

    /** From the trolley or from the deck's attendant. True when the player is on the cable. */
    private boolean board(Player p, Line line) {
        if (ignored(p)) {
            p.sendActionBar(Text.mm("<gold>Tiroliana nu merge in modul spectator.</gold>"));
            return false;
        }
        if (p.isInsideVehicle()) return false;
        if (p.getWorld()!=world || p.getLocation().distanceSquared(location(line.cable,line.cable.seat(line.cable.board())))>64) {
            p.sendActionBar(Text.mm("<gold>Vino mai aproape.</gold>"));
            return false;
        }
        if (line.ride!=null || cooldown.getOrDefault(p.getUniqueId(),Instant.MIN).isAfter(EventClock.now())) {
            p.sendActionBar(Text.mm("<gold>Asteapta putin pana la urmatoarea cursa.</gold>"));
            return false;
        }
        p.setFlying(false);
        Ride ride=new Ride(p,line);
        if (!ride.mount()) {
            ride.stand.remove();
            p.sendActionBar(Text.mm("<gold>Nu te-am putut prinde de cablu. Mai incearca o data.</gold>"));
            return false;
        }
        p.getPersistentDataContainer().set(recovery,PersistentDataType.STRING,world.getUID()+"/"+line.cable.id());
        line.ride=ride;
        if (line.hit!=null) line.hit.remove();
        // A modest FOV change on clients with speed effects enabled. Leave potion effects intact.
        var speed=p.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speed!=null) speed.addTransientModifier(new AttributeModifier(rush,.18,
                AttributeModifier.Operation.MULTIPLY_SCALAR_1));
        p.playSound(p.getLocation(),"minecraft:block.chain.place",.8f,.8f);
        p.sendActionBar(Text.mm("<aqua>Tine-te bine! SHIFT: cobori direct la sosire</aqua>"));
        return true;
    }

    /** Puts the rider on the edge of the landing deck they arrive at, still looking along the cable. */
    private void land(Player p, World w, Cable cable) {
        Cable.Point end=cable.at(cable.arrive());
        var target=new Location(w,Math.clamp(Math.floor(end.x()),cable.endX()-1,cable.endX()+1)+.5,cable.endY(),
                Math.clamp(Math.floor(end.z()),cable.endZ()-1,cable.endZ()+1)+.5,cable.yaw(),0);
        Location safe=Walkable.near(target,l -> l.getBlockY()==cable.endY() && cable.endDeck(l.getBlockX(),l.getBlockZ()))
                .orElse(w.getSpawnLocation());
        p.setFallDistance(0);
        p.setVelocity(new org.bukkit.util.Vector());
        if (p.teleport(safe)) p.getPersistentDataContainer().remove(recovery);
        p.stopSound("minecraft:item.elytra.flying");
    }

    @EventHandler(ignoreCancelled=true)
    public void click(PlayerInteractEntityEvent event) {
        if (event.getHand()!=EquipmentSlot.HAND) return;
        for (Line line : lines) if (event.getRightClicked().equals(line.hit)) {
            event.setCancelled(true);
            board(event.getPlayer(),line);
            return;
        }
    }

    @EventHandler
    public void quit(PlayerQuitEvent e) {
        for (Line line : lines) if (line.ride!=null && line.ride.rider==e.getPlayer()) {
            line.ride.finish();
            // The final player save can precede a teleport on quit: land again on the next join.
            e.getPlayer().getPersistentDataContainer().set(recovery,PersistentDataType.STRING,
                    world.getUID()+"/"+line.cable.id());
        }
    }

    @EventHandler
    public void join(PlayerJoinEvent e) {
        var p=e.getPlayer();
        String key=p.getPersistentDataContainer().get(recovery,PersistentDataType.STRING);
        if (key==null) return;
        // The key of older versions ended in the start x.
        for (var w : Bukkit.getWorlds()) for (Line line : lines)
            if (key.equals(w.getUID()+"/"+line.cable.id()) || key.equals(w.getUID()+"/"+line.cable.x())) land(p,w,line.cable);
    }

    void tick() {
        if (world==null) return;
        for (Line line : lines) if (line.ride!=null) line.ride.advance();
        if (++ticks%5!=0) return;
        if (ticks%10==0) lines.forEach(Line::presence);
        if (!cooldown.isEmpty()) cooldown.values().removeIf(t -> !t.isAfter(EventClock.now()));
        for (Line line : lines) if (line.ride==null && line.hit!=null)
            for (Player p : Props.playersNear(line.hit.getLocation(),6))
                if (!p.isInsideVehicle() && line.hit.equals(p.getTargetEntity(4)))
                    p.sendActionBar(Text.mm("<gold>Tiroliana - click dreapta ca sa pornesti</gold>"));
    }

    void close() {
        lines.forEach(Line::close);
        lines.clear();
        venues.clear();
    }
}
