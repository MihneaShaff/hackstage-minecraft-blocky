package ro.nibiru.events.fixture;

import org.bukkit.Color;
import ro.nibiru.events.fx.FxRuntime;

/**
 * Lumina de scena (moving head / spot): un con de lumina volumetric ({@code nibiru:fx/light_cone}),
 * o "lentila" care straluceste la sursa ({@code nibiru:fx/glow}) si lumina reala acolo unde cade
 * fasciculul (bloc {@code light} trimis doar publicului, mutat odata cu fasciculul).
 *
 * <p>Pe langa actiunile comune: {@code flash} - aprinde scurt la maxim (blinder), parametru {@code time}.
 * Parametri in plus: {@code light} (nivelul luminii reale, 0-15, implicit 12; 0 = fara), {@code lens} (marimea lentilei).
 */
final class LightDriver extends BeamDriver {

    LightDriver(FxRuntime runtime, FakeLights lights, boolean flipModel) {
        super(runtime, flipModel, lights);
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
}
