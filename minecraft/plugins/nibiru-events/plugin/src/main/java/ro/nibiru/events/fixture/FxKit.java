package ro.nibiru.events.fixture;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.DyedItemColor;
import java.util.Collection;
import java.util.Locale;
import java.util.ArrayList;
import java.util.HashMap;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import ro.nibiru.events.fx.FxRuntime.Run;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ro.nibiru.events.api.fixture.FixtureAction;
import ro.nibiru.events.util.Durations;

/** Unelte comune pentru driverele de echipamente: timp in beat-uri, sunet cu viteza sunetului, sprite-uri. */
final class FxKit {

    /** Viteza sunetului, m/s (1 bloc = 1 m). Bubuitura unei artificii la 170 m se aude dupa o jumatate de secunda. */
    private static final double SPEED_OF_SOUND = 343.0;
    /** Daca show-ul nu are muzica, "1b" inseamna 120 BPM. */
    private static final double DEFAULT_BEAT_MS = 500.0;

    private FxKit() {
    }

    // ------------------------------------------------------------------ timp

    /**
     * O durata dintr-un parametru, in tick-uri. Accepta tot ce accepta show-urile ({@code 2s}, {@code 500ms}, {@code 1:02})
     * plus beat-uri: {@code 2b} = doua beat-uri din piesa show-ului, {@code 0.5b} = o optime.
     */
    static int ticks(FixtureAction action, String key, String fallback) {
        Object raw = action.params().getOrDefault(key, fallback);
        return Math.max(1, (int) Math.round(millis(raw, action.beatMillis()) / Durations.MILLIS_PER_TICK));
    }

    static double millis(Object raw, double beatMillis) {
        String text = String.valueOf(raw).trim().toLowerCase(Locale.ROOT);
        double beat = beatMillis > 0 ? beatMillis : DEFAULT_BEAT_MS;
        if (text.endsWith("beats")) {
            return Double.parseDouble(text.substring(0, text.length() - 5).trim()) * beat;
        }
        if (text.endsWith("b")) {
            return Double.parseDouble(text.substring(0, text.length() - 1).trim()) * beat;
        }
        return Durations.toMillis(raw);
    }

    // ------------------------------------------------------------------ sunet

    /**
     * Sunet din resource pack, cu intarzierea data de distanta (viteza sunetului): publicul din spate
     * vede flacara si o aude o clipa mai tarziu, ca la un festival real.
     */
    static void sound(Run run, Collection<? extends Player> viewers, Location at, String key,
                      float volume, float pitch, boolean speedOfSound) {
        Sound sound = Sound.sound(Key.key(key), Sound.Source.BLOCK, volume, pitch);
        var batches = new HashMap<Long, ArrayList<Player>>();
        for (Player viewer : viewers) {
            if (!viewer.isOnline() || viewer.getWorld() != at.getWorld()) {
                continue;
            }
            long delay = speedOfSound
                    ? Math.round(viewer.getLocation().distance(at) / SPEED_OF_SOUND * Durations.TICKS_PER_SECOND)
                    : 0;
            batches.computeIfAbsent(delay, ignored -> new ArrayList<>()).add(viewer);
        }
        batches.forEach((delay, players) -> run.later(delay, () -> {
            for (Player viewer : players) {
                if (viewer.isOnline() && viewer.getWorld() == at.getWorld()) {
                    viewer.playSound(sound, at.getX(), at.getY(), at.getZ());
                }
            }
        }));
    }

    // ------------------------------------------------------------------ particule

    /** Particula "directionala": cu count 0, offset-ul devine viteza, iar clientul o misca singur (un singur pachet). */
    static void jet(Collection<? extends Player> viewers, Particle particle, Location at, Vector direction, double speed) {
        for (Player viewer : viewers) {
            viewer.spawnParticle(particle, at, 0, direction.getX(), direction.getY(), direction.getZ(), speed);
        }
    }

    /** Flash de lumina (particula FLASH); in versiunile noi primeste culoare. */
    static void flash(Collection<? extends Player> viewers, Location at, Color color) {
        Class<?> data = Particle.FLASH.getDataType();
        for (Player viewer : viewers) {
            if (data == Color.class) {
                viewer.spawnParticle(Particle.FLASH, at, 1, 0, 0, 0, 0, color);
            } else if (data == Void.class) {
                viewer.spawnParticle(Particle.FLASH, at, 1);
            }
        }
    }

    // ------------------------------------------------------------------ display entities

