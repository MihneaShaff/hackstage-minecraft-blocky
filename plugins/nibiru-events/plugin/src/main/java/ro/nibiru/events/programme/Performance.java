package ro.nibiru.events.programme;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.sound.SoundStop;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Vector;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.api.music.BeatGrid;
import ro.nibiru.events.api.music.Track;
import ro.nibiru.events.api.show.Cue;
import ro.nibiru.events.api.show.Show;
import ro.nibiru.events.api.show.ShowPlayback;
import ro.nibiru.events.screen.ScreenService;
import ro.nibiru.events.util.EventClock;
import ro.nibiru.events.util.Frames;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/**
 * One act on one stage, from the walk out of backstage to the bow. Songs are ordinary shows of the show engine, so lights
 * and effects follow the music; this class moves the artist, makes them talk between songs and leads the crowd.
 */
public final class Performance {

    enum Phase {
        ENTER, HELLO, SONG, TALK, PAUSE, BOW, LEAVE, DONE
    }

    private static final double ENTER_SPEED = 3.6 / 20;
    private static final double STAGE_SPEED = 2.6 / 20;
    private static final int LINE = 70;                  // ticks a line stays up
    private static final int POSTER_SECONDS = 30;

    private final NibiruEventsPlugin plugin;
    private final ProgrammeService service;
    final ProgrammeSpec.Stage stage;
    final ProgrammeSpec.Act act;
    final Timetable.Slot slot;
    private final Location anchor;
    private final Body body;
    private final Fans fans;
    private final Set<UUID> heard = new HashSet<>();     // who already has the running song in their ears
    private final Deque<Location> path = new ArrayDeque<>();
    private final Deque<String> lines = new ArrayDeque<>();

    private Phase phase;
    private long tick;
    private long phaseStart;
    private Location at;
    private String movement = "idle";
    private double tempo = 120;
    private TextDisplay bubble;
    private long bubbleUntil;
    private ShowPlayback song;
    private Track track;
    private String section = "";
    private int songs;
    private int talks;
    private boolean encorePlayed;
    private boolean closing;
    private boolean pauseWanted;
    private long lastPoster = Long.MIN_VALUE / 2;

    /** @param arrive walk on from backstage; false when the act is already going on and somebody just came to watch */
    Performance(NibiruEventsPlugin plugin, ProgrammeService service, ProgrammeSpec.Stage stage, ProgrammeSpec.Act act, Timetable.Slot slot,
                Location anchor, boolean arrive) {
        this.plugin = plugin;
        this.service = service;
        this.stage = stage;
        this.act = act;
        this.slot = slot;
        this.anchor = anchor;
        boolean walk = arrive && !stage.enter().isEmpty();
        at = Frames.offset(anchor, walk ? stage.enter().getFirst() : home());
        body = Body.create(plugin, act.model(), act.skin(), stage.scale(), at, plugin.getLogger());
        fans = new Fans(stage, anchor, Frames.offset(anchor, stage.mark("front")), act.hold(), slot.key().hashCode(), plugin.getLogger());
        body.audience(Props.playersNear(at, 96));
        if (walk) {
            stage.enter().stream().skip(1).forEach(p -> path.add(Frames.offset(anchor, p)));
            path.add(Frames.offset(anchor, home()));
            enter(Phase.ENTER);
        } else {
            hello();
        }
    }

    private double[] home() {
        return stage.mark(act.dj() ? "booth" : "front");
    }

    private void enter(Phase next) {
        phase = next;
        phaseStart = tick;
    }

    public ProgrammeSpec.Act act() {
        return act;
    }

    /** What the organiser reads: "50 de Bani, SONG act-restul (drop)". */
    String describe() {
        return act.name() + ": " + phase.name().toLowerCase() + (song == null ? "" : " " + song.show().id() + (section.isEmpty() ? "" : " / " + section));
    }

    boolean done() {
        return phase == Phase.DONE;
    }

    public boolean singing() {
        return phase == Phase.SONG;
    }

    /** True while the act waits at the back of the stage for a sponsored moment. */
    public boolean paused() {
        return phase == Phase.PAUSE;
    }

