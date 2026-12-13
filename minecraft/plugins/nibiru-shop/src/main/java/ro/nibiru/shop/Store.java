package ro.nibiru.shop;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import net.kyori.adventure.key.Key;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.profile.PlayerTextures;
import ro.nibiru.shop.Shelf.Item;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;

/**
 * The shop in the world: furniture models, staff, mannequins and everything you can click, placed by layouts/shop.json.
 * It exists only while players are near. Nothing is saved with the world.
 */
final class Store implements Listener {

    record Spot(double x, double y, double z, float yaw) {
        Location in(World world) {
            return new Location(world, x, y, z, yaw, 0);
        }

        /** {@code d} blocks ahead of somebody who stands here. */
        Spot ahead(double d) {
            double r = Math.toRadians(yaw);
            return new Spot(x - Math.sin(r) * d, y, z + Math.cos(r) * d, yaw);
        }

        double distance(Spot o) {
            return Math.sqrt((x - o.x) * (x - o.x) + (y - o.y) * (y - o.y) + (z - o.z) * (z - o.z));
        }
    }

    private record Prop(String id, Spot at) {
    }

    /** {@code says} may contain &lt;drop&gt;. */
    record Npc(String name, String skin, boolean slim, String says) {
    }

    record Layout(List<Prop> models, Map<String, Spot> points, double[] inside) {
        static Layout read(String json) {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            List<Prop> models = new ArrayList<>();
            for (JsonElement e : root.getAsJsonArray("models")) {
                JsonObject m = e.getAsJsonObject();
                JsonArray at = m.getAsJsonArray("at");
                models.add(new Prop(m.get("id").getAsString(), new Spot(at.get(0).getAsDouble(), at.get(1).getAsDouble(), at.get(2).getAsDouble(), m.get("yaw").getAsFloat())));
            }
            Map<String, Spot> points = new TreeMap<>();
            root.getAsJsonObject("points").asMap().forEach((id, e) -> {
                JsonArray at = e.getAsJsonArray();
                points.put(id, new Spot(at.get(0).getAsDouble(), at.get(1).getAsDouble(), at.get(2).getAsDouble(), at.get(3).getAsFloat()));
            });
            for (String needed : List.of("shop.door", "shop.reception", "shop.rewards", "shop.wheel")) {
                if (!points.containsKey(needed)) throw new IllegalArgumentException("layout: no point " + needed);
            }
            JsonArray box = root.getAsJsonObject("boxes").getAsJsonArray("shop.inside");
            double[] inside = new double[6];
            for (int i = 0; i < 6; i++) inside[i] = box.get(i).getAsDouble();
            return new Layout(models, points, inside);
        }

        Spot point(String id) {
            return points.get(id);
        }

        /** shop.rack.1, shop.rack.2 ... as 1, 2 ... */
        Map<Integer, Spot> numbered(String prefix) {
            Map<Integer, Spot> all = new TreeMap<>();
            points.forEach((id, at) -> {
                if (id.startsWith(prefix) && id.substring(prefix.length()).matches("\\d{1,3}")) all.put(Integer.parseInt(id.substring(prefix.length())), at);
            });
            return all;
        }

        boolean inside(Location l) {
            return l.getX() >= inside[0] && l.getX() <= inside[3] + 1 && l.getY() >= inside[1] - 1 && l.getY() <= inside[4] + 1 && l.getZ() >= inside[2] && l.getZ() <= inside[5] + 1;
        }
    }

    private static final double FURNITURE_SIGHT = 56;

    private final JavaPlugin plugin;
    private final Layout layout;
    private final World world;
    private final Shelf shelf;
    private final Wardrobe wardrobe;
    private final DoubleSupplier wheelAngle;
    private final double near;
    private final Map<String, Npc> people;
    private final boolean betterModel;

