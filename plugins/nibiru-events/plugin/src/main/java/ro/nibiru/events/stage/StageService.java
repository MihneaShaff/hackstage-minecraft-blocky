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
import org.bukkit.scheduler.BukkitTask;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.api.zone.ZoneService;
import ro.nibiru.events.fixture.SimpleFixtureService;

/** All world access runs on the server thread. Only one operation may own the snapshot. */
public final class StageService {
    private static final int BATCH = 4096;
    private final NibiruEventsPlugin plugin;
    private final ZoneService zones;
    private final StageModels models;
    private final Path config;
    private final StageSnapshots snapshots;
    private final SiteTitle title;
    private final FohService foh;
    private int positions;
    private boolean editing;
    private final Queue<Step> steps = new ArrayDeque<>();
    private StagePlan plan;
    private boolean built;
    private BukkitTask task;
    private int cursor;
    private String lastError;

    public StageService(NibiruEventsPlugin plugin, ZoneService zones, StageModels models) {
        this.plugin = plugin;
        this.zones = zones;
        this.models = models;
        config = plugin.getDataFolder().toPath().resolve("stage.yml");
        title = new SiteTitle(config.resolveSibling("data/site-title.txt"));
        snapshots = new StageSnapshots(config.resolveSibling("data/stage-backup.dat"));
        foh = new FohService(plugin);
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
            editing = yaml.getBoolean("stage.editing") || yaml.getBoolean("stage.pending");
            positions = plan.footprint().stream().mapToInt(StageBox::size).sum();
            // A manually installed plan may still have the v1 built flag. Do not write gates into
            // unprotected plaza blocks until a complete matching snapshot exists.
            if (built && !editing && (!plan.gates().isEmpty() || plan.footprint().size() > 1)) {
                var world = Bukkit.getWorld(plan.world());
                editing = world == null || !snapshots.matches(world.getUID(), plan.footprint());
            }
            lastError = null;
            if (built && !editing) {
                World world = Bukkit.getWorld(plan.world());
                if (world != null) syncTitle(world, yaml.getBoolean("stage.hide-site-title", true));
            }
            spawnPieces();
        } catch (Exception e) {
            removePieces();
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

    private void saveState(boolean value, boolean busy) throws Exception {
        var yaml = readConfig();
        yaml.set("stage.built", value);
        yaml.set("stage.editing", busy ? true : null);
        yaml.set("stage.pending", null);
        Path tmp = Files.createTempFile(config.getParent(), "stage-", ".tmp");
        try {
            yaml.save(tmp.toFile());
            Files.move(tmp, config, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            built = value;
            editing = busy;
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    public String status() {
        Step step = steps.peek();
        String phase = step == null ? (editing ? "necesită build / restore" : built ? "construită" : "neconstruită")
                : step.name + " " + cursor + "/" + step.box.size();
        String copy;
        try {
            copy = snapshots.available() ? "disponibilă" : "absentă";
        } catch (IOException e) {
            copy = "eroare";
        }
        return "<aqua>Scenă</aqua> " + phase + " · " + positions + " blocuri · copie " + copy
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
            var previous = snapshots.read();
            if (StageUpgrade.legacy(plan)) {
                if (built && previous.isEmpty()) throw new IOException("Missing original stage backup");
                StageUpgrade.install(config.getParent());
                plugin.reloadContent();
                if (plan == null || StageUpgrade.legacy(plan)) throw new IOException("Stage upgrade failed");
            }
            World world = Bukkit.getWorld(plan.world());
            for (var box : plan.footprint()) checkWorld(world, box);
            for (var piece : plan.pieces()) {
                if (position(piece).getWorld() != world) {
                    throw new IllegalArgumentException("Ancora este în altă lume: " + piece.anchor());
                }
            }
            positions = plan.footprint().stream().mapToInt(StageBox::size).sum();
            if (previous.isEmpty() && built) {
                return "<red>Lipsește copia scenei originale. Reconstrucția a fost oprită.</red>";
            }
            Path dir = snapshots.begin();
            BlockData air = Bukkit.createBlockData("minecraft:air");
            for (var work : plan.rebuild(previous)) {
                switch (work.phase()) {
                    case RESTORE -> queueRestore(world, previous.get(work.index()));
                    case SNAPSHOT -> queueSnapshot(world, work.box(), dir, work.index());
                    case CLEAR -> steps.add(new Step("curățare", work.box(), (block, i) -> {
                        if (!block.getType().isAir()) block.setBlockData(air, false);
                    }, () -> {}));
                    case FILL -> {
                        BlockData data = Bukkit.createBlockData(plan.floor().get(work.index()).block());
                        steps.add(new Step("platformă", work.box(), (block, i) -> block.setBlockData(data, false), () -> {}));
                    }
                }
            }
            start(world, () -> {
                syncTitle(world, readConfig().getBoolean("stage.hide-site-title", true));
                saveState(true, false);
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
        try {
            var saved = snapshots.read();
            if (saved.isEmpty()) return "<red>Nu există o copie de restaurat.</red>";
            World world = Bukkit.getWorld(saved.getFirst().world());
            for (var part : saved) queueRestore(world, part);
            positions = saved.stream().mapToInt(p -> p.box().size()).sum();
            start(world, () -> {
                syncTitle(world, false);
                saveState(false, false);
                snapshots.retire();
            });
            return status();
        } catch (Exception e) {
            return fail(e);
        }
    }

    private void queueSnapshot(World world, StageBox box, Path dir, int part) {
        var palette = new LinkedHashMap<String, Integer>();
        int[] indices = new int[box.size()];
        steps.add(new Step("salvare", box, (block, i) -> {
            if (!block.getType().isAir() && block.getState(false) instanceof org.bukkit.block.TileState)
                throw new IllegalStateException("Block entity in stage footprint: " + block.getLocation());
            String data = block.getBlockData().getAsString();
            indices[i] = palette.computeIfAbsent(data, key -> palette.size());
        }, () -> {
            new StageBackup(world.getUID(), box, new ArrayList<>(palette.keySet()), indices)
                    .write(dir.resolve(part + ".dat"));
            if (part == plan.footprint().size() - 1) snapshots.publish(dir, plan.footprint().size());
        }));
    }

    private void queueRestore(World world, StageBackup saved) {
        checkWorld(world, saved.box());
        if (!saved.world().equals(world.getUID())) throw new IllegalArgumentException("Altă lume");
        var palette = saved.palette().stream().map(Bukkit::createBlockData).toList();
        steps.add(new Step("restaurare", saved.box(), (block, i) -> {
            BlockData original = palette.get(saved.indices()[i]);
            if (!block.getBlockData().equals(original)) block.setBlockData(original, false);
        }, () -> {}));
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
        if (built && !editing && plan != null) {
            foh.close();
            models.closeAll();
            boolean expanded = !StageUpgrade.legacy(plan);
            plugin.screens().stageBuilt(expanded);
            plugin.fixtures().stageBuilt(expanded);
            foh.open(plan, this::position);
            for (var piece : plan.pieces()) {
                try {
                    models.place(piece.id(), piece.model(), position(piece));
                } catch (RuntimeException e) {
                    plugin.getLogger().warning("Scenă " + piece.id() + ": " + e.getMessage());
                }
            }
        } else removePieces();
        return status();
    }

    public void removePieces() {
        if (plugin.screens() != null) plugin.screens().stageBuilt(false);
        plugin.fixtures().stageBuilt(false);
        foh.close();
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

    private void start(World world, Completion finish) throws Exception {
        saveState(built, true);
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
                    plugin.getLogger().info((built ? "Stage built: " : "Stage restored: ") + positions + " blocks");
                }
            } catch (Exception e) {
                fail(e);
            }
        }, 1, 1);
    }

    /** The site title is cosmetic: a missing or broken title never stops a build or a restore. */
    private void syncTitle(World world, boolean hide) {
        try {
            title.sync(world, hide);
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "Site title (" + (hide ? "hide" : "restore") + ")", e);
        }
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
