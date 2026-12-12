package ro.nibiru.core.service.pack;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ro.nibiru.core.api.pack.ResourcePackMode;
import ro.nibiru.core.api.pack.ResourcePackService.BuildResult;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class PackBuilderTest {

    static void write(Path root, String rel, String text) throws IOException {
        Path p = root.resolve(rel);
        Files.createDirectories(p.getParent());
        Files.writeString(p, text);
    }

    @Test
    void mergesBaseAndModulesFirstWins(@TempDir Path dir) throws Exception {
        Path base = dir.resolve("base"), events = dir.resolve("events"), food = dir.resolve("food");
        write(base, "pack.mcmeta", "{\"pack\":{}}");
        write(base, "assets/nibiru/font/default.json", "{}");
        write(base, ".DS_Store", "junk");
        write(events, "assets/events/sounds.json", "{}");
        write(events, "pack.mcmeta", "{\"pack\":{\"description\":\"ignored\"}}");
        write(events, "assets/nibiru/font/default.json", "clash");
        write(food, "assets/food/textures/item/langos.png", "png");

        List<PackBuilder.Source> sources = List.of(new PackBuilder.Source("base", base),
                new PackBuilder.Source("events", events), new PackBuilder.Source("food", food),
                new PackBuilder.Source("missing", dir.resolve("nope")));
        BuildResult r = PackBuilder.build(sources, dir.resolve("out/pack.zip"));
        assertEquals(4, r.files());
        assertEquals(2, r.conflicts().size(), r.conflicts()::toString);
        assertTrue(r.conflicts().get(0).startsWith("missing not found"));
        assertTrue(r.conflicts().get(1).startsWith("assets/nibiru/font/default.json"));
        assertTrue(PackBuilder.isSha1(r.sha1()));
        try (ZipFile zip = new ZipFile(r.zip().toFile())) {
            List<String> names = new ArrayList<>();
            zip.stream().forEach(e -> names.add(e.getName()));
            assertEquals(List.of("assets/events/sounds.json", "assets/food/textures/item/langos.png",
                    "assets/nibiru/font/default.json", "pack.mcmeta"), names);
            assertEquals("{}", new String(zip.getInputStream(zip.getEntry("assets/nibiru/font/default.json")).readAllBytes()));
        }

        BuildResult again = PackBuilder.build(sources, dir.resolve("out/pack2.zip"));
        assertEquals(r.sha1(), again.sha1(), "same inputs, same sha1");
    }

    static final String BASE = "{\"pack\":{\"description\":\"NIBIRU\",\"min_format\":69,\"max_format\":999}}";

    static String overlay(String dir, String range) {
        return "{\"overlays\":{\"entries\":[{\"directory\":\"" + dir + "\"," + range + "}]}}";
    }

    /** Builds base + the given sources (labelled by folder name) and returns the zip's files as text. */
    static Map<String, String> build(Path dir, List<String> notes, String... sources) throws IOException {
        List<PackBuilder.Source> list = new ArrayList<>();
        for (String s : sources) list.add(new PackBuilder.Source(s, dir.resolve(s)));
        BuildResult r = PackBuilder.build(list, dir.resolve("out/pack.zip"));
        assertEquals(r.sha1(), PackBuilder.build(list, dir.resolve("out/again.zip")).sha1(), "same inputs, same sha1");
        notes.addAll(r.conflicts());
        Map<String, String> out = new TreeMap<>();
        try (ZipFile zip = new ZipFile(r.zip().toFile())) {
            for (var e : Collections.list(zip.entries())) out.put(e.getName(), new String(zip.getInputStream(e).readAllBytes()));
        }
        return out;
    }

    static JsonObject json(String s) {
        return JsonParser.parseString(s).getAsJsonObject();
    }

    static void zip(Path zip, Map<String, String> files) throws IOException {
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip))) {
            for (var e : files.entrySet()) {
                out.putNextEntry(new ZipEntry(e.getKey()));
                out.write(e.getValue().getBytes());
            }
        }
    }

    @Test
    void addsModuleOverlaysToTheBaseMeta(@TempDir Path dir) throws Exception {
        write(dir, "base/pack.mcmeta", BASE);
        write(dir, "ui/pack.mcmeta", overlay("overlay_26_3", "\"min_format\":97,\"max_format\":98"));
        write(dir, "ui/index.txt", "not shipped");
        write(dir, "ui/undeclared/assets/ui/a.txt", "not shipped");
        write(dir, "ui/overlay_26_3/junk.txt", "not shipped");
        write(dir, "ui/assets/minecraft/shaders/core/text.vsh", "26.4");
        write(dir, "ui/overlay_26_3/assets/minecraft/shaders/core/text.vsh", "26.3");
        List<String> notes = new ArrayList<>();
        Map<String, String> out = build(dir, notes, "base", "ui");
        assertEquals(List.of(), notes);
        assertEquals(Set.of("pack.mcmeta", "assets/minecraft/shaders/core/text.vsh",
                "overlay_26_3/assets/minecraft/shaders/core/text.vsh"), out.keySet());
        JsonObject expected = json(BASE);
        expected.add("overlays", json(overlay("overlay_26_3", "\"min_format\":97,\"max_format\":98")).get("overlays"));
        assertEquals(expected, json(out.get("pack.mcmeta")));
    }

    @Test
    void overlaysWidenTheBaseRangeOnlyWhenNeeded() throws Exception {
        List<String> notes = new ArrayList<>();
        String wide = "\"formats\":[46,97],\"min_format\":46,\"max_format\":[97,1]";
        List<PackMeta.Overlay> overlays = PackMeta.overlays(overlay("o", wide).getBytes(), "bm", 1, notes);
        JsonObject meta = json(new String(PackMeta.withOverlays(
                "{\"pack\":{\"min_format\":[97,1],\"max_format\":97}}".getBytes(), overlays)));
        assertEquals(json("{\"min_format\":65,\"max_format\":97}"), meta.get("pack"), "cut at 65, no legacy keys");
        assertEquals(json(overlay("o", "\"min_format\":65,\"max_format\":[97,1]")).get("overlays"), meta.get("overlays"));

        JsonObject legacy = json(new String(PackMeta.withOverlays("{\"pack\":{\"pack_format\":46}}".getBytes(), overlays)));
        assertEquals(json("{\"pack_format\":46,\"min_format\":46,\"max_format\":[97,1],\"supported_formats\":[46,97]}"), legacy.get("pack"));

        assertEquals(List.of(), PackMeta.overlays(overlay("old", "\"formats\":{\"min_inclusive\":46,\"max_inclusive\":64}").getBytes(), "bm", 1, notes));
        assertEquals(1, notes.size());
        assertThrows(IOException.class, () -> PackMeta.withOverlays("[]".getBytes(), overlays));
    }

    @Test
    void sameOverlayDirectoryIsRenamedAndEarlierSourceStaysOnTop(@TempDir Path dir) throws Exception {
        write(dir, "base/pack.mcmeta", BASE);
        write(dir, "base/assets/nibiru/a.txt", "base");
        for (String m : List.of("ui", "food")) {
            write(dir, m + "/pack.mcmeta", overlay("o", "\"min_format\":97,\"max_format\":98"));
            write(dir, m + "/o/assets/minecraft/a.txt", m);
        }
        write(dir, "food/o/assets/nibiru/a.txt", "food");
        List<String> notes = new ArrayList<>();
        Map<String, String> out = build(dir, notes, "base", "ui", "food");
        assertEquals("ui", out.get("o/assets/minecraft/a.txt"));
        assertEquals("food", out.get("o_2/assets/minecraft/a.txt"));
        assertFalse(out.containsKey("o_2/assets/nibiru/a.txt"), "the base wins on every client");
        var entries = json(out.get("pack.mcmeta")).getAsJsonObject("overlays").getAsJsonArray("entries");
        assertEquals("o_2", entries.get(0).getAsJsonObject().get("directory").getAsString());
        assertEquals("o", entries.get(1).getAsJsonObject().get("directory").getAsString(), "the client lets the last one win");
        assertEquals(3, notes.size(), notes::toString);
        assertTrue(notes.get(0).startsWith("overlay directory o (already taken, food uses o_2)"));
    }

    @Test
    void refusesUnsafeOverlayDirectories(@TempDir Path dir) throws Exception {
        write(dir, "base/pack.mcmeta", BASE);
        write(dir, "evil.txt", "x");
        for (String name : List.of("../base", "..", ".", "a/b", "/etc", "", "assets", "a\\\\b")) {
            write(dir, "bad/pack.mcmeta", overlay(name, "\"min_format\":97,\"max_format\":98"));
            List<String> notes = new ArrayList<>();
            assertEquals(Map.of("pack.mcmeta", BASE), build(dir, notes, "base", "bad"), name);
            assertEquals(1, notes.size(), name);
        }
        zip(dir.resolve("evil.zip"), Map.of("assets/../../evil.txt", "x"));
        assertThrows(IOException.class, () -> build(dir, new ArrayList<>(), "base", "evil.zip"));
    }

    @Test
    void mergesZipsLikeFolders(@TempDir Path dir) throws Exception {
        write(dir, "base/pack.mcmeta", BASE);
        write(dir, "base/assets/minecraft/items/a.json", "base");
        zip(dir.resolve("build.zip"), Map.of(
                "pack.mcmeta", overlay("bm", "\"formats\":[46,97],\"min_format\":46,\"max_format\":97"),
                "pack.png", "not shipped",
                "assets/minecraft/items/a.json", "bm",
                "assets/bettermodel/models/m.json", "model",
                "bm/assets/bettermodel/models/m.json", "old model"));
        List<String> notes = new ArrayList<>();
        Map<String, String> out = build(dir, notes, "base", "build.zip", "nope.zip");
        assertEquals(Set.of("pack.mcmeta", "assets/minecraft/items/a.json", "assets/bettermodel/models/m.json",
                "bm/assets/bettermodel/models/m.json"), out.keySet());
        assertEquals("base", out.get("assets/minecraft/items/a.json"));
        assertEquals(2, notes.size(), notes::toString);
        assertTrue(notes.get(0).startsWith("nope.zip not found"));
        Files.writeString(dir.resolve("broken.zip"), "half a zip");
        assertThrows(IOException.class, () -> build(dir, new ArrayList<>(), "base", "broken.zip"));
    }

    @Test
    void mergesSharedJson(@TempDir Path dir) throws Exception {
        write(dir, "base/pack.mcmeta", BASE);
        write(dir, "a/assets/minecraft/atlases/blocks.json", "{\"sources\":[{\"source\":\"a\"}]}");
        write(dir, "b/assets/minecraft/atlases/blocks.json", "{\"sources\":[{\"source\":\"b\"}]}");
        write(dir, "a/assets/minecraft/font/default.json", "{\"providers\":[{\"file\":\"a\"}]}");
        write(dir, "b/assets/minecraft/font/default.json", "{\"providers\":[{\"file\":\"b\"}]}");
        write(dir, "a/assets/minecraft/lang/ro_ro.json", "{\"x\":\"a\",\"same\":\"s\"}");
        write(dir, "b/assets/minecraft/lang/ro_ro.json", "{\"x\":\"b\",\"y\":\"\uE000\",\"same\":\"s\"}");
        write(dir, "a/assets/minecraft/sounds.json", "{\"add\":{\"sounds\":[\"a\"]},\"own\":{\"replace\":true,\"sounds\":[\"a\"]}}");
        write(dir, "b/assets/minecraft/sounds.json",
                "{\"add\":{\"sounds\":[\"b\"],\"subtitle\":\"s\"},\"own\":{\"sounds\":[\"b\"]},\"new\":{\"sounds\":[\"b\"]}}");
        // An overlay font hides the root one, so it needs b's providers too.
        write(dir, "a/pack.mcmeta", overlay("o", "\"min_format\":97,\"max_format\":98"));
        write(dir, "a/o/assets/minecraft/font/default.json", "{\"providers\":[{\"file\":\"a263\"}]}");
        List<String> notes = new ArrayList<>();
        Map<String, String> out = build(dir, notes, "base", "a", "b");
        assertEquals(json("{\"sources\":[{\"source\":\"b\"},{\"source\":\"a\"}]}"), json(out.get("assets/minecraft/atlases/blocks.json")));
        assertEquals(json("{\"providers\":[{\"file\":\"a\"},{\"file\":\"b\"}]}"), json(out.get("assets/minecraft/font/default.json")));
        assertEquals(json("{\"providers\":[{\"file\":\"a263\"},{\"file\":\"b\"}]}"), json(out.get("o/assets/minecraft/font/default.json")));
        assertEquals(json("{\"x\":\"a\",\"same\":\"s\",\"y\":\"\uE000\"}"), json(out.get("assets/minecraft/lang/ro_ro.json")));
        assertEquals(json("{\"add\":{\"sounds\":[\"a\",\"b\"],\"subtitle\":\"s\"},\"own\":{\"replace\":true,\"sounds\":[\"a\"]},"
                + "\"new\":{\"sounds\":[\"b\"]}}"), json(out.get("assets/minecraft/sounds.json")));
        assertEquals(List.of("1 key(s) in assets/minecraft/lang/ro_ro.json (a kept, b ignored)"), notes);
    }

    @Test
    void requiresPackMcmeta(@TempDir Path dir) throws Exception {
        write(dir.resolve("base"), "assets/x/a.json", "{}");
        assertThrows(IOException.class,
                () -> PackBuilder.build(List.of(new PackBuilder.Source("base", dir.resolve("base"))), dir.resolve("p.zip")));
    }

    @Test
    void repoPackMcmetaIsBundled() throws Exception {
        try (var in = getClass().getClassLoader().getResourceAsStream("resourcepack-default/pack.mcmeta")) {
            assertNotNull(in);
            assertTrue(new String(in.readAllBytes()).contains("\"pack\""));
        }
    }

    @Test
    void parsesMode() {
        assertEquals(Optional.of(ResourcePackMode.CORE), ResourcePackManager.parseMode(" Core "));
        assertEquals(Optional.of(ResourcePackMode.EXTERNAL), ResourcePackManager.parseMode("external"));
        assertEquals(Optional.of(ResourcePackMode.OFF), ResourcePackManager.parseMode("off"));
        assertEquals(Optional.empty(), ResourcePackManager.parseMode("itemsadder"));
    }
}