    private final List<Entity> entities = new ArrayList<>();
    private final Map<UUID, Consumer<Player>> clicks = new HashMap<>();
    private final Map<String, Mannequin> staff = new LinkedHashMap<>();
    private final Map<Prop, Object> models = new LinkedHashMap<>();     // Models, kept as Object so it loads without BetterModel
    private final List<ArmorStand> window = new ArrayList<>();
    private final Map<UUID, Long> lastClick = new HashMap<>();
    private LocalDate dressedFor;
    private boolean open;

    /** Called for a click on a rack (collection id), the counter, the wheel or its NPC, a fitting room, a mannequin. */
    interface Clicked {
        void rack(Player player, String collection);

        void reception(Player player);

        void rewards(Player player);

        void mirror(Player player, int number);

        void staff(Player player, String npc);
    }

    private final Clicked clicked;

    Store(JavaPlugin plugin, Layout layout, World world, Shelf shelf, Wardrobe wardrobe, ConfigurationSection yaml, DoubleSupplier wheelAngle, Clicked clicked) {
        this.plugin = plugin;
        this.layout = layout;
        this.world = world;
        this.shelf = shelf;
        this.wardrobe = wardrobe;
        this.wheelAngle = wheelAngle;
        this.clicked = clicked;
        this.near = yaml.getDouble("view-distance");
        this.betterModel = Bukkit.getPluginManager().isPluginEnabled("BetterModel");
        people = new LinkedHashMap<>();
        ConfigurationSection npcs = yaml.getConfigurationSection("npcs");
        npcs.getKeys(false).stream().filter(k -> !k.equals("staff")).forEach(k -> people.put("shop." + k, npc(npcs.getConfigurationSection(k))));
        ConfigurationSection crew = npcs.getConfigurationSection("staff");
        if (crew != null) crew.getKeys(false).forEach(k -> people.put("shop.staff." + k, npc(crew.getConfigurationSection(k))));
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    private static Npc npc(ConfigurationSection c) {
        return new Npc(c.getString("name", ""), c.getString("skin", "staff_1"), c.getBoolean("slim"), c.getString("says", ""));
    }

    Layout layout() {
        return layout;
    }

    World world() {
        return world;
    }

    Npc npc(String point) {
        return people.get(point);
    }

    Location at(String point) {
        return layout.point(point).in(world);
    }

    // ------------------------------------------------------------------ twice a second

    void pulse(LocalDate today) {
        List<Player> around = world.getPlayers().stream().filter(p -> distance(p) < near + (open ? 16 : 0)).toList();
        if (around.isEmpty() == open) {
            if (open) close();
            else open();
        }
        if (!open) return;
        if (!today.equals(dressedFor)) dress(today);
        if (betterModel) for (Prop prop : layout.models()) furniture(prop, around);
        staff.forEach((id, npc) -> {
            Location at = npc.getLocation();
            around.stream().filter(p -> p.getLocation().distanceSquared(at) < 49).min(Comparator.comparingDouble(p -> p.getLocation().distanceSquared(at)))
                    .ifPresentOrElse(p -> npc.lookAt(p.getEyeLocation(), io.papermc.paper.entity.LookAnchor.EYES), () -> npc.setRotation(layout.point(id).yaw(), 0));
        });
    }

    /** From the outside of the building. */
    private double distance(Player p) {
        Location l = p.getLocation();
        double[] b = layout.inside();
        double dx = Math.max(0, Math.max(b[0] - l.getX(), l.getX() - b[3])), dz = Math.max(0, Math.max(b[2] - l.getZ(), l.getZ() - b[5]));
        return Math.hypot(dx, dz);
    }

    private void furniture(Prop prop, List<Player> around) {
        Models model = (Models) models.get(prop);
        if (model == null || model.gone()) {
            try {
                model = Models.create(prop.id(), prop.at().in(world));
            } catch (RuntimeException | LinkageError e) {
                plugin.getLogger().warning("Model " + prop.id() + ": " + e);
                return;
            }
            if (model == null) return;
            if (prop.id().equals("shop_wheel") && !model.turn("disc", "turn", wheelAngle)) plugin.getLogger().warning("shop_wheel needs the bone 'disc' and the animation 'turn'");
            models.put(prop, model);
        }
        Location at = prop.at().in(world);
        for (Player p : world.getPlayers()) model.show(p, around.contains(p) && p.getLocation().distanceSquared(at) < FURNITURE_SIGHT * FURNITURE_SIGHT);
    }

    // ------------------------------------------------------------------ building it up

    private void open() {
        open = true;
        people.forEach((point, npc) -> {
            Spot at = layout.point(point);
            if (at == null) return;
            Mannequin m = spawn(at, Mannequin.class, e -> {
                skin(e, npc);
                e.setInvulnerable(true);
                e.setImmovable(true);
                e.setGravity(false);
                e.setSilent(true);
                e.setCollidable(false);
                e.setDescription(null);
            });
            staff.put(point, m);
            clicks.put(m.getUniqueId(), p -> {
                m.swingMainHand();
                switch (point) {
                    case "shop.reception" -> clicked.reception(p);
                    case "shop.rewards" -> clicked.rewards(p);
                    default -> clicked.staff(p, point);
                }
            });
            label(at, 2.25, point.equals("shop.rewards") ? "<gradient:#f5b014:#ff5fb0><b>IRL REWARDS</b></gradient>\n<white>Vorbeste cu mine ca sa invarti roata" : "<white>" + npc.name());
        });
        layout.numbered("shop.rack.").forEach((n, stand) -> {
            Prop prop = layout.models().stream().filter(m -> m.id().startsWith("shop_rack")).min(Comparator.comparingDouble(m -> m.at().distance(stand.ahead(2)))).orElse(null);
            List<String> ids = List.copyOf(shelf.collections().keySet());
            String collection = prop == null ? null : shelf.racks().get(prop.id());
            String sells = collection != null ? collection : ids.get(n % ids.size());
            Spot at = prop != null && prop.at().distance(stand) < 4 ? prop.at() : stand.ahead(2);
            button(at, 2.4f, 2.6f, p -> clicked.rack(p, sells));
            label(at, 3, "<#ffd05a><b>" + shelf.collections().get(sells).name().toUpperCase(java.util.Locale.ROOT));
        });
        // The wheel itself takes no clicks: its host, the NPC shop.rewards, starts every spin.
        Spot desk = layout.point("shop.reception").ahead(1.5);
        button(desk, 1.6f, 1.4f, clicked::reception);
        layout.numbered("shop.mirror.").forEach((n, at) -> button(at.ahead(1.6), 1.2f, 2.2f, p -> clicked.mirror(p, n)));
        layout.numbered("shop.mannequin.").forEach((n, at) -> {
            boolean modelled = betterModel && layout.models().stream().anyMatch(m -> m.id().startsWith("shop_mannequin"));
            window.add(spawn(at, ArmorStand.class, a -> {
                a.setInvisible(modelled);
                a.setBasePlate(false);
                a.setArms(!modelled);
                a.setGravity(false);
                a.setInvulnerable(true);
                a.setDisabledSlots(EquipmentSlot.values());
            }));
            button(at, 1f, 2f, p -> clicked.rack(p, Shelf.DROP));
        });
        dressedFor = null;
    }

    /** The drop of the day in every second window, the rest of the collection between. */
    private void dress(LocalDate today) {
        dressedFor = today;
        List<Item> others = shelf.items().values().stream().filter(i -> !i.limited()).toList();
        for (int i = 0; i < window.size(); i++) {
            var equipment = window.get(i).getEquipment();
            for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS)) equipment.setItem(slot, null);
            List<Item> outfit = new ArrayList<>();
            if (i % 2 == 0) outfit.add(shelf.drop(today));
            int first = (int) Math.floorMod(today.toEpochDay() + i * 5L, (long) others.size());
            for (int k = 0; k < others.size(); k++) {
                Item next = others.get((first + k) % others.size());
                if (outfit.stream().noneMatch(o -> o.slot() == next.slot())) outfit.add(next);
            }
            outfit.forEach(o -> equipment.setItem(o.slot(), wardrobe.stack(o)));
        }
    }

    /** The wheel's host turns to it and calls the spin, for everybody near. */
    void host(String player) {
        Mannequin host = staff.get("shop.rewards");
        if (host == null) return;
        host.swingMainHand();
        Location wheel = layout.point("shop.wheel").in(world).add(0, 2.9, 0);
        host.lookAt(wheel, io.papermc.paper.entity.LookAnchor.EYES);
        Npc npc = people.get("shop.rewards");
        for (Player p : world.getPlayers()) {
            if (p.getLocation().distanceSquared(wheel) > 28 * 28) continue;
            p.sendMessage(Say.parse("<#ff7ac0><b>" + Say.safe(npc == null ? "IRL Rewards" : npc.name()) + "</b></#ff7ac0> <dark_gray>»</dark_gray> <white>Roata e a lui <#ffd05a>"
                    + Say.safe(player) + "</#ffd05a>. Toata lumea cu ochii pe ea!"));
        }
    }

    void skin(Mannequin m, Npc npc) {
        Key texture = Key.key("nibiru", "entity/npc/" + npc.skin());
        m.setProfile(ResolvableProfile.resolvableProfile().uuid(UUID.nameUUIDFromBytes(texture.asString().getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                .skinPatch(patch -> patch.body(texture).model(npc.slim() ? PlayerTextures.SkinModel.SLIM : PlayerTextures.SkinModel.CLASSIC)).build());
    }

    private void button(Spot at, float width, float height, Consumer<Player> click) {
        Interaction i = spawn(at, Interaction.class, e -> {
            e.setInteractionWidth(width);
            e.setInteractionHeight(height);
            e.setResponsive(true);
        });
        clicks.put(i.getUniqueId(), click);
    }

    private void label(Spot at, double up, String text) {
        spawn(new Spot(at.x(), at.y() + up, at.z(), 0), TextDisplay.class, d -> {
            d.text(Say.parse(text));
            d.setBillboard(Display.Billboard.VERTICAL);
            d.setShadowed(true);
            d.setDefaultBackground(false);
            d.setBackgroundColor(org.bukkit.Color.fromARGB(0));
            d.setViewRange(0.25f);
        });
    }

    private <T extends Entity> T spawn(Spot at, Class<T> type, Consumer<T> setup) {
        T entity = world.spawn(at.in(world), type, e -> {
            e.setPersistent(false);
            setup.accept(e);
        });
        entities.add(entity);
        return entity;
    }

    // ------------------------------------------------------------------ clicks

    @EventHandler(ignoreCancelled = true)
    public void onUse(PlayerInteractEntityEvent e) {
        if (click(e.getPlayer(), e.getRightClicked())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onUseAt(PlayerInteractAtEntityEvent e) {
        if (clicks.containsKey(e.getRightClicked().getUniqueId())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onHit(PrePlayerAttackEntityEvent e) {
        if (click(e.getPlayer(), e.getAttacked())) e.setCancelled(true);
    }

    private boolean click(Player player, Entity entity) {
        Consumer<Player> does = clicks.get(entity.getUniqueId());
        if (does == null) return false;
        long time = System.currentTimeMillis();
        Long last = lastClick.put(player.getUniqueId(), time);
        if (last == null || time - last > 250) does.accept(player);     // both hands and both events arrive for one press
        return true;
    }

    // ------------------------------------------------------------------ end

    private void close() {
        open = false;
        entities.forEach(Entity::remove);
        entities.clear();
        clicks.clear();
        staff.clear();
        window.clear();
        models.values().forEach(m -> ((Models) m).close());
        models.clear();
        lastClick.clear();
    }

    void shutdown() {
        org.bukkit.event.HandlerList.unregisterAll(this);
        close();
    }

    String describe() {
        return (open ? "open" : "nobody near") + ", " + models.size() + "/" + layout.models().size() + " models, " + staff.size() + " staff";
    }
}
