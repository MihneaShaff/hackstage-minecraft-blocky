package ro.nibiru.events.hypeplay;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import ro.nibiru.events.life.MatchNpc;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.title.Title;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.MapInitializeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.fixture.model.FixtureModels;
import ro.nibiru.events.hypeplay.HallPlan.Pos;
import ro.nibiru.events.hypeplay.Round.Game;
import ro.nibiru.events.util.EventClock;
import ro.nibiru.events.util.Frames;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/** A single main-thread coordinator for the overlay, the public furniture and private game prompts. */
public final class HypePlayService implements Listener {
    private static final String OWNER = "hypeplay";
    private static final float[] BASS = {0.75f, 1f, 1.125f, 1.5f};
    private final NibiruEventsPlugin plugin;
    private final FixtureModels models;
    private final ZoneId zone;
    private final HallOverlay overlay;
    private final PhotoBooth photos;
    private final File folder;
    private final Map<String, Station> stations = new LinkedHashMap<>();
    private final Map<UUID, Station> hits = new HashMap<>();
    private final Map<UUID, Play> playing = new HashMap<>();
    private final Map<Station, Play> tables = new HashMap<>();
    private final List<Motion> motions = new ArrayList<>();

    /** Player-only basketball and claw animations, also removed during restore or reload. */
    private record Motion(Player viewer, ItemDisplay prop, Location from, Location to, Instant start, boolean arc) {
        boolean step(Instant now) {
            double t = Math.clamp(Duration.between(start, now).toMillis() / 650.0, 0, 1);
            if (!viewer.isOnline() || !prop.isValid() || t >= 1) {
                prop.remove();
                return true;
            }
            Location next = from.clone().add(to.clone().subtract(from).multiply(t));
            if (arc) next.add(0, 3.8 * t * (1 - t), 0);
            prop.teleport(next);
            return false;
        }
    }

    private void animate(Player viewer, Location from, Location to, boolean arc) {
        ItemDisplay prop = world.spawn(from, ItemDisplay.class, d -> {
            Props.tag(d, OWNER);
            d.setVisibleByDefault(false);
            d.setItemStack(new ItemStack(arc ? Material.ORANGE_CONCRETE : Material.IRON_BARS));
            var transform = d.getTransformation();
            transform.getScale().set(arc ? 0.26f : 0.18f);
            d.setTransformation(transform);
            d.setTeleportDuration(1);
        });
        viewer.showEntity(plugin, prop);
        motions.add(new Motion(viewer, prop, from, to, EventClock.now(), arc));
    }

    private Tournament tournament;
    private HallPlan plan;
    private World world;
    private double beat;
    private int maxPoints;
    private boolean active;
    private long ticks;
    private String error = "";

    private static final class Station {
        final String id;
        final Game game;
        final String label;
        final String model;
        final Location at;
        Interaction hit;
        TextDisplay sign;

        Station(String id, Game game, String label, String model, Location at) {
            this.id = id;
            this.game = game;
            this.label = label;
            this.model = model;
            this.at = at;
        }
    }

    private static final class Play {
        final Player player;
        final Station station;
        final Round round;
        final TextDisplay prompt;
        Instant start;
        Play opponent;
        MatchNpc npc;
        int npcScore;
        boolean npcLeft;
        long nextBall;

        boolean paired() { return opponent != null || npc != null; }
        int against() { return npc != null ? npcScore : opponent.round.score; }
        void choose() { npcLeft = java.util.concurrent.ThreadLocalRandom.current().nextBoolean(); }
        Boolean choice;
        int lastBeat = -1;
        boolean stepping;
        String previous = "";

        Play(Player player, Station station, Round round, TextDisplay prompt) {
            this.player = player;
            this.station = station;
            this.round = round;
            this.prompt = prompt;
            start = EventClock.now();
        }

        long age() {
            return Duration.between(start, EventClock.now()).toMillis();
        }
    }

