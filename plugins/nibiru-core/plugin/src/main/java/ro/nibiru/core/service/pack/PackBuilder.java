package ro.nibiru.core.service.pack;

import ro.nibiru.core.api.pack.ResourcePackService.BuildResult;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Merges resource-pack folders into one zip. Pure file I/O, no Bukkit.
 *
 * <p>Sources are applied in order and the first one to provide a path wins (so the base pack's {@code pack.mcmeta}
 * and {@code pack.png} always win). Only the first source may provide root files; other sources contribute
 * {@code assets/…} only. Entries are sorted and time-stamped at a fixed instant, so the same inputs give the same
 * SHA-1.
 */
public final class PackBuilder {

    /** A folder laid out like a resource pack root. */
    public record Source(String label, Path folder) {
    }

    private static final Set<String> SKIP = Set.of(".DS_Store", "Thumbs.db", ".gitkeep", "README.md");
    private static final long FIXED_TIME = 315532800000L; // 1980-01-01, the zip epoch

    private PackBuilder() {
    }

    public static BuildResult build(List<Source> sources, Path zip) throws IOException {
        TreeMap<String, Path> files = new TreeMap<>();
        Map<String, String> owner = new TreeMap<>();
        List<String> conflicts = new ArrayList<>();
        boolean first = true;
        for (Source source : sources) {
            if (!Files.isDirectory(source.folder())) {
                first = false;
                continue;
            }
            boolean rootAllowed = first;
            first = false;
            try (Stream<Path> walk = Files.walk(source.folder())) {
                for (Path p : walk.filter(Files::isRegularFile).sorted().toList()) {
                    if (SKIP.contains(p.getFileName().toString())) continue;
                    String rel = source.folder().relativize(p).toString().replace('\\', '/');
                    if (!rootAllowed && !rel.startsWith("assets/")) continue;
                    if (files.containsKey(rel)) {
                        conflicts.add(rel + " (" + owner.get(rel) + " kept, " + source.label() + " ignored)");
                        continue;
                    }
                    files.put(rel, p);
                    owner.put(rel, source.label());
                }
            }
        }
        if (!files.containsKey("pack.mcmeta")) throw new IOException("No pack.mcmeta in the base pack folder");

        Files.createDirectories(zip.toAbsolutePath().getParent());
        Path tmp = zip.resolveSibling(zip.getFileName() + ".tmp");
        try (OutputStream out = Files.newOutputStream(tmp); ZipOutputStream zos = new ZipOutputStream(out)) {
            for (var e : files.entrySet()) {
                ZipEntry entry = new ZipEntry(e.getKey());
                entry.setTime(FIXED_TIME);
                zos.putNextEntry(entry);
                Files.copy(e.getValue(), zos);
                zos.closeEntry();
            }
        }
        Files.move(tmp, zip, StandardCopyOption.REPLACE_EXISTING);
        return new BuildResult(zip, sha1(zip), files.size(), List.copyOf(conflicts));
    }

    public static String sha1(Path file) throws IOException {
        try (InputStream in = new DigestInputStream(Files.newInputStream(file), MessageDigest.getInstance("SHA-1"))) {
            in.transferTo(OutputStream.nullOutputStream());
            return HexFormat.of().formatHex(((DigestInputStream) in).getMessageDigest().digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** True for a 40-character hex SHA-1. */
    public static boolean isSha1(String s) {
        return s != null && s.matches("[0-9a-fA-F]{40}");
    }
}
