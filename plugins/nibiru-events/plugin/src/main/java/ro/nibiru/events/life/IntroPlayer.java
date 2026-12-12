package ro.nibiru.events.life;

import com.destroystokyo.paper.event.player.PlayerStopSpectatingEntityEvent;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import ro.nibiru.events.util.Frames;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/**
 * Plays a zone intro: title, narration in the action bar and, when enabled, a camera flight. For the flight the
 * player is put in spectator mode and looks through an invisible display entity that glides along the path; after
 * it (or when the player presses SHIFT) they get their game mode and position back. The way back is also saved on
 * the player, so a crash or a quit mid-flight can't leave anyone stuck in spectator.
 */
final class IntroPlayer implements Listener {

    private static final int STEP = 2;

    private final Plugin plugin;
    private final NamespacedKey backKey;
    private final Map<UUID, Run> running = new HashMap<>();

    private final class Run {
        final Player player;
        final LifeSpec.Area area;
        final Location center;
        final CameraPath path;
        final double length;
        final List<LifeSpec.Line> lines;
        ItemDisplay camera;
        BukkitTask task;
        long ticks;
        int nextLine;
        boolean ending;

        Run(Player player, LifeSpec.Area area, Location center, CameraPath path) {
            this.player = player;
            this.area = area;
            this.center = center;
            this.path = path;
            this.length = area.intro().length();
            this.lines = new ArrayList<>(area.intro().lines());
        }
    }

    IntroPlayer(Plugin plugin) {
        this.plugin = plugin;
        this.backKey = new NamespacedKey(plugin, "intro_back");
    }

    boolean isRunning(Player player) {
        return running.containsKey(player.getUniqueId());
    }

    /** Starts the intro. {@code camera}: fly the camera (spectator) or only show the texts. */
    void play(Player player, LifeSpec.Area area, Location center, boolean camera) {
        if (isRunning(player)) {
            return;
        }
        LifeSpec.Intro intro = area.intro();
        CameraPath path = camera ? path(intro, center) : null;
        Run run = new Run(player, area, center, path);
        running.put(player.getUniqueId(), run);

        if (!intro.title().isEmpty() || !intro.subtitle().isEmpty()) {
            player.showTitle(Title.title(Text.mm(intro.title(), player), Text.mm(intro.subtitle(), player),
                    Title.Times.times(Duration.ofMillis(400), Duration.ofMillis(2600), Duration.ofMillis(600))));
        }
        if (!intro.sound().isEmpty()) {
            try {
                player.playSound(Sound.sound(Key.key(intro.sound()), Sound.Source.MASTER, 0.8f, 1f), Sound.Emitter.self());
            } catch (RuntimeException ignored) {
                // a bad sound key must not stop the intro
            }
        }
        if (path != null) {
            startCamera(run);
        }
        run.task = Bukkit.getScheduler().runTaskTimer(plugin, () -> step(run), 1L, STEP);
    }

