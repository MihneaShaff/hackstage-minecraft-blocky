package ro.nibiru.events.venue;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.FoodProperties;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import java.io.File;
import java.time.ZoneId;
import java.util.List;
import java.util.logging.Level;
import net.kyori.adventure.key.Key;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.grounds.Limit;
import ro.nibiru.events.util.EventClock;
import ro.nibiru.events.util.Frames;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/**
 * The live side of the Beraria overlay ({@link BerariaPlan}): the three bars take free, alcohol-free orders from
 * {@code beraria.yml}, picnic seats face their table, and the house band ({@link BandSet}) plays its looping set for the
 * players near the stage only: positional noteblock sounds, note particles over the musicians and two warm spot beams.
 * The NPCs (band, dancers, bartenders, queues, guests) are the {@code beraria-*} areas of venue-staff.yml.
 */
final class Beraria implements Listener {
    static final int DAILY = 12, COOLDOWN = 20, FIRST_BONUS = 1;
    /** Players this close to the stage anchor hear the band and see its particles. */
    static final double AUDIENCE = 48;
    static final String STAGE = "beraria_stage", BAND = "beraria-band";
    /** Spot heads on the beraria_backdrop truss, as {@code [right, up, forward]} from the stage anchor. */
    private static final double[][] SPOTS = {{-5.6, 4.3, -5.9}, {5.6, 4.3, -5.9}};
    /** The musicians' venue-staff.yml offsets, used until the band area is loaded. */
    static final java.util.Map<String, double[]> MUSICIANS = java.util.Map.of(
            "solista", new double[]{0, 1, -3}, "chitara", new double[]{-3.1, 1, -4}, "toba", new double[]{3, 1, -5.8});

    private final NibiruEventsPlugin plugin;
    private final NamespacedKey key;
    private List<BarDrink> menu = List.of();
    private Limit limits;
    private World world;
    private boolean open;
    private long lastStep = Long.MIN_VALUE, lastLoop = Long.MIN_VALUE;

    private static final class Menu implements InventoryHolder {
        final String bar;
        final Location counter;
        final List<BarDrink> drinks;
        final Inventory inventory;

        Menu(String bar, String title, Location counter, List<BarDrink> drinks, Beraria owner) {
            this.bar = bar;
            this.counter = counter;
            this.drinks = drinks;
            inventory = Bukkit.createInventory(this, 9, Text.mm("<gold>" + title + "</gold> <gray>- fara alcool</gray>"));
            for (int i = 0; i < drinks.size(); i++) inventory.setItem(BarDrink.slot(i, drinks.size()), owner.item(drinks.get(i)));
        }

        BarDrink at(int slot) {
            for (int i = 0; i < drinks.size(); i++) if (BarDrink.slot(i, drinks.size()) == slot) return drinks.get(i);
            return null;
        }

        @Override public Inventory getInventory() { return inventory; }
    }

    Beraria(NibiruEventsPlugin plugin) {
        this.plugin = plugin;
        key = new NamespacedKey(plugin, "beraria_drink");
    }

    void open(World world) {
        this.world = world;
        try {
            File file = new File(plugin.getDataFolder(), "beraria.yml");
            if (!file.exists()) plugin.saveResource("beraria.yml", false);
            var config = YamlConfiguration.loadConfiguration(file);
            menu = BarDrink.menu(config.getStringList("menu"));
            limits = new Limit(new File(plugin.getDataFolder(), "data/beraria/limits.yml"),
                    ZoneId.of(plugin.getConfig().getString("timezone", "Europe/Bucharest")));
        } catch (Exception ex) {
            menu = List.of();
            plugin.getLogger().log(Level.WARNING, "beraria.yml: barurile raman inchise", ex);
        }
        open = true;
    }

