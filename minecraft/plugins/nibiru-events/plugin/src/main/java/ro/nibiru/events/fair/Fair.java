package ro.nibiru.events.fair;

import com.google.gson.Gson;
import io.papermc.paper.event.player.PlayerArmSwingEvent;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.fixture.model.FixtureModels;
import ro.nibiru.events.grounds.Limit;
import ro.nibiru.events.rides.RideModels;
import ro.nibiru.events.util.EventClock;
import ro.nibiru.events.life.Duty;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/**
 * The fair games: {@link Balloons} and a {@link Striker} next to the zipline tower, a bigger {@link Striker} at the gate
 * of the Lunapark, and their rule boards. The blocks come from {@code /nebuniru gen zipline|ciocan paste}, the places
 * from {@code layouts/zipline.json} and {@code layouts/lunapark.json}, the numbers and the words from {@code fair.yml}.
 * Everything here exists only while somebody is around. docs/ZIPLINES.md, docs/BUMPER-GAME.md.
 */
public final class Fair implements Listener {
    private static final double NEAR = 48;
    private static final String OWNER = "fair";

    private static final class Layout {
        Map<String,double[]> points, boxes;
    }

    /** One game: one player at a time, the others watch. */
    abstract class Booth {
        /** The game, also the name of the daily limit: the same game in two places has one limit. */
        final String id;
        final ConfigurationSection settings;
        final Location play;
        final List<Entity> props = new ArrayList<>();
        Entity button;
        Player player;
        Instant start;
        private Instant swung = Instant.MIN;

        /** @param place where its points start in the layouts, like {@code lunapark.striker} */
        Booth(String id, String place, ConfigurationSection settings) {
            this.id = id;
            this.settings = settings;
            play = point(place+".play");
        }

        abstract void spawn();
        abstract void begin();
        abstract void tick(double seconds);
        abstract void swing(double seconds);
        void end() {}

        /** Seconds since the round started. */
        double seconds() {
            return player == null ? 0 : Duration.between(start,EventClock.now()).toMillis()/1000.0;
        }

        /** How long ago the player saw what they clicked on: their ping and the glide of a display. */
        double lag() {
            return Math.min(.4, player.getPing()/1000.0 + .1);
        }

        /** The stall keeper was clicked (or the playing player clicked the counter). True when a round started. */
        boolean click(Player p) {
            if (player == p) {
                act();
                return false;
            }
            if (p.getGameMode() == GameMode.SPECTATOR) return false;
            if (player != null) {
                p.sendActionBar(Text.mm("<gold>Acum joaca "+Text.escape(player.getName())+". Urmezi tu!</gold>"));
                return false;
            }
            if (booths.stream().anyMatch(b -> b.player == p)) return false;
            if (p.getLocation().distanceSquared(play) > 25) {
                p.sendActionBar(Text.mm("<gold>Vino mai aproape de joc.</gold>"));
                return false;
            }
            player = p;
            start = EventClock.now();
            swung = start;
            begin();
            return true;
        }

        /** A click of the player who is playing. One click can arrive twice (as a swing and on the button). */
        void act() {
            Instant now = EventClock.now();
            if (Duration.between(swung,now).toMillis() < 200) return;
            swung = now;
            swing(seconds());
        }

        void step() {
            if (player == null) {
                tick(0);
            } else if (!player.isOnline() || player.isDead() || player.getWorld() != world
                    || player.getLocation().distanceSquared(play) > 36) {
                Player p = player;
                stop();
                if (p.isOnline()) p.sendActionBar(Text.mm("<gray>Ai plecat: runda s-a oprit.</gray>"));
            } else tick(seconds());
        }

        void stop() {
            if (player == null) return;
            player = null;
            end();
        }

        /** Ends the round and pays it, a few times a day. Playing on for fun is always allowed. */
        void finish(int points, String result) {
            Player p = player;
            stop();
            int max = settings.getInt("max"), perDay = settings.getInt("per-day"), wait = settings.getInt("cooldown");
            points = Math.min(points,max);
            p.sendMessage(Text.prefixed(result));
            if (points <= 0) return;
            if (!limits.available(id,p.getUniqueId(),EventClock.now(),perDay,wait)) {
                p.sendMessage(Text.prefixed("<gray>Runda de distractie: punctele se dau de "+perDay+" ori pe zi, la "
                        +wait/60+" minute distanta.</gray>"));
                return;
            }
            try {
                limits.mark(id,p.getUniqueId(),EventClock.now());
            } catch (IOException e) {
                plugin.getLogger().log(Level.SEVERE,"data/fair/limits.yml",e);
                return;
            }
            plugin.points().award(p,points,OWNER+"."+id,settings.getString("title",id));
        }

