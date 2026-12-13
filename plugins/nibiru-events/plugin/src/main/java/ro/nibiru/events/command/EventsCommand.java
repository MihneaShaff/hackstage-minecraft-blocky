package ro.nibiru.events.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import ro.nibiru.events.api.campaign.Campaign;
import ro.nibiru.events.api.campaign.Objective;
import ro.nibiru.events.api.event.EventRun;
import ro.nibiru.events.api.event.NibiruEvent;
import ro.nibiru.events.api.fixture.Fixture;
import ro.nibiru.events.api.fixture.FixtureAction;
import ro.nibiru.events.api.fx.EffectContext;
import ro.nibiru.events.api.music.Track;
import ro.nibiru.events.fixture.Patterns;
import ro.nibiru.events.api.show.ShowPlayback;
import ro.nibiru.events.api.zone.Zone;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.util.Durations;
import ro.nibiru.events.util.Text;
import ro.nibiru.events.util.EventClock;

/**
 * {@code /ne} (alias {@code /nevents}) - unelte pentru echipa: repetitii de show, test de efecte,
 * pornire manuala de evenimente, ancore. Lista completa in docs/COMMANDS.md.
 */
public final class EventsCommand {

    private static final String ADMIN = "nibiru.events.admin";

    private final NibiruEventsPlugin plugin;
    private final WorldCommands world;

    private final FxCommands fx;

    public EventsCommand(NibiruEventsPlugin plugin) {
        fx = new FxCommands(plugin, ADMIN);
        this.plugin = plugin;
        this.world = new WorldCommands(plugin);
    }

    public LiteralCommandNode<CommandSourceStack> build() {
        return tree("ne").build();
    }

    /**
     * The whole command tree under another literal. {@code /ne} uses "ne"; with NibiruCore the same tree is also
     * registered as {@code /nebuniru events ...}.
     */
    public LiteralArgumentBuilder<CommandSourceStack> tree(String literal) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal(literal)
                .executes(ctx -> help(ctx.getSource().getSender()));

        root.then(Commands.literal("progress").executes(this::progress));

        root.then(Commands.literal("events").requires(this::isAdmin).executes(this::listEvents));
        root.then(Commands.literal("event").requires(this::isAdmin)
                .then(Commands.literal("start")
                        .then(Commands.argument("event", StringArgumentType.word())
                                .suggests(suggest(() -> plugin.events().all().stream().map(NibiruEvent::id).toList()))
                                .executes(ctx -> startEvent(ctx, 10))
                                .then(Commands.argument("secunde", IntegerArgumentType.integer(0, 86_400))
                                        .executes(ctx -> startEvent(ctx, IntegerArgumentType.getInteger(ctx, "secunde"))))))
                .then(Commands.literal("cancel")
                        .then(Commands.argument("event", StringArgumentType.word())
                                .suggests(suggest(() -> plugin.events().all().stream().map(NibiruEvent::id).toList()))
                                .then(Commands.argument("run", StringArgumentType.word())
                                        .executes(this::cancelEvent)))));

        root.then(Commands.literal("show").requires(this::isAdmin)
                .then(Commands.literal("play")
                        .then(Commands.argument("show", StringArgumentType.word())
                                .suggests(suggest(() -> plugin.shows().all().stream().map(s -> s.id()).toList()))
                                .executes(this::playShow)))
                .then(Commands.literal("stop").executes(this::stopShows))
                .then(Commands.literal("list").executes(this::listShows)));

        root.then(Commands.literal("fx").requires(this::isAdmin)
                .then(Commands.argument("effect", StringArgumentType.greedyString())
                        .suggests(suggest(() -> List.copyOf(plugin.effects().ids())))
                        .executes(this::playEffect)));

        root.then(Commands.literal("anchor").requires(this::isAdmin)
                .then(Commands.literal("set")
                        .then(Commands.argument("anchor", StringArgumentType.word())
                                .suggests(suggest(() -> List.copyOf(plugin.zones().anchorIds())))
                                .executes(this::setAnchor)))
                .then(Commands.literal("list").executes(this::listAnchors)));

        root.then(Commands.literal("zones").requires(this::isAdmin).executes(this::listZones));

