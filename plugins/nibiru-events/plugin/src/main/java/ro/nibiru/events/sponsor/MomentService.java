package ro.nibiru.events.sponsor;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.programme.Body;
import ro.nibiru.events.programme.Fans;
import ro.nibiru.events.programme.ProgrammeService;
import ro.nibiru.events.programme.ProgrammeSpec;
import ro.nibiru.events.programme.Speech;
import ro.nibiru.events.screen.ScreenService;
import ro.nibiru.events.util.Frames;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/**
 * Sponsored moments on the main stage: the host runs on, the brand takes the screens, the crowd plays for points, half a
 * minute later the music goes on. Everything about a brand is in moments.yml and brands.yml.
 */
public final class MomentService implements Listener {

    static final String OWNER = "sponsor";
    private static final int LINE = 60;

    private enum Phase {
        WAIT, RUN_IN, HELLO, PLAY, BYE, RUN_OUT
    }

    private final NibiruEventsPlugin plugin;
    private final ProgrammeService programme;
    private MomentSpec spec;
    private BukkitTask task;
    private Run run;
    private int rotation;
    private long sinceLast;

    public MomentService(NibiruEventsPlugin plugin) {
        this.plugin = plugin;
        this.programme = plugin.programme();
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public void load(File file) {
        if (run != null) run.close();
        Props.removeAll(OWNER);
        try {
            spec = MomentSpec.parse(YamlConfiguration.loadConfiguration(file));
        } catch (RuntimeException e) {
            spec = null;
            plugin.getLogger().severe("moments.yml e gresit, fara momente sponsorizate: " + e.getMessage());
            return;
        }
        spec.moments().values().stream().filter(m -> plugin.brands().get(m.brand()).isEmpty())
                .forEach(m -> plugin.getLogger().warning("Momentul '" + m.id() + "' are un brand care lipseste din brands.yml: " + m.brand()));
        if (task == null) task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 60L, 1L);
        plugin.getLogger().info("Momente sponsorizate: " + spec.moments().size());
    }

    public void shutdown() {
        if (task != null) task.cancel();
        if (run != null) run.close();
    }

