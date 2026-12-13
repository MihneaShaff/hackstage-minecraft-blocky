package ro.nibiru.events.stage;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Interaction;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.scheduler.BukkitTask;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.util.EventClock;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

final class FohService implements Listener {
    private static final String BUTTONS = "<green><click:run_command:'/ne foh play'>[PLAY]</click> "
            + "<aqua><click:run_command:'/ne foh loop'>[LOOP]</click> "
            + "<yellow><click:run_command:'/ne foh stop'>[STOP]</click> "
            + "<red><click:run_command:'/ne foh blackout'>[BLACKOUT]</click>";
    private final NibiruEventsPlugin plugin;
    private final StagePlayback playback;
    private final List<Control> controls = new ArrayList<>();
    private final RunwayChase chase = new RunwayChase();
    private BukkitTask accessTask;
    private BukkitTask chaseTask;

    FohService(NibiruEventsPlugin plugin) {
        this.plugin = plugin;
        playback = new StagePlayback(plugin);
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    void open(StagePlan plan, Function<StagePlan.Piece, Location> locate) {
        World world = Bukkit.getWorld(plan.world());
        if (world == null) return;
        for (var piece : plan.pieces()) {
            if (piece.id().equals("lighting") || piece.id().equals("mixing")) {
                controls.add(new Control(locate.apply(piece), piece.id(), null));
            }
        }
        for (var gate : plan.gates()) {
            controls.add(new Control(new Location(world, (gate.x0() + gate.x1() + 1) / 2.0,
                    gate.y0(), gate.z0() + .5), "gate", gate));
        }
        accessTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            controls.forEach(Control::refresh);
            if (!plan.restricted().isEmpty()) AccessZones.check(world, plan.restricted());
        }, 1, 10);
        if (!plan.edges().isEmpty()) {
            chaseTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> chase.update(playback, world, plan.edges()), 1, 1);
        }
    }

    void close() {
        if (accessTask != null) accessTask.cancel();
        if (chaseTask != null) chaseTask.cancel();
        chase.clear();
        for (var c : controls) {
            if (c.hit != null) c.hit.remove();
            if (c.gate != null && c.until != null) c.setOpen(false);
        }
        controls.clear();
    }

    private static final class Control {
        final Location at;
        final String id;
        final StageBox gate;
        Interaction hit;
        Instant until;

        Control(Location at, String id, StageBox gate) {
            this.at = at;
            this.id = id;
            this.gate = gate;
        }

        void refresh() {
            if (!Props.loaded(at)) return;
            if (hit == null || !hit.isValid()) {
                hit = at.getWorld().spawn(at, Interaction.class, i -> {
                    i.setInteractionWidth(gate == null ? 3f : gate.size() + .1f);
                    i.setInteractionHeight(gate == null ? 1.45f : 1.9f);
                    i.setResponsive(true);
                    Props.tag(i, "foh");
                });
                if (gate != null && until == null) setOpen(false);
            }
            if (until != null && !EventClock.now().isBefore(until)
                    && at.getWorld().getNearbyPlayers(at, 2.1).stream()
                    .noneMatch(p -> Math.abs(p.getZ() - at.getZ()) < .9)) setOpen(false);
        }

        void setOpen(boolean open) {
            until = open ? EventClock.now().plusSeconds(3) : null;
            var data = Bukkit.createBlockData(open ? "minecraft:air" : "minecraft:iron_bars[east=true,west=true]");
            for (int x = gate.x0(); x <= gate.x1(); x++) {
                var block = at.getWorld().getBlockAt(x, gate.y0(), gate.z0());
                if (block.isEmpty() || block.getType() == Material.IRON_BARS) block.setBlockData(data, false);
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void interact(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || !(event.getRightClicked() instanceof Interaction hit)) return;
        for (Control c : controls) {
            if (!hit.equals(c.hit)) continue;
            event.setCancelled(true);
            var p = event.getPlayer();
            if (!AccessZones.crew(p) || (c.id.equals("lighting") && !AccessZones.operator(p))) {
                p.sendMessage(Text.prefixed("<gold>Crew only. Multumim pentru intelegere!</gold>"));
            } else if (c.gate != null) {
                c.setOpen(true);
            } else if (c.id.equals("lighting")) {
                p.performCommand("ne console");
            } else {
                p.sendMessage(Text.prefixed("<aqua>" + Text.escape(playback.status()) + "</aqua>\n" + BUTTONS));
            }
            return;
        }
    }
}
