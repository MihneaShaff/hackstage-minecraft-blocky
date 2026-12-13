package ro.nibiru.events.fixture;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ro.nibiru.events.api.fixture.FixtureAction;
import ro.nibiru.events.fx.FxRuntime;

/** Models occupy the front half of the unit cube. Both layers pivot at exactly the same origin. */
final class BeamRig {
    private record Ray(ItemDisplay body, ItemDisplay core, ItemDisplay dot) {}
    private final List<Ray> beams = new ArrayList<>();
    private final boolean flip, light;
    private final String model;
    private final ItemDisplay lens;
    private final FxRuntime.Run run;
    private Color color;
    private double dimmer;
    private boolean visible = true;

    BeamRig(FxRuntime.Run run, Location at, FixtureAction action, int count, Color color, boolean light, boolean flip) {
        this.run = run;
        this.color = color;
        this.light = light;
        this.flip = flip;
        model = !light ? "nibiru:fx/beam_glow" : action.flag("gobo", false) ? "nibiru:fx/gobo" : "nibiru:fx/light_cone";
        dimmer = FxKit.bounded(action, "dimmer", 1, 0, 1);
        var empty = new ItemStack(Material.AIR);
        var tiny = FxKit.scaled(0.01f);
        lens = light ? FxKit.display(run, at, empty, action.viewers(), Display.Billboard.CENTER,
                FxKit.scaled((float) FxKit.bounded(action, "lens", 1.2, 0, 12))) : null;
        for (int i = 0; i < count && run.remaining() >= (light ? 2 : 3); i++) {
            var body = FxKit.display(run, at, empty, action.viewers(), Display.Billboard.FIXED, tiny);
            var core = FxKit.display(run, at, empty, action.viewers(), Display.Billboard.FIXED, tiny);
            for (var layer : List.of(body, core)) {
                layer.setDisplayWidth(256f);
                layer.setDisplayHeight(256f);
            }
            core.setGlowing(action.flag("glow", false));
            var dot = light ? null : FxKit.display(run, at, empty, action.viewers(), Display.Billboard.CENTER, tiny);
            beams.add(new Ray(body, core, dot));
        }
        refresh();
    }

    boolean valid() {
        if (lens != null && !lens.isValid()) return false;
        for (Ray ray : beams) {
            if (!ray.body.isValid() || !ray.core.isValid() || (ray.dot != null && !ray.dot.isValid())) return false;
        }
        return !beams.isEmpty();
    }

    int size() { return beams.size(); }
    Color color() { return color; }
    double dimmer() { return dimmer; }
    boolean lit() { return visible && dimmer > 0; }

    void color(Color tint, double level) {
        color = tint;
        dimmer = level;
        refresh();
    }

    void visible(boolean show) {
        if (visible != show) {
            visible = show;
            refresh();
        }
    }

    private Color dim(Color c) {
        return Color.fromRGB((int) (c.getRed() * dimmer), (int) (c.getGreen() * dimmer), (int) (c.getBlue() * dimmer));
    }

    private void refresh() {
        var empty = new ItemStack(Material.AIR);
        var body = lit() ? FxKit.item(model, dim(color)) : empty;
        Color bright = dim(color.mixColors(Color.WHITE));
        var core = lit() ? FxKit.item(light ? "nibiru:fx/light_cone" : "nibiru:fx/beam", bright) : empty;
        var dotItem = lit() ? FxKit.item("nibiru:fx/glow", dim(color)) : empty;
        if (lens != null) lens.setItemStack(dotItem);
        for (Ray ray : beams) {
            ray.body.setItemStack(body);
            ray.core.setItemStack(core);
            if (ray.core.isGlowing()) ray.core.setGlowColorOverride(dim(color));
            if (ray.dot != null) ray.dot.setItemStack(dotItem);
        }
    }

    void aim(int index, BeamGeometry angles, float length, float width, Location hit, int ticks) {
        Ray ray = beams.get(index);
        rotate(ray.body, angles, length, light ? width : width * 5, ticks);
        rotate(ray.core, angles, length, light ? width * 0.35f : width, ticks);
        if (ray.dot != null) {
            if (hit != null) {
                double d = Math.max(0.38, width * 6);
                FxKit.pose(ray.dot, hit, d, d, 0, 0, ticks);
            } else {
                ray.dot.setInterpolationDuration(0);
                ray.dot.setTransformation(FxKit.scaled(0.0001f));
            }
        }
    }

    private void rotate(ItemDisplay layer, BeamGeometry angles, float length, float width, int ticks) {
        Quaternionf rotation = new Quaternionf().rotateY((float) Math.toRadians(-angles.yaw()))
                .rotateX((float) Math.toRadians(angles.pitch()));
        Quaternionf right = flip ? new Quaternionf().rotateY((float) Math.PI) : new Quaternionf();
        layer.setInterpolationDelay(0);
        layer.setInterpolationDuration(ticks);
        layer.setTransformation(new Transformation(new Vector3f(), rotation, new Vector3f(width, width, length * 2), right));
    }

    void remove() { run.close(); }
}
