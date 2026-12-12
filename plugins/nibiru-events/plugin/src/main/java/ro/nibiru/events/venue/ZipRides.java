package ro.nibiru.events.venue;

import java.time.Instant;
import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import ro.nibiru.events.fixture.model.FixtureModels;
import ro.nibiru.events.life.Walkable;
import ro.nibiru.events.util.EventClock;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/**
 * Zipline rides. The rider sits on an invisible armor stand that the server pushes along the cable every tick
 * (velocity, so the client interpolates: no teleport jitter); the trolley model follows it. One rider per line,
 * a cooldown per player, and every way out of a ride (end of line, SHIFT, mode change, quit, crash) lands the
 * player on the end deck. Docs: docs/ZIPLINES.md.
 */
final class ZipRides implements Listener {
    static final int COOLDOWN_SECONDS = 15;
    /** Safety stop: no ride lasts longer than this, whatever happens to the stand. */
    static final int MAX_TICKS = 20 * 30;

    private final Map<Cable,Ride> rides=new HashMap<>();
    private final Map<UUID,Instant> cooldown=new HashMap<>();
    private final NamespacedKey recovery;
    private final NamespacedKey rush;
    private final FixtureModels models;

    ZipRides(Plugin plugin, FixtureModels models) {
        this.models=models;
        recovery=new NamespacedKey(plugin,"zip_landing");
        rush=new NamespacedKey(plugin,"zip_rush");
    }

    /** Where the seat stands after {@code distance} blocks: the rider's head just under the cable, facing along it. */
    private static Location position(World w,Cable line,double distance) {
        Cable.Point p=line.at(distance);
        return new Location(w,p.x(),p.y()-1.45,p.z(),
                (float)Math.toDegrees(Math.atan2(line.x()-line.endX(),line.endZ()-line.z())),0);
    }

    /** Spectators cannot ride; creative players can (organizers test in creative). */
    private static boolean ignored(Player p) {
        return p.getGameMode()==GameMode.SPECTATOR;
    }

    private final class Ride {
        final Player rider;
        final ArmorStand mount;
        final Cable line;
        double distance;
        int ticks;

        Ride(Player p,Cable line) {
            this.line=line;
            rider=p;
            Location start=position(p.getWorld(),line,0);
            mount=p.getWorld().spawn(start,ArmorStand.class,a -> {
                Props.tag(a,"ziplines");
                a.setVisible(false);
                a.setSmall(true);
                a.setCollidable(false);
                a.setInvulnerable(true);
                a.setSilent(true);
                // Keep physics enabled. Marker/no-gravity stands ignore travel velocity.
                a.setGravity(true);
            });
        }

        void advance() {
            if (!mount.isValid() || rider.getVehicle()!=mount || ignored(rider) || ++ticks>MAX_TICKS) {
                finish();
                return;
            }
            double speed=line.speed(distance);
            distance=Math.min(line.length(),distance+speed/20);
            Location target=position(mount.getWorld(),line,distance);
            Location actual=mount.getLocation();
            if (actual.distanceSquared(target)>6.25 || distance>=line.length()) {
                finish();
                return;
            }
            mount.setVelocity(target.toVector().subtract(actual.toVector()));
            mount.setFallDistance(0);
            rider.setFallDistance(0);
            models.move(key(line),actual);
            // One long wind loop for the whole ride (stopped on landing), plus the cable hum as speed builds.
            if (ticks==1) rider.playSound(actual,"minecraft:item.elytra.flying",.5f,1.1f);
            if (ticks%20==10) rider.playSound(actual,"minecraft:block.chain.step",.35f,(float)(.6+speed*.05));
        }

        void finish() {
            rides.remove(line);
            cooldown.put(rider.getUniqueId(),EventClock.now().plusSeconds(COOLDOWN_SECONDS));
            World world=mount.getWorld();
            mount.remove();
            var speed=rider.getAttribute(Attribute.MOVEMENT_SPEED);
            if (speed!=null) speed.removeModifier(rush);
            models.move(key(line),position(world,line,0));
            land(rider,world,line);
        }
    }

    static String key(Cable line) { return "trolley-"+line.x(); }

    void board(Player p,Cable line) {
        // The click already requires the player within 5 blocks of the start post; the seat is put on the
        // cable start, so the exact spot on the deck does not matter.
        if (ignored(p)) {
            p.sendActionBar(Text.mm("<gold>Tiroliana nu merge in modul spectator.</gold>"));
            return;
        }
        if (p.isInsideVehicle()) return;
        if (rides.containsKey(line) || cooldown.getOrDefault(p.getUniqueId(),Instant.MIN).isAfter(EventClock.now())) {
            p.sendActionBar(Text.mm("<gold>Asteapta putin pana la urmatoarea cursa.</gold>"));
            return;
        }
        p.setFlying(false);
        Ride ride=new Ride(p,line);
        if (!ride.mount.addPassenger(p)) {
            ride.mount.remove();
            p.sendActionBar(Text.mm("<gold>Nu te-am putut prinde de cablu. Mai incearca o data.</gold>"));
            return;
        }
        p.getPersistentDataContainer().set(recovery,PersistentDataType.STRING,p.getWorld().getUID()+"/"+line.x());
        rides.put(line,ride);
        // A modest FOV change on clients with speed effects enabled. Leave potion effects intact.
        var speed=p.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speed!=null) speed.addTransientModifier(new AttributeModifier(rush,.18,
                AttributeModifier.Operation.MULTIPLY_SCALAR_1));
        p.playSound(p.getLocation(),"minecraft:block.chain.place",.8f,.8f);
        p.sendActionBar(Text.mm("<aqua>Tine-te bine! SHIFT: cobori direct la sosire</aqua>"));
    }

    private void land(Player p, World w, Cable line) {
        int deck=81+Cable.END_HEIGHT;
        var target=new Location(w,line.endX()+.5,deck,line.endZ()+.5,180,0);
        Location safe=Walkable.near(target,l -> l.getBlockY()==deck && line.endDeck(l.getBlockX(),l.getBlockZ()))
                .orElse(w.getSpawnLocation());
        p.setFallDistance(0);
        p.setVelocity(new org.bukkit.util.Vector());
        if (p.teleport(safe)) p.getPersistentDataContainer().remove(recovery);
        p.stopSound("minecraft:item.elytra.flying");
    }

    @EventHandler
    public void quit(PlayerQuitEvent e) {
        for (Ride ride : List.copyOf(rides.values())) if (ride.rider==e.getPlayer()) {
            ride.finish();
            // The final player save can precede a teleport on quit: land again on the next join.
            e.getPlayer().getPersistentDataContainer().set(recovery,PersistentDataType.STRING,
                    ride.mount.getWorld().getUID()+"/"+ride.line.x());
        }
    }

    @EventHandler
    public void join(PlayerJoinEvent e) {
        var p=e.getPlayer();
        String key=p.getPersistentDataContainer().get(recovery,PersistentDataType.STRING);
        if (key==null) return;
        for (var world : Bukkit.getWorlds()) for (var line : Cable.LINES)
            if (key.equals(world.getUID()+"/"+line.x())) land(p,world,line);
    }

    void tick() {
        for (var ride : List.copyOf(rides.values())) ride.advance();
        if (!cooldown.isEmpty()) cooldown.values().removeIf(t -> !t.isAfter(EventClock.now()));
    }

    void close() {
        for (var ride : List.copyOf(rides.values())) ride.finish();
    }
}
