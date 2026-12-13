package ro.nibiru.events.api.fixture;

import java.util.Set;
import org.bukkit.Location;

/**
 * Stie sa "conduca" un tip de echipament: ce inseamna "fire" pentru o flacara sau "sweep" pentru un laser.
 * Alte module pot inlocui un driver (de ex. lasere randate altfel) cu {@link FixtureService#registerDriver}.
 */
public interface FixtureDriver {

    /** Actiunile pe care le intelege driverul (pentru tab-complete si validare). */
    Set<String> actions();

    /**
     * Executa o actiune.
     *
     * @param at locatia echipamentului (ancora + offset), cu yaw/pitch ale ancorei
     */
    void apply(Fixture fixture, Location at, FixtureAction action);

    /** Opreste tot ce face echipamentul (fascicule aprinse, lumini, miscari). */
    default void reset(Fixture fixture) {
    }
}
