package ro.nibiru.events.openstage;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.sound.SoundStop;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.api.music.BeatGrid;
import ro.nibiru.events.arena.LightShow;
import ro.nibiru.events.api.music.Track;
import ro.nibiru.events.programme.Fans;
import ro.nibiru.events.programme.ProgrammeService;
import ro.nibiru.events.programme.ProgrammeSpec;
import ro.nibiru.events.screen.ScreenService;
import ro.nibiru.events.sponsor.Presenter;
import ro.nibiru.events.stage.AccessZones;
import ro.nibiru.events.util.Frames;
import ro.nibiru.events.util.Text;

/** One player's turn on the main stage, from the call to the way out. Whatever ends it, {@link #close} leaves nothing behind. */
final class PlayerShow {

    enum Phase {
        CALL, INTRO, PLAY, SCORE, OUT, DONE
    }

    private static final int LINE = 60;

    final Player player;
    final Ticket ticket;
    private final NibiruEventsPlugin plugin;
    private final OpenStageService service;
    private final ShowSpec spec;
    private final ProgrammeSpec.Stage stage;
    private final Location anchor;
    private final Track track;
    private final String name;

    private Phase phase = Phase.CALL;
    private int tick;
    private boolean dressed;
    private Presenter host;
    private Fans fans;
    private final List<String> lines = new ArrayList<>();

    private long startedAt;
    private final BeatJudge judge;
    private final ShowScore score = new ShowScore();
    private final Set<UUID> heard = new HashSet<>();
    private final Map<String, Integer> variant = new HashMap<>();
    private Riser riser;
    private LightShow lights;                            // drawn from the playlist when the song starts
    private long gridBeat = -1;
    private final Set<UUID> night = new HashSet<>();     // whose sky the light show darkened
    private final Map<UUID, Integer> cheered = new HashMap<>();
    private String section = "";
    private long lastBeat = -1;
    private String praise = "";
    private int notes;
    private int lastClick = -1;
    private int leaveAsked = -1000;
    private int wild;
    private final BossBar bar = BossBar.bossBar(Text.mm(""), 0, BossBar.Color.PINK, BossBar.Overlay.NOTCHED_10);
    private final Set<Player> barViewers = new HashSet<>();

    PlayerShow(NibiruEventsPlugin plugin, OpenStageService service, ShowSpec spec, ProgrammeSpec.Stage stage, Location anchor, Player player, Ticket ticket, Track track) {
        this.plugin = plugin;
        this.service = service;
        this.spec = spec;
        this.stage = stage;
        this.anchor = anchor;
        this.player = player;
        this.ticket = ticket;
        this.track = track;
        name = Text.escape(player.getName());
        judge = new BeatJudge(track.grid().beatMillis());
        plugin.programme().hold(ProgrammeService.MAIN, true);
        AccessZones.pass(player, true);
        title("<#ffd05a><b>E RANDUL TAU!", "<white>Urca pe scena Arena A", 3000);
        player.playSound(player.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_BELL, 1, 1.2f);
        player.sendMessage(Text.prefixed("<white>Scena e a ta! Click dreapta pe <#ffd05a>Paza scenei</#ffd05a>, la capatul podului, si urci pe pod. Te asteptam "
                + spec.callTicks() / 20 + " de secunde."));
        poster("URMEAZA", "15s");
    }

    Phase phase() {
        return phase;
    }

    /** The player has the kit in their hands: nothing in their inventory is theirs. */
    boolean dressed() {
        return dressed;
    }

    private void enter(Phase next) {
        phase = next;
        tick = 0;
    }

    // ------------------------------------------------------------------ every tick

