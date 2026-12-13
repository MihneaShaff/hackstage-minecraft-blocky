package ro.nibiru.core.service.brand;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ro.nibiru.core.api.brand.Brand;
import ro.nibiru.core.service.YamlIO;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class BrandRegistryTest {

    @Test
    void saveLoadDelete(@TempDir Path dir) {
        Path file = dir.resolve("brands.yml");
        BrandRegistry r = new BrandRegistry(file, Logger.getAnonymousLogger());
        r.save(new Brand("nibiru", "NIBIRU", "#ff4fd8", ""));
        r.save(new Brand("beach-please", "Beach, Please!", "00C2A8", null));
        BrandRegistry again = new BrandRegistry(file, Logger.getAnonymousLogger());
        again.load();
        assertEquals(r.list(), again.list());
        assertEquals("", again.get("nibiru").orElseThrow().logo());
        assertTrue(again.delete("nibiru"));
        assertEquals(List.of("beach-please"), again.list().stream().map(Brand::id).toList());
    }

    @Test
    void decodeSkipsBadColours() {
        String yaml = """
                brands:
                  ok: {name: OK, color: '#123456'}
                  bad: {name: Bad, color: pink}
                  nocolor: {name: None}
                """;
        List<String> errors = new ArrayList<>();
        assertEquals(1, BrandRegistry.decode(YamlIO.parse(yaml), errors).size());
        assertEquals(2, errors.size());
    }

    @Test
    void bundledDefaultParses() throws Exception {
        try (var in = getClass().getClassLoader().getResourceAsStream("brands.yml")) {
            assertNotNull(in);
            List<String> errors = new ArrayList<>();
            List<Brand> brands = BrandRegistry.decode(YamlIO.parse(new String(in.readAllBytes())), errors);
            assertEquals(List.of(), errors);
            assertEquals("#FF4FD8", brands.getFirst().color());
        }
    }
}
