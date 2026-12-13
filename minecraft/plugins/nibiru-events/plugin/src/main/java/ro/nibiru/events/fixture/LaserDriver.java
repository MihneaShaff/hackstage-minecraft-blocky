package ro.nibiru.events.fixture;

import org.bukkit.Color;
import ro.nibiru.events.fx.FxRuntime;

/**
 * Laser de scena: unul sau mai multe fascicule subtiri ({@code nibiru:fx/beam}), luminate la maxim,
 * care se opresc in primul bloc solid. Cu {@code beams: 12, spread: 60} face un evantai ("fan"),
 * cu {@code sweep} matura publicul pe ritm.
 *
 * <p>Implicit: culoare verde, pitch 3 (putin in jos, peste capetele publicului), lungime 90, grosime 0.07.
 */
final class LaserDriver extends BeamDriver {

    LaserDriver(FxRuntime runtime, boolean flipModel) {
        super(runtime, flipModel, null);
    }

    @Override
    protected float defaultPitch() {
        return 3f;
    }

    @Override
    protected float defaultLength() {
        return 90f;
    }

    @Override
    protected float defaultWidth() {
        return 0.07f;
    }

    @Override
    protected float defaultSpread(int beams) {
        return beams > 1 ? 50f : 0f;
    }

    @Override
    protected Color defaultColor() {
        return Color.fromRGB(0x00ff4c);
    }
}
