package ro.nibiru.events.show;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Logger;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.sound.SoundStop;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import ro.nibiru.events.api.fx.EffectContext;
import ro.nibiru.events.api.fx.EffectService;
import ro.nibiru.events.api.show.Cue;
import ro.nibiru.events.api.show.ShowContext;
import ro.nibiru.events.util.Durations;
import ro.nibiru.events.util.Text;

/**
 * Tipurile de cue cu care vine core-ul. Lista completa si parametrii: docs/SHOW-ENGINE.md.
 */
public final class BuiltinCues {

    /** Parametri ai cue-ului {@code fx} care nu sunt trimisi mai departe efectului. */
    private static final Set<String> FX_OWN_PARAMS = Set.of("effect", "anchor", "anchors", "always");

    private BuiltinCues() {
    }

    public static void registerAll(SimpleShowService shows, EffectService effects, Logger logger) {
        shows.registerCueHandler("fx", (cue, ctx) -> fx(cue, ctx, effects, logger));
        shows.registerCueHandler("title", BuiltinCues::title);
        shows.registerCueHandler("actionbar", BuiltinCues::actionbar);
        shows.registerCueHandler("message", BuiltinCues::message);
        shows.registerCueHandler("sound", (cue, ctx) -> sound(cue, ctx, logger));
        shows.registerCueHandler("stopsound", BuiltinCues::stopSound);
        shows.registerCueHandler("teleport", (cue, ctx) -> teleport(cue, ctx, logger));
        shows.registerCueHandler("time", BuiltinCues::time);
        shows.registerCueHandler("command", BuiltinCues::command);
    }

    /** {@code fx}: ruleaza un efect la una sau mai multe ancore. */
    private static void fx(Cue cue, ShowContext ctx, EffectService effects, Logger logger) {
        String effectId = cue.requireString("effect");
        Map<String, Object> params = new LinkedHashMap<>();
        cue.params().forEach((key, value) -> {
            if (!FX_OWN_PARAMS.contains(key)) {
                params.put(key, value);
            }
        });
        List<? extends Player> viewers = List.copyOf(ctx.audience().players());
        for (String anchorId : anchors(cue)) {
            Optional<Location> anchor = ctx.anchor(anchorId);
            if (anchor.isEmpty()) {
                logger.warning("Cue fx: ancora '" + anchorId + "' nu exista (show " + ctx.playback().show().id() + ")");
                continue;
            }
            effects.play(effectId, new EffectContext(anchor.get(), viewers, params));
        }
    }

    /** {@code title}: titlu + subtitlu pe ecran. Parametri: title, subtitle, fade-in, stay, fade-out. */
    private static void title(Cue cue, ShowContext ctx) {
        Title title = Title.title(
                Text.mm(cue.string("title").orElse("")),
                Text.mm(cue.string("subtitle").orElse("")),
                Title.Times.times(
                        Durations.toDuration(cue.string("fade-in").orElse("0.5s")),
                        Durations.toDuration(cue.string("stay").orElse("3s")),
                        Durations.toDuration(cue.string("fade-out").orElse("0.5s"))));
        ctx.audience().players().forEach(player -> player.showTitle(title));
    }

    /** {@code actionbar}: text deasupra hotbar-ului. Parametru: text. */
    private static void actionbar(Cue cue, ShowContext ctx) {
        String text = cue.requireString("text");
        ctx.audience().players().forEach(player -> player.sendActionBar(Text.mm(text, player)));
    }

    /** {@code message}: mesaj in chat. Parametru: text ({@code <player>} = numele jucatorului). */
    private static void message(Cue cue, ShowContext ctx) {
        String text = cue.requireString("text");
        ctx.audience().players().forEach(player -> player.sendMessage(Text.mm(text, player)));
    }

    /**
     * {@code sound}: sunet sau muzica din resource pack. Parametri: sound (ex. {@code nibiru:show.demo_track}),
     * volume, pitch, source (master/music/record/ambient...), anchor (optional; fara ancora se aude "in casti").
     */
    private static void sound(Cue cue, ShowContext ctx, Logger logger) {
        Sound.Source source = soundSource(cue.string("source").orElse("record"));
        Sound sound = Sound.sound(Key.key(cue.requireString("sound")), source,
                (float) cue.number("volume", 1), (float) cue.number("pitch", 1));
        Optional<String> anchorId = cue.string("anchor");
        if (anchorId.isPresent()) {
            Optional<Location> anchor = ctx.anchor(anchorId.get());
            if (anchor.isEmpty()) {
                logger.warning("Cue sound: ancora '" + anchorId.get() + "' nu exista");
                return;
            }
            Location at = anchor.get();
            ctx.audience().players().forEach(player -> player.playSound(sound, at.getX(), at.getY(), at.getZ()));
        } else {
            ctx.audience().players().forEach(player -> player.playSound(sound, Sound.Emitter.self()));
        }
    }

    /** {@code stopsound}: opreste un sunet (parametru sound) sau toate sunetele. */
    private static void stopSound(Cue cue, ShowContext ctx) {
        SoundStop stop = cue.string("sound")
                .map(key -> SoundStop.named(Key.key(key)))
                .orElse(SoundStop.all());
        ctx.audience().players().forEach(player -> player.stopSound(stop));
    }

    /**
     * {@code teleport}: muta publicul intr-o alta scena (ca la concertele din Fortnite).
     * Parametri: anchor, spread (raza de imprastiere, implicit 3). Recomandat cu {@code always: true}.
     */
    private static void teleport(Cue cue, ShowContext ctx, Logger logger) {
        String anchorId = cue.requireString("anchor");
        Optional<Location> anchor = ctx.anchor(anchorId);
        if (anchor.isEmpty()) {
            logger.warning("Cue teleport: ancora '" + anchorId + "' nu exista");
            return;
        }
        double spread = cue.number("spread", 3);
        for (Player player : List.copyOf(ctx.audience().players())) {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            Location target = anchor.get().add(
                    spread > 0 ? random.nextDouble(-spread, spread) : 0,
                    0,
                    spread > 0 ? random.nextDouble(-spread, spread) : 0);
            player.teleportAsync(target);
        }
    }

    /**
     * {@code time}: ora din cer, doar pentru public (lumea ramane neatinsa).
     * Parametri: value (tick-uri: 6000 = pranz, 18000 = miezul noptii) sau reset: true.
     */
    private static void time(Cue cue, ShowContext ctx) {
        boolean reset = Boolean.parseBoolean(cue.string("reset").orElse("false"));
        long value = (long) cue.number("value", 18000);
        ctx.audience().players().forEach(player -> {
            if (reset) {
                player.resetPlayerTime();
            } else {
                player.setPlayerTime(value, false);
            }
        });
    }

    /**
     * {@code command}: comanda de consola, pentru integrari cu alte pluginuri.
     * Daca contine {@code {player}}, ruleaza o data pentru fiecare jucator din public.
     */
    private static void command(Cue cue, ShowContext ctx) {
        String command = cue.requireString("command");
        if (command.contains("{player}")) {
            for (Player player : List.copyOf(ctx.audience().players())) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command.replace("{player}", player.getName()));
            }
        } else {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
        }
    }

    private static List<String> anchors(Cue cue) {
        List<String> many = cue.strings("anchors");
        return many.isEmpty() ? cue.strings("anchor") : many;
    }

    private static Sound.Source soundSource(String name) {
        try {
            return Sound.Source.valueOf(name.toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Sound.Source.RECORD;
        }
    }
}
