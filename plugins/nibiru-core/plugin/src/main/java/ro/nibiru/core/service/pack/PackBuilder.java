package ro.nibiru.core.service.pack;

import com.google.gson.JsonObject;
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
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Merges resource packs (folders or zips) into one zip. Pure file I/O, no Bukkit.
 *
 * <p>Sources are applied in order and the first one to provide a path wins (so the base pack's {@code pack.png}
 * always wins); every clash is reported. Only the first source may provide root files; other sources contribute
 * {@code assets/…} and the overlay directories declared in their own {@code pack.mcmeta}, whose entries are added to
 * the base's. Files that the client stacks across packs ({@link SharedJson}) are merged instead. Entries are sorted
 * and time-stamped at a fixed instant, so the same inputs give the same SHA-1.
 */
public final class PackBuilder {

    /** A folder laid out like a resource pack root, or a zip of one. */
    public record Source(String label, Path path) {
    }

    @FunctionalInterface
    private interface Content {
        byte[] read() throws IOException;
    }

    /** One source's version of a file. */
    private record Part(int source, String label, Content content) {
    }

    private static final String META = "pack.mcmeta";
    private static final Set<String> SKIP = Set.of(".DS_Store", "Thumbs.db", ".gitkeep", "README.md");
    private static final long FIXED_TIME = 315532800000L; // 1980-01-01, the zip epoch

    private PackBuilder() {
    }

    public static BuildResult build(List<Source> sources, Path zip) throws IOException {
        TreeMap<String, List<Part>> files = new TreeMap<>(); // path in the built zip -> versions, best first
        List<PackMeta.Overlay> overlays = new ArrayList<>(); // directory = its name in the built zip
        Set<String> directories = new HashSet<>();
        List<String> notes = new ArrayList<>();
        for (int i = 0; i < sources.size(); i++) {
            String label = sources.get(i).label();
            TreeMap<String, Content> found = read(sources.get(i).path());
            if (found == null) {
                notes.add(label + " not found, left out (" + sources.get(i).path().toAbsolutePath().normalize() + ")");
                continue;
            }
            if (i == 0) found.keySet().forEach(rel -> directories.add(top(rel)));
            Map<String, String> renamed = new TreeMap<>(); // this source's overlay directories -> name in the zip
            if (found.containsKey(META)) {
                for (PackMeta.Overlay o : PackMeta.overlays(found.get(META).read(), label, i, notes)) {
                    String name = renamed.get(o.directory());
                    if (name == null) {
                        name = o.directory();
                        for (int n = 2; i > 0 && directories.contains(name); n++) name = o.directory() + "_" + n;
                        if (!name.equals(o.directory())) {
                            notes.add("overlay directory " + o.directory() + " (already taken, " + label + " uses " + name + ")");
                        }
                        directories.add(name);
                        renamed.put(o.directory(), name);
                    }
                    overlays.add(new PackMeta.Overlay(name, o.range(), i));
                }
            }
            for (var e : found.entrySet()) {
                String rel = e.getKey();
                if (i > 0 && !rel.startsWith("assets/")) {
                    String dir = renamed.get(top(rel));
                    String rest = rel.substring(rel.indexOf('/') + 1);
                    if (dir == null || !rest.startsWith("assets/")) continue;
                    rel = dir + "/" + rest;
                }
                files.computeIfAbsent(rel, k -> new ArrayList<>()).add(new Part(i, label, e.getValue()));
            }
        }
        if (!files.containsKey(META)) throw new IOException("No pack.mcmeta in the base pack folder");

        resolveOverlayFiles(files, overlays, notes);
        TreeMap<String, Content> out = new TreeMap<>();
        for (var e : files.entrySet()) out.put(e.getKey(), resolve(e.getKey(), e.getValue(), notes));
        if (overlays.stream().anyMatch(o -> o.source() > 0)) {
            // The client lets the last overlay win, so earlier sources go last.
            overlays.sort(Comparator.comparingInt(PackMeta.Overlay::source).reversed());
            byte[] meta = PackMeta.withOverlays(out.get(META).read(), overlays);
            out.put(META, () -> meta);
        }

        Files.createDirectories(zip.toAbsolutePath().getParent());
        Path tmp = zip.resolveSibling(zip.getFileName() + ".tmp");
        try (OutputStream os = Files.newOutputStream(tmp); ZipOutputStream zos = new ZipOutputStream(os)) {
            for (var e : out.entrySet()) {
                ZipEntry entry = new ZipEntry(e.getKey());
                entry.setTime(FIXED_TIME);
                zos.putNextEntry(entry);
                zos.write(e.getValue().read());
                zos.closeEntry();
            }
        }
        Files.move(tmp, zip, StandardCopyOption.REPLACE_EXISTING);
        return new BuildResult(zip, sha1(zip), out.size(), List.copyOf(notes));
    }

