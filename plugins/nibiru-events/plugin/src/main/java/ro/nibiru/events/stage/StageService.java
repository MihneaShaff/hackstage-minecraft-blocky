package ro.nibiru.events.stage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Queue;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import ro.nibiru.events.api.zone.ZoneService;
import ro.nibiru.events.fixture.SimpleFixtureService;

/** All world access runs on the server thread. Only one operation may own the snapshot. */
public final class StageService {
    private static final int BATCH = 4096;
    private final Plugin plugin;
    private final ZoneService zones;
    private final StageModels models;
    private final Path config;
    private final Path backup;
    private final Queue<Step> steps = new ArrayDeque<>();
    private StagePlan plan;
    private boolean built;
    private BukkitTask task;
    private int cursor;
    private String lastError;

    public StageService(Plugin plugin, ZoneService zones, StageModels models) {
        this.plugin = plugin;
        this.zones = zones;
        this.models = models;
        config = plugin.getDataFolder().toPath().resolve("stage.yml");
        backup = config.resolveSibling("data/stage-backup.dat");
    }

    public void load() {
        if (task != null) {
            plugin.getLogger().warning("Scena este în lucru. Reîncarcă stage.yml după terminare.");
            return;
        }
        try {
            var yaml = readConfig();
            StagePlan next = StagePlan.parse(yaml);
            plan = next;
            built = yaml.getBoolean("stage.built");
            lastError = null;
            spawnPieces();
        } catch (Exception e) {
            plan = null;
            fail(e);
        }
    }

    private YamlConfiguration readConfig() throws IOException, InvalidConfigurationException {
        var yaml = new YamlConfiguration();
        yaml.load(config.toFile());
        if (!yaml.isBoolean("stage.built")) {
            throw new IllegalArgumentException("stage.built trebuie să fie true sau false");
        }
        return yaml;
    }

