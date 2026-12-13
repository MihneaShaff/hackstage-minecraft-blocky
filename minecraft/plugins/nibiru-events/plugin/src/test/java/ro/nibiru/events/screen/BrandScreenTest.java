package ro.nibiru.events.screen;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class BrandScreenTest {
    @Test
    void bothFacesReadLeftToRightEvenOnEvenWidths() {
        for (int width : new int[]{3, 6}) {
            for (int col = 0; col < width; col++) {
                assertEquals(ScreenService.column(col, width, false), ScreenService.column(width-1-col, width, true));
            }
        }
    }

    @Test
    void eachStandHasArtAndAWinFrame() throws Exception {
        Path dir = Path.of("src/main/resources");
        var yaml = new YamlConfiguration();
        yaml.load(dir.resolve("screens.yml").toFile());
        for (String key : new String[]{"bulbuc", "transilvampira", "emagie", "ladita", "opa"}) {
            var screen = yaml.getConfigurationSection("screens.brand-" + key);
            assertTrue(screen.getBoolean("double-sided"));
            assertEquals(3, screen.getMapList("playlist").size());
            for (int i = 0; i < 4; i++) {
                String path = "brands/" + key + "-" + i + ".png";
                if (i < 3) assertEquals(path, screen.getMapList("playlist").get(i).get("file"));
                var art = ImageIO.read(dir.resolve("screens/" + path).toFile());
                assertEquals(192, art.getWidth());
                assertEquals(128, art.getHeight());
            }
        }
    }
}
