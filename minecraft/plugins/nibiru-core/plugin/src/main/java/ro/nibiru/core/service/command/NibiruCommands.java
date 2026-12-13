package ro.nibiru.core.service.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.BlockPositionResolver;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import io.papermc.paper.math.BlockPosition;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import ro.nibiru.core.NibiruCore;
import ro.nibiru.core.api.Ids;
import ro.nibiru.core.api.brand.Brand;
import ro.nibiru.core.api.command.CommandService;
import ro.nibiru.core.api.module.ModuleInfo;
import ro.nibiru.core.api.pack.PackContribution;
import ro.nibiru.core.api.pack.ResourcePackService;
import ro.nibiru.core.service.pack.ResourcePackManager;
import ro.nibiru.core.api.zone.Cuboid;
import ro.nibiru.core.api.zone.Zone;
import ro.nibiru.core.command.NibiruCommand;
import ro.nibiru.core.service.CoreApi;

import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.logging.Level;

import static ro.nibiru.core.NibiruCore.esc;
import static ro.nibiru.core.NibiruCore.msg;
import static ro.nibiru.core.NibiruCore.raw;

/**
 * The Brigadier {@code /nebuniru} tree: legacy core subcommands (info, reload, anchor, gen), the service admin
 * subcommands (modules, zone, brand, pack) and every module subcommand. Rebuilt each time Paper reloads commands.
 */
public final class NibiruCommands implements CommandService {

    private static final Set<String> RESERVED = Set.of("info", "help", "reload", "anchor", "gen", "recolor", "modules", "module",
            "zone", "zones", "brand", "brands", "pack", "point", "points", "wp", "path");
    private static final String ADMIN = "nibiru.admin";

    private record ModuleCommand(String moduleId, LiteralArgumentBuilder<CommandSourceStack> node) {
    }

    private final NibiruCore plugin;
    private final CoreApi api;
    private final NibiruCommand legacy;
    private final Map<String, ModuleCommand> moduleCommands = new LinkedHashMap<>();
    private volatile boolean built;

    public NibiruCommands(NibiruCore plugin, CoreApi api) {
        this.plugin = plugin;
        this.api = api;
        this.legacy = new NibiruCommand(plugin);
    }

    // --- CommandService ---

    @Override
    public synchronized void register(String moduleId, LiteralArgumentBuilder<CommandSourceStack> subcommand) {
        Ids.require(moduleId, "module");
        String name = subcommand.getLiteral();
        Ids.require(name, "subcommand");
        if (RESERVED.contains(name)) throw new IllegalArgumentException("/nebuniru " + name + " is a core subcommand");
        ModuleCommand existing = moduleCommands.get(name);
        if (existing != null && !existing.moduleId().equals(moduleId)) {
            throw new IllegalArgumentException("/nebuniru " + name + " is already registered by module " + existing.moduleId());
        }
        moduleCommands.put(name, new ModuleCommand(moduleId, subcommand));
        if (built) {
            plugin.getLogger().info("/nebuniru " + name + " registered after start-up: available after /minecraft:reload or a restart");
        }
    }

    @Override
    public synchronized boolean unregister(String literal) {
        return moduleCommands.remove(literal) != null;
    }

    @Override
    public synchronized void unregisterAll(String moduleId) {
        moduleCommands.values().removeIf(c -> c.moduleId().equals(moduleId));
    }

    @Override
    public synchronized Set<String> registered() {
        return Set.copyOf(moduleCommands.keySet());
    }

    @Override
    public Set<String> reserved() {
        return RESERVED;
    }

    // --- tree ---

