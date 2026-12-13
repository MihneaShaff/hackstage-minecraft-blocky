package ro.nibiru.events.openstage;

import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import ro.nibiru.events.life.LifeService;
import ro.nibiru.events.util.Text;

/** The hotbar of a show: slot 1 the instrument, then the tools, slot 8 the poses, slot 9 the way out. */
final class ShowKit {

    static final int PLAY = 0;
    static final int POSE = 7;
    static final int LEAVE = 8;

    private static final NamespacedKey MARK = new NamespacedKey("nibiru_events", "show_kit");

    private ShowKit() {
    }

    static void give(Player player, ShowSpec spec, ShowSpec.Instrument instrument) {
        var inventory = player.getInventory();
        inventory.setItem(PLAY, item(instrument.hold(), "Canta pe bataie", "Click cand se aprinde punctul"));
        for (int i = 0; i < spec.tools().size(); i++) inventory.setItem(i + 1, item(spec.tools().get(i).icon(), spec.tools().get(i).name(), "Pe bataie face mai mult"));
        if (!spec.poses().isEmpty()) inventory.setItem(POSE, item("minecraft:armor_stand", "Miscare", "Saritura, piruleta, alunecare, plecaciune"));
        inventory.setItem(LEAVE, item("minecraft:oak_door", "Cobor de pe scena", "Doua clickuri"));
        inventory.setHeldItemSlot(PLAY);
    }

    private static ItemStack item(String spec, String name, String hint) {
        ItemStack stack = LifeService.item(spec).orElseGet(() -> new ItemStack(Material.PAPER));
        stack.editMeta(meta -> {
            meta.displayName(plain("<#ffd05a>" + name));
            meta.lore(List.of(plain("<gray>" + hint)));
            meta.addItemFlags(ItemFlag.values());
            meta.getPersistentDataContainer().set(MARK, PersistentDataType.BYTE, (byte) 1);
        });
        return stack;
    }

    private static Component plain(String text) {
        return Text.mm(text).decoration(TextDecoration.ITALIC, false);
    }

    /** Takes away kit items that survived somewhere, for example on a cursor. */
    static void sweep(Player player) {
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack != null && stack.getPersistentDataContainer().has(MARK)) inventory.setItem(i, null);
        }
    }
}
