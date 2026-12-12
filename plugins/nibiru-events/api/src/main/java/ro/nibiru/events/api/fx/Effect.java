package ro.nibiru.events.api.fx;

/**
 * Un efect special: flacara, coloana de fum, artificii, flash pe ecran etc.
 * Efectele sunt reutilizabile si parametrizabile; show-urile le apeleaza prin id.
 */
@FunctionalInterface
public interface Effect {

    void play(EffectContext context);
}