        void sound(String sound, float pitch) {
            for (Player p : Props.playersNear(play,24)) p.playSound(play,sound,1,pitch);
        }

        <T extends Entity> T prop(T entity) {
            props.add(Props.tag(entity,OWNER));
            return entity;
        }

        void button(Location at, float width, float height) {
            button = prop(world.spawn(at,Interaction.class,i -> {
                i.setInteractionWidth(width);
                i.setInteractionHeight(height);
                i.setResponsive(true);
            }));
        }

        void clear() {
            stop();
            props.forEach(Entity::remove);
            props.clear();
        }
    }

    /** A group of games that wakes up together, when somebody is near and its blocks are there. */
    private final class Site {
        final Location centre;
        /** Place of the board in the layouts, and the section of fair.yml with its words. */
        final Map<String,String> panels;
        final List<Booth> booths;
        final List<Entity> boards = new ArrayList<>();

        Site(Map<String,String> panels, Booth... booths) {
            this.panels = panels;
            this.booths = List.of(booths);
            centre = this.booths.getFirst().play;
        }

        /** Only where the corner has been pasted: the boards are blue. */
        boolean built() {
            var board = point(panels.keySet().iterator().next()+".board");
            return Props.loaded(board) && board.clone().subtract(board.getDirection()).getBlock().getType() == Material.BLUE_CONCRETE;
        }

        void presence() {
            boolean near = Props.anyPlayerNear(centre,NEAR) && built();
            if (near && !boards.isEmpty() && boards.stream().allMatch(Entity::isValid)) return;
            if (near || !boards.isEmpty()) close();
            if (!near) return;
            panels.forEach((place,section) -> boards.add(board(place,section)));
            booths.forEach(Booth::spawn);
        }

        void step() {
            if (!boards.isEmpty()) booths.forEach(Booth::step);
        }

        void close() {
            booths.forEach(Booth::clear);
            boards.forEach(Entity::remove);
            boards.clear();
        }
    }

    final NibiruEventsPlugin plugin;
    final FixtureModels models;
    /** For the pieces that turn (the mallet, the bell). */
    final RideModels bodies;
    private final ZoneId zone;
    private final List<Site> sites = new ArrayList<>();
    private final List<Booth> booths = new ArrayList<>();
    private YamlConfiguration yml;
    private Layout layout;
    private Limit limits;
    World world;
    private int ticks;

    public Fair(NibiruEventsPlugin plugin, FixtureModels models, ZoneId zone) {
        this.plugin = plugin;
        this.models = models;
        this.zone = zone;
        bodies = RideModels.load(plugin);
        plugin.getServer().getPluginManager().registerEvents(this,plugin);
        plugin.getServer().getScheduler().runTaskTimer(plugin,this::tick,20,1);
    }