    private void saveState(boolean value) throws Exception {
        var yaml = readConfig();
        yaml.set("stage.built", value);
        Path tmp = Files.createTempFile(config.getParent(), "stage-", ".tmp");
        try {
            yaml.save(tmp.toFile());
            Files.move(tmp, config, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            built = value;
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    public String status() {
        Step step = steps.peek();
        String phase = step == null ? (built ? "construită" : "neconstruită")
                : step.name + " " + cursor + "/" + step.box.size();
        return "<aqua>Scenă</aqua> " + phase + " · copie " + (Files.exists(backup) ? "disponibilă" : "absentă")
                + " · " + models.describe() + (lastError == null ? "" : " <red>" + lastError + "</red>");
    }

    public String build() {
        if (task != null) {
            return status();
        }
        if (plan == null) {
            return "<red>Verifică stage.yml și rulează /ne reload.</red>";
        }
        try {
            World world = Bukkit.getWorld(plan.world());
            StageBox box = plan.clear();
            checkWorld(world, box);
            for (var piece : plan.pieces()) {
                if (position(piece).getWorld() != world) {
                    throw new IllegalArgumentException("Ancora este în altă lume: " + piece.anchor());
                }
            }
            if (Files.exists(backup)) {
                // A re-paste or interrupted edit must never replace the original undo point.
                StageBackup previous = StageBackup.read(backup);
                if (!previous.world().equals(world.getUID()) || !previous.box().equals(box)) {
                    return "<red>Există o copie pentru altă zonă. Restaurează întâi scena.</red>";
                }
            } else if (built) {
                return "<red>Lipsește copia scenei originale. Reconstrucția a fost oprită.</red>";
            } else {
                var palette = new LinkedHashMap<String, Integer>();
                int[] indices = new int[box.size()];
                steps.add(new Step("salvare", box, (block, i) -> {
                    String data = block.getBlockData().getAsString();
                    indices[i] = palette.computeIfAbsent(data, key -> palette.size());
                }, () -> new StageBackup(world.getUID(), box, new ArrayList<>(palette.keySet()), indices).write(backup)));
            }
            BlockData air = Bukkit.createBlockData("minecraft:air");
            steps.add(new Step("curățare", box, (block, i) -> {
                if (!block.getType().isAir()) {
                    block.setBlockData(air, false);
                }
            }, () -> {}));
            for (var fill : plan.floor()) {
                BlockData data = Bukkit.createBlockData(fill.block());
                steps.add(new Step("platformă", fill.box(), (block, i) -> block.setBlockData(data, false), () -> {}));
            }
            start(world, () -> {
                saveState(true);
                spawnPieces();
            });
            return status();
        } catch (Exception e) {
            return fail(e);
        }
    }

    public String restore() {
        if (task != null) {
            return status();
        }
        if (!Files.exists(backup)) {
            return "<red>Nu există o copie de restaurat.</red>";
        }
        try {
            StageBackup saved = StageBackup.read(backup);
            World world = Bukkit.getWorld(saved.world());
            checkWorld(world, saved.box());
            var palette = saved.palette().stream().map(Bukkit::createBlockData).toList();
            steps.add(new Step("restaurare", saved.box(), (block, i) -> {
                BlockData original = palette.get(saved.indices()[i]);
                if (!block.getBlockData().equals(original)) {
                    block.setBlockData(original, false);
                }
            }, () -> {}));
            start(world, () -> {
                saveState(false);
                Files.delete(backup);
            });
            return status();
        } catch (Exception e) {
            return fail(e);
        }
    }

    private static void checkWorld(World world, StageBox box) {
        if (world == null || box.y0() < world.getMinHeight() || box.y1() >= world.getMaxHeight()) {
            throw new IllegalArgumentException("Lume indisponibilă sau înălțime invalidă");
        }
    }

    private Location position(StagePlan.Piece piece) {
        Location anchor = zones.anchor(piece.anchor()).orElseThrow(() ->
                new IllegalArgumentException("Lipsește ancora " + piece.anchor()));
        Location at = SimpleFixtureService.offset(anchor, piece.offset());
        at.setYaw(piece.yaw());
        at.setPitch(0);
        return at;
    }

    public String spawnPieces() {
        if (task != null) {
            return status();
        }
        removePieces();
        if (built && plan != null) {
            for (var piece : plan.pieces()) {
                try {
                    models.place(piece.id(), piece.model(), position(piece));
                } catch (RuntimeException e) {
                    plugin.getLogger().warning("Scenă " + piece.id() + ": " + e.getMessage());
                }
            }
        }
        return status();
    }

    public void removePieces() {
        models.closeAll();
    }

    @FunctionalInterface
    private interface Edit {
        void apply(Block block, int index);
    }

    @FunctionalInterface
    private interface Completion {
        void run() throws Exception;
    }

    private record Step(String name, StageBox box, Edit edit, Completion done) {}

    private void start(World world, Completion finish) {
        lastError = null;
        removePieces();
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            try {
                int remaining = BATCH;
                while (remaining > 0 && !steps.isEmpty()) {
                    Step step = steps.element();
                    StageBox box = step.box;
                    int x = box.x(cursor), z = box.z(cursor);
                    // Defer a synchronous chunk load if this tick already did work.
                    if (remaining < BATCH && !world.isChunkLoaded(x >> 4, z >> 4)) {
                        break;
                    }
                    step.edit.apply(world.getBlockAt(x, box.y(cursor), z), cursor);
                    remaining--;
                    if (++cursor == box.size()) {
                        step.done.run();
                        steps.remove();
                        cursor = 0;
                    }
                }
                if (steps.isEmpty()) {
                    stop();
                    finish.run();
                    plugin.getLogger().info(built ? "Scena a fost construită." : "Scena a fost restaurată.");
                }
            } catch (Exception e) {
                fail(e);
            }
        }, 1, 1);
    }

    private String fail(Exception e) {
        stop();
        plugin.getLogger().log(Level.SEVERE, "Operația pentru scenă a eșuat", e);
        lastError = "Operație eșuată. Verifică jurnalul serverului.";
        return "<red>" + lastError + "</red>";
    }

    private void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        steps.clear();
        cursor = 0;
    }

    public void shutdown() {
        stop();
        removePieces();
    }
}
