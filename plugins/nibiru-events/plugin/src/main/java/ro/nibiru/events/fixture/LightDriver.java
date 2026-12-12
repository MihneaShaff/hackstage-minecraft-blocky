package ro.nibiru.events.fixture;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;
import ro.nibiru.events.api.fixture.Fixture;
import ro.nibiru.events.api.fixture.FixtureAction;

/**
 * Lumina de scena (moving head / spot): un con de lumina volumetric ({@code nibiru:fx/light_cone}),
 * o "lentila" care straluceste la sursa ({@code nibiru:fx/glow}) si lumina reala acolo unde cade
 * fasciculul (bloc {@code light} trimis doar publicului, mutat odata cu fasciculul).
 *
 * <p>Pe langa actiunile comune: {@code flash} - aprinde scurt la maxim (blinder), parametru {@code time}.
 * Parametri in plus: {@code light} (nivelul luminii reale, 0-15, implicit 12; 0 = fara), {@code lens} (marimea lentilei).
 */
final class LightDriver extends BeamDriver {

    private final FakeLights lights;
    private final Map<String, ItemDisplay> lenses = new HashMap<>();

    LightDriver(Plugin plugin, FakeLights lights, boolean flipModel) {
        super(plugin, "nibiru:fx/light_cone", flipModel);
        this.lights = lights;
    }

    @Override
    public Set<String> actions() {
        return Set.of("on", "off", "move", "sweep", "color", "strobe", "flash");
    }

    @Override
    protected float defaultPitch() {
        return 40f;
    }

    @Override
    protected float defaultLength() {
        return 40f;
    }

    @Override
    protected float defaultWidth() {
        return 7f;
    }

    @Override
    protected float defaultSpread(int beams) {
        return beams > 1 ? 30f : 0f;
    }

    @Override
    protected Color defaultColor() {
        return Color.fromRGB(0xd8ecff);
    }

    @Override
    protected void onSpawn(Fixture fixture, Head head, FixtureAction action) {
        removeLens(fixture.id());
        float size = (float) action.number("lens", 1.2);
        ItemDisplay lens = FxKit.display(plugin, head.at, FxKit.item("nibiru:fx/glow", head.rig.color()),
                head.viewers, Display.Billboard.CENTER, FxKit.scaled(size));
        lenses.put(fixture.id(), lens);
    }

    @Override
    protected void afterAim(Fixture fixture, Head head, FixtureAction action, int ticks) {
        ItemDisplay lens = lenses.get(fixture.id());
        if (lens != null && lens.isValid()) {
            lens.setItemStack(FxKit.item("nibiru:fx/glow", head.rig.color()));
        }
        int level = (int) action.number("light", 12);
        if (level <= 0) {
            return;
        }
        // Lumina reala unde cade fasciculul central, mutata cand fasciculul ajunge acolo.
        FxKit.later(plugin, ticks, () -> {
            if (!head.rig.isSpawned()) {
                return;
            }
            float yaw = head.at.getYaw() + head.yaw;
            float distance = clip(head.at, yaw, head.pitch, head.length);
            Vector direction = FxKit.direction(yaw, head.pitch);
            Location spot = head.at.clone().add(direction.multiply(Math.max(0, distance - 0.6)));
            lights.set(fixture.id() + "#spot", spot, level, head.viewers);
        });
    }

    @Override
    protected void custom(Fixture fixture, Head head, FixtureAction action) {
        if (!action.action().equals("flash")) {
            super.custom(fixture, head, action);
            return;
        }
        // Pe o lumina stinsa: aprinde scurt si stinge la loc (blinder). Pe una aprinsa: o lasa aprinsa.
        head.cancelStrobe();
        head.rig.visible(true);
        if (head.autoOn) {
            int time = FxKit.ticks(action, "time", "0.25b");
            FxKit.later(plugin, time, () -> reset(fixture));
        }
    }

    @Override
    protected void onColor(Fixture fixture, Head head) {
        ItemDisplay lens = lenses.get(fixture.id());
        if (lens != null && lens.isValid()) {
            lens.setItemStack(FxKit.item("nibiru:fx/glow", head.rig.color()));
        }
    }

    @Override
    protected void onReset(Fixture fixture, Head head) {
        removeLens(fixture.id());
        lights.clearPrefix(fixture.id() + "#");
    }

    private void removeLens(String fixtureId) {
        ItemDisplay lens = lenses.remove(fixtureId);
        if (lens != null) {
            lens.remove();
        }
    }
}
