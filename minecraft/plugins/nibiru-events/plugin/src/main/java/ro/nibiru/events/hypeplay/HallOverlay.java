package ro.nibiru.events.hypeplay;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import ro.nibiru.events.hypeplay.HallPlan.Pos;

public record HallOverlay(Path path) {
    public boolean exists() {
        return Files.exists(path);
    }

    boolean matches(World world, HallPlan plan) throws IOException {
        return matches(world, plan.blocks());
    }

    public boolean matches(World world, Map<Pos, String> blocks) throws IOException {
        HallBackup backup = HallBackup.load(path);
        return backup.world().equals(world.getUID()) && backup.original().keySet().equals(blocks.keySet());
    }

    void build(World world, HallPlan plan) throws IOException {
        build(world, plan.blocks());
    }

    public void build(World world, Map<Pos, String> blocks) throws IOException {
        if (exists()) throw new IOException("Exista deja o copie. Foloseste restore.");
        Map<Pos, String> original = new HashMap<>();
        for (Pos p : blocks.keySet()) {
            original.put(p, world.getBlockAt(p.x(), p.y(), p.z()).getBlockData().getAsString());
        }
        var parsed = validate(world, blocks);
        new HallBackup(world.getUID(), original).save(path);
        apply(world, parsed);
    }

    public void restore() throws IOException {
        HallBackup backup = HallBackup.load(path);
        World world = Bukkit.getWorld(backup.world());
        if (world == null) throw new IOException("Lumea salvata nu este incarcata");
        apply(world, validate(world, backup.original()));
        Files.delete(path);
    }

    private static Map<Pos, BlockData> validate(World world, Map<Pos, String> blocks) throws IOException {
        Map<Pos, BlockData> result = new HashMap<>();
        Map<String, BlockData> palette = new HashMap<>();
        for (var entry : blocks.entrySet()) {
            Pos p = entry.getKey();
            if (world.getBlockAt(p.x(), p.y(), p.z()).getState() instanceof TileState) {
                throw new IOException("Bloc cu date speciale la " + p);
            }
            result.put(p, palette.computeIfAbsent(entry.getValue(), Bukkit::createBlockData));
        }
        return result;
    }

    private static void apply(World world, Map<Pos, BlockData> changes) {
        changes.forEach((p, data) -> world.getBlockAt(p.x(), p.y(), p.z()).setBlockData(data, false));
    }
}
