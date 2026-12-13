package ro.nibiru.events.life;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import javax.imageio.ImageIO;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class NpcTest {
    @Test
    void wrapsAndBoundsLongWords() {
        assertEquals("Codul are trei\ncifre. Restul e\nintuitie.",
                BubbleLayout.wrap("Codul are trei cifre. Restul e intuitie."));
        String longWord = BubbleLayout.wrap("a".repeat(90));
        assertEquals(3, longWord.lines().count());
        assertTrue(longWord.endsWith("..."));
        assertTrue(longWord.lines().allMatch(row -> row.length() <= 20));
    }

    @Test
    void stackReservesAllThreeRowsAndReusesFreeSpace() {
        var occupied = new ArrayList<BubbleLayout.Spot>();
        double floor = BubbleLayout.bottom(0, 80, 0, occupied);
        assertTrue(floor > 82.4);
        for (int i = 0; i < 5; i++) {
            double next = BubbleLayout.bottom(i, 80, 0, occupied);
            assertEquals(floor + i * BubbleLayout.GAP, next, 1e-6);
            occupied.addFirst(new BubbleLayout.Spot(i, next, 0));
        }
        assertEquals(floor, BubbleLayout.bottom(11, 80, 0, occupied));
        occupied.removeLast();
        assertEquals(floor, BubbleLayout.bottom(0, 80, 0, occupied), 1e-6);
    }

    @Test
    void defaultsAreStableAndMatchTheArmLayout() {
        String waiter = NpcSkins.choose("waiter", "food-1");
        assertEquals(waiter, NpcSkins.choose("waiter", "food-1"));
        assertNotEquals(waiter, NpcSkins.choose("waiter", "food-2"));
        assertEquals("security_1", NpcSkins.choose("security-2", "entrance"));
        assertTrue(NpcSkins.slim("nibiru:entity/npc/opa"));
        assertFalse(NpcSkins.slim("transilvampira"));
    }

    @Test
    void everyCastMemberHasAPackSkinAndShortLines() throws Exception {
        var yaml = new YamlConfiguration();
        yaml.load(Path.of("src/main/resources/life.yml").toFile());
        var areas = yaml.getConfigurationSection("areas");
        for (String id : areas.getKeys(false)) {
            var area = LifeSpec.area(id, areas.getConfigurationSection(id));
            for (var npc : area.npcs().values()) {
                Path png = Path.of("../../../resourcepack/assets/nibiru/textures/entity/npc", npc.skin() + ".png");
                assertTrue(Files.isRegularFile(png), png.toString());
                var image = ImageIO.read(png.toFile());
                assertEquals(64, image.getWidth());
                assertEquals(64, image.getHeight());
                assertEquals(NpcSkins.slim(npc.skin()), npc.slim());
                for (String line : npc.talk()) check(line);
            }
            area.scene().beats().forEach(b -> check(b.say()));
        }
    }

    private void check(String line) {
        assertEquals(line, BubbleLayout.wrap(line).replace('\n', ' '));
    }
}
