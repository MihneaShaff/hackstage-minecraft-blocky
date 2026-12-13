package ro.nibiru.events.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.activation.Activation;
import ro.nibiru.events.life.LifeSpec;
import ro.nibiru.events.points.PointsService;
import ro.nibiru.events.screen.ScreenService;
import ro.nibiru.events.util.Text;

/**
 * Commands for the living site: points ({@code /ne puncte}, {@code /ne cont}), intros ({@code /ne intro}), and the
 * admin tools for zone life, LED screens and brand activations. Added to the {@code /ne} tree by
 * {@link EventsCommand}. List: docs/EVENT-COMMANDS.md.
 */
final class WorldCommands {

    private static final String ADMIN = "nibiru.events.admin";

    private final NibiruEventsPlugin plugin;

    private final ro.nibiru.events.world.BiomePainter biomes;

    WorldCommands(NibiruEventsPlugin plugin) {
        this.plugin = plugin;
        this.biomes = new ro.nibiru.events.world.BiomePainter(plugin);
        this.connections = new ro.nibiru.events.world.Connections(plugin);
    }

    private final ro.nibiru.events.world.Connections connections;

    void attach(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(Commands.literal("brands")
                .executes(ctx -> plugin.activations().menu(ctx.getSource().getSender(), false))
                .then(Commands.literal("stats").requires(this::isAdmin)
                        .executes(ctx -> plugin.activations().menu(ctx.getSource().getSender(), true)))
                .then(Commands.literal("check").requires(this::isAdmin).executes(this::brandsCheck))
                .then(Commands.literal("move").requires(this::isAdmin)
                        .then(Commands.argument("brand", StringArgumentType.word())
                                .suggests(suggest(this::brandKeys))
                                .then(Commands.literal("here").executes(this::brandsMove)))));
        root.then(Commands.literal("play")
                .then(Commands.argument("activation", StringArgumentType.word())
                        .suggests(suggest(() -> plugin.activations().all().stream().map(Activation::id).toList()))
                        .executes(this::activationPlay)));
        root.then(Commands.literal("report").requires(this::isAdmin)
                .then(Commands.argument("brand", StringArgumentType.word())
                        .suggests(suggest(() -> {
                            List<String> keys = new java.util.ArrayList<>(brandKeys());
                            plugin.moments().brands().stream().filter(b -> plugin.activations().forBrand(b).isEmpty()).forEach(keys::add);
                            keys.add("all");
                            return keys;
                        }))
                        .executes(ctx -> report(ctx, ""))
                        .then(Commands.argument("period", StringArgumentType.greedyString())
                                .executes(ctx -> report(ctx, StringArgumentType.getString(ctx, "period"))))));
        root.then(Commands.literal("puncte")
                .executes(this::balance)
                .then(Commands.literal("top").executes(this::top))
                .then(Commands.literal("give").requires(this::isAdmin)
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests(suggest(() -> Bukkit.getOnlinePlayers().stream().map(Player::getName).toList()))
                                .then(Commands.argument("amount", IntegerArgumentType.integer(-100_000, 100_000))
                                        .executes(this::give))))
                .then(Commands.literal("export").requires(this::isAdmin).executes(this::export)));
        root.then(Commands.literal("biome").requires(this::isAdmin)
                .then(Commands.literal("status").executes(ctx -> {
                    ctx.getSource().getSender().sendMessage(Text.mm("<gray>" + biomes.status() + "</gray>"));
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("paint")
                        .executes(ctx -> paintBiome(ctx, "nibiru:resort"))
                        .then(Commands.argument("biome", StringArgumentType.greedyString())
                                .suggests(suggest(() -> List.of("nibiru:resort", "minecraft:the_void", "minecraft:plains")))
                                .executes(ctx -> paintBiome(ctx, StringArgumentType.getString(ctx, "biome").trim())))));
        root.then(Commands.literal("blocks").requires(this::isAdmin)
                .then(Commands.literal("status").executes(ctx -> {
                    ctx.getSource().getSender().sendMessage(Text.mm("<gray>" + connections.status() + "</gray>"));
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("connect").executes(ctx -> {
                    CommandSender sender = ctx.getSource().getSender();
                    var world = sender instanceof Player p ? p.getWorld() : Bukkit.getWorlds().getFirst();
                    if (!connections.run(world, sender)) {
                        sender.sendMessage(Text.mm("<gold>Deja lucrez: " + connections.status() + "</gold>"));
                        return 0;
                    }
                    sender.sendMessage(Text.mm("<gray>Conectez geamurile, barele, gardurile si zidurile din toata statiunea...</gray>"));
                    return Command.SINGLE_SUCCESS;
                })));
        root.then(Commands.literal("cont").executes(this::link));
        root.then(Commands.literal("site").executes(this::link));
        root.then(Commands.literal("hud")
                .then(Commands.literal("on").executes(ctx -> hud(ctx, true)))
                .then(Commands.literal("off").executes(ctx -> hud(ctx, false))));
        root.then(Commands.literal("intro")
                .then(Commands.literal("on").executes(ctx -> intros(ctx, true)))
                .then(Commands.literal("off").executes(ctx -> intros(ctx, false))));

        root.then(Commands.literal("life").requires(this::isAdmin)
                .then(Commands.literal("list").executes(this::lifeList))
                .then(Commands.literal("check").executes(ctx -> {
                    var issues = plugin.life().check();
                    issues.forEach(issue -> reply(ctx, "<gold>" + Text.escape(issue) + "</gold>"));
                    reply(ctx, "Probleme NPC: " + issues.size());
                    return 1;
                }))
                .then(Commands.literal("intro")
                        .then(Commands.argument("area", StringArgumentType.word())
                                .suggests(suggest(this::areaIds))
                                .executes(ctx -> lifeIntro(ctx, true))
                                .then(Commands.literal("text").executes(ctx -> lifeIntro(ctx, false)))))
                .then(Commands.literal("place")
                        .then(Commands.argument("area", StringArgumentType.word())
                                .suggests(suggest(this::areaIds))
                                .then(Commands.argument("npc", StringArgumentType.word())
                                        .suggests((ctx, b) -> {
                                            String area = ctx.getArgument("area", String.class);
                                            plugin.life().get(area).ifPresent(a -> a.npcs().keySet().forEach(b::suggest));
                                            return b.buildFuture();
                                        })
                                        .executes(this::lifePlace))))
                .then(Commands.literal("respawn")
                        .then(Commands.argument("area", StringArgumentType.word())
                                .suggests(suggest(this::areaIds))
                                .executes(ctx -> {
                                    plugin.life().respawn(StringArgumentType.getString(ctx, "area"));
                                    reply(ctx, "<green>NPC-urile reapar in cateva secunde.</green>");
                                    return Command.SINGLE_SUCCESS;
                                }))));

        root.then(Commands.literal("screen").requires(this::isAdmin)
                .then(Commands.literal("list").executes(this::screenList))
                .then(Commands.literal("next")
                        .then(Commands.argument("screen", StringArgumentType.word())
                                .suggests(suggest(this::screenIds))
                                .executes(ctx -> {
                                    boolean ok = plugin.screens().next(StringArgumentType.getString(ctx, "screen"));
                                    reply(ctx, ok ? "<green>Urmatorul slide.</green>" : "<red>Nu exista ecranul.</red>");
                                    return Command.SINGLE_SUCCESS;
                                })))
                .then(Commands.literal("flash")
                        .then(Commands.argument("screen", StringArgumentType.word())
                                .suggests(suggest(this::screenTargets))
                                .then(Commands.argument("color", StringArgumentType.word())
                                        .executes(this::screenFlash))))
                .then(Commands.literal("text")
                        .then(Commands.argument("screen", StringArgumentType.word())
                                .suggests(suggest(this::screenTargets))
                                .then(Commands.argument("text", StringArgumentType.greedyString())
                                        .executes(this::screenText)))));

        root.then(Commands.literal("activation").requires(this::isAdmin)
                .then(Commands.literal("list").executes(this::activationList))
                .then(Commands.literal("test")
                        .then(Commands.argument("activation", StringArgumentType.word())
                                .suggests(suggest(() -> plugin.activations().all().stream().map(Activation::id).toList()))
                                .executes(this::activationTest)))
                .then(Commands.literal("reset")
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests(suggest(() -> Bukkit.getOnlinePlayers().stream().map(Player::getName).toList()))
                                .executes(this::activationReset))));
    }

    /** Help lines for {@code /ne}. */
    void help(CommandSender sender) {
        sender.sendMessage(Text.mm("<gray>/ne puncte</gray> <dark_gray>-</dark_gray> punctele tale NEBUNIRU · <gray>/ne puncte top</gray>"));
        sender.sendMessage(Text.mm("<gray>/ne site</gray> <dark_gray>-</dark_gray> linkul tau personal catre site (puncte, reduceri la bilete)"));
        sender.sendMessage(Text.mm("<gray>/ne hud on|off</gray> <dark_gray>-</dark_gray> panoul din stanga sus (puncte, jucatori online)"));
        sender.sendMessage(Text.mm("<gray>/ne intro on|off</gray> <dark_gray>-</dark_gray> animatiile de intrare in zone"));
        if (sender.hasPermission(ADMIN)) {
            sender.sendMessage(Text.mm("<gray>/ne life list|check|intro|place|respawn</gray> <dark_gray>-</dark_gray> zone vii, NPC-uri"));
            sender.sendMessage(Text.mm("<gray>/ne screen list|next|flash|text</gray> <dark_gray>-</dark_gray> ecrane LED"));
            sender.sendMessage(Text.mm("<gray>/ne activation list|test|reset</gray> <dark_gray>-</dark_gray> activari de brand"));
            sender.sendMessage(Text.mm("<gray>/ne brands check · /ne brands move \\<brand> here</gray> <dark_gray>-</dark_gray> locul standurilor"));
            sender.sendMessage(Text.mm("<gray>/ne report \\<brand|all> [zile | --from AAAA-LL-ZZ --to AAAA-LL-ZZ]</gray> <dark_gray>-</dark_gray> raport de campanie"));
            sender.sendMessage(Text.mm("<gray>/ne puncte give|export</gray> <dark_gray>-</dark_gray> administrare puncte"));
        }
    }

    // ------------------------------------------------------------------ points

    private int balance(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getSender() instanceof Player player)) {
            reply(ctx, "<red>Doar pentru jucatori.</red>");
            return 0;
        }
        PointsService points = plugin.points();
        reply(ctx, "<gold>" + points.balance(player.getUniqueId()) + " " + points.unit() + "</gold> <gray>· azi "
                + points.earnedToday(player.getUniqueId()) + "/" + points.dailyCap() + "</gray>");
        reply(ctx, "<gray>Le strangi la standurile brandurilor. Le schimbi pe site pe reduceri la bilete sau bilete gratuite: </gray><white>/ne site</white>");
        return Command.SINGLE_SUCCESS;
    }

