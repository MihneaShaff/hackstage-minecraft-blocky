package ro.nibiru.core.gen.site;

/**
 * A display-entity "model" requested by a generator. Generators stay Bukkit-free; the plugin spawns these
 * after the blocks are pasted (tagged so a regeneration can remove them first).
 *
 * @param kind      BLOCK (scaled/rotated block), TEXT (sign), ITEM (item model)
 * @param x,y,z     entity position (world, block units, may be fractional)
 * @param content   block state for BLOCK, MiniMessage text for TEXT, item id for ITEM
 * @param sx,sy,sz  scale
 * @param yaw,pitch,roll rotation in degrees applied as Y, then X, then Z around the entity position
 * @param tx,ty,tz  translation applied before rotation (use -0.5·scale to centre a block)
 * @param glow      full-bright
 * @param viewRange display view range multiplier (1 = 64 blocks)
 * @param billboard TEXT only: FIXED, VERTICAL or CENTER
 */
public record Prop(Kind kind, double x, double y, double z, String content,
                   float sx, float sy, float sz, float yaw, float pitch, float roll,
                   float tx, float ty, float tz, boolean glow, float viewRange, String billboard) {

    public enum Kind { BLOCK, TEXT, ITEM }

    /** Block scaled about its centre, rotated about the same centre. */
    public static Prop block(double x, double y, double z, String block, float sx, float sy, float sz,
                             float yaw, float pitch, float roll, boolean glow, float viewRange) {
        return new Prop(Kind.BLOCK, x, y, z, block, sx, sy, sz, yaw, pitch, roll,
                -sx / 2f, -sy / 2f, -sz / 2f, glow, viewRange, "FIXED");
    }

    /** Beam from its base point: block stretched along local +Y by {@code length}, then rotated. */
    public static Prop beam(double x, double y, double z, String block, float thickness, float length,
                            float yaw, float pitch, float roll, boolean glow, float viewRange) {
        return new Prop(Kind.BLOCK, x, y, z, block, thickness, length, thickness, yaw, pitch, roll,
                -thickness / 2f, 0f, -thickness / 2f, glow, viewRange, "FIXED");
    }

    public static Prop text(double x, double y, double z, String miniMessage, float scale, float yaw, String billboard) {
        return new Prop(Kind.TEXT, x, y, z, miniMessage, scale, scale, scale, yaw, 0, 0, 0, 0, 0, true, 3f, billboard);
    }
}