        for (String id : java.util.List.of("sports", "food")) {
            var venue = Commands.literal(id).requires(this::isAdmin);
            for (String action : java.util.List.of("build", "restore", "status"))
                venue.then(Commands.literal(action).executes(ctx ->
                        stageReply(ctx, (id.equals("sports") ? plugin.sports() : plugin.food()).command(action))));
            root.then(venue);
        }
        for (String venue : ro.nibiru.events.venue.VenueService.NAMES) {
            var branch = Commands.literal(venue).requires(this::isAdmin);
            for (String action : List.of("build", "restore", "status")) {
                branch.then(Commands.literal(action).executes(ctx ->
                        stageReply(ctx, plugin.venues().command(venue, action))));
            }
            root.then(branch);
        }
        root.then(Commands.literal("hypeplay").requires(this::isAdmin)
                .then(Commands.literal("build").executes(ctx -> stageReply(ctx, plugin.hypePlay().build())))
                .then(Commands.literal("restore").executes(ctx -> stageReply(ctx, plugin.hypePlay().restore())))
                .then(Commands.literal("status").executes(ctx -> stageReply(ctx, plugin.hypePlay().status()))));
        root.then(Commands.literal("stage").requires(this::isAdmin)
                .then(Commands.literal("build").executes(ctx -> stageReply(ctx, plugin.stage().build())))
                .then(Commands.literal("restore").executes(ctx -> stageReply(ctx, plugin.stage().restore())))
                .then(Commands.literal("status").executes(ctx -> stageReply(ctx, plugin.stage().status())))
                .then(Commands.literal("respawn").executes(ctx -> stageReply(ctx, plugin.stage().spawnPieces()))));
        root.then(Commands.literal("fixture").requires(this::isAdmin)
                .then(Commands.literal("list").executes(this::listFixtures))
                .then(Commands.argument("target", StringArgumentType.word())
                        .suggests(suggest(this::fixtureTargets))
                        .then(Commands.argument("action", StringArgumentType.word())
                                .suggests(suggest(() -> List.copyOf(plugin.fixtures().actions())))
                                .executes(ctx -> triggerFixture(ctx, "all"))
                                .then(Commands.argument("pattern", StringArgumentType.word())
                                        .suggests(suggest(() -> Patterns.NAMES))
                                        .executes(ctx -> triggerFixture(ctx, StringArgumentType.getString(ctx, "pattern")))))));
        fx.attach(root);
        StageCommands.attach(plugin, root);
        CinematicCommands.attach(plugin, root, this::isAdmin);
        GameCommands.attach(plugin, root, this::isAdmin);
        RideCommands.attach(plugin, root, this::isAdmin);
        ProgrammeCommands.attach(plugin, root, this::isAdmin);
        MomentCommands.attach(plugin, root, this::isAdmin);
        OpenStageCommands.attach(plugin, root, this::isAdmin);
        root.then(Commands.literal("blackout").requires(this::isAdmin).executes(ctx -> {
            plugin.fixtures().blackout();
            reply(ctx, "<yellow>Blackout: toate echipamentele stinse.</yellow>");
            return Command.SINGLE_SUCCESS;
        }));
        root.then(Commands.literal("tracks").requires(this::isAdmin).executes(this::listTracks));

        world.attach(root);
        ro.nibiru.events.texts.TextsService.attach(plugin, root, this::isAdmin);

        root.then(Commands.literal("reload").requires(this::isAdmin).executes(ctx -> {
            plugin.reloadContent();
            reply(ctx, "<green>Configuratia a fost reincarcata.</green>");
            return Command.SINGLE_SUCCESS;
        }));

