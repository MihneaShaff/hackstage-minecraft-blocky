package ro.nibiru.shop;

import io.papermc.paper.datacomponent.item.ResolvableProfile;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.plugin.java.JavaPlugin;
import ro.nibiru.core.api.NibiruCoreApi;
import ro.nibiru.shop.Shelf.Item;
import ro.nibiru.shop.Store.Spot;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

/** Trying something on: everybody sees it on you for a while, and in a fitting room the mirror shows you yourself. */
final class Fitting implements Listener {

    /** The double in the mirror, seen by one player only. {@code mirror} is null when all rooms were taken. */
    private static final class Visit {
        final Item item;
        final Integer mirror;
        Mannequin twin;

        Visit(Item item, Integer mirror) {
            this.item = item;
            this.mirror = mirror;
        }
    }

    private final JavaPlugin plugin;
    private final NibiruCoreApi api;
    private final Store store;
    private final Wardrobe wardrobe;
    private final double distance;
    private final Duration time;
    private final BiConsumer<Player, Item> done;
    private final Map<UUID, Visit> visits = new HashMap<>();

    /** {@code done}: the time is up and the player is still there. */
    Fitting(JavaPlugin plugin, NibiruCoreApi api, Store store, Wardrobe wardrobe, double distance, int seconds, BiConsumer<Player, Item> done) {
        this.plugin = plugin;
        this.api = api;
        this.store = store;
        this.wardrobe = wardrobe;
        this.distance = distance;
        this.time = Duration.ofSeconds(seconds);
        this.done = done;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    void start(Player player, Item item) {
        Visit before = visits.remove(player.getUniqueId());
        Integer room = before != null && before.mirror != null ? before.mirror : free();
        if (before != null) forget(before);
        Visit visit = new Visit(item, room);
        visits.put(player.getUniqueId(), visit);
        wardrobe.tryOn(player, item, api.clock().now().plus(time));
        Say.sound(player, "item.armor.equip_leather", 1, 1.1f);
        if (room == null) {
            Say.chat(player, "<gray>Cabinele sunt ocupate, dar o porti deja pe tine. Apasa F5 ca sa te vezi.");
            return;
        }
        Spot at = store.layout().numbered("shop.mirror.").get(room);
        Location stand = at.in(store.world());
        if (player.getWorld() == stand.getWorld() && player.getLocation().distance(stand) < 1.2) {
            reflect(player, visit, at);
        } else {
            player.teleportAsync(stand).thenAccept(ok -> Bukkit.getScheduler().runTask(plugin, () -> {
                if (ok && player.isOnline() && visits.get(player.getUniqueId()) == visit) reflect(player, visit, at);
            }));
        }
    }

    private Integer free() {
        return store.layout().numbered("shop.mirror.").keySet().stream()
                .filter(n -> visits.values().stream().noneMatch(v -> n.equals(v.mirror))).findFirst().orElse(null);
    }

    private void reflect(Player player, Visit visit, Spot at) {
        Location place = at.ahead(distance).in(store.world());
        place.setYaw(at.yaw() + 180);
        visit.twin = api.audiences().spawnFor(plugin, place, Mannequin.class, List.of(player), m -> {
            m.setProfile(ResolvableProfile.resolvableProfile(player.getPlayerProfile()));
            m.setInvulnerable(true);
            m.setImmovable(true);
            m.setGravity(false);
            m.setSilent(true);
            m.setCollidable(false);
            m.setDescription(null);
            wardrobe.look(player.getUniqueId()).forEach((slot, item) -> m.getEquipment().setItem(slot, wardrobe.stack(item)));
        });
    }

    /** Every tick: the double does what the player does, mirrored. */
    void tick() {
        visits.forEach((id, v) -> {
            Player p = Bukkit.getPlayer(id);
            if (p == null || v.twin == null || v.mirror == null) return;
            Spot at = store.layout().numbered("shop.mirror.").get(v.mirror);
            v.twin.setRotation(2 * at.yaw() + 180 - p.getLocation().getYaw(), p.getLocation().getPitch());
            Pose pose = p.isSneaking() ? Pose.SNEAKING : Pose.STANDING;
            if (v.twin.getPose() != pose) v.twin.setPose(pose, true);
        });
    }

    /** Twice a second. */
    void pulse() {
        for (UUID id : List.copyOf(visits.keySet())) {
            Visit v = visits.get(id);
            Player p = Bukkit.getPlayer(id);
            if (p == null) {
                leave(id);
                continue;
            }
            if (v.twin != null && p.getLocation().distanceSquared(store.layout().numbered("shop.mirror.").get(v.mirror).in(p.getWorld())) > 16) {
                v.twin.remove();     // out of the room; it stays on for the rest of the time
                v.twin = null;
            }
            long left = wardrobe.secondsLeft(id);
            if (left > 0) {
                p.sendActionBar(Say.parse("<#ffd05a>" + Say.safe(v.item.name()) + "</#ffd05a> <gray>- proba, inca <white>" + left + "</white> s"));
                continue;
            }
            boolean inRoom = v.twin != null;
            leave(id);
            wardrobe.endTryOn(p);
            if (inRoom) done.accept(p, v.item);
            else Say.chat(p, "<gray>Proba s-a terminat. <white>" + Say.safe(v.item.name()) + "</white> te asteapta pe raft.");
        }
    }

    void leave(UUID player) {
        Visit v = visits.remove(player);
        if (v != null) forget(v);
    }

    private static void forget(Visit v) {
        if (v.twin != null) v.twin.remove();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onSwing(PlayerAnimationEvent e) {
        Visit v = visits.get(e.getPlayer().getUniqueId());
        if (v != null && v.twin != null) v.twin.swingMainHand();
    }

    void shutdown() {
        org.bukkit.event.HandlerList.unregisterAll(this);
        visits.values().forEach(Fitting::forget);
        visits.clear();
    }
}