    private int top(CommandContext<CommandSourceStack> ctx) {
        List<Map.Entry<String, Integer>> top = plugin.points().top(10);
        reply(ctx, "<white>Top " + plugin.points().unit() + "</white>");
        int i = 1;
        for (Map.Entry<String, Integer> e : top) {
            reply(ctx, "<gray>" + i++ + ".</gray> <white>" + Text.escape(e.getKey()) + "</white> <gold>" + e.getValue() + "</gold>");
        }
        return Command.SINGLE_SUCCESS;
    }

    @SuppressWarnings("deprecation")
    private int give(CommandContext<CommandSourceStack> ctx) {
        String name = StringArgumentType.getString(ctx, "player");
        int amount = IntegerArgumentType.getInteger(ctx, "amount");
        OfflinePlayer target = Bukkit.getOfflinePlayer(name);
        if (!target.hasPlayedBefore() && !target.isOnline()) {
            reply(ctx, "<red>Jucatorul " + Text.escape(name) + " n-a intrat niciodata pe server.</red>");
            return 0;
        }
        int change = plugin.points().adjust(target.getUniqueId(), name, amount, "admin:" + ctx.getSource().getSender().getName());
        reply(ctx, "<green>" + Text.escape(name) + ": " + (change >= 0 ? "+" : "") + change + " (" + plugin.points().balance(target.getUniqueId()) + ")</green>");
        return Command.SINGLE_SUCCESS;
    }

