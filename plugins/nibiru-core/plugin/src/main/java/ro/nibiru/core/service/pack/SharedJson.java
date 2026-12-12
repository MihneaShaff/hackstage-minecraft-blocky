package ro.nibiru.core.service.pack;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * JSON files the client itself stacks across packs instead of taking only the top one. Merging them here gives the
 * same result as sending the packs separately, with the earlier source as the higher pack.
 */
enum SharedJson {
    /** Every pack's sources run, lowest pack first. */
    ATLAS("assets/[^/]+/atlases/.+\\.json") {
        @Override
        void addLower(JsonObject top, JsonObject lower, String clash, List<String> notes) {
            top.add("sources", concat(lower, top, "sources"));
        }
    },
    /** The first provider that has a glyph wins, highest pack first. */
    FONT("assets/[^/]+/font/.+\\.json") {
        @Override
        void addLower(JsonObject top, JsonObject lower, String clash, List<String> notes) {
            top.add("providers", concat(top, lower, "providers"));
        }
    },
    /** Sounds of the same event add up, unless the higher pack says {@code "replace": true}. */
    SOUNDS("assets/[^/]+/sounds\\.json") {
        @Override
        void addLower(JsonObject top, JsonObject lower, String clash, List<String> notes) {
            for (Map.Entry<String, JsonElement> e : lower.entrySet()) {
                JsonObject theirs = e.getValue().getAsJsonObject();
                if (!top.has(e.getKey())) {
                    top.add(e.getKey(), theirs);
                    continue;
                }
                JsonObject ours = top.getAsJsonObject(e.getKey());
                if (replaces(ours) || ours.equals(theirs)) continue;
                ours.add("sounds", concat(ours, theirs, "sounds"));
                if (!ours.has("subtitle") && theirs.has("subtitle")) ours.add("subtitle", theirs.get("subtitle"));
                if (replaces(theirs)) ours.addProperty("replace", true);
            }
        }
    },
    /** Per key, the highest pack wins. */
    LANG("assets/[^/]+/lang/[^/]+\\.json") {
        @Override
        void addLower(JsonObject top, JsonObject lower, String clash, List<String> notes) {
            int clashes = 0;
            for (Map.Entry<String, JsonElement> e : lower.entrySet()) {
                if (!top.has(e.getKey())) top.add(e.getKey(), e.getValue());
                else if (!top.get(e.getKey()).equals(e.getValue())) clashes++;
            }
            if (clashes > 0) notes.add(clashes + " key(s) in " + clash);
        }
    };

    private final Pattern path;

    SharedJson(String path) {
        this.path = Pattern.compile(path);
    }

    /** The kind of a path inside a pack ({@code assets/…}), or null if the file cannot be merged. */
    static SharedJson of(String path) {
        for (SharedJson s : values()) if (s.path.matcher(path).matches()) return s;
        return null;
    }

    /** Merges a lower-priority file into {@code top}; {@code clash} describes the pair for {@code notes}. */
    abstract void addLower(JsonObject top, JsonObject lower, String clash, List<String> notes);

    private static boolean replaces(JsonObject event) {
        return event.has("replace") && event.get("replace").getAsBoolean();
    }

    private static JsonArray concat(JsonObject first, JsonObject second, String key) {
        JsonArray out = new JsonArray();
        if (first.has(key)) out.addAll(first.getAsJsonArray(key));
        if (second.has(key)) out.addAll(second.getAsJsonArray(key));
        return out;
    }
}
