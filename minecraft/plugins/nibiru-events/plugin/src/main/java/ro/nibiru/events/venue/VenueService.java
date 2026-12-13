package ro.nibiru.events.venue;

import java.io.File;
import java.util.*;
import org.bukkit.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.fixture.model.FixtureModels;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

public final class VenueService implements Listener {
    public static final List<String> NAMES=List.of("central","vip","ziplines","backstage","spacetheatre","fool","arena","market","fences","beraria","trampoline");
    private final Map<String, LandmarkShow> shows=new HashMap<>();
    private final NibiruEventsPlugin plugin;
    private final FixtureModels models;
    private final Map<String,VenueOverlay> overlays=new LinkedHashMap<>();
    private final Map<String,VenuePlan> live=new HashMap<>();
    private final Map<VenuePlan.Stop,Interaction> hits=new HashMap<>();
    private final Vip vip=new Vip();
    private final ZipRides rides;
    private final Beraria beraria;
    private final Trampolines trampolines;
    private World world;
    private int ticks;

    public VenueService(NibiruEventsPlugin plugin, FixtureModels models) {
        this.plugin=plugin;
        this.models=models;
        rides=new ZipRides(plugin,models);
        beraria=new Beraria(plugin);
        trampolines=new Trampolines(plugin);
        for (Listener listener : List.of(this,vip,rides,beraria,trampolines)) Bukkit.getPluginManager().registerEvents(listener,plugin);
        Bukkit.getScheduler().runTaskTimer(plugin,this::tick,1,1);
    }

    public void load() {
        shutdown();
        world=Bukkit.getWorld(plugin.getConfig().getString("venues.world","world"));
        if (world==null) return;
        rides.load(world,new File(plugin.getDataFolder(),"ziplines.yml"));
        for (var name : NAMES) {
            var overlay=new VenueOverlay(world,plugin.getDataFolder().toPath().resolve("data/venues"),name,this);
            overlays.put(name,overlay);
            if (overlay.active) open(name);
        }
    }

    public void shutdown() {
        for (var name : List.copyOf(live.keySet())) close(name);
        overlays.values().forEach(VenueOverlay::release);
        overlays.clear();
        rides.close();
        models.closeAll();
    }

    public String command(String name,String action) {
        var overlay=overlays.get(name);
        if (overlay==null) return "<red>Lumea lipseste - verifica venues.world in config.yml";
        try {
            if (!action.equals("status")) {
                overlay.begin(name,action.equals("restore"));
                close(name);
            }
            return name+" - "+overlay.status();
        } catch (Exception ex) { return "<red>"+Text.escape(ex.getMessage()); }
    }

    VenuePlan plan(String name) throws Exception {
        if (name.equals("market") && !plugin.food().readyForMarket(world))
            throw new IllegalStateException("Verifica /ne food status si lumea ancorei food_row");
        if (!name.equals("fences")) return new VenuePlan(name);
        return FencePlan.load(new File(plugin.getDataFolder(),"fences.yml"), id -> {
            Location at=plugin.zones().anchor(id).filter(a -> a.getWorld()==world)
                    .orElseThrow(() -> new IllegalArgumentException("Ancora: "+id));
            return new VenuePlan.Pos(at.getBlockX(),at.getBlockY(),at.getBlockZ());
        }, id -> plugin.brands().get(id).isPresent());
    }

