package ro.nibiru.events.grounds;

import org.bukkit.Location;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class CounterTest {
    @Test void boardFacesCustomersAndVendorStandsBehindCounter() {
        for (int yaw : new int[]{0,90,180,-90}) {
            Location origin=new Location(null,10,80,20,yaw,0);
            var board=FoodCourt.local(origin,1.8,3.05,1.4);
            var vendor=FoodCourt.local(origin,0,0,-.26);
            var forward=origin.getDirection();
            assertEquals(1.4,board.toVector().subtract(origin.toVector()).dot(forward),1e-6);
            assertEquals(-.26,vendor.toVector().subtract(origin.toVector()).dot(forward),1e-6);
            assertEquals(83.05,board.getY(),1e-6);
            assertEquals(1.8,Math.hypot(board.getX()-10-forward.getX()*1.4,
                    board.getZ()-20-forward.getZ()*1.4),1e-6);
        }
    }
}
