package ro.nibiru.events.venue;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import ro.nibiru.events.life.LifeSpec;
import ro.nibiru.events.venue.VenuePlan.Pos;
import static org.junit.jupiter.api.Assertions.*;

class LandmarkTest {
    @Test void domeBoundaryAndLoop() {
        assertTrue(Sky.inside(5,0,8));
        assertFalse(Sky.inside(0,0,12));
        assertFalse(Sky.inside(0,-1,0));
        assertFalse(Sky.inside(0,13,0));
        assertEquals(Sky.at(0),Sky.at(128000));
        assertEquals(14,Sky.at(0).light());
        assertEquals(2,Sky.at(6000).light());
        assertEquals(14,Sky.at(120000).light());
        assertTrue(Sky.at(127999).sparks().isEmpty());
        assertNotEquals(Sky.at(20000).sparks(),Sky.at(21000).sparks());
        assertEquals(5,Sky.at(50000).body().size());
        assertEquals("BLUE_CONCRETE",Sky.at(70000).body().getFirst().material());
        assertEquals(1,Sky.at(90000).body().size());
        for (int ms=0;ms<128000;ms+=250) {
            var frame=Sky.at(ms);
            assertFalse(frame.line().isBlank());
            for (var s : frame.sparks()) assertTrue(Sky.inside(s.x(),s.y(),s.z()),s.toString());
        }
    }

    @Test void seatsAndOverlayIsolation() {
        var dome=new VenuePlan("spacetheatre");
        var club=new VenuePlan("fool");
        assertEquals(38,dome.stops.size());
        assertEquals(30,club.stops.size());
        assertEquals(4,dome.lamps.size());
        for (var plan : List.of(dome,club)) {
            var used=new HashSet<Pos>();
            for (var stop : plan.stops) {
                var p=stop.pos();
                assertTrue(used.add(p));
                assertTrue(plan.blocks.get(p).contains("stairs"));
                assertFalse(plan.blocks.containsKey(new Pos(p.x(),p.y()+1,p.z())));
            }
            for (String id : List.of("central","vip","ziplines","backstage"))
                assertTrue(Collections.disjoint(plan.blocks.keySet(),new VenuePlan(id).blocks.keySet()));
        }
        assertTrue(Collections.disjoint(dome.blocks.keySet(),club.blocks.keySet()));
        for (int x=73;x<=75;x++) for (int z=-44;z<=-31;z++)
            for (int y=80;y<=82;y++) assertFalse(dome.blocks.containsKey(new Pos(x,y,z)));
    }

    private YamlConfiguration yaml(String name) throws Exception {
        var config=new YamlConfiguration();
        try (var in=getClass().getResourceAsStream("/"+name+".yml")) {
            config.load(new InputStreamReader(in,StandardCharsets.UTF_8));
        }
        return config;
    }

    @Test void reservedSeatsMatchAnchorAndScript() throws Exception {
        var plan=new VenuePlan("fool");
        var staff=yaml("venue-staff");
        var area=LifeSpec.area("fool-club",staff.getConfigurationSection("fool-club"));
        var anchor=yaml("zones").getConfigurationSection("anchors."+area.center());
        assertEquals(180,anchor.getInt("yaw"));
        var places=new HashSet<Pos>();
        for (var npc : area.npcs().values()) if (npc.pose().equals("seated")) {
            var d=npc.offset();
            int x=(int)Math.floor(anchor.getDouble("x")+d[0]), y=anchor.getInt("y")+(int)d[1];
            int z=(int)Math.floor(anchor.getDouble("z")-d[2]);
            var cushion=new Pos(x,y-1,z);
            assertTrue(places.add(cushion));
            assertEquals("red_wool",plan.blocks.get(cushion));
            assertFalse(plan.blocks.containsKey(new Pos(x,y,z)));
            assertFalse(plan.blocks.containsKey(new Pos(x,y+1,z)));
        }
        assertEquals(6,places.size());
        assertEquals(6,area.scene().beats().stream().filter(b -> b.anim().equals("clap")).count());
        for (var beat : area.scene().beats()) {
            assertTrue(beat.at()<area.scene().every());
            assertTrue(beat.npc().equals("fan*") || area.npcs().containsKey(beat.npc()));
        }
    }
}