    private void tick() {
        if (run != null) {
            try {
                run.tick();
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.WARNING, "Momentul " + run.moment.id() + " s-a oprit", e);
                run.close();
            }
            return;
        }
        if (spec == null || !spec.enabled() || spec.everyTicks() <= 0 || spec.moments().isEmpty() || Bukkit.getCurrentTick() % 20 != 0) return;
        ProgrammeSpec.Stage stage = programme.stage(ProgrammeService.MAIN).orElse(null);
        if (stage == null || programme.audience(stage).size() < spec.minPlayers()) return;
        sinceLast += 20;
        if (sinceLast < spec.everyTicks()) return;
        start(new ArrayList<>(spec.moments().keySet()).get(rotation++ % spec.moments().size()));
    }

    // ------------------------------------------------------------------ /ne moment

    public Collection<String> ids() {
        return spec == null ? List.of() : spec.moments().keySet();
    }

    /** Brands that have a moment, for the reports. */
    public List<String> brands() {
        return spec == null ? List.of() : spec.moments().values().stream().map(MomentSpec.Moment::brand).distinct().toList();
    }

    public boolean running() {
        return run != null;
    }

    public List<String> list() {
        List<String> out = new ArrayList<>();
        if (spec == null) return List.of("<red>moments.yml e gresit; vezi consola.</red>");
        out.add("<white>Momente sponsorizate</white> <gray>(" + (spec.enabled() && spec.everyTicks() > 0 ? "unul la " + spec.everyTicks() / 1200 + " min cu public" : "doar manual") + ")</gray>");
        for (var m : spec.moments().values()) {
            out.add("<gray>" + m.id() + "</gray> <white>" + Text.escape(m.title()) + "</white> <dark_gray>" + m.mechanic() + ", " + m.brand() + "</dark_gray>"
                    + (run != null && run.moment == m ? " <green>acum</green>" : ""));
        }
        return out;
    }

    public String start(String id) {
        if (spec == null) return "<red>moments.yml e gresit; vezi consola.</red>";
        MomentSpec.Moment moment = spec.moments().get(id);
        if (moment == null) return "<red>Moment necunoscut: " + Text.escape(id) + "</red>";
        if (run != null) return "<yellow>Ruleaza deja " + run.moment.id() + ".</yellow>";
        ProgrammeSpec.Stage stage = programme.stage(ProgrammeService.MAIN).orElse(null);
        Location anchor = stage == null ? null : plugin.zones().anchor(stage.anchor()).orElse(null);
        if (anchor == null) return "<red>Scena principala nu are ancora.</red>";
        if (programme.organiserShow()) return "<yellow>Acum e un show de organizator pe scena.</yellow>";
        if (programme.held(ProgrammeService.MAIN)) return "<yellow>Un jucator isi face show-ul pe scena. Incearca dupa el.</yellow>";
        sinceLast = 0;
        run = new Run(moment, stage, anchor);
        return "<green>" + Text.escape(moment.title()) + (programme.on(ProgrammeService.MAIN).isPresent() ? " incepe dupa piesa asta." : " incepe acum.") + "</green>";
    }

    public String stop() {
        if (run == null) return "<yellow>Nu ruleaza niciun moment.</yellow>";
        String id = run.moment.id();
        run.close();
        return "<green>Oprit: " + id + ".</green>";
    }

    @EventHandler
    public void onSwing(PlayerAnimationEvent event) {
        if (run != null && run.mechanic instanceof Photo photo) photo.swung(event.getPlayer());
    }

    // ------------------------------------------------------------------ one moment

    private final class Run implements Mechanic.Floor {

        final MomentSpec.Moment moment;
        final ProgrammeSpec.Stage stage;
        final Location anchor;
        final String brandName;
        final String color;
        final Mechanic mechanic;
        final Speech speech;
        final BossBar bar;
        final Set<Player> barViewers = new HashSet<>();
        final Set<UUID> present = new HashSet<>();
        final List<String> lines = new ArrayList<>();
        Phase phase = Phase.WAIT;
        int tick;
        Body host;
        Location at;
        Location goal;
        int slide;

        Run(MomentSpec.Moment moment, ProgrammeSpec.Stage stage, Location anchor) {
            this.moment = moment;
            this.stage = stage;
            this.anchor = anchor;
            brandName = plugin.brands().get(moment.brand()).map(b -> b.name()).orElse(moment.brand());
            color = plugin.brands().get(moment.brand()).map(b -> b.color()).filter(c -> c.matches("#[0-9a-fA-F]{6}")).orElse("#ff5fb0");
            mechanic = Mechanic.of(moment, this);
            speech = new Speech(spec.host().name(), spec.host().color(), stage.scale());
            bar = BossBar.bossBar(Text.mm("<" + color + "><b>" + Text.escape(brandName) + "</b> <white>" + Text.escape(moment.title())), 1,
                    BossBar.Color.WHITE, BossBar.Overlay.PROGRESS);
            programme.hold(ProgrammeService.MAIN, true);
            programme.on(ProgrammeService.MAIN).ifPresent(p -> p.pause());
        }

        private void enter(Phase next) {
            phase = next;
            tick = 0;
        }

        void tick() {
            if (programme.organiserShow()) {
                close();
                return;
            }
            tick++;
            speech.tick(goal == null ? null : at);
            if (phase != Phase.WAIT) {
                if (Bukkit.getCurrentTick() % 20 == 0) audienceTick();
                walk();
            }
            switch (phase) {
                case WAIT -> {
                    var act = programme.on(ProgrammeService.MAIN);
                    if (act.isEmpty() || act.get().paused()) runIn();
                    else act.get().pause();
                    if (tick > 150 * 20) close(); // the act left or something else is wrong
                }
                case RUN_IN -> {
                    if (goal == null) {
                        host.once("wave");
                        lines.addAll(moment.hello());
                        enter(Phase.HELLO);
                    }
                }
                case HELLO -> {
                    if (talkedOut()) play();
                }
                case PLAY -> {
                    if (tick % 120 == 0) screens();
                    bar.progress(Math.clamp(1 - tick / (float) moment.length(), 0, 1));
                    mechanic.tick(tick - 1);
                    if (tick >= moment.length()) result();
                }
                case BYE -> {
                    if (talkedOut()) {
                        goal = Frames.offset(anchor, spec.host().enter());
                        host.loop("walk", 180);
                        enter(Phase.RUN_OUT);
                    }
                }
                case RUN_OUT -> {
                    if (goal == null) close();
                }
            }
        }

        private boolean talkedOut() {
            if (speech.talking()) return false;
            if (lines.isEmpty()) return true;
            speech.say(at, lines.removeFirst(), LINE, audience());
            return false;
        }

        private void runIn() {
            at = Frames.offset(anchor, spec.host().enter());
            goal = Frames.offset(anchor, spec.host().mark());
            host = Body.create(plugin, spec.host().model(), spec.host().skin(), stage.scale(), at, plugin.getLogger());
            host.audience(Props.playersNear(at, 96));
            host.loop("walk", 180);
            enter(Phase.RUN_IN);
            screens();
            brandLights();
            audienceTick();
            for (Player p : audience()) p.playSound(p.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_CHIME, 1, 1.2f);
            plugin.analytics().track("sponsor.start", Map.of("brand", moment.brand(), "moment", moment.id(), "jucatori", audience().size()));
        }

        private void walk() {
            if (goal == null) return;
            Vector way = goal.toVector().subtract(at.toVector());
            double speed = 6.0 / 20;
            if (way.length() <= speed) {
                at = goal.clone();
                at.setYaw(anchor.getYaw());
                goal = null;
                host.loop("talk", 120);
            } else {
                at.add(way.clone().normalize().multiply(speed));
                at.setDirection(way.setY(0));
            }
            host.move(at);
        }

        private void play() {
            enter(Phase.PLAY);
            host.loop("hype", 120);
            var title = net.kyori.adventure.title.Title.title(Text.mm("<" + color + "><b>" + Text.escape(moment.call())), Text.mm("<white>" + Text.escape(brandName)),
                    net.kyori.adventure.title.Title.Times.times(java.time.Duration.ofMillis(150), java.time.Duration.ofMillis(1500), java.time.Duration.ofMillis(300)));
            if (!moment.mechanic().equals("photo")) audience().forEach(p -> p.showTitle(title));
            screens();
        }

        private void result() {
            mechanic.clean();
            host.loop("talk", 120);
            int total = 0;
            int given = 0;
            List<String> names = new ArrayList<>();
            var ranking = mechanic.catches.entrySet().stream().sorted(Map.Entry.<UUID, Integer>comparingByValue().reversed()).toList();
            for (var e : ranking) {
                total += e.getValue();
                Player p = Bukkit.getPlayer(e.getKey());
                if (p == null) continue;
                names.add(p.getName());
                int points = moment.points(e.getValue());
                int got = points > 0 ? plugin.points().award(p, points, "sponsor:" + moment.id(), moment.title() + ", " + brandName) : 0;
                given += got;
                plugin.analytics().track("sponsor.participare", p.getUniqueId(), Map.of("brand", moment.brand(), "moment", moment.id(), "prinse", e.getValue(), "puncte", got));
            }
            plugin.analytics().track("sponsor.final", Map.of("brand", moment.brand(), "moment", moment.id(), "jucatori", present.size(),
                    "participanti", ranking.size(), "prinse", total, "puncte", given, "secunde", moment.length() / 20));
            if (!names.isEmpty()) {
                String shown = String.join("\n", names.subList(0, Math.min(3, names.size())));
                takeOver(Map.of("type", "text", "text", (moment.mechanic().equals("photo") ? "In poza\n" : "Cei mai rapizi\n") + shown, "color", color, "duration", "9s"));
            }
            lines.clear();
            lines.add(names.isEmpty() ? "N-a prins nimeni nimic? Mai venim noi!" : "Cel mai tare: " + names.getFirst() + "!");
            lines.addAll(moment.bye());
            enter(Phase.BYE);
        }

        void close() {
            if (run == this) run = null;
            mechanic.clean();
            speech.silence();
            if (host != null) host.remove();
            barViewers.forEach(p -> p.hideBossBar(bar));
            barViewers.clear();
            programme.hold(ProgrammeService.MAIN, false);
            if (host != null) programme.dark(stage);
            programme.on(ProgrammeService.MAIN).ifPresentOrElse(p -> {
                p.posterNow();
                p.resume();
            }, () -> {
                if (host != null) takeOver(Map.of("type", "color", "color", "#120a1f", "duration", "1s"));
            });
        }

        private void audienceTick() {
            List<Player> now = audience();
            now.forEach(p -> present.add(p.getUniqueId()));
            host.audience(Props.playersNear(at, 96));
            barViewers.removeIf(p -> {
                boolean gone = !now.contains(p);
                if (gone) p.hideBossBar(bar);
                return gone;
            });
            for (Player p : now) if (barViewers.add(p)) p.showBossBar(bar);
        }

        private void screens() {
            boolean brand = moment.slides().isEmpty() || slide % (moment.slides().size() + 1) == 0;
            takeOver(brand ? Map.of("type", "brand", "brand", moment.brand(), "tagline", moment.tagline(), "duration", "30s")
                    : Map.of("type", "image", "file", moment.slides().get(slide % (moment.slides().size() + 1) - 1), "duration", "30s"));
            slide++;
        }

        private void takeOver(Map<String, Object> params) {
            var picture = ScreenService.slide(params);
            stage.screens().forEach(id -> plugin.screens().takeOver(id, picture));
        }

        private void brandLights() {
            programme.light(stage, List.of(
                    new ProgrammeSpec.Light(List.of("act-wash"), "on", Map.of("color", color)),
                    new ProgrammeSpec.Light(List.of("act-heads"), "sweep", Map.of("color", color, "from-yaw", -25, "to-yaw", 25, "period", "5s", "duration", "40s"))), audience());
        }

        // ---------------------------------------------------------- what the mechanics use

        @Override
        public List<Player> audience() {
            return programme.audience(stage);
        }

        @Override
        public Location spot(double from, double to) {
            List<Player> audience = audience();
            var random = ThreadLocalRandom.current();
            for (int i = 0; i < 8; i++) {
                Location center;
                if (audience.isEmpty() || random.nextInt(4) == 0 && !stage.crowd().isEmpty()) {
                    var b = stage.crowd().get(random.nextInt(stage.crowd().size()));
                    center = Frames.offset(anchor, random.nextDouble(b.right0(), b.right1()), stage.crowdUp(), random.nextDouble(b.forward0(), b.forward1()));
                } else {
                    double a = random.nextDouble(Math.PI * 2);
                    double d = random.nextDouble(from, to);
                    center = audience.get(random.nextInt(audience.size())).getLocation().add(Math.cos(a) * d, 0, Math.sin(a) * d);
                }
                Location ground = Fans.ground(center);
                // Only the floor of the plaza, never the deck or the pit in front of it.
                if (ground != null && Math.abs(ground.getY() - anchor.getY() - stage.crowdUp()) < 2.5) return ground;
            }
            return null;
        }

        @Override
        public Location hands() {
            return at.clone().add(0, 1.4 * stage.scale(), 0);
        }

        @Override
        public void hostDoes(String movement) {
            if (movement.equals("wave")) host.once("wave");
            else host.loop(movement, 120);
        }

        @Override
        public void flash() {
            programme.light(stage, List.of(new ProgrammeSpec.Light(List.of("act-flash"), "flash", Map.of("color", "white", "time", "0.3s"))), audience());
        }
    }
}