    private void startCamera(Run run) {
        Player player = run.player;
        Location back = player.getLocation();
        player.getPersistentDataContainer().set(backKey, PersistentDataType.STRING, encode(back, player.getGameMode()));
        CameraPath.Pose pose = run.path.at(0);
        Location start = new Location(run.center.getWorld(), pose.x(), pose.y(), pose.z(), pose.yaw(), pose.pitch());
        run.camera = start.getWorld().spawn(start, ItemDisplay.class, d -> {
            d.setVisibleByDefault(false);
            d.setTeleportDuration(STEP);
            d.setPersistent(false);
            Props.tag(d, "intro");
        });
        player.showEntity(plugin, run.camera);
        player.setGameMode(GameMode.SPECTATOR);
        // The client must know the camera entity before it can look through it.
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!run.ending && run.camera != null && run.camera.isValid() && player.isOnline()) {
                player.setSpectatorTarget(run.camera);
                player.sendActionBar(Text.mm("<gray>SHIFT = sari peste</gray>"));
            }
        }, 3L);
    }

    private void step(Run run) {
        run.ticks += STEP;
        double seconds = run.ticks / 20.0;
        Player player = run.player;
        if (!player.isOnline()) {
            finish(run, false);
            return;
        }
        while (run.nextLine < run.lines.size() && run.lines.get(run.nextLine).at() <= seconds) {
            player.sendActionBar(Text.mm(run.lines.get(run.nextLine).text(), player));
            run.nextLine++;
        }
        if (run.camera != null && run.camera.isValid()) {
            CameraPath.Pose pose = run.path.at(seconds);
            run.camera.teleport(new Location(run.camera.getWorld(), pose.x(), pose.y(), pose.z(), pose.yaw(), pose.pitch()));
        }
        if (seconds >= run.length) {
            finish(run, true);
        }
    }

    private void finish(Run run, boolean completed) {
        if (run.ending) {
            return;
        }
        run.ending = true;
        running.remove(run.player.getUniqueId());
        if (run.task != null) {
            run.task.cancel();
        }
        Player player = run.player;
        if (run.camera != null) {
            if (player.isOnline() && player.getSpectatorTarget() != null) {
                player.setSpectatorTarget(null);
            }
            run.camera.remove();
            restore(player);
        }
        if (player.isOnline() && !completed) {
            player.clearTitle();
        }
    }

    /** Puts a player back where they were before a camera flight, if a way back is saved on them. */
    void restore(Player player) {
        String saved = player.getPersistentDataContainer().get(backKey, PersistentDataType.STRING);
        if (saved == null || !player.isOnline()) {
            return;
        }
        player.getPersistentDataContainer().remove(backKey);
        Object[] back = decode(saved);
        if (back == null) {
            if (player.getGameMode() == GameMode.SPECTATOR) {
                player.setGameMode(GameMode.ADVENTURE);
            }
            return;
        }
        player.setGameMode((GameMode) back[1]);
        player.teleport((Location) back[0]);
    }

    void stopArea(String id) {
        for (Run run : List.copyOf(running.values())) {
            if (run.area.id().equals(id)) finish(run, false);
        }
    }

    void stopAll() {
        for (Run run : List.copyOf(running.values())) {
            finish(run, false);
        }
    }

    // ------------------------------------------------------------------ events

    @EventHandler
    public void onStopSpectating(PlayerStopSpectatingEntityEvent event) {
        Run run = running.get(event.getPlayer().getUniqueId());
        if (run != null && !run.ending && run.camera != null && event.getSpectatorTarget().equals(run.camera)) {
            // SHIFT: skip. Finish on the next tick, after the client has left the camera.
            Bukkit.getScheduler().runTask(plugin, () -> finish(run, false));
        }
    }

    @EventHandler
    public void onGameMode(PlayerGameModeChangeEvent event) {
        Run run = running.get(event.getPlayer().getUniqueId());
        if (run != null && !run.ending && run.camera != null && event.getNewGameMode() != GameMode.SPECTATOR) {
            // Someone else changed the game mode mid-flight: stop the flight but keep their choice.
            run.ending = true;
            running.remove(event.getPlayer().getUniqueId());
            run.task.cancel();
            run.camera.remove();
            event.getPlayer().getPersistentDataContainer().remove(backKey);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Run run = running.get(event.getPlayer().getUniqueId());
        if (run != null) {
            finish(run, false);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        restore(event.getPlayer());
    }

    // ------------------------------------------------------------------ helpers

    static CameraPath path(LifeSpec.Intro intro, Location center) {
        List<CameraPath.Key> keys = new ArrayList<>();
        for (LifeSpec.CameraKey key : intro.camera()) {
            Location pos = Frames.offset(center, key.offset());
            Location look = Frames.offset(center, key.look());
            keys.add(new CameraPath.Key(key.at(), new double[]{pos.getX(), pos.getY(), pos.getZ()},
                    new double[]{look.getX(), look.getY(), look.getZ()}));
        }
        return new CameraPath(keys);
    }

    static String encode(Location at, GameMode mode) {
        return at.getWorld().getName() + ";" + at.getX() + ";" + at.getY() + ";" + at.getZ() + ";" + at.getYaw() + ";"
                + at.getPitch() + ";" + mode.name();
    }

    static Object[] decode(String saved) {
        String[] p = saved.split(";");
        if (p.length != 7) {
            return null;
        }
        World world = Bukkit.getWorld(p[0]);
        if (world == null) {
            return null;
        }
        try {
            Location at = new Location(world, Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]),
                    Float.parseFloat(p[4]), Float.parseFloat(p[5]));
            GameMode mode = GameMode.valueOf(p[6]);
            return new Object[]{at, mode == GameMode.SPECTATOR ? GameMode.ADVENTURE : mode};
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
