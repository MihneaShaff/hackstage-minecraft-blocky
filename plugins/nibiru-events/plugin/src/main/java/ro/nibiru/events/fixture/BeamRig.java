package ro.nibiru.events.fixture;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Fasciculele unui laser sau ale unei lumini: cate un ItemDisplay per fascicul, cu un model din pack
 * ({@code nibiru:fx/beam} sau {@code nibiru:fx/light_cone}) colorat prin dye si luminat la maxim.
 *
 * <p>Modelele sunt desenate de la origine spre +Z (doar jumatatea "din fata" a cubului), deci
 * rotim fasciculul in jurul sursei lui fara translatie. Cand clientul interpoleaza intre doua
 * pozitii, fasciculul ramane prins de sursa (rotatia e interpolata sferic), exact ca un moving head real.
 */
final class BeamRig {

    private final Plugin plugin;
    private final String model;
    private final boolean flipModel;
    private final List<ItemDisplay> beams = new ArrayList<>();

    private Color color = Color.WHITE;
    private boolean visible = true;

    BeamRig(Plugin plugin, String model, boolean flipModel) {
        this.plugin = plugin;
        this.model = model;
        this.flipModel = flipModel;
    }

    void spawn(Location at, Collection<? extends Player> viewers, int count, Color color, boolean glow) {
        remove();
        this.color = color;
        this.visible = true;
        for (int i = 0; i < count; i++) {
            ItemDisplay beam = FxKit.display(plugin, at, FxKit.item(model, color), viewers,
                    Display.Billboard.FIXED, transform(0, 0, 0.01f, 0.01f));
            // Fara asta, clientul "taie" fasciculul cand sursa iese din ecran (cutia de randare e 0x0).
            beam.setDisplayWidth(256f);
            beam.setDisplayHeight(256f);
            if (glow) {
                beam.setGlowing(true);
                beam.setGlowColorOverride(color);
            }
            beams.add(beam);
        }
    }

    boolean isSpawned() {
        beams.removeIf(beam -> !beam.isValid());
        return !beams.isEmpty();
    }

    int size() {
        return beams.size();
    }

    /** Indreapta fasciculul {@code index} spre yaw/pitch (grade, absolute), cu animatie lina de {@code ticks}. */
    void aim(int index, float yaw, float pitch, float length, float width, int ticks) {
        if (index >= beams.size()) {
            return;
        }
        ItemDisplay beam = beams.get(index);
        if (!beam.isValid()) {
            return;
        }
        beam.setInterpolationDelay(0);
        beam.setInterpolationDuration(Math.max(0, ticks));
        beam.setTransformation(transform(yaw, pitch, length, width));
    }

    void color(Color newColor) {
        color = newColor;
        for (ItemDisplay beam : beams) {
            if (beam.isValid()) {
                if (visible) {
                    beam.setItemStack(FxKit.item(model, newColor));
                }
                if (beam.isGlowing()) {
                    beam.setGlowColorOverride(newColor);
                }
            }
        }
    }

    Color color() {
        return color;
    }

    /** Pentru strobe: ascunde/arata fasciculele fara sa le distruga (schimbare instantanee). */
    void visible(boolean show) {
        if (show == visible) {
            return;
        }
        visible = show;
        ItemStack item = show ? FxKit.item(model, color) : new ItemStack(Material.AIR);
        for (ItemDisplay beam : beams) {
            if (beam.isValid()) {
                beam.setItemStack(item);
            }
        }
    }

    void remove() {
        beams.forEach(ItemDisplay::remove);
        beams.clear();
    }

    private Transformation transform(float yawDegrees, float pitchDegrees, float length, float width) {
        Quaternionf rotation = new Quaternionf()
                .rotateY((float) Math.toRadians(-yawDegrees))
                .rotateX((float) Math.toRadians(pitchDegrees));
        // Modelul ocupa z in [0, 0.5] (jumatatea din fata), deci scala pe Z e dublul lungimii.
        Quaternionf right = flipModel ? new Quaternionf().rotateY((float) Math.PI) : new Quaternionf();
        return new Transformation(new Vector3f(), rotation, new Vector3f(width, width, length * 2f), right);
    }
}
