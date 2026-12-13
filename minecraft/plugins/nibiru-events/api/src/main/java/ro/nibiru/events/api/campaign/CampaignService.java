package ro.nibiru.events.api.campaign;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.entity.Player;

public interface CampaignService {

    Collection<Campaign> all();

    Optional<Campaign> get(String campaignId);

    void register(Campaign campaign);

    /**
     * Raporteaza o actiune a jucatorului. Avanseaza toate obiectivele care se potrivesc,
     * din toate campaniile active, si acorda recompensele cand o campanie e completa.
     */
    void progress(Player player, ObjectiveType type, String target);

    /** Cat a progresat jucatorul la un obiectiv (0..amount). */
    int progressOf(UUID playerId, String campaignId, String objectiveId);

    boolean isCompleted(UUID playerId, String campaignId);
}
