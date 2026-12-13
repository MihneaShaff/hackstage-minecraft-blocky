package ro.nibiru.events.rides;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/**
 * Ferris wheel ({@code Fun.ferrisWheel}): 20 gondolas on a 19-block radius around the hub 22.5 blocks above the
 * anchor, in the X-Y plane. Players wait in the boarding zone; {@link WheelCycle} decides when the wheel turns, stops
 * and loads, {@link WheelStation} shows it on the ground, and this class moves the wheel and its riders.
 */
final class FerrisWheel extends Ride implements WheelCycle.Crew<Player> {
    static final String PANEL = "panel";
    private static final String ADMIN = "nibiru.events.admin";
    private static final String[] CABINS = {"magenta", "purple", "cyan", "yellow", "pink"};
    private static final String[] GONDOLAS = {"rides_wheel_gondola", "rides_wheel_gondola_gold", "rides_wheel_gondola_ice",
            "rides_wheel_gondola_violet"};
    private static final List<String> JOKES = List.of(
            "Nu apasa pe rosu! ...Prea tarziu.",
            "Bzzt! Parul tau arata mult mai bine acum.",
            "Butonul asta face cafea. Uneori.",
            "Maneta e pentru operatori. Si pentru scarpinat pe spate.",
            "Ai pornit... lumina din baie. Roata n-are treaba.",
            "220 de volti de bun venit in statiune!");

    private final WheelCycle.Settings settings;
    private final WheelCycle<Player> cycle;
    private final WheelStation station;
    private final RideMath.Wheel wheel;
    private final Location hub;
    private final double radius, hang, view;
    private final int places;
    private final Map<Integer, BlockDisplay> cabins = new HashMap<>();
    private final Set<Player> sawTop = new HashSet<>(), landing = new HashSet<>();
    private final Map<Player, Instant> clicked = new HashMap<>();
    private Set<Player> inZone = new HashSet<>();
    private Scene.Piece rim;
    private final List<Scene.Piece> gondolas = new ArrayList<>();
    private Instant last;
    private long second;
    private boolean odd;

    FerrisWheel(RidesService service, String id, ConfigurationSection cfg, Location anchor) {
        super(service, id, cfg, anchor);
        places = Math.max(1, cfg.getInt("seats-per-gondola", 2));
        settings = new WheelCycle.Settings(Math.max(3, cfg.getInt("gondolas", 20)), places,
                Math.max(5, cfg.getDouble("countdown", 30)), Math.max(20, cfg.getDouble("turn", 75)),
                Math.max(1, cfg.getDouble("turns", 2)), Math.max(1, cfg.getDouble("ramp", 4)),
                Math.max(.3, cfg.getDouble("load-stop", .7)), Math.max(.8, cfg.getDouble("load-move", 1.5)),
                cfg.getDouble("share-distance", 1.5));
        cycle = new WheelCycle<>(settings, this);
        wheel = new RideMath.Wheel(settings.gondolas());
        hub = at("hub", 0, 22.5, 0);
        radius = cfg.getDouble("radius", 19);
        hang = cfg.getDouble("hang", 1.4);
        view = cfg.getDouble("view", 160);
        station = new WheelStation(service, this, cfg, settings.countdown());
    }

    // ------------------------------------------------------------------ models

    @Override
    List<String> models() {
        var all = new ArrayList<>(List.of(GONDOLAS));
        all.addAll(List.of("rides_wheel_base", "rides_wheel_rim", "rides_ticket_booth"));
        return all;
    }

    @Override
    String misfit() {
        return changed(Map.of("gondolas", 20.0, "seats-per-gondola", 2.0, "radius", 19.0, "hang", 1.4));
    }

    @Override
    void build() {
        scene.add("rides_wheel_base", anchor, Pose.REST);
        rim = scene.add("rides_wheel_rim", hub, Pose.REST);
        gondolas.clear();
        for (int i = 0; i < wheel.gondolas(); i++)
            gondolas.add(scene.add(GONDOLAS[i % GONDOLAS.length], hub, Pose.REST));
        pose(cycle.position());
    }