    private int export(CommandContext<CommandSourceStack> ctx) {
        try {
            File file = plugin.points().exportCsv();
            reply(ctx, "<green>Exportat: " + file.getName() + "</green>");
        } catch (IOException e) {
            reply(ctx, "<red>Exportul a esuat: " + Text.escape(e.getMessage()) + "</red>");
        }
        return Command.SINGLE_SUCCESS;
    }

    private int link(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getSender() instanceof Player player)) {
            reply(ctx, "<red>Doar pentru jucatori.</red>");
            return 0;
        }
        PointsService.Link link = plugin.points().link(player);
        if (link.url() == null) {
            reply(ctx, "<gray>Ai cerut un link acum putin. Mai incearca in <white>" + Math.max(1, link.retryIn().toSeconds()) + " s</white>.</gray>");
            return 0;
        }
        // The link goes only to this player's chat: it is their personal key to the website.
        player.sendMessage(Text.prefixed("<gray>Linkul tau personal pentru site:</gray> <click:open_url:'" + link.url()
                + "'><hover:show_text:'<gray>Deschide site-ul NEBUNIRU, logat pe contul " + Text.escape(player.getName())
                + "</gray>'><gold><b><u>[Deschide contul meu NEBUNIRU]</u></b></gold></hover></click>"));
        player.sendMessage(Text.mm("<dark_gray>Merge o singura data, doar " + plugin.points().linkLifetime().toMinutes()
                + " minute, si doar pe contul tau. Nu-l da nimanui: oricine il are intra pe contul tau. Un link nou il anuleaza pe cel vechi.</dark_gray>"));
        return Command.SINGLE_SUCCESS;
    }

    private int hud(CommandContext<CommandSourceStack> ctx, boolean on) {
        if (!(ctx.getSource().getSender() instanceof Player player)) {
            reply(ctx, "<red>Doar pentru jucatori.</red>");
            return 0;
        }
        plugin.pointsHud().setOff(player, !on);
        reply(ctx, on ? "<gray>Panoul din stanga sus (puncte, jucatori online) e afisat.</gray>" : "<gray>Panoul din stanga sus e ascuns. Il readuci cu /ne hud on.</gray>");
        return Command.SINGLE_SUCCESS;
    }

    private int intros(CommandContext<CommandSourceStack> ctx, boolean on) {
        if (!(ctx.getSource().getSender() instanceof Player player)) {
            return 0;
        }
        plugin.life().setIntros(player, on);
        reply(ctx, on ? "<green>Animatiile de intrare in zone sunt pornite.</green>" : "<yellow>Animatiile de intrare in zone sunt oprite.</yellow>");
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------ life

    private int lifeList(CommandContext<CommandSourceStack> ctx) {
        reply(ctx, "<white>Zone vii</white>");
        for (LifeSpec.Area area : plugin.life().all()) {
            boolean found = plugin.life().center(area).isPresent();
            reply(ctx, "<gray>-</gray> <white>" + area.id() + "</white> <gray>" + Text.escape(area.name()) + " · NPC "
                    + plugin.life().npcCount(area.id()) + "/" + area.npcs().size()
                    + (plugin.life().isActive(area.id()) ? " · <green>activa</green>" : " · inactiva")
                    + (found ? "" : " · <red>fara pozitie</red>") + "</gray>");
        }
        return Command.SINGLE_SUCCESS;
    }

    private int lifeIntro(CommandContext<CommandSourceStack> ctx, boolean camera) {
        if (!(ctx.getSource().getSender() instanceof Player player)) {
            return 0;
        }
        String id = StringArgumentType.getString(ctx, "area");
        Optional<LifeSpec.Area> area = plugin.life().get(id);
        if (area.isEmpty() || !plugin.life().playIntro(player, area.get(), camera)) {
            reply(ctx, "<red>Zona '" + Text.escape(id) + "' nu exista sau nu are pozitie.</red>");
            return 0;
        }
        return Command.SINGLE_SUCCESS;
    }

    /** Puts an NPC where the admin stands, looking where the admin looks, and saves it to life.yml. */
    private int lifePlace(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getSender() instanceof Player player)) {
            return 0;
        }
        String areaId = StringArgumentType.getString(ctx, "area");
        String npcId = StringArgumentType.getString(ctx, "npc");
        Optional<LifeSpec.Area> area = plugin.life().get(areaId);
        if (area.isEmpty()) {
            reply(ctx, "<red>Zona nu exista.</red>");
            return 0;
        }
        Location at = player.getLocation();
        Location look = at.clone().add(at.getDirection().setY(0).normalize().multiply(3)).add(0, 1.6, 0);
        Optional<double[]> offset = plugin.life().offsetOf(area.get(), at);
        Optional<double[]> lookAt = plugin.life().offsetOf(area.get(), look);
        if (offset.isEmpty()) {
            reply(ctx, "<red>Zona nu are pozitie (ancora sau 'at').</red>");
            return 0;
        }
        boolean venue = plugin.life().isVenue(areaId);
        File file = new File(plugin.getDataFolder(), venue ? "venue-staff.yml" : "life.yml");
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        boolean operator = plugin.life().isOperator(areaId);
        String root = venue ? "" : operator ? "operators." : "areas.";
        if (operator && !yaml.isConfigurationSection("operators." + areaId)) {
            // The operator came from the jar: copy it whole, or the server entry would only hold the new position.
            plugin.life().shippedOperator(areaId).ifPresent(shipped -> shipped.getValues(true).forEach((key, value) -> {
                if (!(value instanceof org.bukkit.configuration.ConfigurationSection)) yaml.set("operators." + areaId + "." + key, value);
            }));
        }
        String base = root + areaId + ".npcs." + npcId;
        yaml.set(base + ".offset", toList(offset.get()));
        yaml.set(base + ".look-at", toList(lookAt.orElse(offset.get())));
        try {
            yaml.save(file);
        } catch (IOException e) {
            reply(ctx, "<red>Nu am putut salva " + file.getName() + ": " + Text.escape(e.getMessage()) + "</red>");
            return 0;
        }
        plugin.reloadContent();
        reply(ctx, "<green>" + npcId + " mutat la " + toList(offset.get()) + " in " + areaId + ". Salvat in " + file.getName() + ".</green>");
        return Command.SINGLE_SUCCESS;
    }

    private static List<Double> toList(double[] v) {
        return List.of(v[0], v[1], v[2]);
    }

    private List<String> areaIds() {
        return plugin.life().all().stream().map(LifeSpec.Area::id).toList();
    }

    // ------------------------------------------------------------------ screens

    private int screenList(CommandContext<CommandSourceStack> ctx) {
        reply(ctx, "<white>Ecrane LED</white>");
        for (ScreenService.Screen s : plugin.screens().all()) {
            reply(ctx, "<gray>-</gray> <white>" + s.id() + "</white> <gray>" + s.width() + "x" + s.height() + " blocuri · "
                    + s.playlist().size() + " slide-uri" + (s.visible() ? " · <green>vizibil</green>" : "") + "</gray>");
        }
        return Command.SINGLE_SUCCESS;
    }

    private int screenFlash(CommandContext<CommandSourceStack> ctx) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("type", "color");
        params.put("color", StringArgumentType.getString(ctx, "color"));
        params.put("duration", "1s");
        int hit = plugin.screens().takeOver(StringArgumentType.getString(ctx, "screen"), ScreenService.slide(params));
        reply(ctx, "<green>Flash pe " + hit + " ecrane.</green>");
        return Command.SINGLE_SUCCESS;
    }

    private int screenText(CommandContext<CommandSourceStack> ctx) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("type", "text");
        params.put("text", StringArgumentType.getString(ctx, "text"));
        params.put("duration", "10s");
        int hit = plugin.screens().takeOver(StringArgumentType.getString(ctx, "screen"), ScreenService.slide(params));
        reply(ctx, "<green>Text pe " + hit + " ecrane, 10 secunde.</green>");
        return Command.SINGLE_SUCCESS;
    }

    private List<String> screenIds() {
        return plugin.screens().all().stream().map(ScreenService.Screen::id).toList();
    }

    private List<String> screenTargets() {
        List<String> ids = new java.util.ArrayList<>(screenIds());
        ids.add("all");
        return ids;
    }

    // ------------------------------------------------------------------ activations

    private int activationList(CommandContext<CommandSourceStack> ctx) {
        reply(ctx, "<white>Activari de brand</white>");
        for (Activation a : plugin.activations().all()) {
            boolean anchored = plugin.zones().anchor(a.anchor()).isPresent();
            reply(ctx, "<gray>-</gray> <white>" + a.id() + "</white> <gray>" + a.type() + " · " + Text.escape(a.name())
                    + " · " + a.points() + " p" + (anchored ? "" : " · <red>ancora " + a.anchor() + " lipseste</red>")
                    + plugin.activations().playerOf(a.id()).map(p -> " · joaca " + p).orElse("") + "</gray>");
        }
        return Command.SINGLE_SUCCESS;
    }

    private int activationPlay(CommandContext<CommandSourceStack> ctx) {
        if (ctx.getSource().getSender() instanceof Player player) {
            plugin.activations().play(player, StringArgumentType.getString(ctx, "activation"))
                    .ifPresent(reason -> reply(ctx, "<gray>Nu merge acum: " + Text.escape(reason) + ".</gray>"));
        }
        return Command.SINGLE_SUCCESS;
    }

    private int activationTest(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getSender() instanceof Player player)) {
            return 0;
        }
        String id = StringArgumentType.getString(ctx, "activation");
        Optional<Activation> a = plugin.activations().get(id);
        if (a.isEmpty()) {
            reply(ctx, "<red>Activarea nu exista.</red>");
            return 0;
        }
        plugin.activations().start(player, a.get()).ifPresent(reason -> reply(ctx, "<red>Nu porneste: " + Text.escape(reason) + "</red>"));
        return Command.SINGLE_SUCCESS;
    }

    @SuppressWarnings("deprecation")
    private int activationReset(CommandContext<CommandSourceStack> ctx) {
        String name = StringArgumentType.getString(ctx, "player");
        int cleared = plugin.activations().resetPlays(Bukkit.getOfflinePlayer(name).getUniqueId());
        reply(ctx, "<green>" + Text.escape(name) + ": " + cleared + " limite sterse.</green>");
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------ brand stands and reports

    private List<String> brandKeys() {
        return plugin.activations().all().stream().map(a -> a.brand().replaceFirst("^demo-", "")).distinct().toList();
    }

    private int brandsCheck(CommandContext<CommandSourceStack> ctx) {
        int bad = 0;
        for (Activation a : plugin.activations().all()) {
            String brand = a.brand().replaceFirst("^demo-", "");
            var report = plugin.activations().check(a);
            if (report.isEmpty()) {
                reply(ctx, "<red>" + brand + ": ancora '" + Text.escape(a.anchor()) + "' nu exista.</red>");
                bad++;
                continue;
            }
            var r = report.get();
            Location base = plugin.activations().base(a).orElseThrow();
            String where = base.getBlockX() + " " + base.getBlockY() + " " + base.getBlockZ();
            String walk = r.from() == null ? "fara indicator"
                    : r.approach() >= 0 ? r.approach() + " blocuri de mers de la indicator"
                    : "<red>nu se poate ajunge pe jos de la indicator (" + r.from().getBlockX() + " " + r.from().getBlockZ() + ")</red>";
            if (r.ok()) {
                reply(ctx, "<green>" + brand + " OK</green> <gray>(" + where + ", " + walk + ")</gray>");
                continue;
            }
            bad++;
            reply(ctx, "<gold>" + brand + ": " + r.problems().size() + " probleme</gold> <gray>(" + where + ", " + walk + ")</gray>");
            r.problems().stream().limit(6).forEach(p -> reply(ctx, "<gray> - " + Text.escape(p.text()) + "</gray>"));
            if (r.problems().size() > 6) reply(ctx, "<gray> - si inca " + (r.problems().size() - 6) + "</gray>");
            if (r.suggestion() != null) {
                Location s = r.suggestion();
                String tp = "/tp @s " + s.getX() + " " + s.getBlockY() + " " + s.getZ() + " " + Math.round(s.getYaw()) + " 0";
                ctx.getSource().getSender().sendMessage(Text.prefixed("<aqua>Loc liber aproape: " + s.getBlockX() + " " + s.getBlockY()
                        + " " + s.getBlockZ() + " <click:suggest_command:'" + tp + "'><u>[du-te]</u></click>, apoi /ne brands move "
                        + brand + " here</aqua>"));
            } else if (!r.problems().isEmpty()) {
                reply(ctx, "<gray>Niciun loc liber in 16 blocuri. Alege altul cu /ne brands move " + brand + " here.</gray>");
            }
        }
        reply(ctx, bad == 0 ? "<green>Toate standurile sunt libere si accesibile.</green>" : "Standuri cu probleme: " + bad);
        return Command.SINGLE_SUCCESS;
    }

    private int brandsMove(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getExecutor() instanceof Player player)) {
            reply(ctx, "<red>Doar pentru jucatori.</red>");
            return 0;
        }
        String key = StringArgumentType.getString(ctx, "brand");
        Optional<Activation> found = plugin.activations().forBrand(key);
        if (found.isEmpty()) {
            reply(ctx, "<red>Nu exista standul '" + Text.escape(key) + "'. Standuri: " + String.join(", ", brandKeys()) + "</red>");
            return 0;
        }
        Activation a = found.get();
        Location here = player.getLocation().toBlockLocation().add(.5, 0, .5);
        // Snap to a quarter turn, so the booth lines up with the paths.
        here.setYaw(Math.round(player.getLocation().getYaw() / 90f) * 90f);
        here.setPitch(0);
        // The anchor is the stand minus its offset; activations.yml usually has none.
        double[] o = a.offset();
        Location anchor = ro.nibiru.events.util.Frames.offset(here, -o[0], -o[1], -o[2]);
        anchor.setYaw(here.getYaw());
        plugin.zones().setAnchor(a.anchor(), anchor);
        plugin.activations().rebuild(a);
        plugin.life().respawn("corner-" + a.brand().replaceFirst("^demo-", ""));
        reply(ctx, "<green>Standul " + Text.escape(a.brand()) + " e acum la " + here.getBlockX() + " " + here.getBlockY() + " "
                + here.getBlockZ() + ", cu fata spre yaw " + Math.round(here.getYaw()) + ". Se reconstruieste in cateva secunde.</green>");
        plugin.activations().check(a).ifPresent(r -> reply(ctx, r.ok() ? "<green>Verificare: OK.</green>"
                : "<gold>Verificare: " + r.problems().size() + " probleme" + (r.approach() < 0 ? ", fara drum de la indicator" : "")
                + ". Detalii: /ne brands check</gold>"));
        return Command.SINGLE_SUCCESS;
    }

    private int report(CommandContext<CommandSourceStack> ctx, String period) {
        String brand = StringArgumentType.getString(ctx, "brand").toLowerCase(java.util.Locale.ROOT);
        List<String> brands;
        if (brand.equals("all")) {
            brands = java.util.stream.Stream.concat(plugin.activations().all().stream().map(Activation::brand), plugin.moments().brands().stream())
                    .distinct().toList();
        } else if (plugin.moments().brands().contains(brand)) {
            brands = List.of(brand);
        } else {
            Optional<Activation> a = plugin.activations().forBrand(brand);
            if (a.isEmpty()) {
                reply(ctx, "<red>Brand necunoscut '" + Text.escape(brand) + "'. Branduri: all, " + String.join(", ", brandKeys()) + "</red>");
                return 0;
            }
            brands = List.of(a.get().brand());
        }
        ro.nibiru.events.report.ReportPeriod range;
        try {
            range = ro.nibiru.events.report.ReportPeriod.parse(period, ro.nibiru.events.util.EventClock.now(), plugin.reports().zone());
        } catch (IllegalArgumentException e) {
            reply(ctx, "<red>" + Text.escape(e.getMessage()) + "</red>");
            return 0;
        }
        CommandSender sender = ctx.getSource().getSender();
        reply(ctx, "<gray>Pregatesc raportul pentru " + String.join(", ", brands) + " (" + range.label() + ")...</gray>");
        plugin.reports().generate(brands, range, files -> {
            for (File file : files) {
                String path = file.getAbsolutePath();
                sender.sendMessage(Text.prefixed("<green>Raport: </green>").append(net.kyori.adventure.text.Component.text(path)
                        .clickEvent(net.kyori.adventure.text.event.ClickEvent.copyToClipboard(path))));
            }
        }, error -> sender.sendMessage(Text.prefixed("<red>Raportul nu s-a putut face: " + Text.escape(error) + "</red>")));
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------ helpers

    private int paintBiome(CommandContext<CommandSourceStack> ctx, String key) {
        CommandSender sender = ctx.getSource().getSender();
        var biome = ro.nibiru.events.world.BiomePainter.biome(key);
        if (biome == null) {
            sender.sendMessage(Text.mm("<red>Biome necunoscut: " + key + ". Pentru nibiru:resort pune datapack-ul nibiru-resort in world/datapacks si reporneste serverul (docs/BIOME.md).</red>"));
            return 0;
        }
        var world = sender instanceof Player p ? p.getWorld() : Bukkit.getWorlds().getFirst();
        if (!biomes.paint(world, biome, sender)) {
            sender.sendMessage(Text.mm("<gold>Deja lucrez: " + biomes.status() + "</gold>"));
            return 0;
        }
        sender.sendMessage(Text.mm("<gray>Pun biome-ul " + key + " pe toata statiunea...</gray>"));
        return Command.SINGLE_SUCCESS;
    }

    private boolean isAdmin(CommandSourceStack source) {
        return source.getSender().hasPermission(ADMIN);
    }

    private static void reply(CommandContext<CommandSourceStack> ctx, String text) {
        ctx.getSource().getSender().sendMessage(Text.prefixed(text));
    }

    private static SuggestionProvider<CommandSourceStack> suggest(Supplier<List<String>> values) {
        return (ctx, builder) -> {
            String typed = builder.getRemaining().toLowerCase(java.util.Locale.ROOT);
            values.get().stream().filter(v -> v.toLowerCase(java.util.Locale.ROOT).startsWith(typed)).forEach(builder::suggest);
            return builder.buildFuture();
        };
    }
}
