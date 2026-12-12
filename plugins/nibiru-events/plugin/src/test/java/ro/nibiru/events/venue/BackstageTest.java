package ro.nibiru.events.venue;

import java.util.List;
import java.util.Collections;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import ro.nibiru.events.venue.VenuePlan.Pos;
import ro.nibiru.events.life.LifeSpec;
import static org.junit.jupiter.api.Assertions.*;

class BackstageTest {
    private final VenuePlan yard = new VenuePlan("backstage");

    @Test void independentBackup() {
        assertTrue(yard.blocks.size()<200000);
        for (String id : List.of("central","vip","ziplines"))
            assertTrue(Collections.disjoint(yard.blocks.keySet(),new VenuePlan(id).blocks.keySet()));
        for (Pos b : yard.blocks.keySet()) {
            assertFalse(b.x()>=-91 && b.x()<=57 && b.z()<=152);
            assertFalse(b.x()>=-90 && b.x()<=-76 && b.z()<=157 && b.y()>=85);
            assertFalse(b.x()>=-60 && b.x()<=26 && b.z()>=153 && b.z()<=159);
        }
    }

    private void clear(int x,int y,int z) {
        for (int h=0;h<2;h++) assertEquals("air",yard.blocks.get(new Pos(x,y+h,z)),x+" / "+z);
    }

    @Test void routes() {
        for (int x=-94;x<=60;x++) clear(x,80,163);
        for (int z=163;z<=175;z++) clear(47,80,z);
        assertTrue(yard.blocks.get(new Pos(47,80,176)).startsWith("iron_bars"));
        for (int x : new int[]{-94,60}) {
            for (int z=156;z<=163;z++) clear(x,80,z);
            for (int i=0;i<5;i++) {
                assertEquals("polished_deepslate_stairs[facing=north]",yard.blocks.get(new Pos(x,80+i,155-i)));
                clear(x,81+i,155-i);
            }
            for (int dx=-2;dx<=2;dx++) clear(x+dx,85,149);
        }
        for (int i=0;i<7;i++) {
            int x=-47+10*i;
            for (int h=0;h<2;h++) {
                String half=h==0?"lower":"upper";
                assertEquals("dark_oak_door[facing=south,half="+half+"]",yard.blocks.get(new Pos(x,80+h,166)));
                for (int dx=-4;dx<=4;dx++) {
                    String face=yard.blocks.get(new Pos(x+dx,80+h,166));
                    assertFalse(face.equals("air") || face.contains("glass"));
                    if (Math.abs(dx)<=1) assertTrue(yard.blocks.get(new Pos(x+dx,80+h,168)).endsWith("_concrete"));
                }
            }
            for (int dx=-2;dx<=2;dx++) clear(x+dx,80,167);
            assertTrue(yard.blocks.get(new Pos(x+2,80,168)).endsWith("_carpet"));
            String model="bs_"+BackstagePlan.ARTISTS.get(i);
            assertTrue(yard.pieces.stream().anyMatch(p -> p.model().equals(model) && p.x()==x+.5));
        }
    }

    private YamlConfiguration yaml(String name) throws Exception {
        var config=new YamlConfiguration();
        try (var in=getClass().getResourceAsStream("/"+name+".yml")) {
            config.load(new java.io.InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8));
        }
        return config;
    }

    @Test void staffStandOnFullBlocks() throws Exception {
        var staff=yaml("venue-staff");
        var anchors=yaml("zones").getConfigurationSection("anchors");
        int count=0;
        for (String id : staff.getKeys(false)) if (id.startsWith("backstage-")) {
            var area=LifeSpec.area(id,staff.getConfigurationSection(id));
            var anchor=anchors.getConfigurationSection(area.center());
            int sign=anchor.getInt("yaw")==180 ? 1 : -1;
            for (var npc : area.npcs().values()) {
                int x=(int)Math.floor(anchor.getDouble("x")+sign*npc.offset()[0]);
                int z=(int)Math.floor(anchor.getDouble("z")-sign*npc.offset()[2]);
                int y=anchor.getInt("y")+(int)npc.offset()[1];
                clear(x,y,z);
                assertTrue(List.of("smooth_stone","spruce_planks","birch_planks").contains(yard.blocks.get(new Pos(x,y-1,z))));
                count++;
            }
        }
        assertEquals(5,count);
    }

    @Test void partnerCoverageAndDistinctModelKeys() throws Exception {
        var brands=yaml("brands").getConfigurationSection("brands");
        var keys=new java.util.HashSet<String>();
        var panels=new java.util.HashMap<String,Integer>();
        for (var piece : yard.pieces) {
            assertTrue(keys.add(piece.model()+"-"+piece.x()+"-"+piece.z()));
            String id="demo-"+piece.model().substring(3);
            if (brands.contains(id)) {
                panels.merge(id,1,Integer::sum);
                if (piece.z()==176.5) assertTrue(piece.x()+4<=43 || piece.x()-4>=51);
            }
        }
        assertEquals(5,panels.size());
        assertEquals(44,panels.values().stream().mapToInt(Integer::intValue).sum());
        for (int count : panels.values()) assertTrue(count==8 || count==9);
    }
}
