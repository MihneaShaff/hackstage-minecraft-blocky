package ro.nibiru.events.fair;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class FairTest {
    private final BalloonField field = new BalloonField(172.2,81.8,244.9,184.8);

    @Test
    void balloonsStayInTheBoothAndApart() {
        for (double t=0; t<60; t+=.05) for (int i=0; i<BalloonField.COUNT; i++) {
            var p = field.at(i,t);
            assertTrue(p.x() >= 172.2+BalloonField.RADIUS-1e-6 && p.x() <= 184.8-BalloonField.RADIUS+1e-6, "wall, balloon "+i);
            assertTrue(p.y() > 81.5 && p.y() < 86, "height, balloon "+i);
            for (int j=0; j<i; j++) {
                var q = field.at(j,t);
                assertTrue(Math.hypot(Math.hypot(p.x()-q.x(),p.y()-q.y()),p.z()-q.z()) > 2*BalloonField.RADIUS-.1, i+" touches "+j);
            }
        }
    }

    @Test
    void balloonsMoveWithoutJumps() {
        for (double t=0; t<20; t+=.05) for (int i=0; i<BalloonField.COUNT; i++) {
            var p = field.at(i,t);
            var q = field.at(i,t+.05);
            assertTrue(Math.hypot(p.x()-q.x(),p.y()-q.y()) < .35, "balloon "+i+" at "+t);
        }
    }

    @Test
    void aDartHitsWhatItIsAimedAt() {
        double x=178.5, y=81.62, z=253.5, t=7.3;
        for (int i=0; i<BalloonField.COUNT; i++) {
            var p = field.at(i,t);
            double dx=p.x()-x, dy=p.y()-y, dz=p.z()-z, n=Math.sqrt(dx*dx+dy*dy+dz*dz);
            int only = i;
            assertEquals(i,field.hit(x,y,z,dx/n,dy/n,dz/n,t,k -> k==only));
            assertEquals(-1,field.hit(x,y,z,-dx/n,-dy/n,-dz/n,t,k -> true),"a dart never flies backwards");
            assertEquals(-1,field.hit(x,y,z,dx/n,dy/n,dz/n,t,k -> false),"a burst balloon is gone");
        }
        assertEquals(-1,field.hit(x,y,z,0,-1,0,t,k -> true));
    }

    @Test
    void theMeterSwingsAndTheBellIsHardButFair() {
        for (int blow=0; blow<Strike.SWING.length; blow++) {
            assertEquals(0,Strike.power(blow,0),1e-9);
            assertEquals(1,Strike.power(blow,Strike.SWING[blow]/2),1e-9);
            assertEquals(0,Strike.power(blow,Strike.SWING[blow]),1e-9);
            double open = 0;
            for (double t=0; t<Strike.SWING[blow]; t+=.001) if (Strike.power(blow,t) >= Strike.BELL) open += .001;
            assertTrue(open > .18 && open < .4,"the bell is open for "+open+" s");
        }
    }

    @Test
    void thePuckReachesTheBellOnlyWithEnoughPower() {
        assertEquals(1,Strike.height(1,Strike.rise(1)),1e-9);
        assertEquals(1,Strike.height(Strike.BELL,Strike.rise(Strike.BELL)),1e-9);
        assertTrue(Strike.height(Strike.BELL-.001,Strike.rise(Strike.BELL-.001)) < .98);
        assertEquals(0,Strike.height(.7,-1));
        assertEquals(0,Strike.height(.7,5));
        assertEquals(5,Strike.points(1));
        assertEquals(1,Strike.points(.1));
        assertEquals(15,3*Strike.points(Strike.BELL));
    }

    @Test
    void aTallerTowerIsSlowerAndTheSmallOneIsAsItWas() {
        assertEquals(1,Strike.slow(13.4),1e-9);
        assertEquals(1,Strike.slow(5),1e-9);
        assertTrue(Strike.slow(22.4) > 1.2 && Strike.slow(22.4) < 1.4);
    }

    @Test
    void everyStrikerHasItsPlacesAndOneLimit() throws Exception {
        var loader = getClass().getClassLoader();
        var points = new java.util.HashSet<String>();
        var boxes = new java.util.HashSet<String>();
        for (String file : new String[]{"zipline","lunapark"})
            try (var json = new InputStreamReader(Objects.requireNonNull(loader.getResourceAsStream("layouts/"+file+".json")),StandardCharsets.UTF_8)) {
                var layout = JsonParser.parseReader(json).getAsJsonObject();
                for (String p : layout.getAsJsonObject("points").keySet()) assertTrue(points.add(p),"twice: "+p);
                for (String b : layout.getAsJsonObject("boxes").keySet()) assertTrue(boxes.add(b),"twice: "+b);
            }
        try (var fair = new InputStreamReader(Objects.requireNonNull(loader.getResourceAsStream("fair.yml")),StandardCharsets.UTF_8)) {
            var shipped = YamlConfiguration.loadConfiguration(fair);
            var places = shipped.getConfigurationSection("striker.places");
            assertEquals(java.util.Set.of("zipline","lunapark"),places.getKeys(false));
            for (String id : places.getKeys(false)) {
                String at = places.getString(id+".at");
                for (String p : new String[]{".play",".pad",".board"}) assertTrue(points.contains(at+p),at+p);
                assertTrue(boxes.contains(at+".track"),at);
                if (places.contains(id+".bell")) assertTrue(points.contains(at+".bell"),at);
            }
            // A fair.yml from before the second striker still gets both of them, and its own numbers.
            var old = new YamlConfiguration();
            old.loadFromString("enabled: true\nstriker:\n  max: 9\n");
            old.setDefaults(shipped);
            old.options().copyDefaults(true);
            var section = old.getConfigurationSection("striker");
            assertEquals(9,section.getInt("max"));
            assertEquals(3,section.getInt("per-day"));
            assertEquals(2,old.getConfigurationSection("striker.places").getKeys(false).size());
            assertEquals("fair_mallet",old.getConfigurationSection("striker.places").getConfigurationSection("lunapark").getString("mallet"));
        }
    }

    @Test
    void theShippedFilesAgree() throws Exception {
        var loader = getClass().getClassLoader();
        try (var json = new InputStreamReader(Objects.requireNonNull(loader.getResourceAsStream("layouts/zipline.json")),StandardCharsets.UTF_8);
             var fair = new InputStreamReader(Objects.requireNonNull(loader.getResourceAsStream("fair.yml")),StandardCharsets.UTF_8);
             var lines = new InputStreamReader(Objects.requireNonNull(loader.getResourceAsStream("ziplines.yml")),StandardCharsets.UTF_8)) {
            var layout = JsonParser.parseReader(json).getAsJsonObject();
            var points = layout.getAsJsonObject("points");
            for (String p : new String[]{"balloons.play","balloons.board","striker.play","striker.pad","striker.board","zipline.board"})
                assertEquals(4,points.getAsJsonArray(p).size(),p);
            for (String b : new String[]{"balloons.air","striker.track"}) assertEquals(6,layout.getAsJsonObject("boxes").getAsJsonArray(b).size(),b);
            var line = YamlConfiguration.loadConfiguration(lines);
            for (var end : new String[][]{{"start","zipline.start"},{"end","zipline.landing"}}) {
                var at = points.getAsJsonArray(end[1]);
                var block = line.getIntegerList("lines.beach."+end[0]);
                for (int i=0; i<3; i++) assertEquals(block.get(i),(int)Math.floor(at.get(i).getAsDouble()),end[1]);
            }
            var yml = YamlConfiguration.loadConfiguration(fair);
            for (String id : new String[]{"balloons","striker"}) {
                assertEquals(3,yml.getInt(id+".per-day"));
                assertTrue(yml.getInt(id+".max") > 0 && yml.getInt(id+".cooldown") > 0);
            }
            for (String id : new String[]{"balloons","striker","zipline"}) {
                assertTrue(yml.getStringList(id+".rules").size() <= 10);
                for (String rule : yml.getStringList(id+".rules")) assertTrue(rule.chars().allMatch(c -> c < 128),rule);
            }
        }
    }
}
