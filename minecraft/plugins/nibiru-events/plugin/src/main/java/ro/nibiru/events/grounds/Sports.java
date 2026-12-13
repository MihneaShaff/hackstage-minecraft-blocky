package ro.nibiru.events.grounds;

import io.papermc.paper.event.player.PlayerArmSwingEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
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
import ro.nibiru.events.life.MatchNpc;
import ro.nibiru.events.util.EventClock;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/** Clock-driven court matches. See docs/SPORTS.md. */
public final class Sports extends Venue {
    static final long LOBBY = MatchNpc.WAIT_MS, MATCH = 120_000, IDLE_RESET = 20_000;
    private final Map<String, Location> courts = new LinkedHashMap<>();
    private final Map<String, Court> matches = new HashMap<>();
    private final Map<Player, Integer> teams = new LinkedHashMap<>();
    private final Map<Player, Integer> touches = new HashMap<>();
    private final Map<Player, Location> previous = new HashMap<>();
    private final Map<String, ItemDisplay> fallback = new HashMap<>();
    private TextDisplay board;
    private Interaction hit;
    private Ball ball;
    private MatchNpc striker;
    private double botX, botZ;
    private int botSide;
    private long chaseAt, audienceAt;
    private int east, west;
    private long end, previousTime, lastKick, kickoff;

