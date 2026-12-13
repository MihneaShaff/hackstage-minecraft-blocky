package ro.nibiru.events.grounds;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.FoodProperties;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import net.kyori.adventure.key.Key;
import java.io.File;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.fixture.model.FixtureModels;
import ro.nibiru.events.life.NpcSkins;
import ro.nibiru.events.util.EventClock;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/**
 * Food Corner overlay: eight stalls with menu boards and a vendor. Click the counter or the vendor, click the item:
 * nothing is paid, the player gets an edible item with its own model. Non-alcoholic only. See docs/FOOD-COURT.md.
 */
public final class FoodCourt extends Venue {
    static final int DAILY = 12, COOLDOWN = 30, TASTE_BONUS = 2;
    private final Map<UUID, Order> orders = new HashMap<>();
    private final NamespacedKey key;
    private List<MenuItem> menu;
    private ConfigurationSection crowd;

    private record Order(Inventory inventory, MenuItem item, Location counter, UUID target) {}

    public FoodCourt(NibiruEventsPlugin plugin, FixtureModels models, ZoneId zone) {
        super(plugin, models, zone, "food");
        key = new NamespacedKey(plugin, "snack");
    }

    @Override void layout() throws Exception {
        var config = new YamlConfiguration();
        config.load(new File(plugin.getDataFolder(), "food.yml"));
        menu = config.getStringList("menu").stream().map(MenuItem::parse).toList();
        if (menu.size() != 8 || menu.stream().map(MenuItem::id).distinct().count() != 8)
            throw new IllegalArgumentException("Expected eight unique counters");
        config = new YamlConfiguration();
        config.load(new File(plugin.getDataFolder(), "life.yml"));
        crowd = config.getConfigurationSection("food-row");
        origin = anchor("food_row");
        for (int i=0; i<menu.size(); i++) {
            for (int x=-2; x<=2; x++) for (int z=-1; z<=2; z++)
                block(origin, i*5+x,-1,z, z<0 ? "smooth_quartz" : "cherry_planks");
            block(origin,i*5,-1,-2,"ochre_froglight");
            keepClear(origin, i*5-2, i*5+2, -2, 2, 5);
            if (i%2==0) keepClear(origin, i*5, i*5+5, -7, -5, 4);
            keepClear(origin, i*5-2, i*5+2, -5, -3, 2);
        }
    }

    private final Map<String,List<Entity>> stations = new HashMap<>();
    private final Map<UUID,String> targets = new HashMap<>();
    private boolean rowOpen;

    @Override void presence() {
        if (!active) return;
        boolean present = Props.loaded(origin) && Props.anyPlayerNear(origin,56);
        if (!present) {
            if (rowOpen) stop();
            return;
        }
        if (!rowOpen) spawn();
        for (int i=0; i<menu.size(); i++) {
            var item=menu.get(i);
            Location at=origin.clone().add(i*5,0,0);
            at.setYaw(180);
            boolean near = Props.loaded(at) && Props.anyPlayerNear(at,56);
            if (near) models.nearby(item.id(),"food_"+item.id(),at);
            else models.remove(item.id());
            market("row-"+i,item.id(),at,near);
            if (i%2==0) {
                var table=at.clone().add(2.5,0,-6);
                if (Props.loaded(table) && Props.anyPlayerNear(table,56)) models.nearby("table"+i,"food_garden",table);
                else models.remove("table"+i);
            }
        }
    }

    @Override void spawn() {
        rowOpen=true;
        if (crowd!=null) plugin.life().venue("food-row",crowd);
    }

    public boolean readyForMarket(org.bukkit.World site) {
        return site==world && error.isEmpty() && menu!=null;
    }

