package ro.nibiru.events.fx;

import java.util.Collection;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * "Sprite"-uri animate: un ItemDisplay care arata o textura din resource pack (prin item model),
 * mereu cu fata la camera, care creste/urca/dispare prin interpolarea clientului.
 *
 * <p>Asa facem flacari si fum care arata mult mai bine decat particulele vanilla:
 * textura e desenata de artist, iar animatia e lina (clientul interpoleaza la 60+ FPS).
 * Entitatea e vizibila doar pentru publicul show-ului si nu se salveaza in lume.
 */
public final class Sprites {

    private Sprites() {
    }

    /**
     * @param model       item model din pack, ex. {@code nibiru:fx/flame}
     * @param startScale  marimea la aparitie (blocuri)
     * @param endScale    marimea la final
     * @param rise        cat urca pe Y pe durata vietii (blocuri)
     * @param lifeTicks   cat traieste
     */
    public static void spawn(Plugin plugin, Location at, String model, Collection<? extends Player> viewers,
                             float startScale, float endScale, float rise, int lifeTicks) {
        NamespacedKey modelKey = NamespacedKey.fromString(model);
        if (modelKey == null || at.getWorld() == null) {
            return;
        }
        ItemStack item = new ItemStack(Material.PAPER);
        item.editMeta(meta -> meta.setItemModel(modelKey));

        ItemDisplay display = at.getWorld().spawn(at, ItemDisplay.class, entity -> {
            entity.setPersistent(false);
            entity.setVisibleByDefault(false);
            entity.setItemStack(item);
            entity.setBillboard(Display.Billboard.CENTER);
            entity.setBrightness(new Display.Brightness(15, 15));
            entity.setShadowRadius(0f);
            entity.setTransformation(transform(0f, startScale));
        });
        for (Player viewer : viewers) {
            viewer.showEntity(plugin, display);
        }

        // Tick-ul urmator: pornim interpolarea spre starea finala; clientul o anima lin.
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!display.isValid()) {
                return;
            }
            display.setInterpolationDelay(0);
            display.setInterpolationDuration(lifeTicks);
            display.setTransformation(transform(rise, endScale));
        }, 1L);
        plugin.getServer().getScheduler().runTaskLater(plugin, display::remove, lifeTicks + 1L);
    }

    private static Transformation transform(float translateY, float scale) {
        return new Transformation(
                new Vector3f(0f, translateY, 0f),
                new Quaternionf(),
                new Vector3f(scale, scale, scale),
                new Quaternionf());
    }
}
