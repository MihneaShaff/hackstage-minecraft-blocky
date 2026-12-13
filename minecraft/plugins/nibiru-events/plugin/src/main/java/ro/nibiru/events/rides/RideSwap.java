package ro.nibiru.events.rides;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.World;

/**
 * The generated blocks of a ride that its models replace. The list ({@code models/rides/swaps}) has one {@code x y z state}
 * per line. Only cells of the list that still hold their own material are ever cleared, and their exact live states are on
 * disk and read back before the first block changes. The saved file is also what marks a ride as swapped.
 */
final class RideSwap {
    record Cell(int x, int y, int z) {}

    interface Grid {
        String get(Cell cell);

        void set(Cell cell, String state);
    }

    /** Cells restored, and cells left alone because something else stands there now. */
    record Restored(int blocks, int kept) {}

    static final String AIR = "minecraft:air";

    private final Map<Cell, String> list;
    private final Path file;

    RideSwap(Map<Cell, String> list, Path file) {
        this.list = list;
        this.file = file;
    }

    /** A ride without blocks in the way (the rink) counts as swapped. */
    boolean done() {
        return list.isEmpty() || Files.exists(file);
    }

    int size() {
        return list.size();
    }

    /**
     * Saves the standing cells, then clears them. Running it again finishes a swap the server forgot in a crash.
     * Returns the number of cells cleared now; 0 without a saved file means the ride's blocks are not here.
     */
    int swap(Grid world) throws IOException {
        var saved = Files.exists(file) ? read(Files.readAllLines(file)) : new LinkedHashMap<Cell, String>();
        var standing = standing(world);
        if (standing.isEmpty()) return 0;
        standing.forEach(saved::putIfAbsent);
        Files.createDirectories(file.getParent());
        Path fresh = file.resolveSibling(file.getFileName() + ".tmp");
        Files.write(fresh, write(saved));
        if (!read(Files.readAllLines(fresh)).equals(saved)) throw new IOException("copia salvata nu se citeste la fel");
        try {
            Files.move(fresh, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException ex) {
            Files.move(fresh, file, StandardCopyOption.REPLACE_EXISTING);
        }
        standing.keySet().forEach(cell -> world.set(cell, AIR));
        return standing.size();
    }

    /** Puts the saved blocks back where the cell is still empty, then retires the copy (kept as {@code .restored}). */
    Restored restore(Grid world) throws IOException {
        var saved = read(Files.readAllLines(file));
        int blocks = 0, kept = 0;
        for (var entry : saved.entrySet()) {
            String live = material(world.get(entry.getKey()));
            if (live.equals(AIR)) {
                world.set(entry.getKey(), entry.getValue());
                blocks++;
            } else if (!live.equals(material(entry.getValue()))) kept++;
        }
        Files.move(file, file.resolveSibling(file.getFileName() + ".restored"), StandardCopyOption.REPLACE_EXISTING);
        return new Restored(blocks, kept);
    }

    /** The listed cells that still hold their own material, with the exact live state. */
    private Map<Cell, String> standing(Grid world) {
        var out = new LinkedHashMap<Cell, String>();
        list.forEach((cell, state) -> {
            String live = world.get(cell);
            if (material(live).equals(material(state))) out.put(cell, live);
        });
        return out;
    }

    static Map<Cell, String> read(Collection<String> lines) {
        var out = new LinkedHashMap<Cell, String>();
        for (String line : lines) {
            if (line.isBlank() || line.startsWith("#")) continue;
            String[] part = line.split(" ", 4);
            out.put(new Cell(Integer.parseInt(part[0]), Integer.parseInt(part[1]), Integer.parseInt(part[2])), part[3]);
        }
        return out;
    }

    static List<String> write(Map<Cell, String> blocks) {
        return blocks.entrySet().stream().map(e -> e.getKey().x + " " + e.getKey().y + " " + e.getKey().z + " "
                + e.getValue()).toList();
    }

    static String material(String state) {
        return state.split("\\[", 2)[0];
    }

    /** The live world. Blocks change without physics: neighbours keep their shape. */
    static Grid grid(World world) {
        return new Grid() {
            @Override public String get(Cell c) {
                return world.getBlockAt(c.x, c.y, c.z).getBlockData().getAsString();
            }

            @Override public void set(Cell c, String state) {
                world.getBlockAt(c.x, c.y, c.z).setBlockData(Bukkit.createBlockData(state), false);
            }
        };
    }
}