    void tick() {
        tick++;
        if (host != null) {
            host.tick();
            if (tick % 20 == 0) host.seen();
        }
        switch (phase) {
            case CALL -> call();
            case INTRO -> {
                stayOnDeck();
                if (host.arrived() && !host.talking() && !speak()) play();
            }
            case PLAY -> {
                stayOnDeck();
                if (riser != null) riser.tick();
                if (phase == Phase.PLAY) song();
            }
            case SCORE -> {
                if (host.arrived() && !host.talking() && !speak()) bowOut();
            }
            case OUT -> {
                if (host != null && host.arrived()) {
                    host.remove();
                    host = null;
                }
                if (host == null && fans.isEmpty() || tick > 240) close(null);
            }
            case DONE -> {
            }
        }
        if (phase == Phase.INTRO || phase == Phase.SCORE || phase == Phase.OUT) fans.tick(Double.NaN, 0);
    }

    private void call() {
        // A spectator is a camera (a zone's welcome tour, an open menu), not somebody who arrived.
        if (player.getGameMode() != org.bukkit.GameMode.SPECTATOR && onDeck(player.getLocation())) {
            intro();
            return;
        }
        int left = spec.callTicks() - tick;
        if (left <= 0) {
            player.sendMessage(Text.prefixed("<yellow>Nu ai ajuns la timp pe scena. Urmeaza altcineva.</yellow>"));
            close("a intarziat");
            return;
        }
        // Bought at the stage pass and still standing there: up the bridge at once.
        if (tick == 40 && spec.board() != null && player.getLocation().distanceSquared(board()) < 14 * 14) climb();
        if (tick % 20 == 0) {
            boolean up = spec.board() != null && onBridge(player.getLocation());
            player.sendActionBar(Text.mm("<#ffd05a>" + left / 20 + " s</#ffd05a> <white>" + (up ? "Mergi pe pod pana pe scena!"
                    : "Click dreapta pe Paza scenei, la capatul podului")));
        }
        if (tick % 280 == 0) poster("URMEAZA", "15s");
    }