    public void market(String key,String id,Location at,boolean near) {
        var group=stations.get(key);
        if (!near || !readyForMarket(at.getWorld())) {
            removeStation(key);
            return;
        }
        if (group==null || group.stream().anyMatch(e -> !e.isValid())) {
            removeStation(key);
            var item=menu.stream().filter(m -> m.id().equals(id)).findFirst().orElseThrow();
            group=new java.util.ArrayList<>();
            stations.put(key,group);
            group.add(world.spawn(local(at,0,.35,1.08),TextDisplay.class,d -> {
                d.setVisibleByDefault(false);
                d.text(Text.mm("<gold>"+item.caption()+"\n<white>Click pe bucatar • gratuit"));
                d.setBillboard(Display.Billboard.VERTICAL);
                d.setBrightness(new Display.Brightness(15,15));
                var tr=d.getTransformation();
                tr.getScale().set(.76f);
                d.setTransformation(tr);
            }));
            // The cook behind the counter takes the order: no invisible click boxes over the counter (docs/ZONE-LIFE.md).
            group.add(world.spawn(local(at,0,0,-.26),Mannequin.class,m -> {
                m.setVisibleByDefault(false);
                NpcSkins.apply(m,"chef_1",false,plugin.getLogger());
                m.customName(Text.mm("<gold>Bucatarul</gold>"));
                m.setCustomNameVisible(true);
                m.setInvulnerable(true);
                m.setSilent(true);
                m.setCollidable(false);
                m.setDescription(null);
                m.getEquipment().setItemInMainHand(snack(item));
            }));
            for (Entity e:group) {
                Props.tag(e,"food");
                if (!(e instanceof TextDisplay)) targets.put(e.getUniqueId(),id);
            }
        }
        for (Entity e:group) if (e instanceof Mannequin cook) face(cook);
        for (Player p:world.getPlayers()) {
            boolean show=p.getLocation().distanceSquared(at)<=56*56;
            for (Entity e:group) {
                if (show && !p.canSee(e)) p.showEntity(plugin,e);
                if (!show && p.canSee(e)) p.hideEntity(plugin,e);
            }
        }
    }

    static Location local(Location at,double right,double up,double forward) {
        double angle=Math.toRadians(at.getYaw()), s=Math.sin(angle), c=Math.cos(angle);
        return at.clone().add(-c*right-s*forward,up,-s*right+c*forward);
    }

    /** The cook looks at the nearest guest at the counter, else straight ahead. */
    private static void face(Mannequin cook) {
        var eye=cook.getEyeLocation();
        cook.getWorld().getNearbyPlayers(eye,5).stream().filter(p -> p.getGameMode()!=org.bukkit.GameMode.SPECTATOR)
                .min(java.util.Comparator.comparingDouble(p -> p.getLocation().distanceSquared(eye))).ifPresent(p -> {
                    var turned=ro.nibiru.events.util.Frames.lookingAt(eye,p.getEyeLocation());
                    cook.setRotation(turned.getYaw(),Math.clamp(turned.getPitch(),-30f,30f));
                });
    }

    private void removeStation(String key) {
        var group=stations.remove(key);
        if (group==null) return;
        for (Entity e:group) {
            targets.remove(e.getUniqueId());
            e.remove();
        }
        for (var entry:Map.copyOf(orders).entrySet()) {
            if (targets.containsKey(entry.getValue().target())) continue;
            Player p=Bukkit.getPlayer(entry.getKey());
            if (p!=null) p.closeInventory();
            orders.remove(entry.getKey());
        }
    }

    public void closeMarket() {
        for (String id:List.copyOf(stations.keySet())) if (!id.startsWith("row-")) removeStation(id);
    }
    private ItemStack snack(MenuItem item) {
        var stack = new ItemStack(Material.BREAD);
        stack.setData(DataComponentTypes.FOOD, FoodProperties.food().nutrition(4).saturation(2).canAlwaysEat(true).build());
        if (item.drink()) {
            Consumable.Builder drink = Consumable.consumable().consumeSeconds(1.6f).animation(ItemUseAnimation.DRINK);
            try {
                drink.sound(Key.key("minecraft:entity.generic.drink"));
            } catch (LinkageError e) {
                // Paper 26.4 changed Consumable.Builder#sound; the drink animation still plays with the default sound.
            }
            stack.setData(DataComponentTypes.CONSUMABLE, drink.build());
        }
        stack.editMeta(meta -> {
            meta.itemName(Text.mm("<gold>" + item.name()));
            meta.setItemModel(new NamespacedKey("nibiru","food/"+item.id()));
            meta.getPersistentDataContainer().set(key,PersistentDataType.STRING,item.id());
            meta.lore(List.of(Text.mm("<gray>Food Corner • " + item.price() + " lei • gratuit")));
        });
        return stack;
    }

