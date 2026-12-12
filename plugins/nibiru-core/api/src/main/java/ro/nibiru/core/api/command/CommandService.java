package ro.nibiru.core.api.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;

import java.util.Set;

/**
 * Subcommands under {@code /nebuniru}, built with Paper's Brigadier API:
 *
 * <pre>{@code
 * api.commands().register("events", Commands.literal("events")
 *         .requires(src -> src.getSender().hasPermission("nibiru.events"))
 *         .then(Commands.literal("start").executes(ctx -> { ...; return Command.SINGLE_SUCCESS; })));
 * }</pre>
 *
 * <p>The core builds the {@code /nebuniru} tree whenever Paper (re)loads commands. Register in your module's
 * {@code enable} during server start-up and it shows up immediately. A subcommand registered later (e.g. a plugin
 * loaded by hand) appears after the next {@code /minecraft:reload} or restart. Main thread only.
 */
public interface CommandService {

    /**
     * Registers a subcommand. The literal's name must be a valid id and must not clash with a core subcommand
     * ({@link #reserved()}) or another module's.
     *
     * @param moduleId owner, for {@code /nebuniru modules} and cleanup
     * @throws IllegalArgumentException for an invalid or taken name
     */
    void register(String moduleId, LiteralArgumentBuilder<CommandSourceStack> subcommand);

    /** Removes a subcommand (takes effect on the next command reload). False if unknown. */
    boolean unregister(String literal);

    /** Removes every subcommand a module registered. Called by the core when the module is disabled. */
    void unregisterAll(String moduleId);

    /** Module subcommand names currently registered. */
    Set<String> registered();

    /** Core subcommand names that modules cannot use. */
    Set<String> reserved();
}
