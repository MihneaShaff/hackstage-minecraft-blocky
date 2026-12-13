package ro.nibiru.events.util;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class LanguageTest {
    @Test
    void transliteratesBothRomanianSpellingsAndCapitals() {
        assertEquals("aaissttAAISSTT", Text.romanian("ăâîșşțţĂÂÎȘŞȚŢ"));
    }

    @Test
    void playerResourcesAndSourcesUsePlainLetters() throws Exception {
        for (Path dir : List.of(Path.of("src/main"), Path.of("../../../resourcepack/assets/nibiru/lang"))) {
            try (var files = Files.walk(dir)) {
                for (var path : files.filter(Files::isRegularFile).toList()) {
                    if (!path.toString().matches(".*\\.(yml|yaml|java|json|properties)")) continue;
                    // The stage team owns Java literals there. All YAML, including stage.yml, is checked.
                    if (path.getParent().endsWith("stage") && path.toString().endsWith(".java")) continue;
                    String raw = Files.readString(path);
                    assertTrue(raw.equals(Text.romanian(raw)), path.toString());
                }
            }
        }
    }
}
