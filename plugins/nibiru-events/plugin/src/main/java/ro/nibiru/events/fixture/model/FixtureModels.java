package ro.nibiru.events.fixture.model;

import org.bukkit.Location;
import ro.nibiru.events.api.fixture.Fixture;
import ro.nibiru.events.stage.StageModels;

/**
 * Corpul vizibil al unui echipament (capul unui moving head, rampa de flacari...), animat din Blockbench.
 * Implementarea reala foloseste BetterModel daca e pe server; altfel nu face nimic, iar efectele merg oricum.
 */
public interface FixtureModels extends StageModels {

    default void place(Fixture fixture, Location at) {
    }

    /** Reda animatia potrivita actiunii (vezi {@link Fixture#animations()}). */
    void animate(Fixture fixture, Location at, String action);

    /** Sterge modelul unui echipament (la reload). */
    void remove(String fixtureId);

    /** Opt in per venue. Call refreshAudience periodically while active. */
    default void audienceRadius(double radius) { }
    default void refreshAudience() { }
    /** Refresh a local model for nearby viewers only. */
    default void nearby(String id, String model, Location at) {}

    /** Move an existing display without creating a tracker per frame. */
    default boolean move(String id, Location at) { return false; }

    /** Puts a model on a real entity: it moves, and is seen, with that entity until the entity is removed. */
    default boolean attach(String model, org.bukkit.entity.Entity entity) { return false; }

    static FixtureModels none() {
        return new FixtureModels() {
            @Override
            public void animate(Fixture fixture, Location at, String action) {
            }

            @Override
            public void remove(String fixtureId) {
            }

            @Override
            public void closeAll() {
            }

            @Override
            public String describe() {
                return "fara modele (BetterModel nu e instalat)";
            }
        };
    }
}
