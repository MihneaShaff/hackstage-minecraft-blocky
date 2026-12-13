package ro.nibiru.events.life;

import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Pose;
import org.bukkit.util.Vector;

/**
 * Non-stop dancing for zone NPCs (the silent disco), with the moves of the cinematic dancing crowd: hop and swing,
 * knee bounce, fist pump, sway. Each NPC keeps one move (from its id), so the floor doesn't look like a drill.
 * DJs ({@code dj*}) nod and work the decks. Beats come from the clock and the BPM, never from tick counts.
 */
final class GrooveMoves {

    static final int DJ = -1;

    private GrooveMoves() {
    }

    /** Beats since the epoch at this BPM; every NPC on the server shares the same grid. */
    static double beat(long epochMillis, double bpm) {
        return epochMillis * bpm / 60_000.0;
    }

    static int style(String npcId) {
        return npcId.startsWith("dj") ? DJ : Math.floorMod(npcId.hashCode(), 4);
    }

    static void onBeat(Mannequin npc, int style, long n, float yaw) {
        switch (style) {
            case DJ -> { // head nod, hands on the decks, a raised hand every 8 beats
                npc.setRotation(yaw, 24);
                if (Math.floorMod(n, 2) == 0) npc.swingMainHand(); else npc.swingOffHand();
                if (Math.floorMod(n, 8) == 0 && npc.isOnGround()) npc.setVelocity(new Vector(0, 0.25, 0));
            }
            case 0 -> { // hop on 1 and 3, swing on 2 and 4
                if (Math.floorMod(n, 2) == 0) {
                    if (npc.isOnGround()) npc.setVelocity(new Vector(0, 0.32, 0));
                } else {
                    npc.swingMainHand();
                }
            }
            case 1 -> { // knee bounce
                npc.setPose(Pose.SNEAKING, true);
                if (Math.floorMod(n, 4) == 0) npc.swingMainHand();
            }
            case 2 -> { // fist pump and head bang
                npc.swingMainHand();
                if (Math.floorMod(n, 2) == 1) npc.swingOffHand();
                npc.setRotation(yaw, 22);
            }
            default -> { // sway left and right
                npc.setRotation(yaw + (Math.floorMod(n, 2) == 0 ? 16 : -16), 6);
                if (Math.floorMod(n, 2) == 0) npc.swingOffHand();
            }
        }
    }

    static void offBeat(Mannequin npc, int style, float yaw) {
        if (style == 1 && npc.getPose() == Pose.SNEAKING) npc.setPose(Pose.STANDING, false);
        if (style == 2 || style == DJ) npc.setRotation(yaw, style == DJ ? 8 : 0);
    }
}