    /** Un item cu model din resource pack, colorat prin componenta {@code dyed_color} (tint "minecraft:dye" in pack). */
    static ItemStack item(String model, Color tint) {
        ItemStack item = new ItemStack(Material.PAPER);
        NamespacedKey key = NamespacedKey.fromString(model);
        if (key != null) {
            item.editMeta(meta -> meta.setItemModel(key));
        }
        // The optional glow shader recognises FX by marker bits in the tint (fx/ShaderMarker).
        Color dye = tint == null && ro.nibiru.events.fx.ShaderMarker.enabled() ? Color.WHITE : tint;
        if (dye != null) {
            if (ro.nibiru.events.fx.ShaderMarker.enabled()) {
                dye = Color.fromRGB(ro.nibiru.events.fx.ShaderMarker.mark(dye.asRGB()));
            }
            item.setData(DataComponentTypes.DYED_COLOR, DyedItemColor.dyedItemColor(dye));
        }
        return item;
    }

    /** ItemDisplay vizibil doar pentru {@code viewers}, nesalvat in lume, luminat la maxim (arata "emisiv"). */
    static ItemDisplay display(Run run, Location at, ItemStack item, Collection<? extends Player> viewers,
                               Display.Billboard billboard, Transformation transformation) {
        Location spawnAt = at.clone();
        spawnAt.setYaw(0);
        spawnAt.setPitch(0);
        ItemDisplay display = run.spawn(() -> at.getWorld().spawn(spawnAt, ItemDisplay.class, entity -> {
            entity.setPersistent(false);
            entity.setVisibleByDefault(false);
            entity.setItemStack(item);
            entity.setBillboard(billboard);
            entity.setBrightness(new Display.Brightness(15, 15));
            entity.setShadowRadius(0f);
            entity.setViewRange(4f);
            entity.setTransformation(transformation);
        }));
        if (display == null) return null;
        for (Player viewer : viewers) {
            viewer.showEntity(run.plugin(), display);
        }
        return display;
    }

    /**
     * Sprite (mereu cu fata la camera) care se misca singur: apare in {@code from} cu marimea {@code startScale},
     * iar clientul il muta lin spre {@code to} si il creste spre {@code endScale} pe durata vietii, apoi dispare.
     * Miscarea e o "teleportare interpolata", nu o translatie, ca sa urce corect si cand privesti de jos.
     */
    static void sprite(Run run, Location from, Location to, ItemStack item, Collection<? extends Player> viewers,
                       float startScale, float endScale, int lifeTicks) {
        if (from.getWorld() == null) {
            return;
        }
        ItemDisplay display = display(run, from, item, viewers, Display.Billboard.CENTER, scaled(startScale));
        if (display == null) return;
        int moveTicks = Math.min(59, lifeTicks);
        run.later(1, () -> {
            if (!display.isValid()) {
                return;
            }
            display.setInterpolationDelay(0);
            display.setInterpolationDuration(lifeTicks);
            display.setTransformation(scaled(endScale));
            display.setTeleportDuration(moveTicks);
            Location target = to.clone();
            target.setYaw(0);
            target.setPitch(0);
            display.teleport(target);
        });
        run.later(lifeTicks + 1L, display::remove);
    }

    static void pose(ItemDisplay display, Location point, double width, double height, double roll, double spin, int frames) {
        if (!display.isValid()) return;
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(frames);
        display.setTransformation(new Transformation(new Vector3f(),
                new Quaternionf().rotateZ((float) roll).rotateY((float) spin),
                new Vector3f((float) width, (float) height, 0.05f), new Quaternionf()));
        display.setTeleportDuration(Math.min(frames, 59));
        Location target = point.clone();
        target.setYaw(0);
        target.setPitch(0);
        display.teleport(target);
    }

    static ItemDisplay sprite(Run run, Location at, ItemStack item, FixtureAction action) {
        return display(run, at, item, action.viewers(), Display.Billboard.CENTER, scaled(0.02f));
    }

    static double bounded(FixtureAction action, String key, double fallback, double min, double max) {
        double n = action.number(key, fallback);
        return Double.isFinite(n) ? Math.clamp(n, min, max) : fallback;
    }

    static Transformation scaled(float scale) {
        return new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(scale, scale, scale), new Quaternionf());
    }

    // ------------------------------------------------------------------ directii

    /** Directia unui yaw/pitch, in conventia Minecraft (yaw 0 = sud, pitch pozitiv = in jos). */
    static Vector direction(double yawDegrees, double pitchDegrees) {
        double yaw = Math.toRadians(yawDegrees);
        double pitch = Math.toRadians(pitchDegrees);
        return new Vector(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
    }
}