    /** The rim turns with the gondolas; the gondolas hang straight from it. */
    private void pose(double steps) {
        // Two turns bring the rim back to the same numbers, so it stays exact after days of turning.
        double wrapped = steps % (2 * wheel.gondolas());
        rim.move(hub, Pose.of(new Quaternionf().rotationZ((float) (wheel.angle(0, wrapped) - 1.5 * Math.PI))));
        for (int i = 0; i < wheel.gondolas(); i++) {
            double a = wheel.angle(i, steps);
            gondolas.get(i).move(hub.clone().add(Math.cos(a) * radius, Math.sin(a) * radius, 0), Pose.REST);
        }
    }

    @Override
    void refresh() {
        super.refresh();
        station.refresh();
    }

    @Override
    void undress() {
        super.undress();
        station.close();
    }

    private Location seatAt(int gondola, int place, double steps) {
        double a = wheel.angle(gondola, steps);
        double side = places == 1 ? 0 : (place - (places - 1) / 2.0) * .6;
        var at = hub.clone().add(Math.cos(a) * radius, Math.sin(a) * radius - hang, side);
        at.setYaw(-90);
        return at;
    }

    // ------------------------------------------------------------------ the entrance and the control desk

    @Override
    List<Button> buttons() {
        var entrance = new Button("entrance", at("entrance", 0, 0, -2), 1.6f, 2f, "<gold><bold>" + name.toUpperCase()
                + "</bold></gold>\n<white>Stai in zona luminata ca sa urci");
        if (!station.hasDesk()) return List.of(entrance);
        return List.of(entrance, new Button(PANEL, station.panel, 1.7f, 1.8f, null));
    }

    @Override
    boolean control(String button) {
        return button.equals(PANEL);
    }

    @Override
    String click(Player player, String button, Instant now) {
        if (!button.equals(PANEL))
            return "Nu trebuie sa apesi nimic: stai in zona luminata din fata arcului si pornim.";
        Instant before = clicked.get(player);
        if (before != null && Math.abs(seconds(before, now)) < 1) return null;
        clicked.put(player, now);
        station.zap(now);
        player.sendActionBar(Text.mm("<yellow>" + JOKES.get(ThreadLocalRandom.current().nextInt(JOKES.size())) + "</yellow>"));
        if (player.hasPermission(ADMIN)) player.sendMessage(Text.prefixed("<gray>Panoul rotii:</gray> "
                + "<click:run_command:'/ne rides start " + id + "'><hover:show_text:'Urca acum cine asteapta, sau reporneste roata'>"
                + "<green><bold>[PORNESTE ACUM]</bold></green></hover></click> "
                + "<click:run_command:'/ne rides stop " + id + "'><hover:show_text:'Roata sta pe loc, cu tot cu pasageri'>"
                + "<red><bold>[OPRIRE DE URGENTA]</bold></red></hover></click>"));
        return null;
    }

    @Override
    String start() {
        if (!open) return "<red>" + name + " e inchisa. Intai: /ne rides open " + id;
        if (cycle.halted()) {
            cycle.halt(false);
            station.pull();
            return "<green>" + name + " • porneste din nou";
        }
        if (cycle.startNow()) return "<green>" + name + " • urcam acum " + cycle.waiting() + " jucatori";
        return cycle.phase() == WheelCycle.Phase.CRUISE ? "<aqua>" + name + " • nu asteapta nimeni in zona de imbarcare"
                : "<aqua>" + name + " • e deja in cursa";
    }

    @Override
    String halt() {
        cycle.halt(true);
        station.pull();
        for (Player p : service.audience(anchor, 48)) p.playSound(anchor, "minecraft:block.note_block.didgeridoo", 1.5f, .6f);
        for (Player p : seats.keySet())
            p.sendActionBar(Text.mm("<red>Roata a fost oprita. Stai linistit, sau SHIFT ca sa cobori in siguranta.</red>"));
        return "<red>" + name + " • oprita de urgenta, cu " + riders() + " pasageri. Porneste cu /ne rides start " + id;
    }

