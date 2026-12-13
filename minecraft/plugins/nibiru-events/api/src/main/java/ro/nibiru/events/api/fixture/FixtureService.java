package ro.nibiru.events.api.fixture;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.bukkit.Location;

/**
 * Echipamentele de scena (flacari, artificii, CO2, lasere, lumini) si comanda lor.
 * Show-urile le controleaza cu cue-uri {@code fixture}; vezi docs/STAGE-FX.md.
 */
public interface FixtureService {

    Collection<Fixture> all();

    Optional<Fixture> get(String fixtureId);

    /** Numele de grupuri: cele din fixtures.yml, tipurile ({@code flame}, {@code laser}...) si {@code all}. */
    Set<String> groups();

    /** Echipamentele unei tinte (id de fixture sau grup), in ordinea din fixtures.yml. */
    List<Fixture> resolve(String target);

    /** Locatia curenta a unui echipament (ancora + offset). Gol daca ancora lipseste. */
    Optional<Location> locate(Fixture fixture);

    /**
     * Trimite o actiune catre una sau mai multe tinte.
     *
     * @param pattern care dintre echipamente reactioneaza la pasul curent: {@code all}, {@code chase},
     *                {@code chase-back}, {@code bounce}, {@code alternate}, {@code inside-out},
     *                {@code outside-in}, {@code halves}, {@code random}
     */
    void trigger(List<String> targets, String pattern, FixtureAction action);

    /** Opreste toate echipamentele (fascicule, lumini, miscari). */
    void blackout();

    void registerDriver(FixtureType type, FixtureDriver driver);
}