    /** Builds the whole {@code /nebuniru} node. Called from the COMMANDS lifecycle event. */
    public synchronized LiteralCommandNode<CommandSourceStack> build() {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("nebuniru")
                .executes(ctx -> legacy(ctx, "info"))
                .then(Commands.literal("info").executes(ctx -> legacy(ctx, "info")))
                .then(Commands.literal("help").executes(ctx -> legacy(ctx, "info")))
                .then(Commands.literal("reload").requires(admin()).executes(ctx -> legacy(ctx, "reload")))
                .then(Commands.literal("anchor").requires(admin()).executes(ctx -> legacy(ctx, "anchor")))
                .then(gen())
                .then(recolor())
                .then(modules())
                .then(zone())
                .then(brand())
                .then(pack())
                .then(new PathCommand(plugin, api.paths()).tree());
        for (ModuleCommand c : moduleCommands.values()) {
            try {
                root.then(c.node());
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.SEVERE, "Could not add /nebuniru " + c.node().getLiteral() + " of module " + c.moduleId(), e);
            }
        }
        built = true;
        return root.build();
    }

    private static java.util.function.Predicate<CommandSourceStack> admin() {
        return src -> src.getSender().hasPermission(ADMIN);
    }

    private int legacy(CommandContext<CommandSourceStack> ctx, String... args) {
        legacy.onCommand(ctx.getSource().getSender(), null, "nibiru", args);
        return Command.SINGLE_SUCCESS;
    }

    private LiteralArgumentBuilder<CommandSourceStack> recolor() {
        var node = Commands.literal("recolor").requires(admin())
                .executes(ctx -> plugin.resortEdits().run(ctx.getSource().getSender(), "recolor", "preview"));
        for (String action : List.of("preview", "paste", "restore"))
            node.then(Commands.literal(action).executes(ctx ->
                    plugin.resortEdits().run(ctx.getSource().getSender(), "recolor", action)));
        return node;
    }

    // /nebuniru gen [args...] -> the existing generator command, unchanged
    private LiteralArgumentBuilder<CommandSourceStack> gen() {
        return Commands.literal("gen").requires(admin())
                .executes(ctx -> legacy(ctx, "gen"))
                .then(Commands.argument("args", StringArgumentType.greedyString())
                        .suggests((ctx, b) -> {
                            String rem = b.getRemaining().toLowerCase(Locale.ROOT);
                            int sp = rem.lastIndexOf(' ');
                            String[] typed = rem.split(" ", -1);
                            List<String> options;
                            if (typed.length == 1) options = legacy.genNames();
                            else if (typed.length == 2 && typed[0].equals("coast")) options = List.of("preview", "paste", "restore");
                            else if (typed.length == 2) options = typed[0].equals("site") ? List.of("scan", "paste", "props") : List.of("paste");
                            else options = List.of();
                            SuggestionsBuilder sub = b.createOffset(b.getStart() + sp + 1);
                            String last = typed[typed.length - 1];
                            options.stream().filter(o -> o.startsWith(last)).forEach(sub::suggest);
                            return sub.buildFuture();
                        })
                        .executes(ctx -> {
                            String[] rest = StringArgumentType.getString(ctx, "args").trim().split("\\s+");
                            String[] args = new String[rest.length + 1];
                            args[0] = "gen";
                            System.arraycopy(rest, 0, args, 1, rest.length);
                            return legacy(ctx, args);
                        }));
    }

    // /nebuniru modules [reload <id>]
    private LiteralArgumentBuilder<CommandSourceStack> modules() {
        return Commands.literal("modules")
                .executes(ctx -> {
                    CommandSender s = ctx.getSource().getSender();
                    List<ModuleInfo> list = api.modules().list();
                    if (list.isEmpty()) {
                        s.sendMessage(msg("<gray>No modules registered."));
                        return 1;
                    }
                    s.sendMessage(msg("<gray>Modules (" + list.size() + "):"));
                    for (ModuleInfo m : list) {
                        String colour = switch (m.state()) {
                            case ENABLED -> "green";
                            case FAILED -> "red";
                            case DISABLED -> "gray";
                        };
                        s.sendMessage(raw(" <light_purple>" + m.id() + "</light_purple> <" + colour + ">" + m.state().name().toLowerCase()
                                + "</" + colour + "> <dark_gray>" + esc(m.plugin()) + (m.error() == null ? "" : " · " + esc(m.error())) + "</dark_gray>"));
                    }
                    return 1;
                })
                .then(Commands.literal("reload").requires(admin())
                        .then(Commands.argument("id", StringArgumentType.word()).suggests(ids(() -> api.modules().list().stream().map(ModuleInfo::id).toList()))
                                .executes(ctx -> {
                                    String id = StringArgumentType.getString(ctx, "id");
                                    Optional<ModuleInfo> info = api.modules().reload(id);
                                    ctx.getSource().getSender().sendMessage(info.isEmpty() ? msg("<red>No module " + esc(id))
                                            : msg("<gray>Module <light_purple>" + id + "</light_purple>: " + info.get().state().name().toLowerCase()));
                                    return 1;
                                })));
    }

    // /nebuniru zone ...
    private LiteralArgumentBuilder<CommandSourceStack> zone() {
        SuggestionProvider<CommandSourceStack> zoneIds = ids(() -> api.zones().list().stream().map(Zone::id).toList());
        return Commands.literal("zone")
                .executes(ctx -> zoneList(ctx.getSource().getSender()))
                .then(Commands.literal("list").executes(ctx -> zoneList(ctx.getSource().getSender())))
                .then(Commands.literal("here").executes(ctx -> {
                    CommandSender s = ctx.getSource().getSender();
                    List<Zone> at = api.zones().zonesAt(ctx.getSource().getLocation());
                    s.sendMessage(at.isEmpty() ? msg("<gray>No zone here.")
                            : msg("<gray>Here: <light_purple>" + String.join("</light_purple>, <light_purple>", at.stream().map(Zone::id).toList()) + "</light_purple>"));
                    return 1;
                }))
                .then(Commands.literal("info").then(Commands.argument("id", StringArgumentType.word()).suggests(zoneIds)
                        .executes(ctx -> withZone(ctx, z -> {
                            CommandSender s = ctx.getSource().getSender();
                            Cuboid b = z.box();
                            s.sendMessage(msg("<light_purple>" + z.id() + "</light_purple> <white>" + esc(z.name())));
                            s.sendMessage(raw(" <gray>" + z.world() + " " + b.minX() + " " + b.minY() + " " + b.minZ() + " → "
                                    + b.maxX() + " " + b.maxY() + " " + b.maxZ() + " <dark_gray>(" + b.volume() + " blocks)"));
                            s.sendMessage(raw(" <gray>tags: <white>" + (z.tags().isEmpty() ? "-" : String.join(", ", z.tags()))
                                    + "</white> brand: <white>" + (z.brand() == null ? "-" : z.brand()) + "</white> priority: <white>" + z.priority()
                                    + "</white> players: <white>" + api.zones().playersIn(z.id()).size()));
                        }))))
                .then(Commands.literal("who").then(Commands.argument("id", StringArgumentType.word()).suggests(zoneIds)
                        .executes(ctx -> withZone(ctx, z -> {
                            Collection<Player> in = api.zones().playersIn(z.id());
                            ctx.getSource().getSender().sendMessage(msg("<gray>" + in.size() + " in <light_purple>" + z.id() + "</light_purple>: <white>"
                                    + String.join(", ", in.stream().map(Player::getName).toList())));
                        }))))
                .then(Commands.literal("define").requires(admin())
                        .then(Commands.argument("id", StringArgumentType.word()).suggests(zoneIds)
                                .executes(this::zoneDefineFromSelection)
                                .then(Commands.argument("from", ArgumentTypes.blockPosition())
                                        .then(Commands.argument("to", ArgumentTypes.blockPosition())
                                                .executes(this::zoneDefineFromCoords)))))
                .then(Commands.literal("name").requires(admin()).then(Commands.argument("id", StringArgumentType.word()).suggests(zoneIds)
                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                .executes(ctx -> editZone(ctx, z -> z.withName(StringArgumentType.getString(ctx, "name")))))))
                .then(Commands.literal("tag").requires(admin()).then(Commands.argument("id", StringArgumentType.word()).suggests(zoneIds)
                        .then(Commands.argument("tag", StringArgumentType.word())
                                .executes(ctx -> editZone(ctx, z -> {
                                    String tag = StringArgumentType.getString(ctx, "tag").toLowerCase(Locale.ROOT);
                                    Set<String> tags = new HashSet<>(z.tags());
                                    if (!tags.remove(tag)) tags.add(tag);
                                    return z.withTags(tags);
                                })))))
                .then(Commands.literal("brand").requires(admin()).then(Commands.argument("id", StringArgumentType.word()).suggests(zoneIds)
                        .then(Commands.argument("brand", StringArgumentType.word())
                                .suggests(ids(() -> concat(api.brands().list().stream().map(Brand::id).toList(), "none")))
                                .executes(ctx -> editZone(ctx, z -> {
                                    String brand = StringArgumentType.getString(ctx, "brand").toLowerCase(Locale.ROOT);
                                    if (brand.equals("none")) return z.withBrand(null);
                                    if (api.brands().get(brand).isEmpty()) throw new IllegalArgumentException("No brand " + brand + " (/nebuniru brand set)");
                                    return z.withBrand(brand);
                                })))))
                .then(Commands.literal("priority").requires(admin()).then(Commands.argument("id", StringArgumentType.word()).suggests(zoneIds)
                        .then(Commands.argument("priority", IntegerArgumentType.integer(-1000, 1000))
                                .executes(ctx -> editZone(ctx, z -> z.withPriority(IntegerArgumentType.getInteger(ctx, "priority")))))))
                .then(Commands.literal("delete").requires(admin()).then(Commands.argument("id", StringArgumentType.word()).suggests(zoneIds)
                        .executes(ctx -> {
                            String id = StringArgumentType.getString(ctx, "id");
                            ctx.getSource().getSender().sendMessage(api.zones().delete(id)
                                    ? msg("<gray>Deleted zone <light_purple>" + id + "</light_purple>.")
                                    : msg("<red>No zone " + esc(id)));
                            return 1;
                        })));
    }

    private int zoneList(CommandSender s) {
        List<Zone> zones = api.zones().list();
        if (zones.isEmpty()) {
            s.sendMessage(msg("<gray>No zones yet. <white>/nebuniru zone define <id></white> (WorldEdit selection) or with two corners."));
            return 1;
        }
        s.sendMessage(msg("<gray>Zones (" + zones.size() + "):"));
        for (Zone z : zones) {
            s.sendMessage(raw("<click:run_command:/nebuniru zone info " + z.id() + "><hover:show_text:'Details'> <light_purple>" + z.id()
                    + "</light_purple> <white>" + esc(z.name()) + "</white> <dark_gray>" + api.zones().playersIn(z.id()).size() + " online"
                    + (z.tags().isEmpty() ? "" : " · " + String.join(",", z.tags())) + "</dark_gray></hover></click>"));
        }
        return 1;
    }

    private interface ZoneAction {
        void accept(Zone z);
    }

    private int withZone(CommandContext<CommandSourceStack> ctx, ZoneAction action) {
        String id = StringArgumentType.getString(ctx, "id");
        Optional<Zone> zone = api.zones().get(id);
        if (zone.isEmpty()) ctx.getSource().getSender().sendMessage(msg("<red>No zone " + esc(id)));
        else action.accept(zone.get());
        return 1;
    }

    private interface ZoneEdit {
        Zone apply(Zone z);
    }

    private int editZone(CommandContext<CommandSourceStack> ctx, ZoneEdit edit) {
        String id = StringArgumentType.getString(ctx, "id");
        CommandSender s = ctx.getSource().getSender();
        Optional<Zone> zone = api.zones().get(id);
        if (zone.isEmpty()) {
            s.sendMessage(msg("<red>No zone " + esc(id)));
            return 1;
        }
        try {
            Zone saved = api.zones().save(edit.apply(zone.get()));
            s.sendMessage(msg("<green>Zone <light_purple>" + saved.id() + "</light_purple> saved."));
        } catch (IllegalArgumentException e) {
            s.sendMessage(msg("<red>" + esc(e.getMessage())));
        }
        return 1;
    }

    private int zoneDefineFromCoords(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        BlockPosition a = ctx.getArgument("from", BlockPositionResolver.class).resolve(ctx.getSource());
        BlockPosition b = ctx.getArgument("to", BlockPositionResolver.class).resolve(ctx.getSource());
        World world = ctx.getSource().getLocation().getWorld();
        if (world == null) world = Bukkit.getWorld(plugin.getConfig().getString("build-world", "world"));
        return defineZone(ctx, world == null ? "world" : world.getName(),
                Cuboid.of(a.blockX(), a.blockY(), a.blockZ(), b.blockX(), b.blockY(), b.blockZ()));
    }

    private int zoneDefineFromSelection(CommandContext<CommandSourceStack> ctx) {
        CommandSender s = ctx.getSource().getSender();
        if (!(s instanceof Player player)) {
            s.sendMessage(msg("<red>From the console give two corners: /nebuniru zone define <id> <x y z> <x y z>"));
            return 1;
        }
        var pm = plugin.getServer().getPluginManager();
        if (!pm.isPluginEnabled("WorldEdit") && !pm.isPluginEnabled("FastAsyncWorldEdit")) {
            s.sendMessage(msg("<red>No WorldEdit: give two corners, /nebuniru zone define <id> <x y z> <x y z>"));
            return 1;
        }
        Optional<WorldEditSelection.Box> sel = WorldEditSelection.of(player);
        if (sel.isEmpty()) {
            s.sendMessage(msg("<red>Make a WorldEdit selection first (//wand, //pos1, //pos2)."));
            return 1;
        }
        return defineZone(ctx, sel.get().world(), sel.get().box());
    }

    private int defineZone(CommandContext<CommandSourceStack> ctx, String world, Cuboid box) {
        CommandSender s = ctx.getSource().getSender();
        Optional<String> id = Ids.normalize(StringArgumentType.getString(ctx, "id"));
        if (id.isEmpty()) {
            s.sendMessage(msg("<red>Zone ids: a-z, 0-9, - and _, starting and ending with a letter or digit."));
            return 1;
        }
        Zone zone = api.zones().get(id.get()).map(z -> z.withBox(world, box)).orElseGet(() -> Zone.of(id.get(), id.get(), world, box));
        api.zones().save(zone);
        s.sendMessage(msg("<green>Zone <light_purple>" + zone.id() + "</light_purple> = " + box.minX() + " " + box.minY() + " " + box.minZ()
                + " → " + box.maxX() + " " + box.maxY() + " " + box.maxZ() + " <gray>(" + box.volume() + " blocks)"));
        return 1;
    }

    // /nebuniru brand ...
    private LiteralArgumentBuilder<CommandSourceStack> brand() {
        SuggestionProvider<CommandSourceStack> brandIds = ids(() -> api.brands().list().stream().map(Brand::id).toList());
        return Commands.literal("brand")
                .executes(ctx -> brandList(ctx.getSource().getSender()))
                .then(Commands.literal("list").executes(ctx -> brandList(ctx.getSource().getSender())))
                .then(Commands.literal("set").requires(admin()).then(Commands.argument("id", StringArgumentType.word()).suggests(brandIds)
                        .then(Commands.argument("colour-and-name", StringArgumentType.greedyString()).executes(ctx -> {
                            CommandSender s = ctx.getSource().getSender();
                            String[] parts = StringArgumentType.getString(ctx, "colour-and-name").trim().split("\\s+", 2);
                            try {
                                String id = Ids.normalize(StringArgumentType.getString(ctx, "id"))
                                        .orElseThrow(() -> new IllegalArgumentException("Brand ids: a-z, 0-9, - and _"));
                                String logo = api.brands().get(id).map(Brand::logo).orElse(null);
                                Brand b = api.brands().save(new Brand(id, parts.length > 1 ? parts[1] : id, parts[0], logo));
                                s.sendMessage(msg("<green>Brand saved: ").append(b.displayName()));
                            } catch (IllegalArgumentException e) {
                                s.sendMessage(msg("<red>" + esc(e.getMessage()) + " <gray>(/nebuniru brand set <id> #RRGGBB <name>)"));
                            }
                            return 1;
                        }))))
                .then(Commands.literal("logo").requires(admin()).then(Commands.argument("id", StringArgumentType.word()).suggests(brandIds)
                        .then(Commands.argument("glyph", StringArgumentType.greedyString()).executes(ctx -> {
                            CommandSender s = ctx.getSource().getSender();
                            String id = StringArgumentType.getString(ctx, "id");
                            Optional<Brand> b = api.brands().get(id);
                            if (b.isEmpty()) {
                                s.sendMessage(msg("<red>No brand " + esc(id)));
                                return 1;
                            }
                            String glyph = StringArgumentType.getString(ctx, "glyph");
                            Brand saved = api.brands().save(new Brand(b.get().id(), b.get().name(), b.get().color(),
                                    glyph.equalsIgnoreCase("none") ? null : glyph));
                            s.sendMessage(msg("<green>Brand saved: ").append(saved.displayName()));
                            return 1;
                        }))))
                .then(Commands.literal("delete").requires(admin()).then(Commands.argument("id", StringArgumentType.word()).suggests(brandIds)
                        .executes(ctx -> {
                            String id = StringArgumentType.getString(ctx, "id");
                            ctx.getSource().getSender().sendMessage(api.brands().delete(id)
                                    ? msg("<gray>Deleted brand <light_purple>" + id + "</light_purple>.")
                                    : msg("<red>No brand " + esc(id)));
                            return 1;
                        })));
    }

    private int brandList(CommandSender s) {
        List<Brand> brands = api.brands().list();
        if (brands.isEmpty()) {
            s.sendMessage(msg("<gray>No brands yet. <white>/nebuniru brand set <id> #RRGGBB <name></white>"));
            return 1;
        }
        s.sendMessage(msg("<gray>Brands (" + brands.size() + "):"));
        for (Brand b : brands) {
            s.sendMessage(raw(" <light_purple>" + b.id() + "</light_purple> ").append(b.displayName())
                    .append(raw(" <dark_gray>" + b.color())));
        }
        return 1;
    }

    // /nebuniru pack [build|send [players]]
    private LiteralArgumentBuilder<CommandSourceStack> pack() {
        return Commands.literal("pack").requires(admin())
                .executes(ctx -> {
                    CommandSender s = ctx.getSource().getSender();
                    ResourcePackService pack = api.resourcePack();
                    s.sendMessage(msg("<gray>Resource pack mode: <white>" + pack.mode().name().toLowerCase(Locale.ROOT)));
                    s.sendMessage(raw(" <gray>url: <white>" + esc(pack.url().orElse("-")) + "</white> sha1: <white>" + pack.sha1().orElse("-")));
                    if (pack instanceof ResourcePackManager m) {
                        s.sendMessage(raw(" <gray>sent: <white>" + (m.sendsAtLogin() ? "during login" : "on join")
                                + (m.loginPending() > 0 ? "</white> (" + m.loginPending() + " logging in)" : "")));
                    }
                    List<PackContribution> list = pack.contributions();
                    s.sendMessage(raw(" <gray>module assets: <white>" + (list.isEmpty() ? "-"
                            : String.join(", ", list.stream().map(PackContribution::moduleId).toList()))));
                    return 1;
                })
                .then(Commands.literal("build").executes(ctx -> {
                    CommandSender s = ctx.getSource().getSender();
                    s.sendMessage(msg("<gray>Building the resource pack..."));
                    Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                        String reply;
                        try {
                            ResourcePackService.BuildResult r = api.resourcePack().build();
                            reply = "<green>Built <white>" + r.files() + "</white> files → <white>" + esc(r.zip().getFileName().toString())
                                    + "</white>\n<gray>sha1: <white><click:copy_to_clipboard:" + r.sha1() + ">" + r.sha1() + "</click></white>"
                                    + (r.conflicts().isEmpty() ? "" : "\n<yellow>" + r.conflicts().size() + " clash(es) or warning(s), see console");
                            r.conflicts().forEach(c -> plugin.getLogger().warning("Pack build: " + c));
                        } catch (Exception e) {
                            reply = "<red>Pack build failed: " + esc(String.valueOf(e.getMessage()));
                        }
                        String finalReply = reply;
                        Bukkit.getScheduler().runTask(plugin, () -> s.sendMessage(msg(finalReply)));
                    });
                    return 1;
                }))
                .then(Commands.literal("send")
                        .executes(ctx -> {
                            Entity e = ctx.getSource().getExecutor();
                            if (e instanceof Player p) packSend(ctx.getSource().getSender(), List.of(p));
                            return 1;
                        })
                        .then(Commands.argument("players", ArgumentTypes.players()).executes(ctx -> {
                            List<Player> players = ctx.getArgument("players", PlayerSelectorArgumentResolver.class).resolve(ctx.getSource());
                            packSend(ctx.getSource().getSender(), players);
                            return 1;
                        })));
    }

    private void packSend(CommandSender s, List<Player> players) {
        int sent = 0;
        for (Player p : players) if (api.resourcePack().send(p)) sent++;
        s.sendMessage(sent > 0 ? msg("<green>Pack sent to " + sent + " player(s).")
                : msg("<red>Not sent: mode must be core and url + sha1 set (/nebuniru pack)."));
    }

    // --- helpers ---

    private static SuggestionProvider<CommandSourceStack> ids(Supplier<List<String>> source) {
        return (ctx, b) -> {
            String p = b.getRemainingLowerCase();
            source.get().stream().filter(id -> id.startsWith(p)).forEach(b::suggest);
            return b.buildFuture();
        };
    }

    private static List<String> concat(List<String> list, String extra) {
        java.util.ArrayList<String> out = new java.util.ArrayList<>(list);
        out.add(extra);
        return out;
    }
}
