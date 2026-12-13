package ro.nibiru.events.activation;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** A brand stand is built once and kept while players are near; it is rebuilt only when a piece of it is gone. */
class StandTest {

    @Test
    void aStandWithAHostIsNotRebuiltEverySecond() {
        // sign + prop, no click box of its own: the host NPC answers the click
        assertFalse(ActivationService.Stand.rebuild(true, 2, 2));
    }

    @Test
    void aStandWithoutAHostIsKeptToo() {
        assertFalse(ActivationService.Stand.rebuild(true, 3, 3));
    }

    @Test
    void aMissingPieceRebuildsTheStand() {
        assertTrue(ActivationService.Stand.rebuild(true, 1, 2));
        assertTrue(ActivationService.Stand.rebuild(true, 2, 3));
    }

    @Test
    void noStandYetIsBuiltOnlyWhenWanted() {
        assertTrue(ActivationService.Stand.rebuild(true, 0, 0));
        assertFalse(ActivationService.Stand.rebuild(false, 0, 0));
        assertFalse(ActivationService.Stand.rebuild(false, 1, 2));
    }
}