    void close() {
        open = false;
        for (Player p : Bukkit.getOnlinePlayers())
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof Menu) p.closeInventory();
    }

    static String barAt(int x) {
        return BerariaPlan.BARS.stream().min(java.util.Comparator.comparingInt(b -> Math.abs(b.x() - x)))
                .map(BerariaPlan.Bar::id).orElseThrow();
    }

    /** A seated player faces away from the stair's back: facing=north sits looking south (yaw 0). */
    static float seatYaw(String stairs) {
        if (stairs == null) return 0;
        if (stairs.contains("facing=south")) return 180;
        if (stairs.contains("facing=east")) return 90;
        if (stairs.contains("facing=west")) return -90;
        return 0;
    }

    /** Bars open their menu (handled: true). Seats only get their facing; {@link Vip} seats the player. */
    boolean click(Player player, VenuePlan.Stop stop, Location at, VenuePlan plan) {
        if (!stop.bar()) {
            at.setYaw(seatYaw(plan.blocks.get(stop.pos())));
            return false;
        }
        if (!open || player.isInsideVehicle()) return true;
        String bar = barAt(stop.pos().x());
        var drinks = BarDrink.of(menu, bar);
        if (drinks.isEmpty()) {
            player.sendActionBar(Text.mm("<red>Barul e inchis momentan.</red>"));
            return true;
        }
        String title = BerariaPlan.BARS.stream().filter(b -> b.id().equals(bar)).findFirst().orElseThrow().title();
        player.openInventory(new Menu(bar, title, at, drinks, this).inventory);
        return true;
    }

    ItemStack item(BarDrink drink) {
        var stack = new ItemStack(Material.BREAD);
        stack.setData(DataComponentTypes.FOOD, FoodProperties.food().nutrition(2).saturation(1).canAlwaysEat(true).build());
        Consumable.Builder sip = Consumable.consumable().consumeSeconds(1.6f).animation(ItemUseAnimation.DRINK);
        try {
            sip.sound(Key.key("minecraft:entity.generic.drink"));
        } catch (LinkageError e) {
            // Paper 26.4 changed Consumable.Builder#sound; the drink animation still plays with the default sound.
        }
        stack.setData(DataComponentTypes.CONSUMABLE, sip.build());
        stack.editMeta(meta -> {
            meta.itemName(Text.mm("<gold>" + drink.name()));
            meta.setItemModel(new NamespacedKey("nibiru", "drink/" + drink.id()));
            meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, drink.id());
            meta.lore(List.of(Text.mm("<gray>Beraria - " + drink.price() + " lei - gratuit"),
                    Text.mm("<green>Fara alcool")));
        });
        return stack;
    }

    @EventHandler
    public void drag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }

    @EventHandler
    public void order(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu menu)) return;
        e.setCancelled(true);
        BarDrink drink = menu.at(e.getRawSlot());
        if (drink == null || !e.isLeftClick() || e.isShiftClick() || !(e.getWhoClicked() instanceof Player p)) return;
        Bukkit.getScheduler().runTask(plugin, () -> serve(p, menu, drink));
    }

    private void serve(Player p, Menu menu, BarDrink drink) {
        p.closeInventory();
        if (!open || limits == null || p.getWorld() != menu.counter.getWorld()
                || p.getLocation().distanceSquared(menu.counter) > 36) return;
        var now = EventClock.now();
        if (!limits.available("drink", p.getUniqueId(), now, DAILY, COOLDOWN)) {
            p.sendMessage(Text.prefixed("O bautura la " + COOLDOWN + "s - maximum " + DAILY + " pe zi."));
            return;
        }
        if (!p.getInventory().addItem(item(drink)).isEmpty()) {
            p.sendMessage(Text.prefixed("<red>Fa loc in inventar."));
            return;
        }
        mark(p, "drink");
        p.playSound(p.getLocation(), "minecraft:block.bubble_column.upwards_inside", .6f, 1.4f);
        p.playSound(p.getLocation(), "minecraft:entity.villager.yes", .8f, 1.2f);
        p.sendMessage(Text.prefixed("<yellow>" + drink.bartenderLine() + "\n<gray>Bon - " + drink.caption() + " - platit 0 lei"));
        // The first drink at each bar, once a day: a small bonus.
        String first = "first-" + menu.bar;
        if (limits.available(first, p.getUniqueId(), now, 1, 0)
                && plugin.points().award(p, FIRST_BONUS, "beraria:" + menu.bar, "Beraria") > 0) mark(p, first);
    }

    private void mark(Player p, String activity) {
        try {
            limits.mark(activity, p.getUniqueId(), EventClock.now());
        } catch (java.io.IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "Saving beraria limits", ex);
        }
    }

    // ------------------------------------------------------------------ the band

    /** The beraria_stage anchor, or the band area's {@code at} fallback when the server's zones.yml predates it. */
    private Location stage() {
        return plugin.zones().anchor(STAGE).filter(a -> a.getWorld() == world)
                .or(() -> plugin.life().get(BAND).flatMap(area -> plugin.life().center(area)))
                .filter(a -> a.getWorld() == world).orElse(null);
    }

    /** Where a musician's head is: its venue-staff.yml offset from the stage anchor (the band area's centre). */
    private Location musician(Location stage, String voice) {
        String id = switch (voice) { case "voce" -> "solista"; case "chitara" -> "chitara"; default -> "toba"; };
        double[] offset = plugin.life().get(BAND).map(area -> area.npcs().get(id)).map(npc -> npc.offset())
                .orElse(MUSICIANS.get(id));
        return Frames.offset(stage, offset).add(0, 2.35, 0);
    }

    void tick() {
        if (!open || world == null) return;
        long now = EventClock.now().toEpochMilli(), step = BandSet.step(now);
        if (step == lastStep) return;
        // Late steps are skipped, never played in a burst (lag, a paused server).
        boolean late = lastStep != Long.MIN_VALUE && step - lastStep > 2;
        lastStep = step;
        Location stage = stage();
        if (stage == null || !Props.loaded(stage)) return;
        List<Player> audience = Props.playersNear(stage, AUDIENCE).stream()
                .filter(p -> p.getGameMode() != GameMode.SPECTATOR).toList();
        long loop = BandSet.loop(step);
        if (loop != lastLoop) {
            lastLoop = loop;
            // The band's scene (lines, applause) starts with each song; a late first tick waits for the next song.
            if (Math.floorMod(step, BandSet.LOOP_STEPS) < BandSet.BAR) plugin.life().restartScene(BAND);
        }
        if (audience.isEmpty() || late) return;
        for (var note : BandSet.at(step)) {
            Location head = musician(stage, note.voice());
            for (Player p : audience) p.playSound(head, note.sound(), SoundCategory.RECORDS, note.volume(), note.pitch());
            if (note.volume() >= .9f) {
                for (Player p : audience) p.spawnParticle(Particle.NOTE, head.clone().add(0, .25, 0), 0, note.key() / 24.0, 0, 0, 1);
            }
        }
        if (Math.floorMod(step, 2) == 0 && BandSet.playing(step)) spots(stage, audience, BandSet.chorus(step));
    }

    /** Two warm beams from the backdrop spots to the singer: a few dust motes each beat. */
    private void spots(Location stage, List<Player> audience, boolean chorus) {
        Location target = musician(stage, "voce").add(0, -1.2, 0);
        var dust = new Particle.DustOptions(chorus ? Color.fromRGB(0xffc46b) : Color.fromRGB(0xffdca0), chorus ? 1.3f : 1f);
        for (double[] s : SPOTS) {
            Vector from = Frames.offset(stage, s).toVector(), beam = target.toVector().subtract(from);
            for (int i = 1; i <= 7; i++) {
                Location at = from.clone().add(beam.clone().multiply(i / 8.0)).toLocation(world);
                for (Player p : audience) p.spawnParticle(Particle.DUST, at, 1, .08 * i / 4, .08 * i / 4, .08 * i / 4, 0, dust);
            }
        }
    }
}
