package ro.nibiru.skate;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PoseTest {

    private static Vector3f end(Pose p, int part, float y) {
        return p.turn[part].transform(new Vector3f(0, y * Pose.PX, 0)).add(p.at[part]);
    }

    @Test
    void feetStandOnTheDeckAndLegsStayTogether() {
        Pose pose = new Pose();
        for (int i = 0; i < 400; i++) {
            Stance s = new Stance();
            s.heading = i * .7;
            s.pitch = Math.sin(i) * 1.1;
            s.crouch = i % 11 / 10.0;
            s.carve = Math.cos(i * 3);
            s.switched = i % 2 == 0;
            s.manual = i % 5 == 0;
            pose.set(s);
            Vector3f up = new Vector3f(0, 1, 0).rotateZ((float) s.roll).rotateX((float) -s.pitch).rotateY((float) -s.heading);
            for (int thigh : new int[]{Pose.THIGH_L, Pose.THIGH_R}) {
                assertEquals(0, end(pose, thigh, -3).distance(end(pose, thigh + 1, 3)), 1e-3, "knee");
                if (!s.manual) assertEquals(.25, end(pose, thigh + 1, -3).dot(up), .06, "foot height, crouch " + s.crouch);
            }
            for (int part = 0; part < Pose.PARTS; part++) assertTrue(pose.at[part].isFinite() && pose.turn[part].isFinite());
        }
    }

    /** When the board starts to roll backwards the heading flips; nobody may see that. */
    @Test
    void switchingTheNoseChangesNothingOnTheScreen() {
        Stance s = new Stance();
        s.heading = .4;
        s.pitch = .5;
        Pose a = new Pose(), b = new Pose();
        a.set(s);
        s.heading += Math.PI;
        s.pitch = -.5;
        s.switched = true;
        b.set(s);
        for (int leg : new int[]{Pose.THIGH_L, Pose.SHIN_R, Pose.TORSO, Pose.BOARD}) {
            assertEquals(0, a.at[leg].distance(b.at[leg]), .06, "part " + leg);
            assertEquals(1, Math.abs(a.turn[leg].dot(b.turn[leg])), .07, "part " + leg);
        }
    }
}