    // ------------------------------------------------------------------ what WheelCycle asks for

    @Override
    public boolean seat(Player player, int gondola, int place) {
        if (!service.free(player, this)) return false;
        var seat = new Seat(seatAt(gondola, place, cycle.position()), null, new Vector3f(1), new Vector3f());
        if (!seat.mount(service, player)) {
            seat.remove();
            return false;
        }
        if (scene != null) player.setRotation(-90, 0);
        seats.put(player, seat);
        service.remember(player, exit());
        if (scene == null) cabins.computeIfAbsent(gondola, g -> Seat.spawn(cabin(g, cycle.position()),
                "minecraft:" + CABINS[g % CABINS.length] + "_stained_glass",
                new Vector3f(1.3f, 1.9f, .6f * places + .5f), new Vector3f(-.65f, -.75f, -(.6f * places + .5f) / 2)));
        service.showProps(this);
        player.playSound(player.getLocation(), "minecraft:block.iron_door.close", .5f, 1.3f);
        player.sendActionBar(Text.mm("<aqua>Cabina ta! Facem " + Math.round(settings.turns()) + " ture, cam "
                + WheelStation.clock(settings.turns() * settings.turn()) + " • SHIFT: cobori</aqua>"));
        return true;
    }

    @Override
    public void done(Player player) {
        leave(player);
        player.sendActionBar(Text.mm("<green>Multumim pentru tura! Ne vedem la urmatoarea.</green>"));
    }

    @Override
    public void full(List<Player> left) {
        for (Player p : left) p.sendMessage(Text.prefixed("<gold>Toate cabinele sunt pline. Ramai in zona: esti printre "
                + "primii la tura urmatoare, in " + WheelStation.clock(cycle.untilBoarding()) + ".</gold>"));
    }

    @Override
    public void phase(WheelCycle.Phase phase) {
        if (phase == WheelCycle.Phase.CRUISE) return;
        station.pull();
        String sound = switch (phase) {
            case BRAKE -> "minecraft:block.note_block.bell";
            case RUN -> "minecraft:block.beacon.activate";
            default -> "minecraft:block.chain.place";
        };
        for (Player p : service.audience(anchor, 40)) p.playSound(p.getLocation(), sound, .6f, 1);
        if (phase == WheelCycle.Phase.RUN) for (Player p : seats.keySet())
            p.sendActionBar(Text.mm("<aqua>Pornim! " + Math.round(settings.turns()) + " ture fara oprire • SHIFT: cobori</aqua>"));
    }

    // ------------------------------------------------------------------ every tick

    @Override
    void tick(Instant now, double dt) {
        // Own clock: a short hiccup of the server is caught up, a jump of the show clock or a long pause is not.
        double passed = last == null ? 0 : seconds(last, now);
        last = now;
        if (passed < 0 || passed > 2) passed = .05;
        for (var entry : List.copyOf(seats.entrySet()))
            if (!entry.getValue().seated()) service.leaveLater(this, entry.getKey());

        List<WheelCycle.Spot<Player>> zone = new ArrayList<>();
        if (open) for (Player p : anchor.getWorld().getPlayers()) {
            var at = p.getLocation();
            if (station.inZone(at) && !has(p) && service.free(p, this)) zone.add(new WheelCycle.Spot<>(p, at.getX(), at.getZ()));
        }
        cycle.open(open);
        cycle.tick(passed, zone);
        callout(zone);
        station.tick(now, passed, cycle);

        double steps = cycle.position();
        odd = !odd;
        // An empty wheel moves in every second tick: its displays glide over two ticks anyway.
        if (scene != null && (!seats.isEmpty() || odd && Props.anyPlayerNear(anchor, view))) pose(steps);
        for (var entry : cycle.riders().entrySet()) {
            var rider = entry.getValue();
            Seat seat = seats.get(entry.getKey());
            if (seat == null) continue;
            seat.move(seatAt(rider.gondola(), rider.place(), steps));
            sights(entry.getKey(), rider, steps);
        }
        for (var entry : cabins.entrySet()) Seat.move(entry.getValue(), cabin(entry.getKey(), steps));
    }

