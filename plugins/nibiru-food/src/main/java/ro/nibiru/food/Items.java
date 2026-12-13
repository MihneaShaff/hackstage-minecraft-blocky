package ro.nibiru.food;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.FoodProperties;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/** The things a player holds: dishes that really can be eaten, and the table locator. */
final class Items {

    private final NamespacedKey dish, locator;

    Items(Plugin plugin) {
        dish = new NamespacedKey(plugin, "dish");
        locator = new NamespacedKey(plugin, "locator");
    }

    static ItemStack sprite(String id) {
        var stack = new ItemStack(Material.PAPER);
        stack.editMeta(meta -> meta.setItemModel(new NamespacedKey("nibiru", "food10/" + id)));
        return stack;
    }

    ItemStack dish(Order.Line line, Menu.Restaurant at) {
        Menu.Dish d = line.dish();
        var stack = new ItemStack(d.drink() ? Material.HONEY_BOTTLE : Material.COOKED_BEEF);
        stack.unsetData(DataComponentTypes.USE_REMAINDER);
        stack.setData(DataComponentTypes.MAX_STACK_SIZE, 1);
        stack.setData(DataComponentTypes.FOOD, FoodProperties.food().nutrition(d.drink() ? 3 : 8)
                .saturation(d.drink() ? 2 : 10).canAlwaysEat(true).build());
        var use = Consumable.consumable().consumeSeconds(1.6f)
                .animation(d.drink() ? ItemUseAnimation.DRINK : ItemUseAnimation.EAT).hasConsumeParticles(!d.drink());
        if (d.drink()) try {
            use.sound(org.bukkit.Sound.ENTITY_GENERIC_DRINK);
        } catch (LinkageError e) {
            // Other Paper builds have another signature: the default sound is fine.
        }
        stack.setData(DataComponentTypes.CONSUMABLE, use.build());
        stack.editMeta(meta -> {
            meta.itemName(Look.mm(Look.fill("<{c}>{d}", "c", at.color(), "d", d.name())));
            meta.setItemModel(new NamespacedKey("nibiru", "food10/" + d.id()));
            var lore = new ArrayList<Component>();
            lore.add(Look.item(Look.fill("<gray>{t}", "t", d.text())));
            if (!line.extras().isEmpty()) lore.add(Look.item(Look.fill("<dark_gray>+ {e}", "e",
                    String.join(", ", line.extras().stream().map(Menu.Extra::name).toList()))));
            lore.add(Look.item(Look.fill("<{c}>{r}", "c", at.color(), "r", at.name())));
            meta.lore(lore);
            meta.getPersistentDataContainer().set(dish, PersistentDataType.STRING, at.id() + "/" + d.id() + "/"
                    + String.join(",", line.extras().stream().map(Menu.Extra::id).toList()));
        });
        return stack;
    }

    /** Restaurant, dish and extras of one of our dishes, or null. */
    String[] dish(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        String raw = stack.getPersistentDataContainer().get(dish, PersistentDataType.STRING);
        return raw == null ? null : raw.split("/", 3);
    }

    ItemStack locator(Order order) {
        var stack = sprite("locator");
        stack.setData(DataComponentTypes.MAX_STACK_SIZE, 1);
        stack.editMeta(meta -> {
            meta.itemName(Look.mm(Look.fill("<#25d6c8>Locator <white><b>{n}", "n", order.number)));
            meta.lore(List.of(Look.item(Look.fill("<gray>Pune-l pe o masa de la <{c}>{r}", "c", order.at.color(), "r", order.at.name()))));
            meta.getPersistentDataContainer().set(locator, PersistentDataType.STRING, tag(order));
        });
        return stack;
    }

    private static String tag(Order order) {
        return order.at.id() + "/" + order.number + "/" + order.placedAt;
    }

    boolean isLocator(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getPersistentDataContainer().has(locator);
    }

    boolean holds(Player p, Order order) {
        for (ItemStack stack : p.getInventory().getContents())
            if (isLocator(stack) && tag(order).equals(stack.getPersistentDataContainer().get(locator, PersistentDataType.STRING)))
                return true;
        return isLocator(p.getItemOnCursor());
    }

    /** Takes every locator away from the player, whatever order it was for. */
    void takeLocators(Player p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getSize(); i++) if (isLocator(inv.getItem(i))) inv.setItem(i, null);
        if (isLocator(p.getItemOnCursor())) p.setItemOnCursor(null);
    }

    /** Into the hand if there is any way, otherwise anywhere; false when the inventory is full. */
    static boolean hand(Player p, ItemStack stack) {
        var inv = p.getInventory();
        if (inv.getItemInMainHand().isEmpty()) {
            inv.setItemInMainHand(stack);
            return true;
        }
        for (int i = 0; i < 9; i++) {
            var there = inv.getItem(i);
            if (there == null || there.isEmpty()) {
                inv.setItem(i, stack);
                inv.setHeldItemSlot(i);
                return true;
            }
        }
        return inv.addItem(stack).isEmpty();
    }
}
