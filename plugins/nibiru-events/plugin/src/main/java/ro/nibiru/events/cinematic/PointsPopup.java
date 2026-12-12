package ro.nibiru.events.cinematic;

import java.util.List;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.Plugin;
import org.joml.Vector3f;
import ro.nibiru.events.util.Text;

/**
 * The demo "+50 NIBIRU points" popup: a card that pops in front of the camera (or above an anchor), rises a little
 * and shrinks away. Only the viewer sees and hears it. No points change hands.
 */
final class PointsPopup {

    private static final long LIFE_MILLIS = 3200;
    private static final long OUT_MILLIS = 2700;

    private final TextDisplay display;
    private final Location fixed;
    private final long start;
    private int stage;

    /** {@code fixed} null = follow the camera. */
    PointsPopup(Plugin plugin, Player viewer, CinematicSpec.Points spec, Location fixed, CameraTrack.Pose camera,
                int teleportTicks, long now) {
        this.fixed = fixed;
        this.start = now;
        Location at = fixed != null ? fixed : inFront(viewer, camera, 0);
        display = Actors.text(plugin, at, false, List.of(viewer), fixed != null ? 3 : teleportTicks);
        String label = spec.label().isBlank() ? "" : "\n<gray>" + spec.label() + "</gray>";
        display.text(Text.mm("<#ffd05a><b>+" + spec.amount() + "</b></#ffd05a> <white>puncte NEBUNIRU</white>" + label));
        var transform = display.getTransformation();
        transform.getScale().set(0.2f);
        display.setTransformation(transform);
        Actors.fade(display, true);
        viewer.playSound(Sound.sound(Key.key("minecraft:entity.experience_orb.pickup"), Sound.Source.MASTER, 0.9f, 1.25f),
                Sound.Emitter.self());
        viewer.playSound(Sound.sound(Key.key("minecraft:block.note_block.bell"), Sound.Source.MASTER, 0.6f, 1.6f),
                Sound.Emitter.self());
    }

    /** Moves and animates the card; true when it is gone. */
    boolean tick(Player viewer, CameraTrack.Pose camera, long now) {
        long age = now - start;
        if (!display.isValid() || age >= LIFE_MILLIS) {
            display.remove();
            return true;
        }
        if (stage == 0 && age >= 50) {
            scale(1.0f);
            stage = 1;
        } else if (stage == 1 && age >= OUT_MILLIS) {
            scale(0.05f);
            stage = 2;
        }
        double rise = Math.min(1, age / (double) LIFE_MILLIS) * 0.5;
        if (fixed != null) {
            display.teleport(fixed.clone().add(0, rise, 0));
        } else if (camera != null) {
            display.teleport(inFront(viewer, camera, rise));
        }
        return false;
    }

    private void scale(float s) {
        var transform = display.getTransformation();
        transform.getScale().set(new Vector3f(s, s, s));
        display.setInterpolationDelay(0);
        display.setTransformation(transform);
    }

    void remove() {
        display.remove();
    }

    /** 3 blocks in front of the camera, a little above the centre of the frame. */
    private static Location inFront(Player viewer, CameraTrack.Pose pose, double rise) {
        if (pose == null) {
            return viewer.getEyeLocation().add(viewer.getLocation().getDirection().multiply(3));
        }
        double yaw = Math.toRadians(pose.yaw());
        double pitch = Math.toRadians(pose.pitch());
        double x = -Math.sin(yaw) * Math.cos(pitch);
        double y = -Math.sin(pitch);
        double z = Math.cos(yaw) * Math.cos(pitch);
        return new Location(viewer.getWorld(), pose.x() + x * 3, pose.y() + y * 3 + 0.45 + rise, pose.z() + z * 3);
    }
}
