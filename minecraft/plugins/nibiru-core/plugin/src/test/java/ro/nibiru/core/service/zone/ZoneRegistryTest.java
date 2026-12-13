package ro.nibiru.core.service.zone;

import org.junit.jupiter.api.Test;
import ro.nibiru.core.api.zone.Cuboid;
import ro.nibiru.core.api.zone.Zone;
import ro.nibiru.core.service.YamlIO;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ZoneRegistryTest {

    @Test
    void zonesAtOrdersByPriorityThenSize() {
        ZoneRegistry r = new ZoneRegistry();
        r.put(Zone.of("site", "Site", "world", Cuboid.of(-300, 0, -300, 300, 255, 300)));
        r.put(Zone.of("foodcourt", "Food", "world", Cuboid.of(0, 60, 0, 50, 120, 50)));
        r.put(Zone.of("stall-1", "Stall", "world", Cuboid.of(10, 60, 10, 14, 70, 14)));
        r.put(Zone.of("vip", "VIP", "world", Cuboid.of(-300, 0, -300, 300, 255, 300)).withPriority(10));
        r.put(Zone.of("other-world", "X", "world_nether", Cuboid.of(0, 0, 0, 50, 255, 50)));

        assertEquals(List.of("vip", "stall-1", "foodcourt", "site"), ids(r.zonesAt("world", 12, 65, 12)));
        assertEquals(List.of("vip", "site"), ids(r.zonesAt("world", -100, 65, 12)));
        assertEquals(List.of(), ids(r.zonesAt("world", 1000, 65, 12)));
        assertEquals(List.of("other-world"), ids(r.zonesAt("world_nether", 1, 1, 1)));
    }

    @Test
    void codecRoundTrip() {
        Zone arena = new Zone("arena", "Arena A - Beach, Please!", "world", Cuboid.of(95, 140, 350, -95, 60, 120),
                Set.of("stage", "music"), "beach-please", 2);
        Zone plain = Zone.of("beach", "Beach", "world", Cuboid.of(0, 0, 0, 1, 1, 1));
        String text = YamlIO.dump(ZoneRegistry.encode(List.of(arena, plain)));
        List<String> errors = new ArrayList<>();
        List<Zone> back = ZoneRegistry.decode(YamlIO.parse(text), errors);
        assertEquals(List.of(), errors);
        assertEquals(List.of(arena, plain), back);
        assertTrue(text.contains("min:"), text);
    }

    @Test
    void decodeReportsBadZones() {
        String yaml = """
                zones:
                  ok: {world: world, min: [0, 0, 0], max: [1, 1, 1]}
                  Bad Id: {world: world, min: [0, 0, 0], max: [1, 1, 1]}
                  short: {world: world, min: [0, 0], max: [1, 1, 1]}
                  badtag: {world: world, min: [0, 0, 0], max: [1, 1, 1], tags: [two words]}
                """;
        List<String> errors = new ArrayList<>();
        assertEquals(List.of("ok"), ids(ZoneRegistry.decode(YamlIO.parse(yaml), errors)));
        assertEquals(3, errors.size(), errors.toString());
    }

    @Test
    void membershipDiffExitsBeforeEnters() {
        ZoneMembership m = new ZoneMembership();
        UUID p = UUID.randomUUID();
        UUID q = UUID.randomUUID();
        ZoneMembership.Diff d1 = m.update(p, List.of("stall-1", "foodcourt", "site"));
        assertEquals(List.of(), d1.exited());
        assertEquals(List.of("stall-1", "foodcourt", "site"), d1.entered());

        assertTrue(m.update(p, List.of("stall-1", "foodcourt", "site")).isEmpty());

        ZoneMembership.Diff d2 = m.update(p, List.of("arena", "site"));
        assertEquals(List.of("stall-1", "foodcourt"), d2.exited());
        assertEquals(List.of("arena"), d2.entered());

        m.update(q, List.of("arena"));
        assertEquals(Set.of(p, q), m.playersIn("arena"));
        assertEquals(Set.of(p), m.playersIn("site"));

        assertEquals(List.of("arena", "site"), m.remove(p));
        assertEquals(Set.of(q), m.playersIn("arena"));
        assertEquals(Set.of(), m.zonesOf(p));
    }

    private static List<String> ids(List<Zone> zones) {
        return zones.stream().map(Zone::id).toList();
    }
}
