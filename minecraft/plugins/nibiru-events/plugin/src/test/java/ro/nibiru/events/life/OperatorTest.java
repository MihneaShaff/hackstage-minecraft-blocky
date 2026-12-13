package ro.nibiru.events.life;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

/** Operator NPCs: the NPCs that do an action when clicked (docs/ZONE-LIFE.md, "Operators"). */
class OperatorTest {
    /** Every operator area a system registers a duty for in code. */
    private static final List<String> REGISTERED = List.of("op-carousel", "op-drop", "op-bumper", "op-coaster",
            "op-swing", "op-rink", "op-zip-beach", "op-zip-west", "op-zip-east", "op-fair-balloons", "op-fair-striker", "op-fair-striker-lunapark", "op-busculada",
            "op-sports-football", "op-sports-basketball", "op-chess", "op-hypeplay");

    private static YamlConfiguration life() throws Exception {
        var yaml = new YamlConfiguration();
        yaml.load(Path.of("src/main/resources/life.yml").toFile());
        return yaml;
    }

    @Test
    void saysTheClosedLineThenTheStartLineThenNothing() {
        var spec = LifeSpec.npc("a", section("start: \"Centura pusa? Hai sus!\"\nclosed: \"Inchis.\""));
        var duty = Duty.of(p -> true);
        assertEquals("Inchis.", duty.line(false, false, spec));
        assertEquals("Inchis.", duty.line(false, true, spec));
        assertEquals("Centura pusa? Hai sus!", duty.line(true, true, spec));
        assertEquals("", duty.line(true, false, spec), "a refusal is explained in the action bar, not by the NPC");
        var bare = LifeSpec.npc("b", section("skin: staff_1"));
        assertEquals(Duty.CLOSED, duty.line(false, false, bare));
        assertEquals(Duty.START, duty.line(true, true, bare));
        assertEquals("Ce iti torn?", duty.says("Ce iti torn?").line(true, true, bare));
    }

    @Test
    void keysCoverOneNpcAPrefixOrAll() {
        assertTrue(Duty.covers("op-wheel/*", "op-wheel", "attendant"));
        assertTrue(Duty.covers("beraria-bars/barman*", "beraria-bars", "barman-halba"));
        assertFalse(Duty.covers("beraria-bars/barman*", "beraria-bars", "guest-1"));
        assertTrue(Duty.covers("corner-bulbuc/promoter", "corner-bulbuc", "promoter"));
        assertFalse(Duty.covers("corner-bulbuc/promoter", "corner-bulbuc", "promoter-2"));
        assertFalse(Duty.covers("op-wheel/*", "op-whee", "attendant"));
        assertFalse(Duty.covers("op-wheel/*", "op-wheel-2", "attendant"), "an area id is never a prefix of another");
    }

    @Test
    void labelRowsLiftTheBubble() {
        assertEquals(0, Duty.rows(null));
        assertEquals(0, Duty.rows(""));
        assertEquals(2, Duty.rows("<gold>ROATA</gold>\n<white>Click dreapta: urca"));
    }

    @Test
    void everyOperatorParsesTalksAndHasAPackSkin() throws Exception {
        var operators = life().getConfigurationSection("operators");
        assertNotNull(operators, "life.yml: operators");
        assertEquals(Set.copyOf(REGISTERED), operators.getKeys(false), "every registered duty has its NPC and vice versa");
        Set<String> names = new HashSet<>();
        for (String id : operators.getKeys(false)) {
            var area = LifeSpec.area(id, operators.getConfigurationSection(id));
            assertTrue(area.fallback() != null || !area.center().equals(id), id + ": center or at");
            assertEquals(1, area.npcs().size(), id + ": one operator per spot");
            for (var npc : area.npcs().values()) {
                assertTrue(Files.isRegularFile(Path.of("../../../resourcepack/assets/nibiru/textures/entity/npc", npc.skin() + ".png")), npc.skin());
                assertEquals(NpcSkins.slim(npc.skin()), npc.slim(), id + ": arm model matches the skin");
                assertTrue(npc.showName() && !npc.name().isBlank(), id + ": name tag");
                assertTrue(names.add(npc.name()), id + ": names are unique");
                assertTrue(npc.talk().size() >= 3 && npc.talk().size() <= 6, id + ": 3 to 6 talk lines");
                assertTrue(npc.lookAt() != null, id + ": faces somewhere");
                for (String line : concat(npc.talk(), npc.start(), npc.closed())) {
                    assertTrue(line.length() <= 60, id + ": three bubble rows: " + line);
                    assertTrue(line.chars().allMatch(c -> c < 128), id + ": no diacritics: " + line);
                    String low = line.toLowerCase();
                    assertFalse(low.contains("festival") || low.contains("nibiru"), id + ": " + line);
                }
            }
        }
    }

    @Test
    void operatorsDoNotCollideWithAmbientAreas() throws Exception {
        var yaml = life();
        for (String id : yaml.getConfigurationSection("operators").getKeys(false))
            assertFalse(yaml.getConfigurationSection("areas").contains(id), id + " is also an ambient area");
    }

    private static List<String> concat(List<String> talk, String start, String closed) {
        var all = new java.util.ArrayList<>(talk);
        if (!start.isBlank()) all.add(start);
        if (!closed.isBlank()) all.add(closed);
        return all;
    }

    private static org.bukkit.configuration.ConfigurationSection section(String text) {
        var yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(text);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        return yaml;
    }
}
