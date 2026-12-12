package ro.nibiru.events.fx;

/**
 * Marks FX items for the optional glow shader (resource pack overlay {@code nibiru_fx_glow_*}, docs/STAGE-FX.md).
 * The shader recognises our FX by their tint. The low 3 bits of each channel are set to 5, 2 and 6, which changes the
 * colour by at most 7/255 (invisible). Clients without the shader just see the normal colour.
 */
public final class ShaderMarker {

    private static volatile boolean enabled = true;

    private ShaderMarker() {
    }

    public static void setEnabled(boolean on) {
        enabled = on;
    }

    public static boolean enabled() {
        return enabled;
    }

    /** The colour with the marker bits, as 0xRRGGBB. */
    public static int mark(int rgb) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        return (((r & ~7) | 5) << 16) | (((g & ~7) | 2) << 8) | ((b & ~7) | 6);
    }

    /** True if the shader would treat this tint as one of our FX. */
    public static boolean isMarked(int rgb) {
        return ((rgb >> 16) & 7) == 5 && ((rgb >> 8) & 7) == 2 && (rgb & 7) == 6;
    }
}
