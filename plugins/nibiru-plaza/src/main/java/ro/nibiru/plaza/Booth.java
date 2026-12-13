package ro.nibiru.plaza;

import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import ro.nibiru.core.api.NibiruCoreApi;
import ro.nibiru.core.api.data.PlayerStore;
import ro.nibiru.core.api.points.PointsBank;
import ro.nibiru.plaza.Court.Prop;
import ro.nibiru.plaza.Court.Spark;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.Consumer;

/** One pavilion: its court in the world, the round engine, the screen and what players read and earn. */
final class Booth implements Round.Out {

    static final ZoneId ZONE = ZoneId.of("Europe/Bucharest");
    /** Who is this close to the middle of the court sees and hears the game. */
    private static final double AUDIENCE = 16, LOOK = 11;

    final Config.Booth spec;
    final LiveCourt court;
    final Round round;
    private final World world;
    private final NibiruCoreApi api;
    private final PlayerStore store;
    private final Best best;
    private final Board board;
    private final Screen screen;
    private final Drops drops;
    private final Consumer<String> say;
    private Prop sign;
    private String shown = "";
    private Instant drawn = Instant.EPOCH;
    private List<Player> audience = List.of();
    private boolean awake;
    private final java.util.Set<UUID> told = new java.util.HashSet<>();

    /** The LED wall, through NibiruEvents when it is there. */
    interface Screen {
        void show(String screen, BufferedImage picture);

        void release(String screen);
    }

    Booth(Config.Booth spec, Config config, World world, LiveCourt court, NibiruCoreApi api, Best best, Board board, Screen screen,
          Drops drops, Consumer<String> say) {
        this.spec = spec;
        this.world = world;
        this.court = court;
        this.api = api;
        this.store = api.playerData().namespace("plaza");
        this.best = best;
        this.board = board;
        this.screen = screen;
        this.drops = drops;
        this.say = say;
        this.round = new Round(config.rules(), Games.ALL.get(spec.id()), court, this, new Random());
    }

    String color(String text) {
        return "<" + spec.signature() + ">" + text + "</" + spec.signature() + ">";
    }

    boolean built() {
        Location floor = court.at(0, -1, 0);
        return world.isChunkLoaded(floor.getBlockX() >> 4, floor.getBlockZ() >> 4) && floor.getBlock().getType() != Material.AIR;
    }

    double distance(Location l) {
        return l.getWorld() != world ? Double.MAX_VALUE : Math.hypot(l.getX() - spec.court().x(), l.getZ() - spec.court().z());
    }

    // ---- every tick -----------------------------------------------------------------------------------------------

    void sleep() {
        if (!awake) return;
        awake = false;
        round.stop();
        court.clear();
        sign = null;
        screen.release("plaza-" + spec.id());
    }

    void tick(Instant now, Collection<Player> near) {
        if (!awake) {
            if (!built()) return;
            awake = true;
        }
        List<Player> hear = new ArrayList<>();
        List<Runner.Seen> seen = new ArrayList<>();
        Frame f = spec.court();
        for (Player p : near) {
            Location l = p.getLocation();
            double d = distance(l);
            if (d > AUDIENCE || Math.abs(l.getY() - f.y()) > 8) continue;
            hear.add(p);
            if (d > LOOK || p.getGameMode() == GameMode.SPECTATOR || p.isDead() || p.isInsideVehicle()) continue;
            seen.add(new Runner.Seen(p.getUniqueId(), p.getName(), f.u(l.getX(), l.getZ()), l.getY() - f.y(), f.v(l.getX(), l.getZ()),
                    f.turn(l.getYaw()), l.getPitch(), p.isSneaking()));
        }
        audience = hear;
        court.audience(hear);
        round.tick(now, seen);
        if (round.phase() == Round.Phase.IDLE) idle(now);
        else draw(now);
    }

    private void idle(Instant now) {
        if (sign == null) {
            List<Best.Entry> top = best.of(spec.id(), today(now));
            sign = court.text(color("<b>" + spec.title()) + "\n<white>" + spec.how() + "\n<yellow>Vorbeste cu " + spec.host() + " ca sa joci!"
                    + (top.isEmpty() ? "" : "\n<gray>Recordul zilei: <white>" + Text.esc(top.getFirst().name()) + " " + top.getFirst().score()),
                    0, 1.9, 0, 0.9);
        }
        // A ring of sparks at the host's feet: the game starts there.
        if (now.getEpochSecond() % 2 == 0 && now.getNano() < 50_000_000) {
            Frame f = spec.court(), d = spec.desk();
            court.spark(Spark.GLOW, f.u(d.x(), d.z()), 0.2, f.v(d.x(), d.z()), 8, 0.4);
        }
    }

    private void draw(Instant now) {
        Game g = round.game();
        Board.View v = switch (round.phase()) {
            case LOBBY -> new Board.View(spec.title(), "INCEPE IN", String.valueOf((int) Math.ceil(round.left(now))), "INTRA PE TEREN", 0, 1, List.of());
            case PLAY -> new Board.View(spec.title(), round.runners().size() == 1 ? "SCOR" : "ECHIPA", String.valueOf(total()), g.board(),
                    g.progress(), round.left(now) / g.length(), last(g.marks()));
            case RESULT -> {
                Runner top = round.runners().stream().max((a, b) -> Integer.compare(a.score, b.score)).orElse(null);
                yield new Board.View(spec.title(), g.progress() >= 1 ? "BRAVO!" : "GATA!", top == null ? "0" : String.valueOf(top.score),
                        top == null ? "" : top.name, g.progress(), 0, last(g.marks()));
            }
            case IDLE -> null;
        };
        if (v == null) return;
        String key = v.toString();
        if (key.equals(shown) && Duration.between(drawn, now).toMillis() < 1500) return;
        if (!key.equals(shown) && Duration.between(drawn, now).toMillis() < 350) return;
        shown = key;
        drawn = now;
        screen.show("plaza-" + spec.id(), board.paint(v));
    }