    public Sports(NibiruEventsPlugin plugin, FixtureModels models, ZoneId zone) {
        super(plugin, models, zone, "sports");
        models.audienceRadius(40);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 20, 1);
        // Referees (life.yml, operators: op-sports-football, op-sports-basketball). The benches still take clicks too.
        plugin.life().duty("op-sports-football", "*", ro.nibiru.events.life.Duty.of(p -> use(p, joined(p) ? "west" : smallerTeam()))
                .when(() -> active && !entities.isEmpty())
                .label(() -> "<aqua>FOTBAL</aqua> <white>" + teams.size() + " in joc</white>\n<white>Click dreapta: intra / iesi"));
        plugin.life().duty("op-sports-basketball", "*", ro.nibiru.events.life.Duty.of(p -> use(p, "basketball"))
                .when(() -> active && !entities.isEmpty())
                .label(() -> "<gold>BASCHET</gold>\n<white>Click dreapta: tinteste un cos"));
    }

    private String smallerTeam() {
        long w = teams.values().stream().filter(side -> side < 0).count();
        return w <= teams.size() - w ? "west" : "east";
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
            if (basket) continue;   // the basketball referee starts it (op-sports-basketball)
            Location start = centre.clone().add(-7,0,1);
            label(start.clone().add(0,2.1,0), "<aqua>PADEL • click\n<white>1v1 sau NPC");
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
        return teams.containsKey(p) || matches.values().stream().anyMatch(d -> d.has(p));
    }

    @EventHandler public void quit(PlayerQuitEvent e) { leave(e.getPlayer()); }

    private void leave(Player p) {
        if (teams.remove(p) != null) {
            touches.remove(p);
            previous.remove(p);
            if (teams.isEmpty() || striker == null && now() >= end - MATCH && (!teams.containsValue(1) || !teams.containsValue(-1))) finish(false);
            scoreboard(now());
        }
        for (var d : List.copyOf(matches.values())) if (d.has(p)) d.close(false);
    }

    @EventHandler(ignoreCancelled = true)
    public void interact(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        String id = hits.get(e.getRightClicked().getUniqueId());
        if (id == null) return;
        e.setCancelled(true);
        use(e.getPlayer(), id);
    }

    /** A bench, a racket stand or a referee: joins (true) or leaves the game. */
    boolean use(Player p, String id) {
        if (joined(p)) {
            leave(p);
            p.sendActionBar(Text.mm("<gray>Ai iesit din joc."));
            return false;
        }
        if (courts.containsKey(id)) {
            var court = matches.computeIfAbsent(id, Court::new);
            court.join(p);
            return court.has(p);
        } else if (end == 0 || now() < end - MATCH) {
            int side = id.equals("west") ? -1 : 1;
            teams.put(p,side);
            p.sendMessage(Text.prefixed(side < 0 ? "<aqua>Vest • inscrie spre est (+X)" : "<light_purple>Est • inscrie spre vest (-X)"));
            if (end == 0) {
                long time = now();
                end = time + LOBBY + MATCH;
                west = east = 0;
                reset(time);
                kickoff = time + LOBBY;
            }
            p.sendMessage(Text.prefixed("Start in " + ((kickoff-now()+999)/1000)
                    + "s. Fara adversar intra un NPC. Click din nou pentru iesire."));
            scoreboard(now());
            return true;
        }
        p.sendActionBar(Text.mm("<yellow>Meci in curs"));
        return false;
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
        for (var d : matches.values()) if (d.has(e.getPlayer())) d.swing(e.getPlayer(),now());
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
            i.setVisibleByDefault(false);
            i.setInteractionWidth(.78f);
            i.setInteractionHeight(.7f);
            i.setResponsive(true);
        });
        model("ball","football",at,0);
        move("ball",at, Material.SNOWBALL);
        if (striker != null) {
            botX = botSide*6;
            botZ = 0;
            chaseAt = time + 1800;
        }
        audienceAt = 0;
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
            d.setVisibleByDefault(false);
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
        for (var d : List.copyOf(matches.values())) d.tick(time);
        for (var p : List.copyOf(teams.keySet())) {
            if (!near(p,origin,18)) leave(p);
        }
        if (time >= audienceAt) {
            models.refreshAudience();
            entities.forEach(e -> MatchNpc.audience(plugin,e,40));
            if (hit != null) MatchNpc.audience(plugin,hit,36);
            fallback.values().forEach(d -> MatchNpc.audience(plugin,d,36));
            audienceAt = time + 250;
        }
        if (end == 0) return;
        int missing = Ball.missingSide(teams.containsValue(-1),teams.containsValue(1));
        if (time >= end-MATCH && striker == null && missing != 0) {
            botSide = missing;
            botX = botSide*6;
            botZ = 0;
            chaseAt = time + 300;
            striker = new MatchNpc(plugin,origin.clone().add(botX,0,0));
            teams.keySet().forEach(p -> p.sendMessage(Text.prefixed("Joci contra unui NPC.")));
        }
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
        double elapsed = dt;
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
        if (striker != null) chase(time,elapsed);
        for (Player p : teams.keySet()) {
            var at = p.getLocation();
            var before = previous.put(p,at);
            if (before == null || at.distanceSquared(centre) >= 1.15) continue;
            double dx = at.getX()-before.getX(), dz = at.getZ()-before.getZ();
            if (Ball.walkingInto(dx, dz, centre.getX()-before.getX(), centre.getZ()-before.getZ()))
                kick(p, true, Ball.yaw(dx, dz));
        }
    }

    private void chase(long time, double dt) {
        double dx = ball.x-botX, dz = ball.z-botZ;
        double distance = Math.hypot(dx,dz);
        if (time >= chaseAt && time >= kickoff) {
            double scale = Math.min(1,3.8*dt/Math.max(.01,distance));
            botX += dx*scale;
            botZ += dz*scale;
            if (distance < 1.35 && ball.y < 1.7 && time-lastKick >= 410) {
                double target = ThreadLocalRandom.current().nextDouble(-3.8,3.8);
                ball.kick(Ball.yaw(-botSide*12-ball.x,target-ball.z),false,false);
                striker.swing();
                lastKick = time;
                chaseAt = time + 650;
            }
        }
        Location at = origin.clone().add(botX,0,botZ);
        at.setYaw((float)Ball.yaw(dx,dz));
        striker.update(time,at);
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
        if (striker != null) striker.remove();
        striker = null;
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
        for (var d : List.copyOf(matches.values())) d.close(false);
    }

    private final class Court {
        final String id, key;
        final Location centre;
        final boolean basket;
        final Player[] players = new Player[2];
        final int[] score = new int[2], attempts = new int[2];
        final Shot[] shots = {new Shot(),new Shot()};
        final Padel rally = new Padel();
        final long start = now()+MatchNpc.WAIT_MS;
        long previousTime, readyAt, reactAt;
        boolean started, miss;
        double npcZ = -.5;
        MatchNpc npc;

        Court(String id) {
            this.id = id;
            key = id+"-ball";
            centre = courts.get(id);
            basket = id.equals("basketball");
        }

        boolean has(Player p) { return p.equals(players[0]) || p.equals(players[1]); }

        void join(Player p) {
            if (started || players[1] != null) {
                p.sendActionBar(Text.mm("<red>Ocupat"));
                return;
            }
            players[players[0] == null ? 0 : 1] = p;
            p.sendMessage(Text.prefixed("Click din nou pentru iesire. Fara adversar intra un NPC."));
        }

        Location baseline(int side) {
            Location at = centre.clone().add(7.5*side,0,-.5);
            at.setYaw(side*90);
            return at;
        }

        void begin(long time) {
            started = true;
            previousTime = time;
            if (players[1] == null) {
                npc = new MatchNpc(plugin, basket ? shooter() : baseline(1));
                players[0].sendMessage(Text.prefixed("Joci contra unui NPC."));
            }
            for (int i=0; i<2; i++) {
                Player p = players[i];
                if (p == null) continue;
                if (!basket && !p.teleport(baseline(i*2-1))) { close(false); return; }
                p.sendMessage(Text.prefixed(basket ? "Tinteste inelul. Click stanga la puterea ceruta. 5 mingi."
                        : "Click stanga la verde. Tinteste spre colturi. Primul la 5 castiga!"));
            }
            if (basket) {
                for (int i=0; i<2; i++) model(key+i,"basketball",centre.clone().add(0,1,0),0);
            } else {
                model(key,"padel",baseline(-1).add(0,1,0),0);
                serve(time);
            }
            audienceAt = 0;
        }

        void serve(long time) {
            rally.ready(Padel.server(score[0],score[1]));
            readyAt = time+900;
            npcZ = -.5;
        }

        boolean canHit(int i, long time) {
            Location at = players[i].getLocation();
            return time >= readyAt && (!rally.serving || time-readyAt < 6000)
                    && rally.reachable(i*2-1, at.getX()-centre.getX(),at.getZ()-centre.getZ());
        }

        void swing(Player p, long time) {
            if (!started || !near(p,centre,13) || time-start >= (basket ? 30000 : 120000)) return;
            int i = players[0].equals(p) ? 0 : 1;
            if (basket) {
                shots[i].shoot(i,time);
            } else if (canHit(i,time)) {
                Location eye = p.getEyeLocation();
                double aim = eye.getDirection().getZ()*1.7;
                rally.strike(aim,eye.getPitch()>55);
                attempts[i]++;
                p.playSound(p.getLocation(),"minecraft:entity.arrow.hit_player",1,1);
                reactAt = time+400;
                miss = ThreadLocalRandom.current().nextDouble() < .10 + .18*Math.min(1,Math.abs(aim));
            }
        }

        void tick(long time) {
            for (Player p : players) {
                if (p == null) continue;
                if (!near(p,centre,13) || !basket && (Math.abs(p.getZ()-centre.getZ()+.5)>5.5
                        || Math.abs(p.getX()-centre.getX()+.5)>10.5 || Math.abs(p.getY()-centre.getY())>3)) {
                    close(false);
                    return;
                }
                if (time < start) p.sendActionBar(Text.mm("<yellow>" + (players[1]==null ? "Astept adversar" : "Start")
                        + " • " + ((start-time+999)/1000) + "s"));
            }
            if (time < start) return;
            if (!started) {
                begin(time);
                if (!matches.containsKey(id)) return;
            }
            long ms = time-start;
            if (ms >= (basket ? 30000 : 120000)) { close(true); return; }
            if (basket) {
                if (npc != null) {
                    npc.update(time,null);
                    if (ms >= 2400+attempts[1]*4600) shots[1].shoot(1,time);
                }
                for (int i=0; i<2; i++) shots[i].show(i,time);
                if (attempts[0]==5 && attempts[1]==5 && time-Math.max(shots[0].launch,shots[1].launch)>=1000)
                    close(true);
            } else padel(time,Math.clamp((time-previousTime)/1000.0,0,.5));
            previousTime = time;
        }

        void padel(long time, double dt) {
            int winner = rally.point(time-readyAt,dt);
            if (winner != 0) {
                int i = winner<0 ? 0 : 1;
                score[i]++;
                if (score[i]==5) { close(true); return; }
                for (int side=0; side<2; side++) {
                    if (players[side] != null) players[side].sendMessage(Text.prefixed(
                            side == i ? "<green>Punct pentru tine!" : "Punct adversar."));
                }
                serve(time);
            }
            if (npc != null) {
                if (time >= reactAt && rally.receiver == 1) {
                    npcZ += Math.clamp(rally.z-npcZ,-dt*3.4,dt*3.4);
                    if (rally.serving ? time >= readyAt+750 :
                            !miss && rally.bounces == 1 && rally.reachable(1,7.5,npcZ)) {
                        rally.strike(ThreadLocalRandom.current().nextDouble(-.85,.85),false);
                        npc.swing();
                    }
                }
                npc.update(time,baseline(1).add(0,0,npcZ+.5));
            }
            Location at = centre.clone().add(rally.x,rally.y,rally.z);
            move(key,at,Material.SLIME_BALL);
            for (int i=0; i<2; i++) {
                Player p = players[i];
                if (p == null) continue;
                int side = i*2-1;
                String cue = canHit(i,time) ? rally.serving ? "<green>SERVESTE • CLICK! " + (6-(time-readyAt)/1000) + "s" : "<green>CLICK!"
                        : rally.receiver != side ? "Adversarul" : rally.serving ? "Mergi la minge" : "Pregateste returul";
                if (side*(p.getX()-centre.getX())<=0) cue = "<red>Revino in terenul tau!";
                hud(i,cue,120-(time-start)/1000);
            }
        }

        void hud(int i,String cue,long seconds) {
            players[i].sendActionBar(Text.mm(cue+" <white>• "+score[i]+" - "+score[1-i]+" • "+seconds+"s"));
        }

        Location shooter() {
            Location at = centre.clone().add(2,0,3);
            at.setYaw(-90);
            return at;
        }

        final class Shot {
            long launch;
            Location from, to;

            Location rim(Player p) {
                return centre.clone().add(p != null && p.getEyeLocation().getDirection().getX()<0 ? -11 : 10,3,0);
            }

            void shoot(int i,long time) {
                if (time-start<350 || time-launch<1000 || attempts[i]>=5) return;
                Player p = players[i];
                from = p == null ? shooter().add(0,1.6,0) : p.getEyeLocation();
                Location rim = rim(p);
                double distance = from.distance(rim);
                var direction = rim.toVector().subtract(from.toVector()).normalize();
                double aim = p == null ? 1 : direction.dot(from.getDirection());
                double power = p == null ? distance/16 + ThreadLocalRandom.current().nextDouble(-.22,.22)
                        : Ball.power(time-start);
                int result = Ball.basket(aim,power,distance);
                to = result > 0 ? rim : from.clone().add((p == null ? direction : from.getDirection()).multiply(.7+16*power));
                score[i] += result;
                attempts[i]++;
                launch = time;
                if (p == null) npc.swing();
                else p.playSound(p.getLocation(),result>0 ? "minecraft:entity.arrow.hit_player" : "minecraft:block.note_block.bass",1,1);
            }

            void show(int i,long time) {
                Player p = players[i];
                double t = (time-launch)/1000.0;
                Location at;
                if (t<1 && from != null) {
                    at = from.clone().add(to.clone().subtract(from).multiply(t)).add(0,9*t*(1-t),0);
                } else if (p == null) at = shooter().add(.65,1,0);
                else at = p.getEyeLocation().add(0,-.75,0).add(p.getLocation().getDirection().multiply(.65));
                move(key+i,at,Material.ORANGE_CONCRETE);
                if (p == null) return;
                long ms = time-start;
                long target = Math.min(95,Math.round(p.getEyeLocation().distance(rim(p))*100/16));
                long power = Math.round(Ball.power(ms)*100);
                hud(i,attempts[i]==5 ? "Gata" : (Math.abs(power-target)<=12 ? "<green>" : "<yellow>")
                        + "Putere "+power+"% • tinta "+target+"% • "+attempts[i]+"/5",30-ms/1000);
            }
        }

        void close(boolean full) {
            matches.remove(id);
            if (npc != null) npc.remove();
            if (basket) { drop(key+0); drop(key+1); }
            else drop(key);
            for (int i=0; i<2; i++) {
                Player p = players[i];
                if (p == null) continue;
                boolean won = score[i]>score[1-i];
                p.sendMessage(Text.prefixed(full ? "<gold>Scor "+score[i]+" - "+score[1-i]+(won ? " • Victorie!" : "")
                        : "Meci oprit."));
                if (full && attempts[i]>=3) pay(p,basket ? "basketball" : "padel",won);
            }
        }
    }
}
