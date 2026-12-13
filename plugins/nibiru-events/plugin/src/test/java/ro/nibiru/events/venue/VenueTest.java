package ro.nibiru.events.venue;

import java.util.HashMap;
import java.util.UUID;
import org.bukkit.GameMode;
import org.junit.jupiter.api.Test;
import ro.nibiru.events.venue.VenuePlan.Pos;
import static org.junit.jupiter.api.Assertions.*;

class VenueTest {
    @Test void cableMatchesTowerCentresAndBrakes() {
        var plan = new VenuePlan("ziplines");
        for (Cable c : Cable.LINES) {
            assertEquals(new Cable.Point(c.x()+.5, c.y()+1.5, c.z()+.5), c.at(-1));
            assertEquals(new Cable.Point(c.endX()+.5, 88.5, c.endZ()+.5), c.at(c.length()+1));
            assertEquals(6, c.speed(0));
            assertTrue(c.speed(c.length()/2) > 6);
            assertEquals(3, c.speed(c.length()));
            for (double d=0; d<c.length(); d+=.2) {
                assertTrue(c.speed(d) <= Cable.MAX_SPEED);
                var p = c.at(d);
                assertEquals("air", plan.blocks.get(new Pos((int)Math.floor(p.x()),
                        (int)Math.floor(p.y()), (int)Math.floor(p.z()))));
            }
        }
        assertTrue(Cable.LINES.getFirst().speed(25) > Cable.LINES.getLast().speed(25));
    }

    /** VenueOverlay refuses to open when its plan is not the one it was built from: these blocks are on the server. */
    @Test void builtLinesKeepTheirBlocks() {
        var text = new StringBuilder();
        var blocks = new VenuePlan("ziplines").blocks;
        blocks.entrySet().stream().map(Object::toString).sorted().forEach(l -> text.append(l).append('\n'));
        var crc = new java.util.zip.CRC32();
        crc.update(text.toString().getBytes());
        assertEquals(2561, blocks.size());
        assertEquals(631304924L, crc.getValue());
    }

    @Test void vipEntryAndRamp() {
        assertFalse(Vip.allowed(false, GameMode.SURVIVAL));
        assertFalse(Vip.allowed(false, GameMode.ADVENTURE));
        assertTrue(Vip.allowed(true, GameMode.ADVENTURE));
        assertTrue(Vip.allowed(false, GameMode.CREATIVE));
        assertTrue(Vip.allowed(false, GameMode.SPECTATOR));
        var plan = new VenuePlan("vip");
        for (int x : VenuePlan.DECKS) {
            assertFalse(Vip.inside(x+3,80,83,x));
            assertTrue(Vip.inside(x+9,80,84,x));
            assertTrue(Vip.inside(x+12,84,106,x));
            for (int i=0; i<8; i++) for (int j=8; j<=10; j++) {
                int y = 80+i/2;
                assertEquals(i%2==0 ? "birch_slab" : "birch_planks", plan.blocks.get(new Pos(x+j,y,84+i)));
                for (int h=1; h<=2; h++) assertEquals("air",plan.blocks.get(new Pos(x+j,y+h,84+i)));
            }
        }
    }

    @Test void oneSeatPerGuestAndOneGuestPerSeat() {
        var seats = new HashMap<Pos, UUID>();
        var plan = new VenuePlan("vip");
        assertEquals(2, plan.stops.stream().filter(VenuePlan.Stop::bar).count());
        var places = plan.stops.stream().filter(s -> !s.bar()).map(VenuePlan.Stop::pos).distinct().toList();
        assertEquals(34, places.size());
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        assertTrue(Vip.reserve(seats, places.getFirst(), a));
        assertFalse(Vip.reserve(seats, places.getFirst(), b));
        assertFalse(Vip.reserve(seats, places.getLast(), a));
        seats.remove(places.getFirst());
        assertTrue(Vip.reserve(seats, places.getFirst(), b));
    }

    @Test void onlyThreeMenuChoices() {
        assertEquals(Vip.Drink.CITRUS, Vip.Drink.choice(2));
        assertEquals(Vip.Drink.MINT, Vip.Drink.choice(4));
        assertEquals(Vip.Drink.WATER, Vip.Drink.choice(6));
        for (int slot : new int[]{-999,0,1,3,5,7,8,9,36}) assertNull(Vip.Drink.choice(slot));
    }

    @Test void independentRestores() {
        var central = new VenuePlan("central");
        assertEquals(3, central.pieces.stream().filter(p -> p.model().matches("venue_(sunset|orbit)")).count());
        var vip = new VenuePlan("vip");
        var zip = new VenuePlan("ziplines");
        assertTrue(java.util.Collections.disjoint(central.blocks.keySet(), zip.blocks.keySet()));
        assertTrue(java.util.Collections.disjoint(vip.blocks.keySet(), zip.blocks.keySet()));
    }
}
