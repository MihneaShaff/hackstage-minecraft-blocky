package ro.nibiru.events.grounds;

import io.papermc.paper.event.player.PlayerArmSwingEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.fixture.model.FixtureModels;
import ro.nibiru.events.util.EventClock;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/**
 * Football on a pitch overlay (ball physics, goals, two teams, a timed match) and the closest playable version of
 * ey's basketball and padel courts (one-player drills). See docs/SPORTS.md.
 */
public final class Sports extends Venue {
    static final long LOBBY = 10_000, MATCH = 120_000, IDLE_RESET = 20_000;
    private final Map<String, Location> courts = new LinkedHashMap<>();
    private final Map<String, Drill> drills = new HashMap<>();
    private final Map<Player, Integer> teams = new LinkedHashMap<>();
    private final Map<Player, Integer> touches = new HashMap<>();
    private final Map<Player, Location> previous = new HashMap<>();
    private final Map<String, ItemDisplay> fallback = new HashMap<>();
    private TextDisplay board;
    private Interaction hit;
    private Ball ball;
    private int east, west;
    private long end, previousTime, lastKick, kickoff;

    public Sports(NibiruEventsPlugin plugin, FixtureModels models, ZoneId zone) {
        super(plugin, models, zone, "sports");
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 20, 1);
    }

    private static long now() { return EventClock.now().toEpochMilli(); }

    @Override void layout() {
        courts.clear();
        origin = anchor("football");
        for (int x = -13; x <= 13; x++) for (int z = -8; z <= 8; z++) {
            boolean border = Math.abs(x) == 13 || Math.abs(z) == 8;
            boolean line = Math.abs(x) == 12 || Math.abs(z) == 7 || x == 0 || Math.abs(Math.hypot(x,z)-3) < .45
                    || Math.abs(x) >= 9 && Math.abs(z) <= 4 && (Math.abs(x)==9 || Math.abs(z)==4);
            block(origin,x,-1,z, border ? "purple_concrete" : line ? "white_concrete"
                    : Math.floorMod(x,6) < 3 ? "green_concrete" : "green_terracotta");
            if (border && !(Math.abs(z)==8 && Math.abs(x)<3) && !(Math.abs(x)==13 && Math.abs(z)<3))
                block(origin,x,0,z,"smooth_quartz_slab");
        }
        // The pitch is new ground, not one of ey's courts: the area, benches and scoreboard spot must be free.
        keepClear(origin, -13, 13, -8, 8, 3);
        keepClear(origin, -5, 5, 9, 9, 2);
        keepClear(origin, -3, 3, -9, -9, 4);
        Location basket = anchor("basketball");
        courts.put("basketball", basket);
        // North gate and replacement for the two block hoops in Fun.sports.
        for (int x = -1; x <= 1; x++) for (int y = 0; y < 3; y++) block(basket,x,y,-9,"air");
        for (int pole : new int[]{-13,12}) {
            int dir = -Integer.signum(pole);
            for (int y = 0; y <= 3; y++) block(basket,pole,y,0,"air");
            block(basket,pole+dir,3,0,"air");
            block(basket,pole+2*dir,2,0,"air");
        }
        for (String id : List.of("padel_north","padel_south")) {
            var net = anchor(id);
            courts.put(id, net);
            for (int z = -1; z <= 1; z++) for (int y = 0; y < 3; y++) block(net,-11,y,z,"air");
            for (int z = -5; z <= 4; z++) block(net,0,0,z,"air");
        }
    }

    private void model(String key, String model, Location at, float yaw) {
        at.setYaw(yaw);
        models.place(key, "sport_" + model, at);
    }

    @Override void spawn() {
        for (int side : new int[]{-1,1}) {
            model("goal"+side,"goal",origin.clone().add(12*side,0,0),side*90);
            var join = origin.clone().add(3.2*side,0,9);
            model("bench"+side,"bench",join.clone(),0);
            label(join.clone().add(0,1.3,0), (side < 0 ? "<aqua>VEST → E" : "<light_purple>EST → V")
                    + "\n<white>Click • intra / iesi");
            button(join, 1.8f, 1.9f, side < 0 ? "west" : "east");
        }
        model("board","board",origin.clone().add(0,0,-8.6),0);
        board = label(origin.clone().add(0,2.38,-8.28), "");
        scoreboard(now());
        for (var entry : courts.entrySet()) {
            String id = entry.getKey();
            Location centre = entry.getValue();
            boolean basket = id.equals("basketball");
            if (basket) {
                model("left","hoop",centre.clone().add(-13,0,0),-90);
                model("right","hoop",centre.clone().add(12,0,0),90);
            } else {
                model(id,"net",centre.clone().add(0,0,-.5),90);
                model(id+"bat","racket",centre.clone().add(-7,0,1),90);
            }
            Location start = centre.clone().add(basket ? 0 : -7,0,0);
            label(start.clone().add(0,1.05,0), basket ? "<gold>BASCHET • click\n<white>Tinteste un cos" :
                    "<aqua>PADEL • click\n<white>Loveste la verde");
            button(start,1.45f,1.9f,id);
        }
    }

    private void scoreboard(long time) {
        if (board == null || !board.isValid()) return;
        boolean lobby = end != 0 && time < kickoff && end - time > MATCH;
        String clock = end == 0 ? "FOTBAL" : lobby ? "START " + (kickoff - time + 999) / 1000 + "s"
                : Math.max(0, (end - time + 999) / 1000) + "s";
        board.text(Text.mm("<aqua>VEST " + west + "   <white>" + clock + "   <light_purple>" + east + " EST\n<white>"
                + (end == 0 || lobby ? "Intra la banci • " + teams.size() : "Click • Shift pentru lob")));
    }

    private boolean joined(Player p) {
        return teams.containsKey(p) || drills.values().stream().anyMatch(d -> d.player.equals(p));
    }

    @EventHandler public void quit(PlayerQuitEvent e) { leave(e.getPlayer()); }

    private void leave(Player p) {
        if (teams.remove(p) != null) {
            touches.remove(p);
            previous.remove(p);
            if (end != 0 && (!teams.containsValue(1) || !teams.containsValue(-1))) finish(false);
            scoreboard(now());
        }
        for (var d : List.copyOf(drills.values())) if (d.player.equals(p)) d.close(false);
    }

    @EventHandler(ignoreCancelled = true)
    public void interact(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        String id = hits.get(e.getRightClicked().getUniqueId());
        if (id == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (joined(p)) {
            leave(p);
            p.sendActionBar(Text.mm("<gray>Ai iesit din joc."));
            return;
        }
        if (courts.containsKey(id)) {
            if (drills.containsKey(id)) p.sendActionBar(Text.mm("<red>Ocupat"));
            else drills.put(id, new Drill(p, id));
        } else if (end == 0 || now() < end - MATCH) {
            int side = id.equals("west") ? -1 : 1;
            teams.put(p,side);
            p.sendMessage(Text.prefixed(side < 0 ? "<aqua>Vest • inscrie spre est (+X)" : "<light_purple>Est • inscrie spre vest (-X)"));
            if (end == 0 && teams.containsValue(-side)) {
                // Lobby: ten seconds for more players to join either bench, then a two-minute match.
                long time = now();
                end = time + LOBBY + MATCH;
                west = east = 0;
                reset(time);
                kickoff = time + LOBBY;
                for (Player other : teams.keySet())
                    other.sendMessage(Text.prefixed("<gold>Meciul incepe in " + LOBBY/1000 + "s. Mai pot intra jucatori."));
            } else if (end == 0) p.sendMessage(Text.prefixed("Asteapta un adversar. Click din nou pentru iesire."));
            scoreboard(now());
        } else p.sendActionBar(Text.mm("<yellow>Meci in curs"));
    }

    @EventHandler(ignoreCancelled = true)
    public void attack(PrePlayerAttackEntityEvent e) {
        if (hit == null || !hit.equals(e.getAttacked())) return;
        e.setCancelled(true);
        Player player = e.getPlayer();
        if (teams.containsKey(player)) kick(player, false, player.getLocation().getYaw());
    }

    @EventHandler public void swing(PlayerArmSwingEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        for (var d : drills.values()) if (d.player.equals(e.getPlayer())) d.swing(now());
    }

    private void kick(Player p, boolean tap, double yaw) {
        long time = now();
        if (ball == null || time < kickoff || time-lastKick < 230 || time >= end) return;
        ball.kick(yaw, !tap && p.isSneaking(), tap);
        lastKick = time;
        touches.merge(p,1,Integer::sum);
        p.playSound(p.getLocation(),"minecraft:entity.player.attack.knockback",1,1.3f);
    }

    private void reset(long time) {
        removeBall();
        ball = new Ball();
        Location at = origin.clone().add(0,.25,0);
        hit = world.spawn(origin, Interaction.class, i -> {
            Props.tag(i,id);
            i.setInteractionWidth(.78f);
            i.setInteractionHeight(.7f);
            i.setResponsive(true);
        });
        model("ball","football",at,0);
        move("ball",at, Material.SNOWBALL);
        previousTime = lastKick = time;
        kickoff = time + 1500;
    }

    private void move(String key, Location at, Material material) {
        if (models.move(key,at)) {
            var old = fallback.remove(key);
            if (old != null) old.remove();
            return;
        }
        fallback.computeIfAbsent(key, k -> world.spawn(at, ItemDisplay.class, d -> {
            Props.tag(d,id);
            d.setItemStack(new ItemStack(material));
            var transform = d.getTransformation();
            transform.getScale().set(.5f);
            d.setTransformation(transform);
            d.setTeleportDuration(1);
        })).teleport(at);
    }

    private void drop(String key) {
        models.remove(key);
        var item = fallback.remove(key);
        if (item != null) item.remove();
    }

    private void removeBall() {
        if (hit != null) hit.remove();
        hit = null;
        ball = null;
        drop("ball");
    }

    private void tick() {
        if (!active || entities.isEmpty()) return;
        long time = now();
        for (var d : List.copyOf(drills.values())) d.tick(time);
        for (var p : List.copyOf(teams.keySet())) {
            if (!near(p,origin,18)) leave(p);
        }
        if (end == 0) return;
        if (time >= end) {
            finish(true);
            return;
        }
        if (time - lastKick > IDLE_RESET || hit == null || !hit.isValid()) {
            reset(time);
            if (time < end) scoreboard(time);
        }
        if (time/1000 != previousTime/1000) scoreboard(time);
        double dt = Math.clamp((time-previousTime)/1000.0,0,.2);
        previousTime = time;
        boolean moving = !ball.resting();
        while (moving && dt > 0) {
            double step = Math.min(dt,.025);
            int goal = ball.step(step);
            if (goal != 0) {
                if (goal > 0) west++; else east++;
                for (Player p : Props.playersNear(origin,30)) {
                    p.spawnParticle(Particle.FIREWORK,origin.clone().add(12*goal,1,0),65, .5,1,2,.15);
                    for (int side : new int[]{-1, 1}) {
                        p.playSound(origin.clone().add(4*side, 1, 8), "minecraft:entity.villager.celebrate", 1.6f, 1 + .18f*side);
                    }
                    p.sendActionBar(Text.mm("<gold>GOL! • Vest " + west + " - " + east + " Est"));
                }
                reset(time);
                scoreboard(time);
                return;
            }
            dt -= step;
        }
        var centre = origin.clone().add(ball.x,ball.y,ball.z);
        if (moving) {
            move("ball",centre,Material.SNOWBALL);
            hit.teleport(centre.clone().subtract(0,.25,0));
        }
        for (Player p : teams.keySet()) {
            var at = p.getLocation();
            var before = previous.put(p,at);
            if (before == null || at.distanceSquared(centre) >= 1.15) continue;
            double dx = at.getX()-before.getX(), dz = at.getZ()-before.getZ();
            if (Ball.walkingInto(dx, dz, centre.getX()-before.getX(), centre.getZ()-before.getZ()))
                kick(p, true, Ball.yaw(dx, dz));
        }
    }

    private boolean near(Player p, Location l, double radius) {
        return p.isOnline() && !p.isDead() && p.getWorld()==world && p.getLocation().distanceSquared(l)<=radius*radius;
    }

    private void pay(Player p, String game, boolean won) {
        if (!limits.available(game,p.getUniqueId(),EventClock.now(),3,600)) {
            p.sendMessage(Text.prefixed("<gray>Pauza de puncte sau limita zilnica."));
        } else if (plugin.points().award(p, won ? 25 : 8, "sports:"+game,game) > 0) mark(p,game);
    }

    private void finish(boolean full) {
        end = 0;
        removeBall();
        teams.forEach((p,side) -> {
            p.sendMessage(Text.prefixed(full ? "<gold>Final • Vest " + west + " - " + east + " Est" : "Meci oprit • echipa incompleta"));
            if (full && touches.getOrDefault(p,0)>0) pay(p,"football",side*(east-west)>0);
        });
        teams.clear();
        previous.clear();
        touches.clear();
        scoreboard(now());
    }

    @Override void stop() {
        if (end != 0) finish(false);
        teams.clear();
        for (var d : List.copyOf(drills.values())) d.close(false);
    }

    /** One visitor per court. Swings use the view vector even when aiming above the hoop. */
    private final class Drill {
        final Player player;
        final String key;
        final boolean basket;
        final Location centre;
        final long start = now();
        long launch, cycle = -1;
        int score, attempts;
        Location from, to;

        Drill(Player p, String id) {
            player = p;
            key = id+"-ball";
            centre = courts.get(id);
            basket = id.equals("basketball");
            model(key,basket ? "basketball" : "padel",centre.clone().add(0,1,0),0);
            p.sendMessage(Text.prefixed(basket ? "Tinteste inelul. Click stanga cand puterea atinge tinta. 5 mingi, castigi la 8."
                    : "Stai langa racheta. Click stanga la VERDE. Castigi cu 8 retururi din 12."));
        }

        void swing(long time) {
            if (!near(player,centre,13) || time-start < 350 || time-start >= 30000) return;
            if (basket) {
                if (time-launch < 1000 || attempts>=5) return;
                from = player.getEyeLocation();
                Location rim = rim();
                var delta = rim.toVector().subtract(from.toVector());
                double power = Ball.power(time-start);
                int result = Ball.basket(delta.normalize().dot(from.getDirection()),power,from.distance(rim));
                to = result > 0 ? rim : from.clone().add(from.getDirection().multiply(.7 + 16*power));
                score += result;
                attempts++;
                launch = time;
                cue(result);
            } else {
                long n = (time-start)/2500;
                if (cycle == n || n>=12) return;
                cycle = n;
                boolean good = Ball.returnable((time-start)%2500) && near(player,centre.clone().add(-7,0,0),3);
                attempts++;
                if (good) { score++; launch = time; }
                cue(good ? 1 : 0);
            }
        }

        Location rim() {
            return centre.clone().add(player.getEyeLocation().getDirection().getX() < 0 ? -11 : 10, 3, 0);
        }

        void cue(int value) {
            player.playSound(player.getLocation(),value > 0 ? "minecraft:entity.arrow.hit_player" : "minecraft:block.note_block.bass",1,1);
        }

        void tick(long time) {
            long ms = time-start;
            if (!near(player,centre,13)) { close(false); return; }
            if (ms>=30000 || basket && attempts>=5 && time-launch>=1000) { close(true); return; }
            String prompt;
            Location at;
            if (basket) {
                double t = (time-launch)/1000.0;
                if (t<1 && from != null) {
                    at = from.clone().add(to.clone().subtract(from).multiply(t)).add(0,9*t*(1-t),0);
                } else at = player.getEyeLocation().add(0,-.75,0).add(player.getLocation().getDirection().multiply(.65));
                long target = Math.min(95,Math.round(player.getEyeLocation().distance(rim())*100/16));
                long power = Math.round(Ball.power(ms)*100);
                prompt = (Math.abs(power-target)<=12 ? "<green>" : "<yellow>") + "Putere " + power + "% • tinta " + target + "% • " + attempts + "/5";
            } else {
                long phase = ms%2500;
                boolean returned = launch>=start && launch >= time-phase;
                double t = returned ? Math.min(1,(time-launch)/(double)(2500-launch+time-phase)) : Math.min(1,phase/1850.0);
                at = centre.clone().add((returned ? -7 : 7)*(1-2*t),1+6*t*(1-t),0);
                prompt = cycle == ms/2500 ? returned ? "<green>+1" : "<red>Ratat" :
                        Ball.returnable(phase) ? "<green>VERDE • CLICK!" : "<yellow>Asteapta";
            }
            move(key,at,basket ? Material.ORANGE_CONCRETE : Material.SLIME_BALL);
            player.sendActionBar(Text.mm(prompt + " <white>• " + score + " puncte • " + (30-ms/1000) + "s"));
        }

        void close(boolean full) {
            drop(key);
            drills.values().remove(this);
            if (!full) return;
            player.sendMessage(Text.prefixed("<gold>Scor " + score + (score>=8 ? " • Victorie!" : "")));
            if (attempts>=3) pay(player,basket ? "basketball" : "padel",score>=8);
        }
    }
}
