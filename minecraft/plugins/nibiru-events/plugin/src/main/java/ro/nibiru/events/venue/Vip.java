package ro.nibiru.events.venue;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import ro.nibiru.events.life.Walkable;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;
import ro.nibiru.events.venue.VenuePlan.Pos;

final class Vip implements Listener {
    /** The free, non-alcoholic VIP menu. Slots 2, 4 and 6 of a one-row chest menu. */
    enum Drink {
        CITRUS("Limonada cu miere", Material.HONEY_BOTTLE, 0),
        MINT("Limonada cu menta", Material.POTION, 0x7fd13b),
        WATER("Apa plata", Material.POTION, 0x43e0ff);

        final String name;
        final Material base;
        final int color;
        Drink(String name, Material base, int color) { this.name=name; this.base=base; this.color=color; }

        static Drink choice(int slot) {
            return switch (slot) { case 2 -> CITRUS; case 4 -> MINT; case 6 -> WATER; default -> null; };
        }

        ItemStack item() {
            ItemStack item=new ItemStack(base);
            item.editMeta(meta -> {
                meta.displayName(Text.mm("<gold>" + name + "</gold>"));
                meta.lore(java.util.List.of(Text.mm("<gray>Bar VIP - fara alcool</gray>")));
                if (meta instanceof org.bukkit.inventory.meta.PotionMeta potion) {
                    potion.setBasePotionType(org.bukkit.potion.PotionType.WATER);
                    potion.setColor(org.bukkit.Color.fromRGB(color));
                }
            });
            return item;
        }
    }

    private static final class Menu implements InventoryHolder {
        final Location counter;
        final Inventory inventory=Bukkit.createInventory(this,9,Text.mm("<gold>Bar VIP - din partea casei</gold>"));
        Menu(Location at) {
            counter=at;
            for (int i=0;i<9;i++) if (Drink.choice(i)!=null) inventory.setItem(i,Drink.choice(i).item());
        }
        public Inventory getInventory() { return inventory; }
    }

    static boolean allowed(boolean permission, GameMode mode) {
        return permission || mode==GameMode.CREATIVE || mode==GameMode.SPECTATOR;
    }

    static boolean allowed(Player player) {
        return allowed(player.hasPermission("nibiru.events.vip"),player.getGameMode());
    }

    /** Inside the access box of the deck whose west edge is {@code left} (lounge, deck and the space under it). */
    static boolean inside(int x,int y,int z,int left) {
        return x>=left && x<=left+VenuePlan.VIP_WIDTH && y>=VenuePlan.VIP_Y1 && y<=VenuePlan.VIP_Y2
                && z>=VenuePlan.VIP_Z1 && z<=VenuePlan.VIP_Z2;
    }

    private final Map<Pos,ArmorStand> seats=new HashMap<>();
    private final Map<Pos,UUID> owners=new HashMap<>();

    static boolean reserve(Map<Pos,UUID> owners, Pos pos, UUID player) {
        return !owners.containsValue(player) && owners.putIfAbsent(pos,player)==null;
    }

    void click(Player player, VenuePlan.Stop stop, Location at, String venue, org.bukkit.plugin.Plugin plugin) {
        boolean vip = venue.equals("vip");
        if ((vip && !allowed(player)) || player.isInsideVehicle()) return;
        if (stop.bar()) {
            player.openInventory(new Menu(at).inventory);
        } else if (reserve(owners,stop.pos(),player.getUniqueId())) {
            ArmorStand seat=at.getWorld().spawn(at.clone().add(0,.35,0),ArmorStand.class,a -> {
                Props.tag(a,venue);
                if (!vip) a.setVisibleByDefault(false);
                a.setVisible(false);
                a.setMarker(true);
                a.setGravity(false);
                a.setInvulnerable(true);
            });
            seats.put(stop.pos(),seat);
            if (!vip) player.showEntity(plugin,seat);
            if (!seat.addPassenger(player)) free(stop.pos());
            else if (!vip) player.setRotation(at.getYaw(),at.getPitch());
        }
    }

    @EventHandler
    public void buy(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu menu)) return;
        e.setCancelled(true);
        var choice=Drink.choice(e.getRawSlot());
        if (choice==null || !e.isLeftClick() || e.isShiftClick() || !(e.getWhoClicked() instanceof Player p)
                || !allowed(p) || p.getWorld()!=menu.counter.getWorld() || p.getLocation().distanceSquared(menu.counter)>25) return;
        if (!p.getInventory().addItem(choice.item()).isEmpty()) {
            p.sendActionBar(Text.mm("<red>Elibereaza un loc in inventar.</red>"));
        } else {
            p.sendActionBar(Text.mm("<gold>" + choice.name + " - din partea casei!</gold>"));
        }
    }

    @EventHandler
    public void drag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }

    private void free(Pos pos) {
        owners.remove(pos);
        ArmorStand seat=seats.remove(pos);
        if (seat!=null) seat.remove();
    }

    void close(VenuePlan plan, boolean vip) {
        for (var stop : plan.stops) free(stop.pos());
        if (!vip) return;
        for (var p : Bukkit.getOnlinePlayers())
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof Menu) p.closeInventory();
    }

    void tick(World w, boolean vip, org.bukkit.plugin.Plugin plugin) {
        for (var pos : java.util.List.copyOf(seats.keySet())) {
            var seat=seats.get(pos);
            if (!seat.isValid() || seat.isEmpty()) free(pos);
            else if (!seat.isVisibleByDefault()) Props.audience(plugin,seat,Props.playersNear(seat.getLocation(),26));
        }
        if (!vip) return;
        for (Player p : w.getPlayers()) {
            if (allowed(p)) continue;
            Location at=p.getLocation();
            for (int left : VenuePlan.DECKS) {
                if (!inside(at.getBlockX(),at.getBlockY(),at.getBlockZ(),left)) continue;
                p.sendActionBar(Text.mm("<gold>Acces cu bratara VIP. Te asteptam in arena!</gold>"));
                p.leaveVehicle();
                var entry=new Location(w,left+3.5,80,83.5,180,0);
                Walkable.near(entry,l -> l.getZ()<84).ifPresent(l -> {
                    if (p.teleport(l)) p.setFallDistance(0);
                });
            }
        }
    }
}
