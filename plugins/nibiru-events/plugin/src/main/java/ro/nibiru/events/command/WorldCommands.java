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

    WorldCommands(NibiruEventsPlugin plugin) {
        this.plugin = plugin;
    }

    void attach(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(Commands.literal("brands")
                .executes(ctx -> plugin.activations().menu(ctx.getSource().getSender(), false))
                .then(Commands.literal("stats").requires(this::isAdmin)
                        .executes(ctx -> plugin.activations().menu(ctx.getSource().getSender(), true))));
        root.then(Commands.literal("puncte")
                .executes(this::balance)
                .then(Commands.literal("top").executes(this::top))
                .then(Commands.literal("give").requires(this::isAdmin)
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests(suggest(() -> Bukkit.getOnlinePlayers().stream().map(Player::getName).toList()))
                                .then(Commands.argument("amount", IntegerArgumentType.integer(-100_000, 100_000))
                                        .executes(this::give))))
                .then(Commands.literal("export").requires(this::isAdmin).executes(this::export)));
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
        sender.sendMessage(Text.mm("<gray>/ne hud on|off</gray> <dark_gray>-</dark_gray> contorul de puncte din dreapta sus"));
        sender.sendMessage(Text.mm("<gray>/ne intro on|off</gray> <dark_gray>-</dark_gray> animatiile de intrare in zone"));
        if (sender.hasPermission(ADMIN)) {
            sender.sendMessage(Text.mm("<gray>/ne life list|check|intro|place|respawn</gray> <dark_gray>-</dark_gray> zone vii, NPC-uri"));
            sender.sendMessage(Text.mm("<gray>/ne screen list|next|flash|text</gray> <dark_gray>-</dark_gray> ecrane LED"));
            sender.sendMessage(Text.mm("<gray>/ne activation list|test|reset</gray> <dark_gray>-</dark_gray> activari de brand"));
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
        reply(ctx, on ? "<gray>Contorul de puncte e afisat.</gray>" : "<gray>Contorul de puncte e ascuns. Il readuci cu /ne hud on.</gray>");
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
        String base = (venue ? "" : "areas.") + areaId + ".npcs." + npcId;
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

    // ------------------------------------------------------------------ helpers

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
