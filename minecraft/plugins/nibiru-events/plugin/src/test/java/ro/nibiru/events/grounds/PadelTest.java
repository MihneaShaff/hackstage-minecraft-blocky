package ro.nibiru.events.grounds;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class PadelTest {
    final Padel ball = new Padel();

    @Test void alternatingServeAndTimeout() {
        assertEquals(-1,Padel.server(0,0));
        assertEquals(1,Padel.server(2,1));
        ball.ready(1);
        assertEquals(0,ball.point(5999,.05));
        assertEquals(-1,ball.point(6000,.05));
        ball.strike(.5,false);
        assertEquals(0,ball.point(6100,.1));
    }

    @Test void onlyServerCanStartAndOnlyReceiverCanReturn() {
        ball.ready(-1);
        assertEquals(0,ball.advance(10));
        assertTrue(ball.reachable(-1,-6,0));
        assertFalse(ball.reachable(-1,-2,0));
        assertFalse(ball.reachable(1,-6,0));
        ball.strike(0,false);
        assertFalse(ball.reachable(-1,-6,0));
        assertEquals(0,ball.advance(1.45));
        assertTrue(ball.reachable(1,6,0));
        assertEquals(1,ball.bounces);
        ball.strike(0,false);
        assertEquals(0,ball.bounces);
        assertEquals(0,ball.advance(1.45));
        assertTrue(ball.reachable(-1,-6,0));
        assertEquals(1,ball.advance(2));
    }

    @Test void lowDriveHitsNetFromEitherSide() {
        for (int side : new int[]{-1,1}) {
            ball.ready(side);
            ball.strike(0,true);
            assertEquals(-side,ball.advance(.5));
            assertEquals(0,ball.bounces);
        }
    }

    @Test void backGlassReflectsBeforeSecondBounce() {
        for (int side : new int[]{-1,1}) {
            ball.ready(side);
            ball.strike(0,false);
            assertEquals(0,ball.advance(2.2));
            assertTrue(side*ball.vx>0);
            assertTrue(ball.x > -11 && ball.x < 10);
            assertTrue(ball.reachable(-side,-side*9,0));
            assertEquals(side,ball.advance(1));
        }
    }

    @Test void cornersBounceOffBothSideWalls() {
        for (int aim : new int[]{-1,1}) {
            ball.ready(-1);
            ball.strike(aim,false);
            assertEquals(0,ball.advance(1.85));
            assertTrue(ball.vz*aim<0);
            assertTrue(ball.z > -6 && ball.z < 5);
        }
    }
}
