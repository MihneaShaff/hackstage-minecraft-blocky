package ro.nibiru.shop;

import com.destroystokyo.paper.event.player.PlayerArmorChangeEvent;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.event.player.PlayerTrackEntityEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryCreativeEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import ro.nibiru.core.api.data.PlayerStore;
import ro.nibiru.shop.Shelf.Item;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Merch on players. Nothing is ever in an inventory: the clients are only told that the player wears it, so it can't be
 * dropped, copied, traded or lost, and real armour underneath keeps working. What somebody wears is in the core's player data.
 */
final class Wardrobe implements Listener {

    private static final List<EquipmentSlot> SLOTS = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS);

    private record TryOn(Item item, Instant until) {
    }

    private final JavaPlugin plugin;
    private final PlayerStore store;
    private final Supplier<Shelf> shelf;
    private final Supplier<Instant> now;
    private final Path pack;
    private final NamespacedKey tag;
    private final Map<UUID, TryOn> trying = new HashMap<>();

    Wardrobe(JavaPlugin plugin, PlayerStore store, Supplier<Shelf> shelf, Supplier<Instant> now, Path pack) {
        this.plugin = plugin;
        this.store = store;
        this.shelf = shelf;
        this.now = now;
        this.pack = pack;
        this.tag = new NamespacedKey(plugin, "merch");
    }

    /** The thing itself, for an entity or a packet. Leather in its colour while our pack doesn't have the model. */
    ItemStack stack(Item item) {
        ItemStack stack = new ItemStack(switch (item.slot()) {
            case HEAD -> Material.LEATHER_HELMET;
            case CHEST -> Material.LEATHER_CHESTPLATE;
            default -> Material.LEATHER_LEGGINGS;
        });
        stack.editMeta(LeatherArmorMeta.class, meta -> {
            meta.customName(Component.text(item.name()).decoration(TextDecoration.ITALIC, false));
            meta.setColor(item.color());
            meta.addItemFlags(ItemFlag.values());
            meta.getPersistentDataContainer().set(tag, PersistentDataType.STRING, item.id());
            NamespacedKey model = NamespacedKey.fromString(item.model());
            if (model == null) return;
            boolean shape = in(model, "items"), worn = in(model, "equipment");
            if (shape) meta.setItemModel(model);
            if (shape || worn) {
                // A worn texture if there is one; otherwise none, so that a head piece shows its own model and not leather.
                var equip = meta.getEquippable();
                equip.setSlot(item.slot());
                equip.setModel(worn ? model : null);
                meta.setEquippable(equip);
            }
        });
        return stack;
    }

    private boolean in(NamespacedKey model, String folder) {
        return Files.exists(pack.resolve("assets").resolve(model.getNamespace()).resolve(folder).resolve(model.getKey() + ".json"));
    }

    // ------------------------------------------------------------------ what a player wears

    Optional<Item> worn(UUID player, EquipmentSlot slot) {
        return Optional.ofNullable(shelf.get().items().get(store.getString(player, key(slot), "")));
    }

    boolean wears(UUID player, Item item) {
        return worn(player, item.slot()).filter(i -> i == item).isPresent();
    }

    private static String key(EquipmentSlot slot) {
        return "wear." + slot.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** True if it is on now. */
    boolean toggle(Player player, Item item) {
        boolean on = !wears(player.getUniqueId(), item);
        store.set(player.getUniqueId(), key(item.slot()), on ? item.id() : null);
        trying.remove(player.getUniqueId());
        show(player);
        return on;
    }

    void wear(Player player, Item item) {
        if (!wears(player.getUniqueId(), item)) toggle(player, item);
    }

    void tryOn(Player player, Item item, Instant until) {
        trying.put(player.getUniqueId(), new TryOn(item, until));
        show(player);
    }

    Optional<Item> trying(UUID player) {
        return Optional.ofNullable(trying.get(player)).map(TryOn::item);
    }

    long secondsLeft(UUID player) {
        TryOn t = trying.get(player);
        return t == null ? 0 : Math.max(0, (t.until.toEpochMilli() - now.get().toEpochMilli() + 999) / 1000);
    }

    void endTryOn(Player player) {
        if (trying.remove(player.getUniqueId()) != null) show(player);
    }

    /** On the body now, with what they are trying on. */
    Map<EquipmentSlot, Item> look(UUID player) {
        Map<EquipmentSlot, Item> look = new EnumMap<>(EquipmentSlot.class);
        SLOTS.forEach(s -> worn(player, s).ifPresent(i -> look.put(s, i)));
        trying(player).ifPresent(i -> look.put(i.slot(), i));
        return look;
    }

    // ------------------------------------------------------------------ telling the clients

    /** Everybody who sees the player, and the player. */
    void show(Player player) {
        player.getTrackedBy().forEach(viewer -> send(player, viewer, true));
        send(player, player, true);
    }

    /** {@code all}: also the slots without merch, back to the real armour. */
    private void send(Player wearer, Player viewer, boolean all) {
        Map<EquipmentSlot, Item> look = look(wearer.getUniqueId());
        Map<EquipmentSlot, ItemStack> items = new EnumMap<>(EquipmentSlot.class);
        for (EquipmentSlot slot : SLOTS) {
            ItemStack real = wearer.getInventory().getItem(slot);
            Item merch = look.get(slot);
            // The client decides itself if it can glide, so a player keeps seeing their own elytra.
            if (merch != null && !(viewer == wearer && real.hasData(DataComponentTypes.GLIDER))) items.put(slot, stack(merch));
            else if (all) items.put(slot, real);
        }
        if (!items.isEmpty()) viewer.sendEquipmentChange(wearer, items);
    }

    private void soon(Player player, Player viewer, long ticks) {
        if (look(player.getUniqueId()).isEmpty()) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && viewer.isOnline()) send(player, viewer, false);
        }, ticks);
    }

    /** The server corrects the player's own armour slots now and then; this puts the merch back. */
    void refreshSelf() {
        for (Player p : Bukkit.getOnlinePlayers()) if (!look(p.getUniqueId()).isEmpty()) send(p, p, false);
    }

    void joined(Player player) {
        soon(player, player, 20);
    }

    void left(Player player) {
        trying.remove(player.getUniqueId());
    }

    /** Back to the real armour for everyone, when the plugin stops. */
    void undress() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            Map<EquipmentSlot, ItemStack> real = new EnumMap<>(EquipmentSlot.class);
            look(p.getUniqueId()).keySet().forEach(s -> real.put(s, p.getInventory().getItem(s)));
            if (real.isEmpty()) continue;
            p.sendEquipmentChange(p, real);
            p.getTrackedBy().forEach(v -> v.sendEquipmentChange(p, real));
        }
        trying.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTrack(PlayerTrackEntityEvent e) {
        if (e.getEntity() instanceof Player wearer) soon(wearer, e.getPlayer(), 2);
    }

    @EventHandler
    public void onArmor(PlayerArmorChangeEvent e) {
        Player p = e.getPlayer();
        if (look(p.getUniqueId()).isEmpty()) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline()) show(p);
        }, 1);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        soon(e.getPlayer(), e.getPlayer(), 5);
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent e) {
        soon(e.getPlayer(), e.getPlayer(), 5);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (e.getPlayer() instanceof Player p) soon(p, p, 1);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClick(InventoryClickEvent e) {
        HumanEntity who = e.getWhoClicked();
        if (e.getSlotType() == org.bukkit.event.inventory.InventoryType.SlotType.ARMOR && who instanceof Player p) soon(p, p, 1);
    }

    /** The creative client sends its slots to the server, also the merch it only believes to have. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onCreative(InventoryCreativeEvent e) {
        if (!merch(e.getCursor())) return;
        e.setCancelled(true);
        if (e.getWhoClicked() instanceof Player p) soon(p, p, 2);
    }

    boolean merch(ItemStack stack) {
        return stack != null && stack.hasItemMeta() && stack.getItemMeta().getPersistentDataContainer().has(tag);
    }
}