    public HypePlayService(NibiruEventsPlugin plugin, FixtureModels models, ZoneId zone) {
        this.plugin = plugin;
        this.models = models;
        models.audienceRadius(40);
        this.zone = zone;
        folder = new File(plugin.getDataFolder(), "data/hypeplay");
        overlay = new HallOverlay(folder.toPath().resolve("original.bin"));
        photos = new PhotoBooth(new File(folder, "photos"));
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
        // The host behind the prize desk (life.yml, operators: op-hypeplay): balance and today's tournament board.
        plugin.life().duty("op-hypeplay", "*", ro.nibiru.events.life.Duty.of(this::desk).when(() -> active)
                .label(() -> "<gold>Premii si clasament</gold>\n<white>Click dreapta: vezi punctele")
                .says("Uite cate puncte ai si cine conduce azi!"));
    }

    private boolean desk(Player player) {
        var points = plugin.points();
        player.sendMessage(Text.prefixed("<gold>" + points.balance(player.getUniqueId()) + " " + points.unit()
                + "</gold> | azi " + points.earnedToday(player.getUniqueId()) + "/" + points.dailyCap() + " | /ne site"));
        if (tournament != null) player.sendMessage(Text.mm(tournament.board(EventClock.now())));
        return true;
    }

    private Location anchor(String key) {
        return plugin.zones().anchor(key).orElseThrow(() -> new IllegalArgumentException("Lipseste ancora " + key));
    }

    private static Pos pos(Location at) {
        return new Pos(at.getBlockX(), at.getBlockY(), at.getBlockZ());
    }

    public void load() {
        shutdown();
        stations.clear();
        error = "";
        try {
            var yaml = new YamlConfiguration();
            yaml.load(new File(plugin.getDataFolder(), "hypeplay.yml"));
            Location hall = anchor(yaml.getString("hall", "hp_hall"));
            world = hall.getWorld();
            plan = new HallPlan(pos(hall));
            beat = plugin.music().track(yaml.getString("track", "demo-128"))
                    .orElseThrow(() -> new IllegalArgumentException("Piesa lipseste")).grid().beatMillis();
            maxPoints = yaml.getInt("max-points", 30);
            tournament = new Tournament(new File(folder, "scores.yml"), zone, yaml.getInt("daily-limit", 3),
                    yaml.getLong("cooldown-seconds", 600));
            var root = yaml.getConfigurationSection("stations");
            if (root == null) throw new IllegalArgumentException("Lipsesc statiile");
            for (String id : root.getKeys(false)) {
                var item = root.getConfigurationSection(id);
                Location at = anchor(item.getString("anchor")).add(item.getInt("x"), 0, item.getInt("z"));
                if (at.getWorld() != world) throw new IllegalArgumentException("Lume diferita: " + id);
                at.setYaw(item.getInt("yaw"));
                at.setPitch(0);
                Game game = Game.valueOf(item.getString("game", "").toUpperCase(Locale.ROOT));
                stations.put(id, new Station(id, game, item.getString("label", id), item.getString("model", "none"), at));
                plan.station(pos(at), game.name().toLowerCase(Locale.ROOT));
            }
            if (overlay.exists()) {
                if (!overlay.matches(world, plan)) throw new IOException("Ancore schimbate. Foloseste restore.");
                active = true;
            }
        } catch (Exception ex) {
            error = ex.toString();
            plugin.getLogger().warning("Hype Play: " + error);
        }
    }

    public String status() {
        if (!error.isBlank()) return "<red>" + Text.escape(error) + "</red>";
        return "Hype Play " + (active ? "activ" : "oprit") + " | statii " + stations.size()
                + " | jucatori " + playing.size() + " | copie " + (overlay.exists() ? "da" : "nu")
                + " | " + models.describe();
    }

    public String build() {
        if (!error.isEmpty() || active) return status();
        try {
            overlay.build(world, plan);
            active = true;
            return status();
        } catch (IOException | RuntimeException e) {
            return "<red>" + Text.escape(e.toString()) + "</red>";
        }
    }

    public String restore() {
        if (!overlay.exists()) return "<red>Nu exista copie.</red>";
        shutdown();
        try {
            overlay.restore();
            load();
            return status();
        } catch (IOException | RuntimeException e) {
            return "<red>" + Text.escape(e.toString()) + "</red>";
        }
    }

    public void shutdown() {
        active = false;
        plugin.life().stopSimulators();
        for (Play play : List.copyOf(playing.values())) cancel(play);
        stations.values().forEach(this::remove);
        models.closeAll();
        hits.clear();
        tables.clear();
        motions.forEach(m -> m.prop.remove());
        motions.clear();
    }

