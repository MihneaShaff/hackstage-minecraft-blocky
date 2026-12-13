package ro.nibiru.core.gen.resort.lunapark;

import ro.nibiru.core.gen.Canvas;
import ro.nibiru.core.gen.site.*;

import static ro.nibiru.core.gen.site.Draw.*;

/**
 * The big "Bate clopotul" at the west entrance of the Lunapark, looking west, in world coordinates: paste at 0 0 0. It stands
 * on the paving and changes none of it: every cell was air. The puck, the mallet, the bell and the words come from
 * NibiruEvents ({@code fair}, {@code layouts/lunapark.json}). docs/ZIPLINES.md.
 */
public final class HighStriker {
    public static final String NAME = "nebuniru-ciocan";
    static final int X1 = -239, X2 = -230, Z1 = -222, Z2 = -209;
    /** Front of the tower, its middle, and the height of the arm that carries the bell. */
    static final int FACE = -231, MID = -215, ARM = 108;
    /** The cell the Lunapark hammer keeper stands on: no carpet, so the NPC is not pushed out of reach. */
    static final int KEEPER_X = -236, KEEPER_Z = -213;

    private final VoxelBuffer o = new VoxelBuffer();

    private HighStriker() {}

    public static Canvas build() {
        return BumperArena.canvas(blocks());
    }

    static VoxelBuffer blocks() {
        HighStriker h = new HighStriker();
        h.ring();
        h.tower();
        h.star();
        h.board();
        Connect.apply(h.o);
        return h.o;
    }

    private static String mc(String id) { return "minecraft:" + id; }

    /** A target of carpets around the player, the pad in front of it and two lamps. */
    private void ring() {
        for (int x = X1; x < FACE; x++) for (int z = MID - 4; z <= MID + 4; z++) {
            double r = Math.hypot(x + 235, z - MID);
            // The hammer keeper (life.yml op-fair-striker-lunapark) stands here, within reach. Air, not a gap: a paste over an older
            // copy has to clear the carpet that was there.
            if (x == KEEPER_X && z == KEEPER_Z) { o.set(x, 80, z, mc("air")); continue; }
            if (r < 4.4) o.set(x, 80, z, mc(r > 3.4 ? "red_carpet" : r > 2.4 ? "white_carpet" : r > 1.4 ? "orange_carpet" : "yellow_carpet"));
        }
        o.set(-234, 80, MID, mc("target"));
        for (int z : new int[]{MID - 5, MID + 5}) {
            o.set(-238, 80, z, mc("pink_concrete"));
            box(o, -238, 81, z, -238, 82, z, "cherry_fence");
            o.set(-238, 83, z, mc("ochre_froglight"));
        }
    }

    private void tower() {
        String[] scale = {"lime", "yellow", "orange", "red", "magenta"};
        for (int y = 80; y <= ARM; y++) {
            String c = y < 83 ? "blue_concrete" : y > 105 ? "gold_block" : scale[Math.min(4, (y - 83) * 5 / 22)] + "_concrete";
            o.set(FACE, y, MID, mc(c));
            for (int s : new int[]{-1, 1}) {
                o.set(FACE, y, MID + s, mc("white_concrete"));
                // Lamps go on for the crowd when the puck passes them.
                o.set(FACE, y, MID + 2 * s, mc(y >= 83 && y <= 105 && y % 2 == 1 ? "redstone_lamp" : "red_concrete"));
            }
            box(o, X2, y, MID - 1, X2, y, MID + 1, y / 2 % 2 == 0 ? "red_concrete" : "white_concrete");
        }
        // A wide foot, so it does not look as if it falls over.
        for (int y = 80; y <= 82; y++) for (int s : new int[]{-1, 1}) if (y < 82) o.set(FACE, y, MID + 3 * s, mc(y == 80 ? "orange_concrete" : "orange_wool"));
        box(o, FACE - 1, ARM, MID, FACE - 1, ARM, MID, "gold_block");
    }

    private void star() {
        for (int a = -6; a <= 6; a++) for (int b = -6; b <= 6; b++) {
            double r = Math.hypot(a, b), edge = 3.9 + 2.2 * Math.cos(5 * Math.atan2(a, b));
            if (r > edge) continue;
            o.set(r < edge - 1.2 ? FACE : X2, ARM + 6 + b, MID + a, mc(r < 1.6 ? "ochre_froglight" : r < edge - 1.2 ? "yellow_concrete" : "orange_concrete"));
        }
    }

    /** The rules stand left of the tower as you look at it; NibiruEvents writes them. */
    private void board() {
        box(o, FACE, 80, -222, FACE, 84, -218, "magenta_concrete");
        box(o, FACE, 81, -221, FACE, 83, -219, "blue_concrete");
        for (int z : new int[]{-222, -218}) o.set(FACE, 84, z, mc("ochre_froglight"));
    }
}
