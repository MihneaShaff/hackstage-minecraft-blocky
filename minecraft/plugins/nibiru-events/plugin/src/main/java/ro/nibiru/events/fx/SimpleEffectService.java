package ro.nibiru.events.fx;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import ro.nibiru.events.api.fx.Effect;
import ro.nibiru.events.api.fx.EffectContext;
import ro.nibiru.events.api.fx.EffectService;

public final class SimpleEffectService implements EffectService {

    private final Map<String, Effect> effects = new LinkedHashMap<>();
    private final Set<String> warnedMissing = new HashSet<>();
    private final Logger logger;

    public SimpleEffectService(Logger logger) {
        this.logger = logger;
    }

    @Override
    public void register(String effectId, Effect effect) {
        effects.put(effectId, effect);
    }

    @Override
    public Optional<Effect> get(String effectId) {
        return Optional.ofNullable(effects.get(effectId));
    }

    @Override
    public Set<String> ids() {
        return Collections.unmodifiableSet(effects.keySet());
    }

    @Override
    public void play(String effectId, EffectContext context) {
        Effect effect = effects.get(effectId);
        if (effect == null) {
            if (warnedMissing.add(effectId)) {
                logger.warning("Efect necunoscut: '" + effectId + "'. Efecte disponibile: " + effects.keySet());
            }
            return;
        }
        try {
            effect.play(context);
        } catch (RuntimeException e) {
            logger.log(Level.WARNING, "Efectul '" + effectId + "' a esuat", e);
        }
    }
}