    private TextDisplay display(Location at, float scale) {
        return at.getWorld().spawn(at, TextDisplay.class, d -> {
            d.setVisibleByDefault(false);
            d.setBillboard(Display.Billboard.VERTICAL);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setLineWidth(400);
            d.setShadowed(true);
            var transform = d.getTransformation();
            transform.getScale().set(scale);
            d.setTransformation(transform);
            Props.tag(d, OWNER);
        });
    }

    private void presence(Station s) {
        if (!Props.loaded(s.at) || !Props.anyPlayerNear(s.at, 40)) {
            remove(s);
            return;
        }
        // The tournament board is only a sign: the prize desk host reads it out (no click box in the air).
        boolean clickable = s.game != Game.BOARD;
        if (s.sign == null || !s.sign.isValid() || clickable && (s.hit == null || !s.hit.isValid())) {
            remove(s);
            if (!s.model.equals("none")) models.place(s.id, "hp_" + s.model, s.at);
            if (clickable) s.hit = world.spawn(s.at, Interaction.class, i -> {
                i.setVisibleByDefault(false);
                i.setInteractionWidth(s.game == Game.DANCE || s.game == Game.FOOTBALL ? 2.6f : 1.55f);
                i.setInteractionHeight(s.game == Game.DANCE ? 0.6f : 2.1f);
                i.setResponsive(true);
                Props.tag(i, OWNER);
            });
            if (clickable) hits.put(s.hit.getUniqueId(), s);
            boolean board = s.game == Game.BOARD;
            s.sign = display(s.at.clone().add(0, board ? 0.35 : s.game == Game.HOOP ? 2.9 : 2.3, 0),
                    board ? 0.93f : 0.7f);
            if (board) s.sign.setBillboard(Display.Billboard.FIXED);
        }
        MatchNpc.audience(plugin,s.sign,40);
        if (s.hit != null) MatchNpc.audience(plugin,s.hit,40);
        String text = switch (s.game) {
            case BOARD -> tournament.board(EventClock.now());
            case HOOP -> "<gold>Baschet | Top azi</gold>\n" + tournament.top(EventClock.now(), s.game, 3);
            default -> "<gold>" + s.label + "</gold> | Click";
        };
        s.sign.text(Text.mm(text));
    }