    private static List<Boolean> last(List<Boolean> marks) {
        return List.copyOf(marks.subList(Math.max(0, marks.size() - 12), marks.size()));
    }

    private int total() {
        return round.runners().stream().mapToInt(r -> r.score).sum();
    }

    // ---- what players notice --------------------------------------------------------------------------------------

    @Override
    public void lobby(int seconds, Collection<UUID> in) {
        if (sign != null) {
            sign.remove();
            sign = null;
        }
        for (UUID id : in) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            if (told.add(id)) p.showTitle(Title.title(Text.mm(color("<b>" + spec.title())), Text.mm("<white>" + spec.how()),
                        Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(2500), Duration.ofMillis(400))));
            p.sendActionBar(Text.mm(color(spec.title()) + " <gray>incepe in <white>" + seconds + "</white>. Intra pe teren!"));
        }
        if (seconds >= 7) say.accept(spec.lines().isEmpty() ? "Hai, hai!" : spec.lines().get(new Random().nextInt(spec.lines().size())));
    }

    @Override
    public void full(UUID who) {
        Player p = Bukkit.getPlayer(who);
        if (p != null) p.sendMessage(Text.mm("<gray>Terenul e plin. Urmatoarea runda e a ta!"));
    }

    @Override
    public void started(Game game, List<Runner> runners) {
        told.clear();
        for (Runner r : runners) {
            Player p = Bukkit.getPlayer(r.id);
            if (p == null) continue;
            p.showTitle(Title.title(Text.mm(color("<b>Start!")), Text.mm("<white>" + spec.how()),
                    Title.Times.times(Duration.ZERO, Duration.ofMillis(1600), Duration.ofMillis(300))));
            if (leftToday(r.id, api.clock().now()) == 0) p.sendMessage(Text.mm("<gray>Azi ai luat deja punctele de aici. Acum e de placere!"));
        }
        api.telemetry().track("plaza.start", Map.of("game", spec.id(), "players", runners.size()));
    }

    @Override
    public void bar(Runner who, int score, double left, String hint) {
        Player p = Bukkit.getPlayer(who.id);
        if (p != null) p.sendActionBar(Text.mm(color("<b>" + score) + " <gray>| " + Text.clock(left) + " |</gray> <white>" + hint));
    }

    @Override
    public void left(Runner who) {
        Player p = Bukkit.getPlayer(who.id);
        if (p != null) p.sendActionBar(Text.mm("<gray>Ai iesit de pe teren. Runda merge mai departe fara tine."));
    }

    @Override
    public void ended(Game game, List<Runner> ranking, double seconds) {
        boolean full = game.progress() >= 1;
        int par = game.par(ranking.size());
        Instant now = api.clock().now();
        if (full) drops.rise(spec.model(), court.at(0, 0.6, 0.5), audience, 120);
        for (int i = 0; i < ranking.size(); i++) {
            Runner r = ranking.get(i);
            Player p = Bukkit.getPlayer(r.id);
            int worth = spec.pay().worth(r.score, par, game.progress()), paid = 0;
            if (p != null && worth > 0 && leftToday(r.id, now) > 0) {
                store.set(r.id, "daily." + spec.id(), today(now) + "/" + (doneToday(r.id, now) + 1));
                paid = PointsBank.find().map(b -> b.award(p, worth, "plaza." + spec.id(), spec.brand() + ": " + spec.title())).orElse(0);
            }
            api.telemetry().track("plaza.finish", r.id, Map.of("game", spec.id(), "score", r.score, "place", i + 1, "players", ranking.size(),
                    "points", paid, "full", full, "seconds", Math.round(seconds)));
            if (p == null) continue;
            String head = ranking.size() > 1 ? (i == 0 ? "<gold><b>Locul 1!" : "<white><b>Locul " + (i + 1)) : full ? color("<b>Bravo!") : "<white><b>Gata!";
            p.showTitle(Title.title(Text.mm(head), Text.mm("<white>" + r.score + " <gray>la " + spec.title() + (full ? " <yellow>Finalul cel mare!" : "")),
                    Title.Times.times(Duration.ofMillis(150), Duration.ofMillis(2800), Duration.ofMillis(500))));
            try {
                int place = best.add(spec.id(), new Best.Entry(r.id.toString(), r.name, r.score), today(now));
                if (place > 0) p.sendMessage(Text.mm(color("Locul " + place + " azi") + " <gray>la " + spec.title() + ": <white>" + r.score));
            } catch (IOException e) {
                Bukkit.getLogger().warning("Plaza best scores not saved: " + e);
            }
        }
        say.accept(full ? "Asa da! Sa vina toata statiunea!" : ranking.isEmpty() ? "Ups." : "Inca o runda? Click pe mine!");
    }

    @Override
    public void idle() {
        told.clear();
        shown = "";
        screen.release("plaza-" + spec.id());
    }

    // ---- daily points ----------------------------------------------------------------------------------------------

    static LocalDate today(Instant now) {
        return now.atZone(ZONE).toLocalDate();
    }

    int leftToday(UUID player, Instant now) {
        return Math.max(0, spec.pay().daily() - doneToday(player, now));
    }

    private int doneToday(UUID player, Instant now) {
        String[] v = store.getString(player, "daily." + spec.id(), "").split("/");
        return v.length == 2 && v[0].equals(today(now).toString()) ? Integer.parseInt(v[1]) : 0;
    }
}