    /** A click on the stage pass, or {@code /scena urca}: up on the end of the bridge (the B-stage), facing the stage; else to the wings. */
    void climb() {
        if (phase != Phase.CALL) return;
        player.leaveVehicle();
        Location to;
        if (spec.board() != null) {
            to = board();
        } else {
            to = Frames.offset(anchor, stage.enter().size() > 1 ? stage.enter().get(1) : stage.mark("front"));
            to.setYaw(anchor.getYaw());
        }
        if (player.teleport(to)) player.setFallDistance(0);
        player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.6f);
    }

    /** The end of the bridge, looking at the stage. */
    private Location board() {
        Location at = Frames.offset(anchor, spec.board());
        at.setYaw(anchor.getYaw() + 180);
        at.setPitch(0);
        return at;
    }

    /** On the bridge between its end and the deck. */
    private boolean onBridge(Location at) {
        Vector d = at.toVector().subtract(anchor.toVector());
        double right = d.dot(Frames.right(anchor.getYaw()));
        double forward = d.dot(Frames.forward(anchor.getYaw()));
        return Math.abs(right - spec.board()[0]) < 6 && forward > spec.deck()[3] - 1 && forward < spec.board()[2] + 4 && d.getY() > -1;
    }

    private boolean onDeck(Location at) {
        if (at.getWorld() != anchor.getWorld()) return false;
        Vector d = at.toVector().subtract(anchor.toVector());
        double right = d.dot(Frames.right(anchor.getYaw()));
        double forward = d.dot(Frames.forward(anchor.getYaw()));
        double[] deck = spec.deck();
        return right >= deck[0] && right <= deck[1] && forward >= deck[2] && forward <= deck[3] && d.getY() > -0.6 && d.getY() < 9;
    }

    /** Where the player plays: the mark, or the step above it. */
    private Location spot() {
        return mark().add(0, ticket.instrument().rise(), 0);
    }

    private Location mark() {
        return Frames.offset(anchor, stage.mark(ticket.instrument().mark()));
    }

    /** A dive into the crowd ends back on the mark; somebody who went somewhere else altogether gave up the stage. */
    private void stayOnDeck() {
        Location at = player.getLocation();
        if (onDeck(at)) return;
        if (at.getWorld() != anchor.getWorld() || at.distanceSquared(anchor) > 60 * 60) {
            player.sendMessage(Text.prefixed("<yellow>Ai plecat de pe scena, show-ul s-a oprit.</yellow>"));
            close(null);
            return;
        }
        Location mark = spot();
        mark.setYaw(at.getYaw());
        mark.setPitch(at.getPitch());
        player.leaveVehicle();
        if (player.teleport(mark)) player.setFallDistance(0);
    }

    // ------------------------------------------------------------------ the introduction

    private void intro() {
        host = plugin.moments().presenter(stage, anchor).orElse(null);
        if (host == null || !service.wardrobe().store(player)) {
            player.sendMessage(Text.prefixed("<red>Scena nu e gata acum. Iti dam punctele inapoi.</red>"));
            close("scena nu e gata");
            return;
        }
        dressed = true;
        if (player.isFlying()) player.setFlying(false);
        ShowKit.give(player, spec, ticket.instrument());
        fans = plugin.programme().crowd(stage, anchor, mark(), spec.fansHold(), ticket.order().hashCode());
        words("intro", 0);
        light(spec.look("intro"));
        poster("LIVE", "40s");
        title("<#ff5fb0><b>Click pe bataie", "<white>Sloturile 2-8: efecte si miscari", 5000);
        var text = Text.mm("<white>Pe scena urca <#ffd05a><b>" + name + "</b></#ffd05a>! Loveste aerul ca sa strigi.");
        for (Player p : audience()) if (p != player) p.sendActionBar(text);
        enter(Phase.INTRO);
    }

    private void words(String key, int points) {
        lines.clear();
        for (String line : spec.words().getOrDefault(key, List.of())) {
            lines.add(line.replace("{name}", player.getName()).replace("{song}", track.name()).replace("{score}", String.valueOf(points)));
        }
    }

    private boolean speak() {
        if (lines.isEmpty()) return false;
        host.say(lines.removeFirst(), LINE, audience());
        return true;
    }

    // ------------------------------------------------------------------ the song

    private void play() {
        enter(Phase.PLAY);
        Location mark = spot();
        int rise = ticket.instrument().rise();
        if (rise > 0) riser = new Riser(player, mark(), rise);
        if (rise > 0 || player.getLocation().distanceSquared(mark) > 36) player.teleport(mark);
        host.leave();
        fans.cheer();
        startedAt = System.nanoTime();
        audience().forEach(this::hear);
        poster("LIVE", "8s");
        lights = plugin.arena() == null ? null : plugin.arena().nextLightShow();
        if (lights != null) {
            player.sendMessage(Text.prefixed("<gray>Show de lumini: <#43e0ff>" + Text.escape(lights.name()) + "</#43e0ff>"));
            audience().forEach(this::sky);
        }
        for (Player p : audience()) if (p != player) p.sendActionBar(Text.mm("<white>Click in aer ca sa aplauzi pentru <#ffd05a>" + Text.escape(player.getName()) + "</#ffd05a>!"));
    }

    private void hear(Player listener) {
        heard.add(listener.getUniqueId());
        plugin.zones().anchor(stage.speaker()).ifPresent(from -> listener.playSound(
                Sound.sound(Key.key(track.sound()), Sound.Source.RECORD, (float) stage.volume(), 1), from.getX(), from.getY(), from.getZ()));
    }

    private double millis() {
        return (System.nanoTime() - startedAt) / 1e6 - track.grid().offsetMillis();
    }

    /** Where in the song the player was when they clicked: they hear everything a ping late, and we hear them one later. */
    private double playerMillis() {
        return millis() - player.getPing() - 25;
    }

    private void song() {
        double now = millis();
        if (now >= track.lengthMillis()) {
            finish();
            return;
        }
        if (host != null && host.arrived()) {
            host.remove();
            host = null;
        }
        BeatGrid grid = track.grid();
        String part = part(grid.sections(), (int) Math.floor(now / grid.barMillis()) + 1);
        if (!part.equals(section)) {
            section = part;
            light(lights != null ? lights.look(section) : spec.look(section));
            if (section.startsWith("hook") || section.startsWith("drop")) fans.cheer();
        }
        long onGrid = (long) Math.floor(now / grid.beatMillis());
        if (lights != null && onGrid != gridBeat && onGrid >= 0) {
            gridBeat = onGrid;
            pulses(onGrid, grid.beatMillis());
        }
        double beats = now / judge.beatMillis();
        fans.tick(beats, score.meter() / 100);
        // Half a trip early, so the dot lights up on the player's screen on the beat.
        long beat = (long) Math.floor((now + player.getPing() / 2.0 + 25) / judge.beatMillis());
        if (beat != lastBeat) {
            lastBeat = beat;
            dots((int) (beat % 4));
        }
        if (tick % 20 == 0) second(now);
    }

    /** The beat pulses of the light show: on the song's grid, so they land on the beat for every song of the playlist. */
    private void pulses(long beat, double beatMillis) {
        for (LightShow.Pulse pulse : lights.pulses()) {
            if (!pulse.fires(section, beat)) continue;
            int step = (int) ((beat - pulse.offset()) / pulse.every());
            String color = pulse.color(step);
            List<ProgrammeSpec.Light> rows = color == null ? pulse.lights() : pulse.lights().stream().map(l -> {
                Map<String, Object> params = new java.util.LinkedHashMap<>(l.params());
                params.put("color", color);
                return new ProgrammeSpec.Light(l.targets(), l.action(), params);
            }).toList();
            if (!rows.isEmpty()) plugin.programme().light(stage, rows, audience(), beatMillis, step);
            if (!pulse.preset().isBlank()) {
                try {
                    plugin.fixtures().presets().play(plugin.fixtures(), pulse.preset(), audience(), beatMillis, step, 0);
                } catch (IllegalArgumentException e) {
                    plugin.getLogger().warning("Show-ul de lumini " + lights.id() + ": " + e.getMessage());
                }
            }
            if (!pulse.screen().isEmpty()) {
                Map<String, Object> slide = new java.util.LinkedHashMap<>(pulse.screen());
                slide.replaceAll((k, v) -> v instanceof String text ? text.replace("{name}", player.getName()) : v);
                screens(slide);
            }
        }
    }

    /** Night for this viewer, if the light show wants it; who comes later gets it too. */
    private void sky(Player viewer) {
        if (lights != null && lights.night() && night.add(viewer.getUniqueId())) viewer.setPlayerTime(18000, false);
    }

    /** The sky back as the server has it. */
    private void day() {
        night.stream().map(Bukkit::getPlayer).filter(java.util.Objects::nonNull).forEach(Player::resetPlayerTime);
        night.clear();
    }

    private static String part(Map<String, Integer> sections, int bar) {
        return sections.entrySet().stream().filter(e -> e.getValue() <= bar).max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("");
    }

    private void dots(int beat) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < 4; i++) text.append(i == beat ? "<#ffd05a>⬤ " : "<dark_gray>⬤ ");
        player.sendActionBar(Text.mm(text + praise));
    }

    private void second(double now) {
        score.second();
        double left = (track.lengthMillis() - now) / 1000;
        player.sendExperienceChange((float) Math.clamp(left * 1000 / track.lengthMillis(), 0, 1), (int) Math.ceil(left));
        bar.progress((float) (score.meter() / 100));
        bar.name(Text.mm("<#ffd05a><b>" + name + "</b></#ffd05a> <white>" + Text.escape(track.name()) + "</white> <gray>Publicul: " + mood(score.meter())));
        Set<Player> here = new HashSet<>(audience());
        barViewers.removeIf(p -> {
            boolean gone = !here.contains(p);
            if (gone) ro.nibiru.events.points.PointsHud.hide(p, bar);
            return gone;
        });
        here.forEach(p -> {
            if (barViewers.add(p)) ro.nibiru.events.points.PointsHud.show(p, bar);
            sky(p);
        });
        int level = score.meter() >= 90 ? 2 : score.meter() >= 60 ? 1 : 0;
        if (level > wild) {
            fans.cheer();
            here.forEach(p -> p.playSound(p.getLocation(), org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, 0.5f, 1.4f));
        }
        wild = level;
        if (level == 2 && tick % 60 == 0) fans.cheer();
        // A sound cannot start in the middle: whoever comes late gets the song from the top, on the beat.
        if (track.lengthMillis() - now > 8000) {
            long wait = Math.max(1, Math.round((track.grid().barMillis() - now % track.grid().barMillis()) / 50));
            for (Player p : here) if (heard.add(p.getUniqueId())) Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (phase == Phase.PLAY && p.isOnline()) hear(p);
            }, wait);
        }
    }

    private static String mood(double meter) {
        return meter >= 90 ? "in delir" : meter >= 60 ? "fierbe" : meter >= 35 ? "danseaza" : meter >= 15 ? "se uita" : "cauta racoritoare";
    }

    // ------------------------------------------------------------------ what the player does

    void use(int slot) {
        if (Bukkit.getCurrentTick() - lastClick < 2) return; // one click can arrive as two events
        lastClick = Bukkit.getCurrentTick();
        if (slot == ShowKit.LEAVE) {
            if (lastClick - leaveAsked < 60) {
                if (phase == Phase.PLAY) finish();
                return;
            }
            leaveAsked = lastClick;
            player.sendActionBar(Text.mm("<yellow>Inca un click si cobori de pe scena."));
            return;
        }
        if (phase != Phase.PLAY) return;
        double at = playerMillis();
        if (slot == ShowKit.PLAY) {
            note(at);
        } else if (slot == ShowKit.POSE && !spec.poses().isEmpty()) {
            if (ready(slot, 30)) pose(judge.onBeat(at));
        } else if (slot - 1 < spec.tools().size()) {
            ShowSpec.Tool tool = spec.tools().get(slot - 1);
            if (ready(slot, tool.cooldown())) tool(tool, judge.onBeat(at));
        }
    }

    private boolean ready(int slot, int cooldown) {
        ItemStack stack = player.getInventory().getItem(slot);
        if (stack == null || player.hasCooldown(stack)) return false;
        player.setCooldown(stack, cooldown);
        return true;
    }

    private void note(double at) {
        BeatJudge.Hit hit = judge.judge(at);
        if (hit == BeatJudge.Hit.IGNORED) return;
        score.note(hit);
        praise = switch (hit) {
            case PERFECT -> "<#43e0ff><b>PERFECT</b>";
            case GOOD -> "<green>BUN";
            default -> "<gray>pe langa";
        } + (score.streak() > 2 ? " <white>x" + score.streak() : "");
        dots((int) (lastBeat % 4));
        if (hit == BeatJudge.Hit.MISS) return;
        // Walks up and down the scale, a little different every time, so a streak sounds like a solo.
        int step = Math.abs((notes++ + ThreadLocalRandom.current().nextInt(3)) % 14 - 7);
        float pitch = ticket.instrument().tuned() ? ticket.song().pitch(step + 2) : 1;
        Location head = player.getLocation().add(0, 2.3, 0);
        for (Player p : audience()) {
            p.playSound(Sound.sound(Key.key(ticket.instrument().sound()), Sound.Source.RECORD, 2.5f, pitch), head.getX(), head.getY(), head.getZ());
            p.spawnParticle(Particle.NOTE, head, 0, step / 8.0, 0, 0, 1);
        }
    }

    private void tool(ShowSpec.Tool tool, boolean onBeat) {
        int n = variant.merge(tool.id(), 1, Integer::sum) - 1;
        if (tool.screens().isEmpty()) {
            light(tool.variants().get(n % tool.variants().size()));
        } else {
            Map<String, Object> slide = new LinkedHashMap<>();
            tool.screens().get(n % tool.screens().size()).forEach((k, v) -> slide.put(String.valueOf(k), v instanceof String t ? t.replace("{name}", player.getName()) : v));
            slide.putIfAbsent("duration", "6s");
            screens(slide);
        }
        effect(tool.id(), tool.name(), onBeat);
    }

    private void effect(String kind, String label, boolean onBeat) {
        score.effect(kind, onBeat);
        praise = (onBeat ? "<#ffd05a><b>" : "<white>") + Text.escape(label) + (onBeat ? " pe bataie!</b>" : "");
        dots((int) (lastBeat % 4));
    }

    private void pose(boolean onBeat) {
        String pose = spec.poses().get((variant.merge("pose", 1, Integer::sum) - 1) % spec.poses().size());
        Vector ahead = player.getLocation().getDirection().setY(0);
        switch (pose) {
            case "jump" -> player.setVelocity(new Vector(0, 0.62, 0));
            case "spin" -> player.startRiptideAttack(18, 0, new ItemStack(Material.STICK));
            case "slide" -> player.setVelocity(ahead.lengthSquared() < 0.01 ? new Vector(0, 0.2, 0) : ahead.normalize().multiply(0.9).setY(0.12));
            default -> {
                player.setPose(Pose.SNEAKING, true);
                Bukkit.getScheduler().runTaskLater(plugin, () -> player.setPose(Pose.STANDING, false), 16L);
            }
        }
        player.swingMainHand();
        effect("pose", switch (pose) {
            case "jump" -> "Saritura";
            case "spin" -> "Piruleta";
            case "slide" -> "Alunecare";
            default -> "Plecaciune";
        }, onBeat);
    }

    /** Somebody in front of the stage waves or hits the air: they shout for the show. */
    void cheer(Player viewer) {
        if (phase != Phase.PLAY || viewer == player || !heard.contains(viewer.getUniqueId())) return;
        int now = Bukkit.getCurrentTick();
        if (now - cheered.getOrDefault(viewer.getUniqueId(), -100) < 30) return;
        cheered.put(viewer.getUniqueId(), now);
        score.cheer();
        Location head = viewer.getLocation().add(0, 2.2, 0);
        player.spawnParticle(Particle.HEART, head, 1);
        viewer.spawnParticle(Particle.HEART, head, 1);
        player.playSound(viewer.getLocation(), org.bukkit.Sound.ENTITY_VILLAGER_CELEBRATE, 1, 1.2f);
    }

    // ------------------------------------------------------------------ the end

    private void finish() {
        double played = Math.clamp(millis() / track.lengthMillis(), 0, 1);
        ShowScore.Result result = score.result((int) (track.lengthMillis() / judge.beatMillis()), spec.tools().size() + (spec.poses().isEmpty() ? 0 : 1));
        // Leaving in the middle is fine, but half a show is half a score.
        if (played < 0.95) result = new ShowScore.Result((int) (result.score() * played), Math.max(1, (int) Math.round(result.stars() * played)), result.hits(), result.bestStreak());
        quiet();
        if (lights != null && played >= 0.95) light(lights.end()); // after the blackout of quiet(), or it would put them out
        undress();
        enter(Phase.SCORE);
        service.played(this);
        if (host == null) host = plugin.moments().presenter(stage, anchor).orElse(null);
        else host.enter();
        if (host == null) {
            close(null);
            return;
        }
        fans.cheer();
        if (result.stars() >= 4) light(spec.finale());
        words("stars-" + result.stars(), result.score());
        int place = service.record(player, result, ticket.song());
        int record = service.recordOf(player);
        String stars = "*".repeat(result.stars());
        screens(Map.of("type", "text", "text", player.getName() + "\n" + result.score() + " DIN 100\n" + stars, "color", "#ffd05a", "duration", "12s"));
        title("<#ffd05a><b>" + result.score() + " din 100", "<white>" + "★".repeat(result.stars()) + "<dark_gray>" + "★".repeat(5 - result.stars()) + "</dark_gray> <gray>cea mai lunga serie: " + result.bestStreak(), 4000);
        int tip = result.tip(spec.tipMost());
        int got = tip > 0 ? plugin.points().award(player, tip, "scena", "Bacsis de la public, show de " + result.score()) : 0;
        player.sendMessage(Text.prefixed("<white>Show de <#ffd05a>" + result.score() + "</#ffd05a>, "
                + (record > result.score() ? "recordul tau de azi ramane <#ffd05a>" + record + "</#ffd05a>, locul " : "locul ") + "<#ffd05a>" + place + "</#ffd05a> azi. <#43e0ff><click:run_command:'/scena top'><u>Topul zilei</u></click>"));
        plugin.analytics().track("scena.show", player.getUniqueId(), Map.of("scor", result.score(), "stele", result.stars(), "piesa", track.id(),
                "instrument", ticket.instrument().id(), "bacsis", got, "public", heard.size() - 1));
    }

    private void bowOut() {
        enter(Phase.OUT);
        host.leave();
        fans.leave();
        stepDown();
    }

    private void stepDown() {
        if (!player.isOnline() || player.isDead() || !onDeck(player.getLocation())) return;
        if (player.teleport(landing(anchor, spec))) player.setFallDistance(0);
    }

    /** Between the people, facing the stage: where a player lands after the show. */
    static Location landing(Location anchor, ShowSpec spec) {
        Location down = Frames.offset(anchor, spec.exit());
        Location ground = Fans.ground(down);
        if (ground == null) ground = down;
        ground.setDirection(anchor.toVector().subtract(ground.toVector()).setY(0.2));
        return ground;
    }

    /** Stops the song and everything it lit. */
    private void quiet() {
        SoundStop stop = SoundStop.named(Key.key(track.sound()));
        heard.stream().map(Bukkit::getPlayer).filter(java.util.Objects::nonNull).forEach(p -> p.stopSound(stop));
        barViewers.forEach(p -> ro.nibiru.events.points.PointsHud.hide(p, bar));
        barViewers.clear();
        plugin.programme().dark(stage);
        day();
    }

    private void undress() {
        if (!dressed) return;
        dressed = false;
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack != null) player.setCooldown(stack, 0);
        }
        ShowKit.sweep(player);
        if (riser != null) riser.remove();
        riser = null;
        service.wardrobe().restore(player);
        player.setPose(Pose.STANDING, false);
        player.sendExperienceChange(player.getExp(), player.getLevel());
    }

    /** Ends everything at once. {@code refund}: why the show never happened, for the ledger; null if it did. */
    void close(String refund) {
        close(refund, false);
    }

    /** @param leaving the player is on their way off the server: their things, yes, but no more teleports */
    void close(String refund, boolean leaving) {
        if (phase == Phase.DONE) return;
        boolean played = phase == Phase.SCORE || phase == Phase.OUT;
        boolean playing = phase == Phase.PLAY;
        phase = Phase.DONE;
        if (playing) quiet();
        day();
        undress();
        if (!played && !leaving) stepDown();
        AccessZones.pass(player, false);
        if (host != null) host.remove();
        if (fans != null) fans.remove();
        plugin.programme().dark(stage);
        plugin.programme().hold(ProgrammeService.MAIN, false);
        screens(Map.of("type", "color", "color", "#120a1f", "duration", "1s"));
        service.closed(this, refund);
    }

    // ------------------------------------------------------------------ small things

    List<Player> audience() {
        List<Player> out = new ArrayList<>(plugin.programme().audience(stage));
        if (!out.contains(player)) out.add(player);
        return out;
    }

    private void light(List<ProgrammeSpec.Light> lights) {
        plugin.programme().light(stage, lights, audience());
    }

    private void screens(Map<String, Object> params) {
        var picture = ScreenService.slide(params);
        stage.screens().forEach(id -> plugin.screens().takeOver(id, picture));
    }

    private void poster(String line, String duration) {
        service.poster(player, line, file -> {
            if (phase == Phase.DONE) return;
            screens(file == null ? Map.of("type", "text", "text", line + "\n" + player.getName(), "color", "#ffd05a", "duration", duration)
                    : Map.of("type", "image", "file", file, "duration", duration));
        });
    }

    private void title(String big, String small, int stay) {
        player.showTitle(Title.title(Text.mm(big), Text.mm(small), Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(stay), Duration.ofMillis(400))));
    }
}
