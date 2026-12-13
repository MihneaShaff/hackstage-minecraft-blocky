package ro.nibiru.circus;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** A free portion from the cart: the corn pops, the player munches. Nothing lands in the inventory. */
final class Popcorn {

    private static final double WAIT = 45;
    private static final List<String> LINES = List.of("Poftim! Sarea e din mare, pe bune.", "Portie mare. Cea mica e in concediu.",
            "Nu-l arunca in foca, se supara ca nu i-ai dat mai devreme.", "Cald, crocant si fara calorii. Glumesc.");

    private final Stage stage;
    private final Cast cast;
    private final Purse purse;
    private final Location cart;
    private final Map<UUID, Double> next = new HashMap<>();

    Popcorn(Stage stage, Cast cast, Purse purse, Location cart) {
        this.stage = stage;
        this.cast = cast;
        this.purse = purse;
        this.cart = cart;
    }

    void serve(Player p) {
        double now = stage.now();
        next.values().removeIf(t -> t <= now);
        if (next.containsKey(p.getUniqueId())) {
            Text.bar(p, "<gold>Mai ai popcorn in gura. Revino imediat!</gold>");
            return;
        }
        next.put(p.getUniqueId(), now + WAIT);
        cast.say("popcorn", LINES.get(ThreadLocalRandom.current().nextInt(LINES.size())));
        Location pot = cart.clone().add(0, 2, 0);
        ItemStack corn = ItemStack.of(Material.POPPED_CHORUS_FRUIT), puff = ItemStack.of(Material.WHITE_WOOL);
        stage.sound(pot, 16, "entity.chicken.egg", .8f, 1.6f);
        stage.particle(pot, Particle.ITEM, 25, .3, .12, puff);
        // The box flies from the cart to the player, then four bites.
        ItemDisplay box = stage.spawn(pot, ItemDisplay.class, d -> {
            d.setItemStack(corn);
            d.setTeleportDuration(8);
            var t = d.getTransformation();
            t.getScale().set(.5f);
            d.setTransformation(t);
        });
        stage.later(3, () -> {
            if (p.isOnline() && p.getWorld() == stage.world) box.teleport(p.getEyeLocation().add(p.getLocation().getDirection().multiply(.7)).subtract(0, .35, 0));
        });
        stage.later(14, () -> stage.remove(box));
        for (int i = 0; i < 4; i++) {
            stage.later(14 + i * 6, () -> {
                if (!p.isOnline()) return;
                stage.sound(p.getLocation(), 12, "entity.generic.eat", .7f, 1.2f);
                stage.particle(p.getEyeLocation().add(p.getLocation().getDirection().multiply(.5)).subtract(0, .25, 0), Particle.ITEM, 6, .1, .05, puff);
            });
        }
        stage.later(40, () -> {
            if (!p.isOnline()) return;
            p.setFoodLevel(Math.min(20, p.getFoodLevel() + 4));
            Text.bar(p, "<#ffd166>Crant! Popcorn cu gust de spectacol.</#ffd166>");
            purse.pay(p, "popcorn", 1, 1, "Popcorn la circ");
        });
    }
}
