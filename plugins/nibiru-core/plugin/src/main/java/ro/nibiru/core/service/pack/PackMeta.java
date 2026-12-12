package ro.nibiru.core.service.pack;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Reads and merges the {@code overlays} section of {@code pack.mcmeta}. Follows what the 26.3 and 26.4 clients do:
 * a directory must match {@code [-_a-zA-Z0-9.]+}; the LAST applicable overlay wins; {@code min_format: 97} means 97.0
 * and {@code max_format: 98} means 98.anything; and if any overlay reaches format 64 or older, EVERY entry must also
 * carry the legacy {@code formats} key or the whole section is refused. Merged entries are therefore always written
 * with {@code min_format}/{@code max_format} only, starting at format 65 at the earliest.
 */
final class PackMeta {

    /** Last resource format before minor versions: it and anything older need the legacy keys. */
    private static final int LAST_LEGACY = 64;
    private static final Pattern DIRECTORY = Pattern.compile("[-_a-zA-Z0-9.]+");
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().setPrettyPrinting().create();

    record Format(int major, int minor) implements Comparable<Format> {
        @Override
        public int compareTo(Format o) {
            return major != o.major ? Integer.compare(major, o.major) : Integer.compare(minor, o.minor);
        }
    }

    record Range(Format min, Format max) {
        boolean overlaps(Range o) {
            return min.compareTo(o.max) <= 0 && o.min.compareTo(max) <= 0;
        }

        Range union(Range o) {
            return new Range(min.compareTo(o.min) <= 0 ? min : o.min, max.compareTo(o.max) >= 0 ? max : o.max);
        }
    }

    /** One {@code overlays.entries} item; {@code source} is the index of the pack that declared it. */
    record Overlay(String directory, Range range, int source) {
    }

    private PackMeta() {
    }

    static JsonObject parse(byte[] json) throws IOException {
        try {
            return JsonParser.parseString(new String(json, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (RuntimeException e) {
            throw new IOException("not a JSON object");
        }
    }

    static byte[] write(JsonObject json) {
        return (GSON.toJson(json) + "\n").getBytes(StandardCharsets.UTF_8);
    }

    /** The usable overlays a source declares; unusable ones are skipped and explained in {@code notes}. */
    static List<Overlay> overlays(byte[] mcmeta, String label, int source, List<String> notes) {
        List<Overlay> out = new ArrayList<>();
        try {
            JsonObject root = parse(mcmeta);
            if (!root.has("overlays")) return out;
            for (JsonElement e : root.getAsJsonObject("overlays").getAsJsonArray("entries")) {
                JsonObject entry = e.getAsJsonObject();
                String dir = entry.get("directory").getAsString();
                if (!DIRECTORY.matcher(dir).matches() || dir.matches("\\.+") || dir.equals("assets")) {
                    notes.add("overlay '" + dir + "' (" + label + " ignored: not a valid directory name)");
                    continue;
                }
                Range range = range(entry, "formats");
                if (range == null || range.min().compareTo(range.max()) > 0) {
                    notes.add("overlay " + dir + " (" + label + " ignored: no valid min_format/max_format)");
                } else if (range.max().major() <= LAST_LEGACY) {
                    notes.add("overlay " + dir + " (" + label + " ignored: only for formats up to " + LAST_LEGACY + ")");
                } else {
                    Format min = range.min().major() <= LAST_LEGACY ? new Format(LAST_LEGACY + 1, 0) : range.min();
                    out.add(new Overlay(dir, new Range(min, range.max()), source));
                }
            }
        } catch (IOException | RuntimeException e) {
            notes.add("pack.mcmeta (" + label + " has no readable overlays: " + e.getMessage() + ")");
        }
        return out;
    }

    /**
     * The base pack.mcmeta with its overlay entries replaced by {@code overlays}. Everything else is kept; the
     * supported range only grows, and only if an overlay reaches outside it.
     */
    static byte[] withOverlays(byte[] base, List<Overlay> overlays) throws IOException {
        JsonObject root;
        JsonObject pack;
        Range range;
        try {
            root = parse(base);
            pack = root.getAsJsonObject("pack");
            range = range(pack, "supported_formats");
        } catch (IOException | RuntimeException e) {
            throw new IOException("The base pack.mcmeta is not valid: " + e.getMessage());
        }
        Range wide = range;
        JsonArray entries = new JsonArray();
        for (Overlay o : overlays) {
            wide = wide == null ? o.range() : wide.union(o.range());
            JsonObject entry = new JsonObject();
            entry.addProperty("directory", o.directory());
            entry.add("min_format", json(o.range().min(), 0));
            entry.add("max_format", json(o.range().max(), Integer.MAX_VALUE));
            entries.add(entry);
        }
        if (wide != null && !wide.equals(range)) {
            pack.add("min_format", json(wide.min(), 0));
            pack.add("max_format", json(wide.max(), Integer.MAX_VALUE));
            pack.remove("supported_formats");
            if (wide.min().major() <= LAST_LEGACY) { // legacy keys: required here, forbidden above
                JsonArray supported = new JsonArray();
                supported.add(wide.min().major());
                supported.add(wide.max().major());
                pack.add("supported_formats", supported);
                if (!pack.has("pack_format")) pack.addProperty("pack_format", wide.min().major());
            }
        }
        JsonObject section = new JsonObject();
        section.add("entries", entries);
        root.add("overlays", section);
        return write(root);
    }

    /** min/max_format, else the legacy range key, else a single pack_format; null if there is none of them. */
    private static Range range(JsonObject o, String legacyKey) {
        if (o.has("min_format") && o.has("max_format")) {
            return new Range(format(o.get("min_format"), 0), format(o.get("max_format"), Integer.MAX_VALUE));
        }
        if (o.has(legacyKey)) {
            JsonElement e = o.get(legacyKey);
            if (e.isJsonArray()) return majors(e.getAsJsonArray().get(0).getAsInt(), e.getAsJsonArray().get(1).getAsInt());
            if (e.isJsonObject()) return majors(e.getAsJsonObject().get("min_inclusive").getAsInt(),
                    e.getAsJsonObject().get("max_inclusive").getAsInt());
            return majors(e.getAsInt(), e.getAsInt());
        }
        return o.has("pack_format") ? majors(o.get("pack_format").getAsInt(), o.get("pack_format").getAsInt()) : null;
    }

    private static Range majors(int min, int max) {
        return new Range(new Format(min, 0), new Format(max, Integer.MAX_VALUE));
    }

    /** {@code 97}, {@code [97]} or {@code [97, 1]}. */
    private static Format format(JsonElement e, int defaultMinor) {
        if (!e.isJsonArray()) return new Format(e.getAsInt(), defaultMinor);
        JsonArray a = e.getAsJsonArray();
        return new Format(a.get(0).getAsInt(), a.size() > 1 ? a.get(1).getAsInt() : defaultMinor);
    }

    private static JsonElement json(Format f, int defaultMinor) {
        if (f.minor() == defaultMinor) return new JsonPrimitive(f.major());
        JsonArray a = new JsonArray();
        a.add(f.major());
        a.add(f.minor());
        return a;
    }
}
