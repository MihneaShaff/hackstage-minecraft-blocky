package ro.nibiru.core.api.pack;

import org.bukkit.entity.Player;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * The ONE server resource pack. The base is the repo's {@code resourcepack/} folder (deployed to
 * {@code plugins/NibiruCore/resourcepack/base/}); modules add asset folders with {@link #contribute}.
 * {@code resource-pack.include} in the core config adds packs that other plugins generate (e.g. BetterModel).
 * {@code /nebuniru pack build} merges everything into one zip and prints its SHA-1; upload it, then put the url and
 * sha1 in config. In {@link ResourcePackMode#CORE} mode the core sends it while the player logs in (configuration
 * phase, before the world; on join if the server can't) and replays the client's answers as
 * {@code PlayerResourcePackStatusEvent}s right after join, so listeners see them as before; in {@code EXTERNAL} mode another
 * plugin (e.g. ItemsAdder) owns sending and hosting; in {@code OFF} nothing is sent.
 */
public interface ResourcePackService {

    ResourcePackMode mode();

    /**
     * Adds (or replaces) a module's asset folder.
     *
     * @throws IllegalArgumentException if the id is invalid or the folder does not exist
     */
    void contribute(String moduleId, Path folder);

    /** Removes a module's contribution. */
    boolean withdraw(String moduleId);

    /** Contributions in registration order (base folder not included). */
    List<PackContribution> contributions();

    /** Configured pack url, if any. */
    Optional<String> url();

    /** Configured pack SHA-1 (40 hex chars), if any. */
    Optional<String> sha1();

    /**
     * Sends the configured pack to a player. Does nothing (returns false) unless the mode is {@code CORE} and url
     * and sha1 are set.
     */
    boolean send(Player player);

    /**
     * Merges the base folder, every contribution and the included packs into
     * {@code plugins/NibiruCore/resourcepack/build/nibiru-pack.zip}. Blocking file I/O: call it off the main thread.
     * Earlier sources win on path clashes (base first, then contributions in order, then includes); clashes are
     * reported in the result. Atlases, fonts, {@code sounds.json} and language files are merged instead.
     */
    BuildResult build() throws IOException;

    /**
     * @param zip       the written zip
     * @param sha1      its SHA-1, lower-case hex
     * @param files     number of files in it
     * @param conflicts notes for the admin: paths provided by more than one source (first one kept), overlay
     *                  directories renamed or rejected, missing sources
     */
    record BuildResult(Path zip, String sha1, int files, List<String> conflicts) {
    }
}