    /** Ask for the stage between two songs; {@link #paused()} turns true when it is free. */
    public void pause() {
        pauseWanted = true;
    }

    public void resume() {
        pauseWanted = false;
        if (phase == Phase.PAUSE) talk();
    }

    /** Bow and leave; the song stops. */
    void finish() {
        if (closing) return;
        closing = true;
        stopSong();
        bow();
    }

    // ------------------------------------------------------------------ every tick

    void tick(Instant now) {
        tick++;
        if (phase == Phase.DONE) return;
        boolean second = tick % 20 == 0;
        List<Player> audience = second || tick % 10 == 0 ? audience() : null;
        if (second) {
            body.audience(Props.playersNear(at, 96));
            poster();
        }
        step();
        bubble();
        switch (phase) {
            case ENTER -> {
                if (path.isEmpty()) {
                    fans.cheer();
                    hello();
                }
            }
            case HELLO, TALK -> {
                if ((tick - phaseStart) % LINE == 0 || bubble == null && tick - phaseStart < 5) speak();
                if (lines.isEmpty() && tick > bubbleUntil) next(now);
            }
            case SONG -> song(now, audience);
            case PAUSE -> {
                if (tick - phaseStart > 120 * 20) resume(); // whoever asked for the stage never gave it back
            }
            case BOW -> {
                if (tick - phaseStart == 30) {
                    body.once("bow");
                    fans.cheer();
                }
                if (tick - phaseStart > 110) leave();
            }
            case LEAVE -> {
                if (path.isEmpty() && fans.isEmpty()) close();
            }
            default -> {
            }
        }
        if (phase != Phase.DONE) fans.tick(beat(now), energy());
    }

    private void step() {
        if (path.isEmpty()) return;
        Location target = path.peek();
        Vector way = target.toVector().subtract(at.toVector());
        double speed = phase == Phase.ENTER || phase == Phase.LEAVE ? ENTER_SPEED : STAGE_SPEED;
        if (way.length() <= speed) {
            at = target.clone();
            path.poll();
        } else {
            at.add(way.clone().normalize().multiply(speed));
        }
        if (path.isEmpty()) {
            at.setYaw(anchor.getYaw());
            at.setPitch(0);
            if (phase == Phase.LEAVE) body.remove();
            else body.loop(movement, tempo);
        } else {
            at.setDirection(new Vector(way.getX(), 0, way.getZ()).lengthSquared() < 1.0E-6 ? Frames.forward(anchor.getYaw()) : way.setY(0));
            body.loop("walk", 120);
        }
        if (phase != Phase.LEAVE || !path.isEmpty()) body.move(at);
    }

    private void move(String mark, String next, double bpm) {
        movement = next;
        tempo = bpm;
        Location target = Frames.offset(anchor, stage.mark(mark));
        path.clear();
        if (target.distanceSquared(at) > 0.3) path.add(target);
        else body.loop(next, bpm);
    }

    // ------------------------------------------------------------------ talking

    private void hello() {
        lines.clear();
        lines.addAll(act.hello());
        move(act.dj() ? "booth" : "front", "talk", 120);
        body.once("wave");
        enter(Phase.HELLO);
    }

    private void talk() {
        lines.clear();
        if (!act.talk().isEmpty()) {
            lines.add(act.talk().get(talks++ % act.talk().size()));
            if (act.talk().size() > 2) lines.add(act.talk().get(talks++ % act.talk().size()));
        }
        move(act.dj() ? "booth" : "front", "talk", 120);
        enter(Phase.TALK);
    }

    private void speak() {
        String line = lines.poll();
        if (line != null) say(line);
    }

