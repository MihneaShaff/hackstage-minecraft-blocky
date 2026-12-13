package ro.nibiru.events.openstage;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Keeps a player's things while they hold the stage kit. They are on disk before the kit is in the hotbar, and the file goes
 * only after the player is saved with their own things, so no crash in between costs anybody an item.
 */
final class Wardrobe {

    private final File folder;
    private final Logger logger;

    Wardrobe(File folder, Logger logger) {
        this.folder = folder;
        this.logger = logger;
    }

    private File file(Player player) {
        return new File(folder, player.getUniqueId() + ".bin");
    }

    /** Empties the player's inventory into the wardrobe. False, and nothing changed, if it could not be written. */
    boolean store(Player player) {
        if (file(player).exists()) return false;
        try {
            Files.createDirectories(folder.toPath());
            Files.write(file(player).toPath(), ItemStack.serializeItemsAsBytes(player.getInventory().getContents()));
        } catch (IOException | RuntimeException e) {
            logger.log(Level.WARNING, "Nu am putut pune deoparte lucrurile lui " + player.getName(), e);
            return false;
        }
        player.closeInventory();
        player.setItemOnCursor(null);
        player.getInventory().clear();
        return true;
    }

    /** Gives everything back, also after a crash. False if the wardrobe holds nothing of theirs. */
    boolean restore(Player player) {
        File file = file(player);
        if (!file.exists()) return false;
        try {
            ItemStack[] items = ItemStack.deserializeItemsFromBytes(Files.readAllBytes(file.toPath()));
            for (int i = 0; i < items.length; i++) if (items[i] != null && items[i].isEmpty()) items[i] = null;
            player.getInventory().setContents(items);
            player.saveData();
            Files.delete(file.toPath());
        } catch (IOException | RuntimeException e) {
            logger.log(Level.SEVERE, "Lucrurile lui " + player.getName() + " au ramas in " + file, e);
        }
        return true;
    }
}
