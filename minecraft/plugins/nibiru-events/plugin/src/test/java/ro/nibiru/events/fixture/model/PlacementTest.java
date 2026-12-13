package ro.nibiru.events.fixture.model;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Location;
import org.junit.jupiter.api.Test;

class PlacementTest {

    private static Location at(double x, double y, double z, float yaw) {
        return new Location(null, x, y, z, yaw, 0);
    }

    @Test
    void theSamePieceAgainKeepsItsTracker() {
        assertTrue(Placement.same("stand_emagie", at(124.5, 80, 36.5, 0), "stand_emagie", at(124.5, 80, 36.5, 0)));
    }

    @Test
    void anotherModelSpotOrFacingBuildsANewOne() {
        Location here = at(124.5, 80, 36.5, 0);
        assertFalse(Placement.same("stand_emagie", here, "stand_opa", here));
        assertFalse(Placement.same("stand_emagie", here, "stand_emagie", at(124.5, 80, 37.5, 0)));
        assertFalse(Placement.same("stand_emagie", here, "stand_emagie", at(124.5, 80, 36.5, 90)));
    }

    @Test
    void nothingPlacedYetBuildsOne() {
        assertFalse(Placement.same(null, null, "stand_emagie", at(0, 80, 0, 0)));
    }
}