    @EventHandler(ignoreCancelled = true)
    public void counter(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        var id = targets.get(e.getRightClicked().getUniqueId());
        if (id == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (e.getRightClicked() instanceof Mannequin cook) cook.swingMainHand();
        MenuItem item = menu.stream().filter(m -> m.id().equals(id)).findFirst().orElseThrow();
        Inventory inv = Bukkit.createInventory(null,9,Text.mm("<dark_purple>Food Corner • " + item.caption()));
        inv.setItem(4,snack(item));
        if (p.openInventory(inv) != null)
            orders.put(p.getUniqueId(), new Order(inv,item,e.getRightClicked().getLocation(),e.getRightClicked().getUniqueId()));
    }

    @EventHandler public void drag(InventoryDragEvent e) {
        var order = orders.get(e.getWhoClicked().getUniqueId());
        if (order != null && order.inventory.equals(e.getView().getTopInventory())) e.setCancelled(true);
    }

    @EventHandler public void close(InventoryCloseEvent e) {
        var order = orders.get(e.getPlayer().getUniqueId());
        if (order != null && order.inventory.equals(e.getInventory())) orders.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler public void buy(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        var order = orders.get(p.getUniqueId());
        if (order == null || !order.inventory.equals(e.getView().getTopInventory())) return;
        e.setCancelled(true);
        if (e.getRawSlot()!=4 || !e.isLeftClick() || !order.inventory.contains(Material.BREAD)) return;
        order.inventory.clear();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (orders.get(p.getUniqueId()) != order) return;
            p.closeInventory();
            if (!targets.containsKey(order.target()) || p.getWorld()!=world || p.getLocation().distanceSquared(order.counter)>36) return;
            if (!limits.available("food",p.getUniqueId(),EventClock.now(),DAILY,COOLDOWN)) {
                p.sendMessage(Text.prefixed("O portie la " + COOLDOWN + "s • maximum " + DAILY + " pe zi."));
                return;
            }
            if (!p.getInventory().addItem(snack(order.item)).isEmpty()) {
                p.sendMessage(Text.prefixed("<red>Fa loc in inventar."));
                return;
            }
            mark(p,"food");
            p.playSound(p.getLocation(),"minecraft:entity.villager.yes",1,1.2f);
            p.sendMessage(Text.prefixed("<yellow>" + order.item.vendorLine()
                    + "\n<gray>Bon • " + order.item.caption() + " • platit 0 lei"));
            // First taste of each stall, once a day: a small bonus.
            String taste = "taste-" + order.item.id();
            if (limits.available(taste,p.getUniqueId(),EventClock.now(),1,0)
                    && plugin.points().award(p, TASTE_BONUS, "food:" + order.item.id(), "Food Corner") > 0)
                mark(p, taste);
        });
    }

    @EventHandler(ignoreCancelled = true)
    public void consume(PlayerItemConsumeEvent e) {
        if ("coffee".equals(e.getItem().getPersistentDataContainer().get(key,PersistentDataType.STRING)))
            e.getPlayer().addPotionEffect(new PotionEffect(PotionEffectType.SPEED,20*15,0));
    }

    @Override void stop() {
        rowOpen=false;
        plugin.life().closeVenue("food");
        models.closeAll();
        for (String id:List.copyOf(stations.keySet())) if (id.startsWith("row-")) removeStation(id);
    }
}
