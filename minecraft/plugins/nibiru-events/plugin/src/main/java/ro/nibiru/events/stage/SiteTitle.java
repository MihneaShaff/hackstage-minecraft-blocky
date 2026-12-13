package ro.nibiru.events.stage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.TextDisplay;

/**
 * The floating site title that NibiruCore's site generator puts above Arena A (a text display prop,
 * {@code Arena.java}). The stage overlay hides it while the stage is built and puts it back on restore.
 * It is outside the block snapshot, so the full entity snapshot is kept in its own file.
 * The title may already be gone (removed by hand): then there is nothing to hide and nothing to restore.
 */
public record SiteTitle(Path file, double sx, double sy, double sz, String expected) {
    SiteTitle(Path file) { this(file, X, Y, Z, TEXT); }
    static final double X = -16.5, Y = 114, Z = 121.5;
    static final String TEXT = "PLAJA, TE ROG!";

    /** Text without accents, so the generator's spelling with or without diacritics both match. */
    static String plain(String text) {
        String repaired = text.strip().replace("\u00c4\u201a", "A").replace("\u00c4\u0082", "A");
        return Normalizer.normalize(repaired, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    static boolean matches(double x, double y, double z, String text) {
        return Math.abs(x - X) < .1 && Math.abs(y - Y) < .1 && Math.abs(z - Z) < .1
                && plain(text).equalsIgnoreCase(TEXT);
    }

    record Backup(UUID world, float yaw, float pitch, String snapshot) {
        void save(Path file) throws IOException {
            Files.createDirectories(file.getParent());
            Path tmp = Files.createTempFile(file.getParent(), "site-title", ".tmp");
            try {
                // Base64 keeps the SNBT on one line whatever it contains.
                Files.write(tmp, List.of(world.toString(), Float.toString(yaw), Float.toString(pitch),
                        Base64.getEncoder().encodeToString(snapshot.getBytes(StandardCharsets.UTF_8))));
                Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(tmp);
            }
        }

        static Backup read(Path file, UUID expected) throws IOException {
            var lines = Files.readAllLines(file);
            if (lines.size() != 4 || !lines.getFirst().equals(expected.toString()))
                throw new IOException("Wrong world or invalid site title backup");
            try {
                return new Backup(expected, Float.parseFloat(lines.get(1)), Float.parseFloat(lines.get(2)),
                        new String(Base64.getDecoder().decode(lines.get(3)), StandardCharsets.UTF_8));
            } catch (IllegalArgumentException e) {
                throw new IOException("Invalid site title backup", e);
            }
        }
    }

    /**
     * {@code hide}: remove the title, keeping a backup the first time. Not hide: put the backup back, if there is one.
     * Both are no-ops when the title is absent and nothing was saved.
     */
    public void sync(World world, boolean hide) throws IOException {
        Backup copy = Files.exists(file) ? Backup.read(file, world.getUID()) : null;
        if (!hide && copy == null) return;
        Location site = new Location(world, sx, sy, sz);
        // Chunk#getEntities also waits for the entity section on a cold chunk.
        for (var entity : site.getChunk().getEntities()) {
            if (!(entity instanceof TextDisplay title)) continue;
            var at = title.getLocation();
            if (at.distanceSquared(site) >= .01 || !plain(PlainTextComponentSerializer.plainText()
                    .serialize(title.text())).equalsIgnoreCase(expected)) continue;
            if (!hide) {
                // Someone already put it back (for example NibiruCore respawned its props): keep that one.
                Files.delete(file);
                return;
            }
            if (copy == null) {
                var state = title.createSnapshot();
                if (state == null) throw new IOException("Cannot snapshot site title");
                copy = new Backup(world.getUID(), at.getYaw(), at.getPitch(), state.getAsString());
                copy.save(file);
            }
            title.remove();
        }
        if (hide) return;
        var state = Bukkit.getEntityFactory().createEntitySnapshot(copy.snapshot());
        if (state.getEntityType() != EntityType.TEXT_DISPLAY) throw new IOException("Invalid site title");
        site.setYaw(copy.yaw());
        site.setPitch(copy.pitch());
        if (!state.createEntity(site).isValid()) throw new IOException("Site title spawn failed");
        Files.delete(file);
    }
}
