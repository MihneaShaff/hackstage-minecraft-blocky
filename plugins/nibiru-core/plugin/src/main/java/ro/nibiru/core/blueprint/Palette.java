package ro.nibiru.core.blueprint;

import org.bukkit.Material;

import java.util.HashMap;
import java.util.Map;

/** Nearest-colour mapping from image pixels to flat, full blocks (approximate top-face colours). */
final class Palette {

    private record Entry(Material material, int r, int g, int b) {}

    private static final Entry[] ENTRIES = {
            e(Material.WHITE_CONCRETE, 207, 213, 214), e(Material.ORANGE_CONCRETE, 224, 97, 0),
            e(Material.MAGENTA_CONCRETE, 169, 48, 159), e(Material.LIGHT_BLUE_CONCRETE, 35, 137, 198),
            e(Material.YELLOW_CONCRETE, 240, 175, 21), e(Material.LIME_CONCRETE, 94, 168, 24),
            e(Material.PINK_CONCRETE, 213, 101, 142), e(Material.GRAY_CONCRETE, 54, 57, 61),
            e(Material.LIGHT_GRAY_CONCRETE, 125, 125, 115), e(Material.CYAN_CONCRETE, 21, 119, 136),
            e(Material.PURPLE_CONCRETE, 100, 31, 156), e(Material.BLUE_CONCRETE, 44, 46, 143),
            e(Material.BROWN_CONCRETE, 96, 59, 31), e(Material.GREEN_CONCRETE, 73, 91, 36),
            e(Material.RED_CONCRETE, 142, 32, 32), e(Material.BLACK_CONCRETE, 8, 10, 15),
            e(Material.TERRACOTTA, 152, 94, 67), e(Material.WHITE_TERRACOTTA, 209, 178, 161),
            e(Material.ORANGE_TERRACOTTA, 161, 83, 37), e(Material.MAGENTA_TERRACOTTA, 149, 88, 108),
            e(Material.LIGHT_BLUE_TERRACOTTA, 113, 108, 137), e(Material.YELLOW_TERRACOTTA, 186, 133, 35),
            e(Material.LIME_TERRACOTTA, 103, 117, 52), e(Material.PINK_TERRACOTTA, 161, 78, 78),
            e(Material.GRAY_TERRACOTTA, 57, 42, 35), e(Material.LIGHT_GRAY_TERRACOTTA, 135, 106, 97),
            e(Material.CYAN_TERRACOTTA, 86, 91, 91), e(Material.PURPLE_TERRACOTTA, 118, 70, 86),
            e(Material.BLUE_TERRACOTTA, 74, 59, 91), e(Material.BROWN_TERRACOTTA, 77, 51, 35),
            e(Material.GREEN_TERRACOTTA, 76, 83, 42), e(Material.RED_TERRACOTTA, 143, 61, 46),
            e(Material.BLACK_TERRACOTTA, 37, 22, 16), e(Material.SAND, 219, 207, 163),
            e(Material.MOSS_BLOCK, 89, 109, 45), e(Material.WHITE_WOOL, 233, 236, 236),
            e(Material.LIGHT_BLUE_WOOL, 58, 175, 217), e(Material.LIME_WOOL, 112, 185, 25),
            e(Material.PINK_WOOL, 237, 141, 172), e(Material.MAGENTA_WOOL, 189, 68, 179),
            e(Material.YELLOW_WOOL, 248, 197, 39), e(Material.GREEN_WOOL, 84, 109, 27),
            e(Material.SNOW_BLOCK, 249, 254, 254), e(Material.PRISMARINE_BRICKS, 99, 171, 158),
    };

    private final Map<Integer, Material> cache = new HashMap<>();

    private static Entry e(Material m, int r, int g, int b) {
        return new Entry(m, r, g, b);
    }

    Material nearest(int rgb) {
        // 5 bits per channel is plenty for a block palette and keeps the cache small.
        int key = ((rgb >> 19) & 0x1F) << 10 | ((rgb >> 11) & 0x1F) << 5 | ((rgb >> 3) & 0x1F);
        return cache.computeIfAbsent(key, k -> search(rgb));
    }

    private static Material search(int rgb) {
        int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        Material best = Material.WHITE_CONCRETE;
        double bestDist = Double.MAX_VALUE;
        for (Entry entry : ENTRIES) {
            // "Redmean" weighted distance: cheap and closer to perceived difference than plain RGB.
            double rm = (r + entry.r) / 2.0;
            int dr = r - entry.r, dg = g - entry.g, db = b - entry.b;
            double dist = (2 + rm / 256) * dr * dr + 4 * dg * dg + (2 + (255 - rm) / 256) * db * db;
            if (dist < bestDist) {
                bestDist = dist;
                best = entry.material;
            }
        }
        return best;
    }
}