    /** The words a rider reads on the way. */
    private void sights(Player player, WheelCycle.Rider rider, double steps) {
        if (Math.sin(wheel.angle(rider.gondola(), steps)) > .97 && sawTop.add(player))
            player.sendActionBar(Text.mm("<light_purple>Esti in varful rotii, la "
                    + Math.round(hub.getY() + radius - anchor.getY()) + " m. Toata statiunea e la picioarele tale!</light_purple>"));
        if (steps > rider.boarded() + settings.rideSteps() - 1.5 && landing.add(player))
            player.sendActionBar(Text.mm("<aqua>Pregateste-te: cobori cand cabina ajunge jos.</aqua>"));
    }

    /** Once a second, everybody in the zone reads where they are; the last five seconds tick. */
    private void callout(List<WheelCycle.Spot<Player>> zone) {
        Set<Player> here = new HashSet<>();
        for (var spot : zone) if (cycle.waits(spot.who())) here.add(spot.who());
        for (Player p : inZone) if (!here.contains(p) && !has(p) && p.isOnline())
            p.sendActionBar(Text.mm("<gray>Ai iesit din zona de imbarcare. Revino daca vrei sa urci.</gray>"));
        boolean fresh = !inZone.containsAll(here);
        inZone = here;
        long left = (long) Math.ceil(cycle.untilBoarding() - 1e-6);
        if (here.isEmpty() || left == second && !fresh) return;
        boolean tick = left != second;
        second = left;
        boolean counting = cycle.phase() == WheelCycle.Phase.CRUISE;
        String count = WheelStation.people(cycle.waiting());
        for (Player p : here) {
            String text = cycle.halted() ? "<red>Roata e oprita de operator. Ramai in zona, reluam curand.</red>"
                    : counting ? "<green>Urcam in " + WheelStation.clock(left) + "s</green> <white>• " + count + " • iesi din zona ca sa renunti</white>"
                    : cycle.called(p) ? "<gold>Ramai in zona, cabina ta vine imediat.</gold>"
                    : "<red>Roata e in cursa.</red> <white>Urmatoarea imbarcare in " + WheelStation.clock(left) + " • " + count + "</white>";
            p.sendActionBar(Text.mm(text));
            if (tick && counting && left <= 5 && !cycle.halted())
                p.playSound(p.getLocation(), "minecraft:block.note_block.pling", .7f, left == 0 ? 2 : 1.2f);
        }
    }

    /** The cabin is centred on the gondola (between its places), facing south. */
    private Location cabin(int gondola, double steps) {
        var at = seatAt(gondola, 0, steps).add(0, 0, places == 1 ? 0 : .3 * (places - 1));
        at.setYaw(0);
        return at;
    }

    @Override
    void left(Player player) {
        cycle.left(player);
        sawTop.remove(player);
        landing.remove(player);
        clean();
    }

    /** Glass cabins exist only around riders. */
    private void clean() {
        cabins.entrySet().removeIf(entry -> {
            if (cycle.riders().values().stream().anyMatch(r -> r.gondola() == entry.getKey())) return false;
            entry.getValue().remove();
            return true;
        });
    }

    @Override
    void stop() {
        super.stop();
        cycle.reset();
        cycle.halt(false);
        clean();
        inZone.clear();
        clicked.clear();
    }

    @Override
    Collection<Display> props() {
        var all = new ArrayList<>(super.props());
        all.addAll(cabins.values());
        return all;
    }

    @Override
    String state() {
        String waiting = cycle.waiting() == 0 ? "" : ", " + WheelStation.people(cycle.waiting()) + " ("
                + WheelStation.clock(cycle.untilBoarding()) + ")";
        return (cycle.halted() ? "OPRITA DE URGENTA" : switch (cycle.phase()) {
            case CRUISE -> "se invarte goala";
            case BRAKE, LOAD -> "imbarcare";
            case RUN -> "in cursa";
        }) + ", " + riders() + " pasageri" + waiting;
    }
}
