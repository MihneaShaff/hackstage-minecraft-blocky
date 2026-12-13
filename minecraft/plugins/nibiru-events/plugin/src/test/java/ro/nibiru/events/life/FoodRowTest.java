package ro.nibiru.events.life;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import ro.nibiru.events.util.Frames;

class FoodRowTest {
    @Test void queueLoopsServeTheRightItemAndReturnEmpty() throws Exception {
        var life = new YamlConfiguration();
        life.load(Path.of("src/main/resources/life.yml").toFile());
        var row = LifeSpec.area("food-row", life.getConfigurationSection("food-row"));
        assertEquals("food_row", row.center());
        var menu = new YamlConfiguration();
        menu.load(Path.of("src/main/resources/food.yml").toFile());
        var ids = menu.getStringList("menu").stream().map(s -> s.split(" ")[0]).toList();
        var counts = new HashMap<String,Integer>();
        var center = new Location(null, -123.5, 80, -166.5, 180, 0);
        var textures = Path.of("../../../resourcepack/assets/nibiru/textures");
        for (var npc : row.npcs().values()) {
            assertTrue(Files.exists(textures.resolve("entity/npc/" + npc.skin() + ".png")));
            String held = npc.pickup().isEmpty() ? npc.mainHand() : npc.pickup();
            String id = held.substring(held.lastIndexOf('/') + 1);
            assertTrue(ids.contains(id));
            assertEquals("minecraft:bread@nibiru:food/" + id, held);
            assertTrue(Files.exists(textures.resolve("item/food/" + id + ".png")));
            if (npc.pickup().isEmpty()) {
                assertEquals(6, npc.offset()[2]);
                assertTrue(row.scene().beats().stream().anyMatch(b -> b.npc().equals(npc.id()) && b.anim().equals("eat")));
                continue;
            }
            counts.merge(id, 1, Integer::sum);
            assertTrue(npc.mainHand().isEmpty());
            assertEquals(ids.indexOf(id)*5 - 1.25, npc.path().getFirst()[0]);
            var route = new LifeService.Route(Frames.offset(center, npc.offset()), npc, center);
            for (int i=0; i<route.stops.size(); i++) {
                var a = route.stops.get(i);
                var b = route.stops.get((i+1) % route.stops.size());
                assertEquals(80, a.getY());
                assertTrue(a.getZ() >= -171 && a.getZ() <= -168);
                assertTrue(a.toVector().distance(b.toVector()) <= 8);
            }
            assertFalse(route.arrive(0));
            assertTrue(route.serving);
            assertTrue(route.waitUntil >= 100 && route.waitUntil <= 140);
            route.serving = false;
            assertFalse(route.arrive(160));
            assertFalse(route.arrive(210));
            assertTrue(route.arrive(240));
            assertFalse(route.arrive(275));
            assertEquals(1, route.next);
        }
        assertEquals(Map.of("burger",3,"kurtos",3,"lemonade",3), counts);
        assertEquals(13, row.npcs().size());
    }
}
