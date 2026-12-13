package ro.nibiru.skate;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import ro.nibiru.core.api.data.PlayerStore;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** What can be bought, what each player owns and wears, and the board item they hold while in the park. */
final class Gear {

    enum Item {
        ORBIT("skate_board", "Orbita", "Placa de imprumut. E a ta cat stai in skatepark, fara puncte."),
        TIDE("skate_board_tide", "Mareea", "Albastru de vara, cu un val pe burta placii."),
        BOLT("skate_board_bolt", "Fulger", "Galbena si grabita. Nu merge mai repede, dar asa pare."),
        KISS("skate_board_kiss", "Inimioara", "Pentru cei care iubesc si juliturile."),
        CHECK("skate_board_check", "Sah", "Alb si negru. Merge cu orice tricou."),
        BLOOM("skate_board_bloom", "Floare", "Portocalie, cu o floare mov."),
        VIPER("skate_board_viper", "Vipera", "Verde otrava. Musca doar pe langa balustrade."),
        NOVA("skate_board_nova", "Nova", "Cea mai rara placa din statiune."),
        HELMET("skate_helmet", "Casca", "Te ridici mai repede dupa o cazatura."),
        PADS("skate_pads", "Genunchiere", "Rezisti la aterizari mai dure.");

        final String art, label, text;

        Item(String art, String label, String text) {
            this.art = art;
            this.label = label;
            this.text = text;
        }

        String key() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        boolean board() {
            return this != HELMET && this != PADS;
        }
    }

    private final PlayerStore store;
    private final NamespacedKey tag;

    Gear(Plugin plugin, PlayerStore store) {
        this.store = store;
        tag = new NamespacedKey(plugin, "board");
    }

    boolean owns(UUID p, Item item) {
        return item == Item.ORBIT || store.getStringList(p, "owned").contains(item.key());
    }

    void add(UUID p, Item item) {
        List<String> all = new ArrayList<>(store.getStringList(p, "owned"));
        if (!all.contains(item.key())) all.add(item.key());
        store.set(p, "owned", all);
    }

    Item board(UUID p) {
        String key = store.getString(p, "deck", "orbit");
        for (Item i : Item.values()) if (i.board() && i.key().equals(key) && owns(p, i)) return i;
        return Item.ORBIT;
    }

    boolean wears(UUID p, Item item) {
        return item.board() ? board(p) == item : owns(p, item) && store.getBoolean(p, "wear." + item.key(), false);
    }

    /** Takes a board, or puts helmet and pads on or off. */
    void equip(UUID p, Item item, boolean on) {
        if (item.board()) store.set(p, "deck", item.key());
        else store.set(p, "wear." + item.key(), on);
    }

    // ------------------------------------------------------------------ the item in the hand

    boolean isBoard(ItemStack stack) {
        return stack != null && stack.hasItemMeta() && stack.getItemMeta().getPersistentDataContainer().has(tag);
    }

    /** Puts the player's current board into the hotbar (or swaps the one there). False if there is no free place. */
    boolean give(Player p) {
        ItemStack item = new ItemStack(Material.PAPER);
        Item board = board(p.getUniqueId());
        item.editMeta(m -> {
            m.itemName(Texts.mm("<#43e0ff>Skateboard " + board.label));
            m.lore(List.of(Texts.mm("<!i><gray>Click dreapta: urci pe placa"), Texts.mm("<!i><gray>SHIFT: cobori")));
            m.setItemModel(new NamespacedKey("nibiru", "skate/" + board.art));
            m.setMaxStackSize(1);
            m.getPersistentDataContainer().set(tag, PersistentDataType.BYTE, (byte) 1);
        });
        var inv = p.getInventory();
        int free = -1;
        for (int i = 35; i >= 0; i--) {
            if (isBoard(inv.getItem(i))) {
                inv.setItem(i, item);
                return true;
            }
        }
        for (int i = 0; i < 9 && free < 0; i++) if (inv.getItem(i) == null || inv.getItem(i).isEmpty()) free = i;
        if (free < 0) return false;
        inv.setItem(free, item);
        return true;
    }

    /**
     * While riding, the board is under the feet. Its place in the hotbar gets an item that is invisible in the hand (pack
     * model {@code nibiru:skate/push}): with it, a right click into the air reaches the server, so any click can push.
     * It counts as a board for {@link #isBoard}, so it can't be dropped or kept, and {@link #give} swaps it back.
     */
    void ride(Player p) {
        ItemStack item = new ItemStack(Material.PAPER);
        item.editMeta(m -> {
            m.itemName(Texts.mm("<#f5b014>Click stanga sau dreapta: impingi"));
            m.setItemModel(new NamespacedKey("nibiru", "skate/push"));
            m.setMaxStackSize(1);
            m.getPersistentDataContainer().set(tag, PersistentDataType.BYTE, (byte) 2);
        });
        var inv = p.getInventory();
        int slot = -1;
        for (int i = 0; i < 9 && slot < 0; i++) if (isBoard(inv.getItem(i))) slot = i;
        for (int i = 0; i < 9 && slot < 0; i++) if (inv.getItem(i) == null || inv.getItem(i).isEmpty()) slot = i;
        take(p);
        if (slot < 0) return;
        inv.setItem(slot, item);
        inv.setHeldItemSlot(slot);
    }

    void take(Player p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getSize(); i++) if (isBoard(inv.getItem(i))) inv.setItem(i, null);
        if (isBoard(p.getItemOnCursor())) p.setItemOnCursor(null);
    }
}