    private void open(String name) {
        var plan=overlays.get(name).layout();
        live.put(name,plan);
        rides.venue(name,true);
        if (name.equals("spacetheatre") || name.equals("fool")) {
            String id=name.equals("fool") ? "fool_mic" : "dome_sky";
            plugin.zones().anchor(id).filter(a -> a.getWorld()==world).ifPresentOrElse(
                    at -> shows.put(name,new LandmarkShow(plugin,at,plan)),
                    () -> plugin.getLogger().warning("Missing venue anchor in venues.world: "+id));
        }
        if (name.equals("market") || name.equals("fences")) return;
        if (name.equals("central")) plugin.fixtures().centralBuilt(true);
        if (name.equals("beraria")) beraria.open(world);
        if (name.equals("trampoline")) trampolines.open(world);
        var config=YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(),"venue-staff.yml"));
        // An older server copy without this venue's crew falls back to the sections shipped in the jar.
        if (config.getKeys(false).stream().noneMatch(id -> id.startsWith(name+"-"))) {
            var shipped=plugin.getResource("venue-staff.yml");
            if (shipped!=null) try (var in=new java.io.InputStreamReader(shipped,java.nio.charset.StandardCharsets.UTF_8)) {
                config=YamlConfiguration.loadConfiguration(in);
            } catch (java.io.IOException ignored) {}
        }
        for (var id : config.getKeys(false)) if (id.startsWith(name+"-")) {
            plugin.life().venue(id,config.getConfigurationSection(id));
            // The bartenders pour: a click on one opens the menu of the nearest bar (no click box over the counter).
            for (String staff : List.of("bartender*","barman*"))
                plugin.life().duty(id,staff,ro.nibiru.events.life.Duty.of(p -> bar(p,name)).when(() -> live.containsKey(name))
                        .says("Ce iti torn? Alege din meniu!"));
        }
        for (var piece : plan.pieces) {
            var at=new Location(world,piece.x(),piece.y(),piece.z(),piece.yaw(),0);
            models.place(key(name,piece),piece.model(),at);
        }
    }

    private static String key(String name,VenuePlan.Piece piece) {
        return name+"-"+piece.model()+"-"+piece.x()+"-"+piece.z();
    }

    private void close(String name) {
        var plan=live.remove(name);
        if (plan==null) return;
        if (name.equals("central")) plugin.fixtures().centralBuilt(false);
        if (name.equals("market")) plugin.food().closeMarket();
        vip.close(plan,name.equals("vip"));
        var show=shows.remove(name);
        if (show!=null) show.close();
        rides.venue(name,false);
        if (name.equals("beraria")) beraria.close();
        if (name.equals("trampoline")) trampolines.close();
        plugin.life().closeVenue(name);
        for (var piece : plan.pieces) models.remove(key(name,piece));
        for (var stop : plan.stops) {
            Interaction hit=hits.remove(stop);
            if (hit!=null) hit.remove();
        }
    }

    private Location at(VenuePlan.Stop stop) {
        var p=stop.pos();
        return new Location(world,p.x()+.5,p.y(),p.z()+.5);
    }

    private void tick() {
        ticks++;
        overlays.forEach((name,overlay) -> {
            overlay.tick();
            if (overlay.active && !live.containsKey(name)) open(name);
        });
        rides.tick();
        if (live.containsKey("beraria")) beraria.tick();
        if (live.containsKey("trampoline")) trampolines.tick();
        if (ticks%5!=0) return;
        for (String name : List.of("market","fences")) {
            var layout=live.get(name);
            if (layout==null) continue;
            for (var piece : layout.pieces) {
                var at=new Location(world,piece.x(),piece.y(),piece.z(),piece.yaw(),0);
                String key=key(name,piece);
                boolean near=Props.loaded(at) && Props.anyPlayerNear(at,56);
                if (near) models.nearby(key,piece.model(),at);
                else models.remove(key);
                if (name.equals("market") && !piece.model().equals("food_garden"))
                    plugin.food().market(key,piece.model().substring(5),at,near);
            }
        }
        if (live.containsKey("backstage")) BackstageGate.check(world);
        if (world==null) return;
        vip.tick(world,live.containsKey("vip"),plugin);
        shows.values().forEach(LandmarkShow::tick);
        for (var entry : live.entrySet()) for (var stop : entry.getValue().stops) {
            if (stop.bar() && !barless(entry.getKey())) continue;   // a bartender serves this bar
            var location=at(stop);
            boolean local=shows.containsKey(entry.getKey());
            if (!Props.loaded(location) || !Props.anyPlayerNear(location,local ? 8 : 40)) {
                Interaction old=hits.remove(stop);
                if (old!=null) old.remove();
                continue;
            }
            if (!hits.containsKey(stop) || !hits.get(stop).isValid()) {
                hits.put(stop,world.spawn(location,Interaction.class,i -> {
                    Props.tag(i,entry.getKey());
                    if (local) i.setVisibleByDefault(false);
                    i.setInteractionWidth(stop.bar() ? 3f : .96f);
                    i.setInteractionHeight(1.15f);
                }));
            }
            if (local)
                Props.audience(plugin,hits.get(stop),Props.playersNear(location,8));
        }
        if (hits.isEmpty()) return;
        for (var player : world.getPlayers()) {
            if (player.isInsideVehicle()) continue;
            if (player.getTargetEntity(4) instanceof Interaction target) {
                hits.forEach((stop,hit) -> {
                    if (target.equals(hit)) player.sendActionBar(Text.mm("<gold>"+stop.label()+"</gold>"));
                });
            }
        }
    }

    @EventHandler(ignoreCancelled=true)
    public void gate(org.bukkit.event.player.PlayerInteractEvent event) {
        if (live.containsKey("backstage")) BackstageGate.click(world,event);
    }

    /** True for a venue without a bartender in venue-staff.yml: its bars keep their click box. */
    private boolean barless(String venue) {
        return plugin.life().all().stream().noneMatch(area -> area.id().startsWith(venue+"-")
                && area.npcs().keySet().stream().anyMatch(id -> id.startsWith("bartender") || id.startsWith("barman")));
    }

    /** A bartender was clicked: the menu of the bar nearest to the player. */
    private boolean bar(Player player, String venue) {
        var plan=live.get(venue);
        if (plan==null || player.getWorld()!=world) return false;
        var stop=plan.stops.stream().filter(VenuePlan.Stop::bar)
                .min(java.util.Comparator.comparingDouble(s -> at(s).distanceSquared(player.getLocation()))).orElse(null);
        if (stop==null || at(stop).distanceSquared(player.getLocation())>100) {
            player.sendActionBar(Text.mm("<gold>Vino la bar.</gold>"));
            return false;
        }
        var location=at(stop);
        if (venue.equals("beraria") && beraria.click(player,stop,location,plan)) return true;
        var show=shows.get(venue);
        if (show!=null) show.face(location);
        vip.click(player,stop,location,venue,plugin);
        return true;
    }

    @EventHandler(ignoreCancelled=true)
    public void click(PlayerInteractEntityEvent event) {
        if (event.getHand()!=EquipmentSlot.HAND || !(event.getRightClicked() instanceof Interaction hit)) return;
        for (var entry : hits.entrySet()) if (entry.getValue().equals(hit)) {
            event.setCancelled(true);
            var stop=entry.getKey();
            var player=event.getPlayer();
            if (player.getWorld()!=world || player.getLocation().distanceSquared(at(stop))>25) {
                player.sendActionBar(Text.mm("<gold>Vino mai aproape.</gold>"));
                return;
            }
            var location=at(stop);
            String venue=live.entrySet().stream().filter(e -> e.getValue().stops.contains(stop))
                    .map(Map.Entry::getKey).findFirst().orElse("vip");
            if (venue.equals("beraria") && beraria.click(player,stop,location,live.get(venue))) return;
            var show=shows.get(venue);
            if (show!=null) show.face(location);
            vip.click(player,stop,location,venue,plugin);
            return;
        }
    }
}