    private void remove(Station s) {
        if (s.hit != null) {
            hits.remove(s.hit.getUniqueId());
            s.hit.remove();
            s.hit = null;
        }
        models.remove(s.id);
        if (s.sign != null) {
            s.sign.remove();
            s.sign = null;
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void right(PlayerInteractEntityEvent e) {
        Station s = hits.get(e.getRightClicked().getUniqueId());
        if (s != null) {
            e.setCancelled(true);
            if (e.getHand() == EquipmentSlot.HAND) click(e.getPlayer(), s, false);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void left(PrePlayerAttackEntityEvent e) {
        Station s = hits.get(e.getAttacked().getUniqueId());
        if (s != null) {
            e.setCancelled(true);
            click(e.getPlayer(), s, true);
        }
    }

    @EventHandler
    public void quit(PlayerQuitEvent e) {
        cancel(playing.get(e.getPlayer().getUniqueId()));
    }

    @EventHandler
    public void map(MapInitializeEvent event) {
        try {
            photos.restore(event.getMap());
        } catch (IOException ex) {
            plugin.getLogger().warning(ex.toString());
        }
    }

    private void click(Player player, Station s, boolean left) {
        Play play = playing.get(player.getUniqueId());
        if (play != null) {
            if (play.station != s) return;
            if (s.game == Game.FOOTBALL) {
                football(play, left);
            } else {
                long age = play.age();
                if (play.round.done(age)) return;
                int before = play.round.attempts;
                int score = play.round.score;
                boolean aimed = true;
                if (s.game == Game.HOOP) {
                    Location rim = Frames.offset(s.at, 0, 1.9, 0.4);
                    var eye = player.getEyeLocation();
                    aimed = eye.getDirection().dot(rim.toVector().subtract(eye.toVector()).normalize()) > 0.97;
                }
                play.round.click(age, left, aimed);
                if (s.game == Game.HOOP && before != play.round.attempts) {
                    boolean hit = score < play.round.score;
                    animate(player, player.getEyeLocation().add(player.getEyeLocation().getDirection().multiply(0.5)),
                            Frames.offset(s.at, hit ? 0 : 0.85, 1.78, 0.4), true);
                    player.playSound(s.at, hit ? "minecraft:block.note_block.bell" : "minecraft:block.note_block.bass", 1, 1);
                } else if (s.game == Game.CLAW) {
                    double x = (play.round.target() - Round.position(age)) * 0.05;
                    animate(player, Frames.offset(s.at, x, 1.65, 0.17), Frames.offset(s.at, x, 0.95, 0.17), false);
                }
            }
            return;
        }
        switch (s.game) {
            case PRIZES -> {
                var points = plugin.points();
                player.sendMessage(Text.prefixed("<gold>" + points.balance(player.getUniqueId()) + " " + points.unit()
                        + "</gold> | azi " + points.earnedToday(player.getUniqueId()) + "/" + points.dailyCap() + " | /ne site"));
                return;
            }
            case BOARD -> {
                player.sendMessage(Text.mm(tournament.board(EventClock.now())));
                return;
            }
            case VR -> {
                plugin.life().simulator(player, s.at);
                return;
            }
            case FOOTBALL -> {
                if (tables.containsKey(s) && tables.get(s).paired()) {
                    player.sendActionBar(Text.mm("Masa ocupata"));
                    return;
                }
            }
            default -> { }
        }
        TextDisplay hud = display(Frames.offset(s.at, 0, 1.25, 0.85), 0.55f);
        player.showEntity(plugin, hud);
        Play next = new Play(player, s, new Round(s.game, beat), hud);
        playing.put(player.getUniqueId(), next);
        if (s.game == Game.FOOTBALL) {
            Play first = tables.putIfAbsent(s, next);
            if (first != null) {
                first.opponent = next;
                next.opponent = first;
                first.start = next.start;
            }
        }
        String hint = switch (s.game) {
            case FOOTBALL -> "Click stanga/dreapta: suteaza sau apara. 6 mingi.";
            case DANCE -> "Pas A/D sau click stanga/dreapta la sunetul inalt.";
            case MEMORY, CONSOLE -> "Click stanga pentru ← si dreapta pentru →.";
            case HOOP -> "Tinteste inelul. Click cand ◆ ajunge la O.";
            case CLAW -> "Click cand ◆ ajunge la O. Centru = premiu rar!";
            default -> s.label;
        };
        player.sendMessage(Text.prefixed(hint));
    }

    private void football(Play p, boolean left) {
        if (p.npc != null) {
            long age = p.age();
            if (age < p.nextBall || p.round.done(age)) return;
            boolean shooting = p.round.attempts % 2 == 0;
            boolean goal = Round.goal(left,p.npcLeft);
            if (goal && shooting) p.round.score++;
            if (goal && !shooting) p.npcScore++;
            p.npc.swing();
            p.player.sendMessage(Text.prefixed(goal ? shooting ? "Gol!" : "Gol NPC!" : "Aparat!"));
            if (++p.round.attempts == 6) finish(p);
            else {
                p.choose();
                p.nextBall = age + 700;
            }
            return;
        }
        Play other = p.opponent;
        if (other == null || p.choice != null || p.round.done(p.age())) return;
        p.choice = left;
        if (other.choice == null) return;
        Play shooter = shooter(p);
        boolean goal = Round.goal(p.choice,other.choice);
        if (goal) shooter.round.score++;
        for (Play side : List.of(p, other)) {
            side.choice = null;
            side.round.attempts++;
            side.player.sendMessage(Text.prefixed(goal ? "Gol! " + shooter.player.getName() : "Aparat!"));
        }
        if (p.round.attempts == 6) {
            finish(p);
            finish(other);
        }
    }

    private Play shooter(Play p) {
        return (tables.get(p.station) == p) == (p.round.attempts % 2 == 0) ? p : p.opponent;
    }

    private void tick() {
        if (!active) return;
        if (!motions.isEmpty()) {
            Instant now = EventClock.now();
            motions.removeIf(motion -> motion.step(now));
        }
        if (ticks++ % 20 == 0) {
            stations.values().forEach(this::presence);
            models.refreshAudience();
        }
        for (Play play : List.copyOf(playing.values())) {
            if (!playing.containsKey(play.player.getUniqueId())) continue;
            Player player = play.player;
            if (!player.isOnline() || player.isDead() || player.getWorld() != world
                    || player.getLocation().distanceSquared(play.station.at) > 36 || !play.prompt.isValid()) {
                cancel(play);
                continue;
            }
            long t = Math.max(0, play.age());
            Round round = play.round;
            if (round.game == Game.FOOTBALL && !play.paired() && t >= MatchNpc.WAIT_MS) {
                Location at = Frames.offset(play.station.at,0,0,-1.45);
                play.npc = new MatchNpc(plugin,at);
                play.choose();
                play.start = EventClock.now();
                t = 0;
                player.sendMessage(Text.prefixed("Joci contra unui NPC."));
            }
            if (play.npc != null) play.npc.update(EventClock.now().toEpochMilli(),null);
            if (round.done(t)) {
                if (round.game == Game.FOOTBALL) cancel(play);
                else finish(play);
                continue;
            }
            String cue = round.cue(t);
            if (round.game == Game.DANCE) {
                var input = player.getCurrentInput();
                boolean moving = input.isLeft() != input.isRight();
                if (moving && !play.stepping) round.click(t, input.isLeft(), true);
                play.stepping = moving;
                int pulse = (int) (t / beat);
                if (pulse != play.lastBeat) {
                    play.lastBeat = pulse;
                    player.playSound(player.getLocation(), "minecraft:block.note_block.bass", 0.65f,
                            BASS[(pulse / 2) % BASS.length]);
                    player.playSound(player.getLocation(), "minecraft:block.note_block.pling", 0.7f,
                            pulse % 2 == 0 ? 0.7f : 1.4f);
                }
            } else if (round.game == Game.FOOTBALL) {
                cue = !play.paired() ? "Astept adversar • NPC in " + (5-t/1000) + "s" : play.choice != null || t < play.nextBall ? "Asteapta..."
                        : ((play.npc != null ? round.attempts%2 == 0 : shooter(play) == play) ? "Sut" : "Apara") + " ← / →  "
                        + round.score + " - " + play.against();
            }
            if (!cue.equals(play.previous) || ticks % 20 == 0) {
                play.previous = cue;
                play.prompt.text(Text.mm(cue));
                player.sendActionBar(Text.mm(cue));
            }
        }
    }

    private void cancel(Play p) {
        if (p == null) return;
        if (p.opponent != null) {
            p.opponent.prompt.remove();
            playing.remove(p.opponent.player.getUniqueId());
        }
        if (p.npc != null) p.npc.remove();
        tables.remove(p.station);
        playing.remove(p.player.getUniqueId());
        p.prompt.remove();
    }

    private void finish(Play p) {
        p.prompt.remove();
        playing.remove(p.player.getUniqueId());
        if (p.npc != null) p.npc.remove();
        tables.remove(p.station);
        Round round = p.round;
        Player player = p.player;
        try {
            if (round.game == Game.PHOTO) {
                player.spawnParticle(Particle.FLASH, player.getEyeLocation().add(player.getEyeLocation().getDirection()), 1);
                photos.print(player);
                return;
            }
            Instant now = EventClock.now();
            UUID id = player.getUniqueId();
            int amount = Round.points(round.percent(), maxPoints);
            boolean paid = amount > 0 && tournament.eligible(now, round.game, id)
                    && plugin.points().award(player, amount, "hypeplay:" + round.game, p.station.label) > 0;
            tournament.record(now, round.game, id, player.getName(), round.score, paid);
            String result = round.game == Game.FOOTBALL ? round.score + " - " + p.against()
                    : "Scor " + round.score + " " + round.result;
            player.showTitle(Title.title(Text.mm("<gold>" + result + "</gold>"),
                    Text.mm("Top azi: " + tournament.top(now, round.game, 1))));
            if (amount > 0 && !paid) player.sendMessage(Text.prefixed("Limita de puncte sau pauza intre premii."));
        } catch (IOException ex) {
            plugin.getLogger().warning("Hype Play: " + ex);
            player.sendMessage(Text.prefixed("Eroare la salvare."));
        }
    }
}
