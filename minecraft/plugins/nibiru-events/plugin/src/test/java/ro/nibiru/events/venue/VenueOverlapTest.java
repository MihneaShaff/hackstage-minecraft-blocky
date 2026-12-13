package ro.nibiru.events.venue;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Two overlays writing the same block would restore each other's blocks wrongly. */
class VenueOverlapTest {

    @Test
    void venuePlansNeverWriteTheSameBlock() {
        Map<VenuePlan.Pos, String> owner = new HashMap<>();
        List<String> clashes = new ArrayList<>();
        for (String name : VenueService.NAMES) {
            if (name.equals("fences")) continue; // loaded from fences.yml at runtime
            for (var pos : new VenuePlan(name).blocks.keySet()) {
                String before = owner.putIfAbsent(pos, name);
                if (before != null && clashes.size() < 10) clashes.add(before + "/" + name + " at " + pos);
            }
        }
        assertTrue(clashes.isEmpty(), "Overlapping overlays: " + clashes);
    }
}