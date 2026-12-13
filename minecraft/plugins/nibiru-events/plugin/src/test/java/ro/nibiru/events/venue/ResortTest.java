package ro.nibiru.events.venue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ro.nibiru.events.venue.VenuePlan.Pos;
import static org.junit.jupiter.api.Assertions.*;

class ResortTest {
    private static File resource(String name) throws Exception {
        return new File(ResortTest.class.getResource("/"+name+".yml").toURI());
    }

    @Test void sparseRemoval() {
        var p=new VenuePlan("market");
        assertEquals(77,p.market.signs.size());
        assertEquals(77,p.market.expected.values().stream().filter(m -> m.contains("smoker")).count());
        assertEquals(77,p.market.expected.values().stream().filter(m -> m.contains("campfire")).count());
        assertTrue(p.blocks.keySet().stream().noneMatch(FencePlan::inGarden));
        assertTrue(p.market.signs.stream().allMatch(sign -> sign.x()>-224));
        assertTrue(p.pieces.stream().allMatch(piece -> piece.x()>-224));
        assertEquals("air",p.blocks.get(new Pos(-138,82,-184)));
        assertEquals("air",p.blocks.get(new Pos(130,82,-104)));
        assertEquals("air",p.blocks.get(new Pos(4,82,-114)));
        assertEquals(14,p.pieces.stream().filter(e -> !e.model().equals("food_garden")).count());
        assertEquals(2,p.pieces.stream().filter(e -> e.model().equals("food_garden")).count());
    }

    @Test void shippedLayout() throws Exception {
        var zones=YamlConfiguration.loadConfiguration(resource("zones"));
        var brands=YamlConfiguration.loadConfiguration(resource("brands"));
        var fences=FencePlan.load(resource("fences"),id -> {
            var a=zones.getConfigurationSection("anchors."+id);
            return new Pos((int)Math.floor(a.getDouble("x")),a.getInt("y"),(int)Math.floor(a.getDouble("z")));
        },id -> brands.contains("brands."+id));
        assertEquals(39,fences.pieces.size());
        assertEquals(39*24,fences.blocks.size());
        assertTrue(fences.blocks.keySet().stream().noneMatch(FencePlan::inGarden));
        assertEquals(brands.getConfigurationSection("brands").getKeys(false),fences.pieces.stream()
                .map(p -> p.model().replace("bs_","demo-")).collect(Collectors.toSet()));
        assertEquals("iron_bars[east=true,west=true]",fences.blocks.get(new Pos(-310,80,-259)));
        assertEquals("iron_bars[north=true,south=true]",fences.blocks.get(new Pos(-112,82,-144)));
        var market=new VenuePlan("market");
        assertTrue(Collections.disjoint(market.blocks.keySet(),fences.blocks.keySet()));
        for (String id:List.of("central","backstage","ziplines","vip")) {
            var other=new VenuePlan(id);
            for (var plan:List.of(market,fences)) assertTrue(Collections.disjoint(plan.blocks.keySet(),other.blocks.keySet()),id);
        }
        for (var p:fences.blocks.keySet()) {
            assertFalse(p.x()>=116 && p.x()<=142 && p.z()>=53 && p.z()<=104);
            assertFalse(p.x()>=-109 && p.x()<=-83 && p.z()>=-160 && p.z()<=-142);
            for (String id:zones.getConfigurationSection("anchors").getKeys(false)) if (id.startsWith("brand_")) {
                var a=zones.getConfigurationSection("anchors."+id);
                assertTrue(Math.hypot(p.x()+.5-a.getDouble("x"),p.z()+.5-a.getDouble("z"))>10,id);
            }
        }
    }

    @Test void rejectBadPanels(@TempDir Path temp) throws Exception {
        String row="  - {anchor: test, offset: [0, 0, 0], yaw: 90, brand: demo-bank}\n";
        var crossing=Files.writeString(temp.resolve("crossing.yml"),"panels:\n"+row);
        assertThrows(IllegalArgumentException.class,() -> FencePlan.load(crossing.toFile(),id -> new Pos(-266,80,-207),id -> true));
        assertThrows(IllegalArgumentException.class,() -> FencePlan.load(crossing.toFile(),id -> new Pos(0,80,0),id -> false));
        for (var bad:List.of(row+row,row.replace("90","45"),row.replace("demo-bank","missing"),row.replace("[0, ","["))) {
            var path=Files.writeString(temp.resolve("panels.yml"),"panels:\n"+bad);
            assertThrows(IllegalArgumentException.class,() -> FencePlan.load(path.toFile(),id -> new Pos(0,80,0),id -> true));
        }
    }
}