    /** Files of a folder or zip by pack path, or null if there is nothing at {@code path}. */
    private static TreeMap<String, Content> read(Path path) throws IOException {
        TreeMap<String, Content> out = new TreeMap<>();
        if (Files.isDirectory(path)) {
            try (Stream<Path> walk = Files.walk(path)) {
                for (Path p : walk.filter(Files::isRegularFile).toList()) {
                    if (SKIP.contains(p.getFileName().toString())) continue;
                    out.put(path.relativize(p).toString().replace('\\', '/'), () -> Files.readAllBytes(p));
                }
            }
            return out;
        }
        if (!Files.isRegularFile(path)) return null;
        try (ZipFile zip = new ZipFile(path.toFile())) {
            for (ZipEntry e : Collections.list(zip.entries())) {
                String name = e.getName();
                if (e.isDirectory() || SKIP.contains(name.substring(name.lastIndexOf('/') + 1))) continue;
                if (name.contains("\\") || List.of(name.split("/", -1)).stream().anyMatch(s -> s.isEmpty() || s.matches("\\.+"))) {
                    throw new IOException("unsafe path in " + path + ": " + name);
                }
                byte[] bytes = zip.getInputStream(e).readAllBytes();
                out.put(name, () -> bytes);
            }
        } catch (ZipException e) {
            throw new IOException("Cannot read " + path + " (still being written?): " + e.getMessage(), e);
        }
        return out;
    }

    /**
     * An overlay file hides the root file of the same path, whoever provides it. Applies "earlier source wins" to
     * that, and gives shared JSON in an overlay the other sources' root entries, which it would hide otherwise.
     */
    private static void resolveOverlayFiles(TreeMap<String, List<Part>> files, List<PackMeta.Overlay> overlays, List<String> notes) {
        Map<String, Integer> owners = new TreeMap<>();
        overlays.forEach(o -> owners.put(o.directory(), o.source()));
        for (String path : List.copyOf(files.keySet())) {
            Integer source = owners.get(top(path));
            if (source == null) continue;
            String sub = path.substring(path.indexOf('/') + 1);
            List<Part> own = files.get(path);
            List<Part> root = files.getOrDefault(sub, List.of()).stream().filter(p -> p.source() != source).toList();
            if (SharedJson.of(sub) != null) {
                own.addAll(root);
                own.sort(Comparator.comparingInt(Part::source));
            } else if (!root.isEmpty()) {
                int winner = files.get(sub).getFirst().source();
                if (winner < source) {
                    notes.add(path + " (" + files.get(sub).getFirst().label() + " kept, " + own.getFirst().label() + " ignored)");
                    files.remove(path);
                    continue;
                }
                if (winner > source) notes.add(path + " (" + own.getFirst().label() + " hides "
                        + root.getFirst().label() + " on clients using this overlay)");
            }
            // Same path in overlapping overlays of a later source: the client only uses the earlier source's.
            for (PackMeta.Overlay o : overlays) {
                if (o.source() > source && files.containsKey(o.directory() + "/" + sub) && overlays.stream()
                        .anyMatch(mine -> mine.directory().equals(top(path)) && mine.range().overlaps(o.range()))) {
                    notes.add(path + " (" + own.getFirst().label() + " hides " + o.directory() + "/" + sub + " on clients using both overlays)");
                }
            }
        }
    }

    /** Picks or merges the versions of one file, best first. */
    private static Content resolve(String path, List<Part> parts, List<String> notes) throws IOException {
        if (parts.size() == 1) return parts.getFirst().content();
        SharedJson shared = SharedJson.of(path.startsWith("assets/") ? path : path.substring(path.indexOf('/') + 1));
        if (shared == null) {
            Part kept = parts.getFirst();
            for (Part p : parts.subList(1, parts.size())) notes.add(path + " (" + kept.label() + " kept, " + p.label() + " ignored)");
            return kept.content();
        }
        JsonObject merged = null;
        Part first = null;
        int good = 0;
        for (Part p : parts) {
            try {
                JsonObject json = PackMeta.parse(p.content().read());
                JsonObject next = merged == null ? new JsonObject() : merged.deepCopy();
                shared.addLower(next, json, path + " (" + (first == null ? p : first).label() + " kept, " + p.label() + " ignored)", notes);
                merged = next;
                good++;
                if (first == null) first = p;
            } catch (IOException | RuntimeException e) {
                notes.add(path + " (" + p.label() + " ignored, cannot be merged: " + e.getMessage() + ")");
            }
        }
        if (good < 2) return (first == null ? parts.getFirst() : first).content();
        byte[] bytes = PackMeta.write(merged);
        return () -> bytes;
    }

    private static String top(String path) {
        return path.substring(0, Math.max(0, path.indexOf('/')));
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
