package ro.nibiru.events.hypeplay;

import java.util.LinkedHashMap;
import java.util.Map;

/** Sparse overlay in world block coordinates. Origin is the centre of Kit.modern at foot level. */
public final class HallPlan {
    public record Pos(int x, int y, int z) {
        Pos plus(int dx, int dy, int dz) {
            return new Pos(x + dx, y + dy, z + dz);
        }
    }

    private final Map<Pos, String> changes = new LinkedHashMap<>();

    Map<Pos, String> blocks() {
        return Map.copyOf(changes);
    }

    HallPlan(Pos hall) {
        // The generator has no doorways or floor openings.
        for (int i = -1; i <= 1; i++) {
            for (int h = 0; h < 3; h++) {
                changes.put(hall.plus(i, h, -24), "air");
                changes.put(hall.plus(-13, h, i - 12), "air");
            }
        }
        for (int x = -9; x <= -7; x++) {
            for (int step = 0; step < 4; step++) {
                changes.put(hall.plus(x, 3, 7 + step), "air");
                changes.put(hall.plus(x, step, 7 + step), "quartz_stairs[facing=south]");
            }
        }
        for (int x : new int[]{-10, -6}) {
            for (int z = 7; z <= 10; z++) {
                changes.put(hall.plus(x, 4, z), "pink_stained_glass");
            }
        }
        for (int floor : new int[]{-1, 3}) {
            for (int z = -23; z <= 21; z++) {
                for (int x : new int[]{-2, 2}) {
                    changes.put(hall.plus(x, floor, z), z % 5 == 0 ? "sea_lantern" : "magenta_concrete");
                }
            }
        }
        // Inset ceiling lights leave three full blocks of headroom on both levels.
        for (int x : new int[]{-8, 8}) {
            for (int z : new int[]{-20, -11, -1, 4, 15, 20}) {
                for (int y : new int[]{3, 7}) {
                    for (int dx = -1; dx <= 1; dx++) {
                        changes.put(hall.plus(x + dx, y, z), dx == 0 ? "sea_lantern" : "pink_concrete");
                    }
                }
            }
        }
        // Striped backdrop behind the camera and an illuminated prize wall.
        for (int x = -3; x <= 3; x++) {
            for (int y = 0; y < 3; y++) {
                changes.put(hall.plus(x, y, 18), Math.abs(x) == 3 ? "ochre_froglight" : "purple_concrete");
                changes.put(hall.plus(x + 8, y, 10), x % 2 == 0 ? "pink_concrete" : "magenta_concrete");
            }
        }
        for (int x = -4; x <= 4; x++) {
            for (int y = 4; y < 7; y++) {
                changes.put(hall.plus(x, y, -19), "purple_concrete");
            }
        }
        for (int side : new int[]{-1, 1}) {
            for (int i = 4; i <= 8; i++) {
                changes.put(hall.plus(side * i, 4, -5), "pink_concrete");
                changes.put(hall.plus(side * i, 4, -6), "smooth_quartz_slab");
            }
        }
    }

    void station(Pos at, String game) {
        int radius = switch (game) {
            case "hoop", "dance", "football" -> 2;
            default -> 1;
        };
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                boolean corner = Math.abs(x * z) == radius * radius;
                String block = corner ? "pearlescent_froglight" : (x + z) % 2 == 0 ? "cyan_concrete" : "purple_concrete";
                changes.put(at.plus(x, -1, z), block);
            }
        }
    }
}
