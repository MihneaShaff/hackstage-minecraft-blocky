package ro.nibiru.events.api.fx;

import java.util.Optional;
import java.util.Set;

public interface EffectService {

    /** Inregistreaza un efect sub un id namespaced, ex. {@code nibiru:flame_jet}. */
    void register(String effectId, Effect effect);

    Optional<Effect> get(String effectId);

    Set<String> ids();

    /** Ruleaza efectul; daca id-ul nu exista, logheaza un avertisment si nu face nimic. */
    void play(String effectId, EffectContext context);
}