    private void say(String line) {
        if (bubble != null) bubble.remove();
        Location head = head();
        bubble = head.getWorld().spawn(head, TextDisplay.class, d -> {
            d.text(Text.mm("<#211637>" + Text.escape(line)));
            d.setBillboard(Display.Billboard.VERTICAL);
            d.setBackgroundColor(org.bukkit.Color.fromARGB(0xF0F5F1EA));
            d.setLineWidth(150);
            d.setViewRange(1.2f);
            d.setTeleportDuration(2);
            d.setBrightness(new Display.Brightness(15, 15));
            double s = 1.1 * stage.scale();
            d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.Quaternionf(),
                    new org.joml.Vector3f((float) s), new org.joml.Quaternionf()));
            Props.tag(d, Fans.OWNER);
        });
        bubbleUntil = tick + LINE - 6;
        var text = Text.mm("<" + act.color() + "><b>" + Text.escape(act.name()) + "</b></" + act.color() + "><white>: " + Text.escape(line));
        audience().forEach(p -> p.sendActionBar(text));
    }

    private Location head() {
        Location head = at.clone().add(0, 2.35 * stage.scale(), 0);
        head.setPitch(0);
        return head;
    }

    private void bubble() {
        if (bubble == null) return;
        if (tick > bubbleUntil || !bubble.isValid()) {
            bubble.remove();
            bubble = null;
        } else if (!path.isEmpty()) {
            bubble.teleport(head());
        }
    }

    // ------------------------------------------------------------------ songs

    private void next(Instant now) {
        if (closing) return;
        if (pauseWanted) {
            move("booth", "dance", 100);
            enter(Phase.PAUSE);
            return;
        }
        List<String> shows = act.shows().stream().filter(id -> plugin.shows().get(id).isPresent()).toList();
        if (shows.isEmpty()) {
            lines.addAll(act.talk());
            if (lines.isEmpty()) lines.add("Stati asa, imi caut cablul.");
            enter(Phase.TALK);
            return;
        }
        long left = Duration.between(now, slot.end()).toSeconds();
        String id = shows.get(songs++ % shows.size());
        boolean encore = !act.encore().isBlank() && !encorePlayed && plugin.shows().get(act.encore()).isPresent();
        long length = plugin.shows().get(id).orElseThrow().durationTicks() / 20;
        if (encore && left < length + 100) {
            id = act.encore();
            encorePlayed = true;
        } else if (left < length + 10) {
            finish();
            return;
        }
        play(id, now);
    }

    private void play(String id, Instant now) {
        Show show = StageFit.fit(plugin.shows().get(id).orElseThrow(), stage);
        track = show.track().flatMap(plugin.music()::track).orElse(null);
        heard.clear();
        section = "";
        song = plugin.shows().play(show, this::audience, now.plusMillis(1200));
        service.own(song, stage.id());
        enter(Phase.SONG);
    }

    private void song(Instant now, List<Player> audience) {
        if (song == null || !song.isRunning()) {
            stopSong();
            fans.cheer();
            talk();
            return;
        }
        if (track == null || song.currentTick() < 0) return;
        BeatGrid grid = track.grid();
        int bar = (int) Math.floor(musicMillis(now) / grid.barMillis()) + 1;
        String now_ = section(grid.sections(), bar);
        if (!now_.equals(section)) {
            section = now_;
            ProgrammeSpec.Part part = ProgrammeSpec.Part.of(section, act.dj());
            move(part.mark(), part.move(), grid.bpm() > 135 ? grid.bpm() / 2 : grid.bpm());
            if (part.energy() >= 1) fans.cheer();
        }
        if (audience != null) lateListeners(audience, now, grid);
    }

    /** The section that holds this bar: the one with the latest start. */
    static String section(Map<String, Integer> sections, int bar) {
        return sections.entrySet().stream().filter(e -> e.getValue() <= bar).max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("");
    }

    private double musicMillis(Instant now) {
        return Duration.between(song.startsAt(), now).toMillis() - musicStart();
    }

    private double musicStart() {
        for (Cue cue : song.show().cues()) if (cue.params().containsKey("_music_ms")) return cue.number("_music_ms", 0);
        return 0;
    }

    /**
     * A sound cannot start in the middle. Whoever comes in during a song gets it from the top on the next first beat of a
     * bar: the sections differ from what the others hear, the beat does not, so the lights still fit.
     */
    private void lateListeners(List<Player> audience, Instant now, BeatGrid grid) {
        if (song.currentTick() < musicStart() / 50 + 2) {
            return;
        }
        boolean first = heard.isEmpty();
        double into = musicMillis(now);
        double left = track.lengthMillis() - into;
        long wait = Math.max(1, Math.round((grid.barMillis() - into % grid.barMillis()) / 50));
        ShowPlayback running = song;
        for (Player player : audience) {
            if (!heard.add(player.getUniqueId()) || first && into < 1500 || left < 8000) continue;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!player.isOnline() || song != running || !running.isRunning()) return;
                plugin.zones().anchor(stage.speaker()).ifPresent(from -> player.playSound(
                        Sound.sound(Key.key(track.sound()), Sound.Source.RECORD, (float) stage.volume(), 1), from.getX(), from.getY(), from.getZ()));
            }, wait);
        }
        heard.removeIf(id -> Bukkit.getPlayer(id) == null);
    }

    private void stopSong() {
        if (song == null) return;
        ShowPlayback old = song;
        song = null;
        section = "";
        if (old.isRunning()) old.stop();
        if (track != null) {
            SoundStop stop = SoundStop.named(Key.key(track.sound()));
            heard.stream().map(Bukkit::getPlayer).filter(java.util.Objects::nonNull).forEach(p -> p.stopSound(stop));
        }
        service.dark(stage);
    }

    private double beat(Instant now) {
        if (song == null || track == null || song.currentTick() < 0) return Double.NaN;
        // Above 135 BPM the crowd moves in half time, as people do.
        double beat = musicMillis(now) / track.grid().beatMillis();
        return track.grid().bpm() > 135 ? beat / 2 : beat;
    }

    private double energy() {
        return section.isEmpty() ? 0.3 : ProgrammeSpec.Part.of(section, act.dj()).energy();
    }

    // ------------------------------------------------------------------ the end

    private void bow() {
        lines.clear();
        move("front", "idle", 120);
        enter(Phase.BOW);
        say(act.bye().isEmpty() ? "Multumesc!" : act.bye().get(Math.floorMod(slot.key().hashCode(), act.bye().size())));
        service.light(stage, List.of(new ProgrammeSpec.Light(List.of("act-paper"), "burst", Map.of("colors", List.of(act.color(), act.accent(), "white")))), audience());
    }

    private void leave() {
        enter(Phase.LEAVE);
        fans.leave();
        path.clear();
        List<double[]> back = new ArrayList<>(stage.enter());
        Collections.reverse(back);
        back.forEach(p -> path.add(Frames.offset(anchor, p)));
        if (path.isEmpty()) body.remove();
    }

    /** At once, without a bow: nobody is watching, the plugin stops, or an organiser's show takes the stage. */
    void close() {
        phase = Phase.DONE;
        closing = true;
        stopSong();
        if (bubble != null) bubble.remove();
        bubble = null;
        fans.remove();
        body.remove();
        if (!stage.screens().isEmpty()) releaseScreens();
    }

    private void releaseScreens() {
        var off = ScreenService.slide(Map.of("type", "color", "color", "#120a1f", "duration", "1s"));
        stage.screens().forEach(id -> plugin.screens().takeOver(id, off));
    }

    // ------------------------------------------------------------------ who watches, and what they see

    List<Player> audience() {
        return service.audience(stage);
    }

    private void poster() {
        if (stage.screens().isEmpty() || phase == Phase.PAUSE || phase == Phase.LEAVE || tick - lastPoster < (POSTER_SECONDS - 3) * 20L) return;
        lastPoster = tick;
        var slide = act.picture().isBlank()
                ? ScreenService.slide(Map.of("type", "text", "text", act.name(), "color", act.color(), "duration", POSTER_SECONDS + "s"))
                : ScreenService.slide(Map.of("type", "frames", "file", act.picture(), "frames", 4, "fps", 2, "duration", POSTER_SECONDS + "s"));
        stage.screens().forEach(id -> plugin.screens().takeOver(id, slide));
    }

    /** After a moment borrowed the screens. */
    public void posterNow() {
        lastPoster = Long.MIN_VALUE / 2;
    }

    Optional<String> songName() {
        return song == null || track == null ? Optional.empty() : Optional.of(track.name());
    }
}
