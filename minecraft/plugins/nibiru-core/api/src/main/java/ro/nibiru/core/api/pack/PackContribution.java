package ro.nibiru.core.api.pack;

import java.nio.file.Path;

/**
 * A module's asset folder: laid out like a resource pack root ({@code assets/<namespace>/…}). Use your module id as
 * the asset namespace ({@code assets/events/…}) so files never clash. An optional
 * {@code pack.mcmeta} with {@code overlays.entries} adds version-specific overlay folders; the rest of it is ignored.
 *
 * @param moduleId who contributed it
 * @param folder   the folder
 */
public record PackContribution(String moduleId, Path folder) {
}
