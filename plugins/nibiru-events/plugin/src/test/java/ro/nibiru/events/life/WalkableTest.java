package ro.nibiru.events.life;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WalkableTest {
    @Test void needsSupportAndTwoClearBlocks() {
        for (int bits=0; bits<16; bits++)
            assertEquals(bits==7, Walkable.clear((bits&1)!=0,(bits&2)!=0,(bits&4)!=0,(bits&8)!=0));
        assertTrue(Walkable.nearest(p -> false).isEmpty());
        assertEquals(new Walkable.Step(0,1,0), Walkable.nearest(p -> p.x()==3 || p.y()==1).orElseThrow());
    }

    @Test void shippedWaypointsAreNestedTriplesWithinWalkingDistance() throws Exception {
        int paths=0;
        for (String file : new String[]{"life.yml","venue-staff.yml"}) {
            var yaml = new YamlConfiguration();
            try (var stream=getClass().getResourceAsStream("/"+file)) {
                yaml.load(new java.io.InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8));
            }
            var areas = file.equals("life.yml") ? yaml.getConfigurationSection("areas") : yaml;
            for (var id : areas.getKeys(false)) {
                var area = LifeSpec.area(id, areas.getConfigurationSection(id));
                for (var npc : area.npcs().values()) {
                    if (npc.path().isEmpty()) continue;
                    paths++;
                    var last = npc.offset();
                    for (var stop : npc.path()) {
                        assertEquals(last[1], stop[1]);
                        double d = Math.hypot(last[0]-stop[0],last[2]-stop[2]);
                        assertTrue(d>0 && d<=8, id+"/"+npc.id());
                        last = stop;
                    }
                }
            }
        }
        // 7 base routes plus the 13 of the Beraria crew (bartenders, queues, waiters); more may follow.
        assertTrue(paths >= 20, "routes: " + paths);
    }
}