        return root;
    }

    // ------------------------------------------------------------------ handlere

    private int help(CommandSender sender) {
        sender.sendMessage(Text.prefixed("<white>Evenimente</white> <gray>v" + plugin.getPluginMeta().getVersion() + "</gray>"));
        sender.sendMessage(Text.mm("<gray>/ne progress</gray> <dark_gray>-</dark_gray> progresul tau in campanii"));
        world.help(sender);
        StageCommands.help(sender);
        GameCommands.help(sender, sender.hasPermission(ADMIN));
        sender.sendMessage(Text.mm("<gold>/ne brands <gray>• Brand Quest"));
        if (sender.hasPermission(ADMIN)) {
            sender.sendMessage(Text.mm("<gray>/ne brands stats • /ne sports|food build|restore|status"));
            sender.sendMessage(Text.mm("<gray>/ne program status | list | start|skip|stop <artist> | next | on | off</gray>"));
            sender.sendMessage(Text.mm("<gray>/ne moment list | start <id> | stop</gray>"));
            sender.sendMessage(Text.mm("<gray>/ne scena status | on | off | stop | invite <jucator> [piesa]</gray>"));
            sender.sendMessage(Text.mm("<gray>/ne events | event start <id> [secunde] | event cancel <id> <run></gray>"));
            sender.sendMessage(Text.mm("<gray>/ne show play <id> | show stop | show list</gray>"));
            sender.sendMessage(Text.mm("<gray>/ne fx <efect> | anchor set <id> | anchor list | zones | reload</gray>"));
            sender.sendMessage(Text.mm("<gray>/ne fixture list | fixture <tinta> <actiune> [pattern] | console | preset <nume> | blackout | tracks</gray>"));
            sender.sendMessage(Text.mm("<gray>/ne central|vip|ziplines build | restore | status</gray>"));
            sender.sendMessage(Text.mm("<gray>/ne hypeplay build | restore | status</gray>"));
            sender.sendMessage(Text.mm("<gray>/ne stage build | restore | status | respawn</gray>"));
            sender.sendMessage(Text.mm("<gray>/ne texts scan | fix</gray>"));
            CinematicCommands.help(sender);
            RideCommands.help(sender);
            sender.sendMessage(Text.mm("<dark_gray>Nucleu: " + plugin.coreStatus().replace("<", "") + "</dark_gray>"));
        }
        return Command.SINGLE_SUCCESS;
    }

    private int listEvents(CommandContext<CommandSourceStack> ctx) {
        Instant now = EventClock.now();
        reply(ctx, "<white>Evenimente:</white>");
        for (NibiruEvent event : plugin.events().all()) {
            ctx.getSource().getSender().sendMessage(Text.mm("<gray>•</gray> <white>" + event.id() + "</white> <dark_gray>("
                    + event.type() + ", show " + event.showId() + ", zona " + event.venueZoneId() + ")</dark_gray>"));
            for (EventRun run : event.runs()) {
                long in = Math.max(0, run.startsAt().getEpochSecond() - now.getEpochSecond());
                ctx.getSource().getSender().sendMessage(Text.mm("   <gray>" + run.runId() + "</gray> <dark_gray>»</dark_gray> "
                        + plugin.events().stateOf(event.id(), run.runId())
                        + (in > 0 ? " <dark_gray>(incepe in " + Durations.clock(in) + ")</dark_gray>" : "")));
            }
        }
        return Command.SINGLE_SUCCESS;
    }

    private int startEvent(CommandContext<CommandSourceStack> ctx, int seconds) {
        String eventId = StringArgumentType.getString(ctx, "event");
        try {
            EventRun run = plugin.events().scheduleRun(eventId, EventClock.now().plusSeconds(seconds));
            reply(ctx, "<green>Rulare</green> <white>" + run.runId() + "</white> <green>programata peste " + seconds + "s.</green>");
        } catch (IllegalArgumentException e) {
            reply(ctx, "<red>" + e.getMessage() + "</red>");
        }
        return Command.SINGLE_SUCCESS;
    }

    private int cancelEvent(CommandContext<CommandSourceStack> ctx) {
        plugin.events().cancelRun(StringArgumentType.getString(ctx, "event"), StringArgumentType.getString(ctx, "run"));
        reply(ctx, "<yellow>Rulare anulata.</yellow>");
        return Command.SINGLE_SUCCESS;
    }

    /** Repetitie: ruleaza show-ul pentru toti jucatorii online, peste o secunda. */
    private int playShow(CommandContext<CommandSourceStack> ctx) {
        String showId = StringArgumentType.getString(ctx, "show");
        try {
            plugin.shows().play(showId, () -> plugin.getServer().getOnlinePlayers(), EventClock.now().plusSeconds(1));
            reply(ctx, "<green>Show-ul</green> <white>" + showId + "</white> <green>porneste (repetitie, toti jucatorii online).</green>");
        } catch (IllegalArgumentException e) {
            reply(ctx, "<red>" + e.getMessage() + "</red>");
        }
        return Command.SINGLE_SUCCESS;
    }

    private int stopShows(CommandContext<CommandSourceStack> ctx) {
        Collection<ShowPlayback> active = plugin.shows().active();
        active.forEach(ShowPlayback::stop);
        reply(ctx, "<yellow>Oprite " + active.size() + " show-uri.</yellow>");
        return Command.SINGLE_SUCCESS;
    }

    private int listShows(CommandContext<CommandSourceStack> ctx) {
        reply(ctx, "<white>Show-uri:</white>");
        plugin.shows().all().forEach(show -> ctx.getSource().getSender().sendMessage(Text.mm(
                "<gray>•</gray> <white>" + show.id() + "</white> <dark_gray>(" + show.cues().size() + " cue-uri, "
                        + Durations.clock(show.durationTicks() / Durations.TICKS_PER_SECOND) + ")</dark_gray>")));
        return Command.SINGLE_SUCCESS;
    }

    /** Test de efect: ruleaza efectul in fata jucatorului, vizibil pentru cei din jur. */
    private int playEffect(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getExecutor() instanceof Player player)) {
            reply(ctx, "<red>Doar jucatorii pot testa efecte.</red>");
            return 0;
        }
        String effectId = StringArgumentType.getString(ctx, "effect").trim();
        if (plugin.effects().get(effectId).isEmpty()) {
            reply(ctx, "<red>Efect necunoscut. Disponibile: " + plugin.effects().ids() + "</red>");
            return 0;
        }
        var at = player.getLocation().add(player.getLocation().getDirection().setY(0).normalize().multiply(4));
        var viewers = player.getWorld().getNearbyPlayers(at, 64);
        plugin.effects().play(effectId, new EffectContext(at, viewers, Map.of()));
        return Command.SINGLE_SUCCESS;
    }

    private int setAnchor(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getExecutor() instanceof Player player)) {
            reply(ctx, "<red>Doar jucatorii pot seta ancore.</red>");
            return 0;
        }
        String anchorId = StringArgumentType.getString(ctx, "anchor");
        plugin.zones().setAnchor(anchorId, player.getLocation());
        reply(ctx, "<green>Ancora</green> <white>" + anchorId + "</white> <green>salvata in zones.yml.</green>");
        return Command.SINGLE_SUCCESS;
    }

    private int listAnchors(CommandContext<CommandSourceStack> ctx) {
        reply(ctx, "<white>Ancore:</white>" + (plugin.zones().isLinked()
                ? " <dark_gray>(puncte din nucleu " + plugin.zones().pointPrefix() + "*)</dark_gray>" : ""));
        for (String anchorId : plugin.zones().anchorIds()) {
            ctx.getSource().getSender().sendMessage(Text.mm("<gray>•</gray> <white>" + anchorId + "</white> <dark_gray>("
                    + plugin.zones().anchorSource(anchorId) + ")</dark_gray>"));
        }
        return Command.SINGLE_SUCCESS;
    }

    private int listZones(CommandContext<CommandSourceStack> ctx) {
        reply(ctx, "<white>Zone:</white>");
        for (Zone zone : plugin.zones().all()) {
            ctx.getSource().getSender().sendMessage(Text.mm("<gray>•</gray> <white>" + zone.id() + "</white> <dark_gray>("
                    + zone.name() + ", " + plugin.zones().playersIn(zone.id()).size() + " jucatori)</dark_gray>"));
        }
        return Command.SINGLE_SUCCESS;
    }

    private int stageReply(CommandContext<CommandSourceStack> ctx, String message) {
        reply(ctx, message);
        return message.startsWith("<red>") ? 0 : Command.SINGLE_SUCCESS;
    }

    private List<String> fixtureTargets() {
        List<String> targets = new java.util.ArrayList<>(plugin.fixtures().groups());
        plugin.fixtures().all().forEach(fixture -> targets.add(fixture.id()));
        return targets;
    }

    private int listFixtures(CommandContext<CommandSourceStack> ctx) {
        reply(ctx, "<white>Echipamente:</white> <dark_gray>(" + plugin.fixtures().modelsInfo() + ")</dark_gray>");
        for (Fixture fixture : plugin.fixtures().all()) {
            boolean located = plugin.fixtures().locate(fixture).isPresent();
            ctx.getSource().getSender().sendMessage(Text.mm("<gray>•</gray> <white>" + fixture.id() + "</white> <dark_gray>("
                    + fixture.type().id() + ", ancora " + fixture.anchor() + (located ? "" : " <red>lipsa</red>")
                    + fixture.modelId().map(m -> ", model " + m).orElse("") + ")</dark_gray>"));
        }
        reply(ctx, "<gray>Grupuri: " + String.join(", ", plugin.fixtures().groups()) + "</gray>");
        return Command.SINGLE_SUCCESS;
    }

    /** Test de echipament: actiunea ruleaza pentru toti jucatorii din aceeasi lume (sau toti, din consola). */
    private int triggerFixture(CommandContext<CommandSourceStack> ctx, String pattern) {
        String target = StringArgumentType.getString(ctx, "target");
        String action = StringArgumentType.getString(ctx, "action");
        Collection<? extends Player> viewers = ctx.getSource().getExecutor() instanceof Player player
                ? player.getWorld().getPlayers()
                : plugin.getServer().getOnlinePlayers();
        if (plugin.fixtures().resolve(target).isEmpty()) {
            reply(ctx, "<red>Tinta necunoscuta. Grupuri: " + plugin.fixtures().groups() + "</red>");
            return 0;
        }
        try {
            plugin.fixtures().trigger(List.of(target), pattern, new FixtureAction(action, Map.of(), viewers, 0, 0));
            reply(ctx, "<green>" + target + " → " + action + (pattern.equals("all") ? "" : " (" + pattern + ")") + "</green>");
        } catch (IllegalArgumentException e) {
            reply(ctx, "<red>" + e.getMessage() + "</red>");
        }
        return Command.SINGLE_SUCCESS;
    }

    private int listTracks(CommandContext<CommandSourceStack> ctx) {
        reply(ctx, "<white>Piese:</white>");
        for (Track track : plugin.music().tracks()) {
            ctx.getSource().getSender().sendMessage(Text.mm("<gray>•</gray> <white>" + track.id() + "</white> <dark_gray>("
                    + track.grid().bpm() + " BPM, " + track.sound() + ", sectiuni " + track.grid().sections().keySet() + ")</dark_gray>"));
        }
        return Command.SINGLE_SUCCESS;
    }

    private int progress(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getExecutor() instanceof Player player)) {
            reply(ctx, "<red>Doar pentru jucatori.</red>");
            return 0;
        }
        Instant now = EventClock.now();
        boolean any = false;
        for (Campaign campaign : plugin.campaigns().all()) {
            if (!campaign.isActiveAt(now)) {
                continue;
            }
            any = true;
            boolean done = plugin.campaigns().isCompleted(player.getUniqueId(), campaign.id());
            player.sendMessage(Text.prefixed("<white>" + campaign.name() + "</white>" + (done ? " <green>(completa)</green>" : "")));
            for (Objective objective : campaign.objectives()) {
                int value = plugin.campaigns().progressOf(player.getUniqueId(), campaign.id(), objective.id());
                String mark = value >= objective.amount() ? "<green>✔</green>" : "<gray>○</gray>";
                player.sendMessage(Text.mm("  " + mark + " " + objective.description()
                        + " <dark_gray>" + Math.min(value, objective.amount()) + "/" + objective.amount() + "</dark_gray>"));
            }
        }
        if (!any) {
            reply(ctx, "<gray>Nu exista campanii active acum.</gray>");
        }
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------ utilitare

    private boolean isAdmin(CommandSourceStack source) {
        return source.getSender().hasPermission(ADMIN);
    }

    private static void reply(CommandContext<CommandSourceStack> ctx, String message) {
        ctx.getSource().getSender().sendMessage(Text.prefixed(message));
    }

    private static SuggestionProvider<CommandSourceStack> suggest(Supplier<List<String>> values) {
        return (ctx, builder) -> {
            String typed = builder.getRemainingLowerCase();
            for (String value : values.get()) {
                if (value.toLowerCase().startsWith(typed)) {
                    builder.suggest(value);
                }
            }
            return builder.buildFuture();
        };
    }
}
