package ro.nibiru.events.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.api.fixture.Fixture;
import ro.nibiru.events.api.fixture.FixtureAction;
import ro.nibiru.events.api.fixture.FixtureType;
import ro.nibiru.events.fixture.SimpleFixtureService;
import ro.nibiru.events.util.Text;
import ro.nibiru.events.stage.AccessZones;

final class FxCommands implements Listener {
    private final NibiruEventsPlugin plugin;
    private final SimpleFixtureService rig;
    private final String permission;

    FxCommands(NibiruEventsPlugin plugin, String permission) {
        this.plugin = plugin;
        this.rig = plugin.fixtures();
        this.permission = permission;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    void attach(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(Commands.literal("console").requires(s -> AccessZones.operator(s.getSender())).executes(ctx -> {
            if (!(ctx.getSource().getExecutor() instanceof Player p)) {
                ctx.getSource().getSender().sendMessage(Text.mm("<red>Open the console in game.</red>"));
                return 0;
            }
            p.openInventory(new Desk().getInventory());
            return 1;
        }));
        root.then(Commands.literal("preset").requires(s -> s.getSender().hasPermission(permission))
                .then(Commands.argument("name", StringArgumentType.word()).suggests((ctx, builder) -> {
                    rig.presets().names().stream().filter(n -> n.startsWith(builder.getRemaining())).forEach(builder::suggest);
                    return builder.buildFuture();
                }).executes(ctx -> {
                    String name = StringArgumentType.getString(ctx, "name");
                    var source = ctx.getSource();
                    if (!rig.presets().names().contains(name)) {
                        source.getSender().sendMessage(Text.mm("<red>Unknown preset.</red>"));
                        return 0;
                    }
                    var viewers = source.getExecutor() instanceof Player p ? p.getWorld().getPlayers() : Bukkit.getOnlinePlayers();
                    rig.presets().play(rig, name, viewers, 0, 0, 0);
                    source.getSender().sendMessage(Text.mm("<green>Preset " + name + "</green>"));
                    return 1;
                })));
    }

    private record Button(Material icon, String name, Consumer<Player> action) {}

    private final class Desk implements InventoryHolder {
        private final Inventory inventory = Bukkit.createInventory(this, 54, Text.mm("<dark_purple><bold>NEBUNIRU</bold> / Live FX"));
        private final Map<Integer, Button> slots = new HashMap<>();

        Desk() { home(0); }
        @Override public Inventory getInventory() { return inventory; }

        void home(int page) {
            var buttons = new ArrayList<Button>();
            for (String name : rig.presets().names()) {
                buttons.add(new Button(Material.NETHER_STAR, "Preset / " + name, p -> {
                    if (rig.presets().names().contains(name))
                        rig.presets().play(rig, name, p.getWorld().getPlayers(), 0, 0, 0);
                }));
            }
            for (FixtureType type : FixtureType.values()) {
                String action = switch (type) {
                    case CO2 -> "blast";
                    case LASER -> "fan";
                    case LIGHT -> "sweep";
                    case FIREWORK -> "launch";
                    case WATER -> "arc";
                    case SMOKE -> "haze";
                    default -> "fire";
                };
                if (rig.groups().contains(type.id())) buttons.add(trigger(type.id(), action, type));
            }
            for (String group : rig.groups()) {
                buttons.add(new Button(Material.CHEST, "Group / " + group, p -> group(group, 0)));
            }
            render(buttons, page, this::home);
        }

        void group(String group, int page) {
            var buttons = new ArrayList<Button>();
            rig.resolve(group).stream().map(Fixture::type).distinct().forEach(type -> {
                var actions = new java.util.TreeSet<>(rig.actions(type));
                actions.add("off");
                for (String action : actions) buttons.add(trigger(group, action, type));
            });
            render(buttons, page, i -> group(group, i));
        }

        Button trigger(String group, String action, FixtureType type) {
            Material icon = switch (type) {
                case FLAME -> Material.BLAZE_POWDER;
                case CO2 -> Material.SNOWBALL;
                case CONFETTI -> Material.PINK_DYE;
                case STREAMER -> Material.MAGENTA_BANNER;
                case LIGHT -> Material.SEA_LANTERN;
                case LASER -> Material.BEACON;
                case SMOKE -> Material.GRAY_DYE;
                case WATER -> Material.WATER_BUCKET;
                case SPARKULAR -> Material.GLOWSTONE_DUST;
                case FIREWORK -> Material.FIREWORK_ROCKET;
            };
            return new Button(icon, group + " / " + type.id() + " / " + action, p -> {
                var ids = rig.resolve(group).stream().filter(f -> f.type() == type).map(Fixture::id).toList();
                rig.trigger(ids, "all", new FixtureAction(action, Map.of(), p.getWorld().getPlayers(), 0, 0));
            });
        }

        void render(List<Button> buttons, int page, java.util.function.IntConsumer navigate) {
            slots.clear();
            inventory.clear();
            int start = page * 45;
            for (int i = start; i < Math.min(start + 45, buttons.size()); i++) put(i - start, buttons.get(i));
            if (page > 0) put(45, new Button(Material.ARROW, "Previous", p -> navigate.accept(page - 1)));
            if (buttons.size() > start + 45) put(53, new Button(Material.ARROW, "Next", p -> navigate.accept(page + 1)));
            put(47, new Button(Material.COMPASS, "All controls", p -> home(0)));
            put(49, new Button(Material.REDSTONE_BLOCK, "BLACKOUT", p -> rig.blackout()));
        }

        void put(int slot, Button button) {
            slots.put(slot, button);
            var stack = new ItemStack(button.icon());
            var color = slot == 49 ? NamedTextColor.RED : NamedTextColor.AQUA;
            stack.editMeta(meta -> meta.displayName(Component.text(button.name(), color).decoration(TextDecoration.ITALIC, false)));
            inventory.setItem(slot, stack);
        }
    }

    @EventHandler
    public void click(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Desk desk)) return;
        event.setCancelled(true);
        var button = desk.slots.get(event.getRawSlot());
        if (button == null || !(event.getWhoClicked() instanceof Player p) || !AccessZones.operator(p)) return;
        if (!event.isLeftClick() || event.isShiftClick()) return;
        button.action().accept(p);
        p.sendActionBar(Component.text(button.name(), NamedTextColor.LIGHT_PURPLE));
    }

    @EventHandler
    public void drag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Desk) event.setCancelled(true);
    }

    @EventHandler
    public void disable(org.bukkit.event.server.PluginDisableEvent event) {
        if (event.getPlugin() == plugin) {
            for (var player : Bukkit.getOnlinePlayers())
                if (player.getOpenInventory().getTopInventory().getHolder() instanceof Desk) player.closeInventory();
        }
    }
}
