package ro.nibiru.core.service.pack;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ro.nibiru.core.api.pack.ResourcePackMode;
import ro.nibiru.core.api.pack.ResourcePackService.BuildResult;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.zip.ZipFile;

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
        write(events, "pack.mcmeta", "ignored: modules contribute assets only");
        write(events, "assets/nibiru/font/default.json", "clash");
        write(food, "assets/food/textures/item/langos.png", "png");

        List<PackBuilder.Source> sources = List.of(new PackBuilder.Source("base", base),
                new PackBuilder.Source("events", events), new PackBuilder.Source("food", food),
                new PackBuilder.Source("missing", dir.resolve("nope")));
        BuildResult r = PackBuilder.build(sources, dir.resolve("out/pack.zip"));
        assertEquals(4, r.files());
        assertEquals(1, r.conflicts().size());
        assertTrue(r.conflicts().getFirst().startsWith("assets/nibiru/font/default.json"));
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
