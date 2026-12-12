package ro.nibiru.events.screen;

import org.bukkit.entity.Player;
import org.bukkit.map.MapCanvas;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;

/**
 * Draws one 128×128 tile of a screen onto its map. The server matches each colour to the map palette; it
 * only sends the part of the map that changed, so a still slide costs nothing after the first frame.
 */
final class TileRenderer extends MapRenderer {

    private volatile int[] pixels = new int[128 * 128];
    private volatile int version;
    private int drawn = -1;

    TileRenderer() {
        super(false);
    }

    /** Replaces the tile; returns false (and changes nothing) when the pixels are the same. */
    boolean update(int[] next) {
        if (java.util.Arrays.equals(pixels, next)) {
            return false;
        }
        pixels = next;
        version++;
        return true;
    }

    @Override
    public void render(MapView map, MapCanvas canvas, Player player) {
        int current = version;
        if (current == drawn) {
            return;
        }
        int[] p = pixels;
        for (int y = 0; y < 128; y++) {
            for (int x = 0; x < 128; x++) {
                canvas.setPixelColor(x, y, new java.awt.Color(p[y * 128 + x]));
            }
        }
        drawn = current;
    }
}