    public void load() {
        close();
        Props.removeAll(OWNER);
        sites.clear();
        booths.clear();
        world = plugin.getServer().getWorld(plugin.getConfig().getString("venues.world","world"));
        yml = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(),"fair.yml"));
        // An older file on the server misses the newer games: they run with the values from the jar.
        try (var shipped = new InputStreamReader(plugin.getResource("fair.yml"),StandardCharsets.UTF_8)) {
            yml.setDefaults(YamlConfiguration.loadConfiguration(shipped));
            yml.options().copyDefaults(true);
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING,"fair.yml",e);
        }
        if (world == null || !yml.getBoolean("enabled",true)) return;
        try {
            layout = layout("zipline");
            var lunapark = layout("lunapark");
            layout.points.putAll(lunapark.points);
            layout.boxes.putAll(lunapark.boxes);
            limits = new Limit(new File(plugin.getDataFolder(),"data/fair/limits.yml"),zone);
            var places = section("striker.places");
            var operators = new java.util.HashMap<Booth,String>();
            var corner = new LinkedHashMap<>(Map.of("balloons","balloons"));
            corner.put("zipline","zipline");
            var games = new ArrayList<Booth>(List.of(new Balloons(this,section("balloons"))));
            for (String id : places.getKeys(false)) {
                var place = places.getConfigurationSection(id);
                if (place == null || !place.getBoolean("open",true)) continue;
                var striker = new Striker(this,section("striker"),place);
                operators.put(striker,id.equals("zipline") ? "op-fair-striker" : "op-fair-striker-"+id);
                String at = place.getString("at","striker");
                if (id.equals("zipline")) {
                    corner.put(at,"striker");
                    games.add(striker);
                } else sites.add(new Site(Map.of(at,"striker"),striker));
            }
            sites.add(new Site(corner,games.toArray(Booth[]::new)));
            for (Site site : sites) booths.addAll(site.booths);
            // The stall keepers (life.yml, operators: op-fair-balloons, op-fair-striker, op-fair-striker-lunapark) start a round.
            for (Site site : sites) for (Booth b : site.booths)
                plugin.life().duty(operators.getOrDefault(b,"op-fair-"+b.id),"*",Duty.of(b::click).when(() -> !site.boards.isEmpty())
                        .label(() -> "<b><yellow>"+b.settings.getString("title","")+"</yellow></b>\n<white>Click dreapta: joaca"));
        } catch (Exception e) {
            sites.clear();
            booths.clear();
            plugin.getLogger().log(Level.WARNING,"Jocurile de balci nu au pornit",e);
        }
    }

    private Layout layout(String name) throws IOException {
        try (var stream = plugin.getResource("layouts/"+name+".json")) {
            if (stream == null) throw new IOException("layouts/"+name+".json");
            return new Gson().fromJson(new InputStreamReader(stream,StandardCharsets.UTF_8),Layout.class);
        }
    }

    private ConfigurationSection section(String id) {
        var s = yml.getConfigurationSection(id);
        if (s == null) throw new IllegalArgumentException("fair.yml: lipseste "+id);
        return s;
    }

    Location point(String name) {
        double[] p = layout.points.get(name);
        return new Location(world,p[0],p[1],p[2],(float)p[3],0);
    }

    double[] box(String name) {
        return layout.boxes.get(name);
    }

    private void tick() {
        if (ticks++ % 20 == 0) sites.forEach(Site::presence);
        sites.forEach(Site::step);
    }

    private TextDisplay board(String place, String section) {
        var s = section(section);
        var lines = new ArrayList<String>();
        lines.add("<b><yellow>"+s.getString("title","")+"</yellow></b>");
        lines.addAll(s.getStringList("rules"));
        var at = point(place+".board");
        // The text stands on its position: start low enough for the rows to end up in the middle of the board.
        at.subtract(0,lines.size()*.0875,0);
        return sign(at,String.join("\n",lines),.7f);
    }

    TextDisplay sign(Location at, String text, float scale) {
        return world.spawn(at,TextDisplay.class,d -> {
            Props.tag(d,OWNER);
            d.text(Text.mm(text));
            d.setBillboard(Display.Billboard.FIXED);
            d.setBrightness(new Display.Brightness(15,15));
            d.setBackgroundColor(Color.fromARGB(0,0,0,0));
            d.setShadowed(true);
            d.setLineWidth(400);
            var t = d.getTransformation();
            t.getScale().set(scale);
            d.setTransformation(t);
        });
    }

    @EventHandler(ignoreCancelled=true)
    public void click(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        for (Booth b : booths) if (e.getRightClicked().equals(b.button)) {
            e.setCancelled(true);
            // The counter only takes the shots of the round; a round starts at the stall keeper.
            if (b.player == e.getPlayer()) b.act();
            else if (b.player == null) e.getPlayer().sendActionBar(Text.mm("<gold>Vorbeste cu omul de la taraba ca sa incepi.</gold>"));
            else b.click(e.getPlayer());
            return;
        }
    }

    @EventHandler
    public void swing(PlayerArmSwingEvent e) {
        for (Booth b : booths) if (b.player == e.getPlayer()) b.act();
    }

    /** The attendants are people: nobody hurts them, not even in creative. */
    @EventHandler(ignoreCancelled=true)
    public void damage(EntityDamageEvent e) {
        if (Props.isOurs(e.getEntity(),OWNER)) e.setCancelled(true);
    }

    @EventHandler
    public void quit(PlayerQuitEvent e) {
        for (Booth b : booths) if (b.player == e.getPlayer()) b.stop();
    }

    /** Takes everything out of the world; {@link #load} or the next visitor brings it back. */
    public void close() {
        sites.forEach(Site::close);
    }
}
