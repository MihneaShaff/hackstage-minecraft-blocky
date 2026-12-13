package ro.nibiru.core.gen.resort;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.block.data.BlockData;
import org.bukkit.command.CommandSender;
import org.bukkit.scheduler.BukkitTask;
import ro.nibiru.core.NibiruCore;
import ro.nibiru.core.gen.site.SiteMap;
import ro.nibiru.core.gen.site.Terrain;
import ro.nibiru.core.gen.site.VoxelBuffer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

import static ro.nibiru.core.gen.resort.EditBatch.*;

/** Single writer for both layers. Chunk generation is asynchronous. All world reads and writes stay on the main thread. */
public final class ResortEdits {
    private static final Change BIOME = new Change("@minecraft:the_void","@nibiru:resort");
    private static final int BATCH = 12;
    private final NibiruCore plugin;
    private Job job;

    public ResortEdits(NibiruCore plugin) { this.plugin = plugin; }

    public int run(CommandSender sender, String layer, String action) {
        if (job != null) {
            sender.sendMessage(job.status());
            return 0;
        }
        if (!Set.of("preview","paste","restore").contains(action)) {
            sender.sendMessage("Alege preview, paste sau restore.");
            return 0;
        }
        try {
            job = new Job(sender,layer,action);
            job.task = Bukkit.getScheduler().runTaskTimer(plugin, job, 1, 1);
            sender.sendMessage(job.status());
            return 1;
        } catch (Exception e) {
            sender.sendMessage("Editare oprita. " + e.getMessage());
            return 0;
        }
    }

    private final class Job implements Runnable {
        final CommandSender sender;
        final World world;
        final String name;
        final boolean coast, restore, preview;
        final Path directory;
        final long start = System.nanoTime();
        final Map<String,BlockData> blocks = new HashMap<>();
        final Deque<ChunkPos> chunks = new ArrayDeque<>();
        final Deque<Path> files = new ArrayDeque<>();
        final CompletableFuture<VoxelBuffer> generated;
        final Biome resort;
        final int total;
        BukkitTask task;
        EditBatch batch;
        CompletableFuture<Void> ready;
        Change[] states;
        int done, count, biomes, conflicts, occupied;

        Job(CommandSender sender,String layer,String action) throws IOException {
            this.sender = sender;
            name = layer+" "+action;
            coast = layer.equals("coast");
            restore = action.equals("restore");
            preview = action.equals("preview");
            world = Objects.requireNonNull(Bukkit.getWorld(plugin.getConfig().getString("build-world","world")), "Lumea lipseste");
            resort = RegistryAccess.registryAccess().getRegistry(RegistryKey.BIOME).get(Key.key("nibiru:resort"));
            if (coast && resort==null) throw new IOException("Instaleaza datapack-ul nibiru-resort si reporneste.");
            directory = plugin.getDataFolder().toPath().resolve("data").resolve(layer);
            if (restore) {
                try (var list = Files.list(directory)) {
                    list.filter(p -> p.toString().endsWith(".gz")).sorted(Comparator.reverseOrder()).forEach(files::add);
                }
            } else {
                if (!preview) {
                    Files.createDirectories(directory.getParent());
                    if (Files.exists(directory)) throw new IOException("Backup existent. Foloseste restore.");
                    Files.createDirectory(directory);
                }
                int west = coast ? Coast.WEST : SiteMap.MIN_X, east = coast ? Coast.EAST : SiteMap.MAX_X;
                int north = coast ? Coast.NORTH : SiteMap.MIN_Z, south = coast ? Coast.SOUTH : SiteMap.MAX_Z;
                for (int z=north>>4; z<=south>>4; z++) for (int x=west>>4; x<=east>>4; x++) {
                    if (coast && Terrain.inside(x*16,z*16) && Terrain.inside(x*16+15,z*16+15)
                            && (z*16+15<130 || x*16+15< -100 || x*16>200)) continue;
                    chunks.add(new ChunkPos(x,z));
                }
            }
            total = restore ? files.size() : chunks.size();
            generated = coast && !restore ? CompletableFuture.supplyAsync(Coast::build) : CompletableFuture.completedFuture(null);
        }

        String status() {
            return name+" "+done+"/"+total+(restore?" loturi":" chunkuri")+", "+count+" blocuri, "+biomes+
                    " celule de biom, "+occupied+" ocupate, "+conflicts+" conflicte, "+(System.nanoTime()-start)/1_000_000+" ms";
        }

        @Override public void run() {
            try {
                if (!generated.isDone()) return;
                VoxelBuffer plan = generated.join();
                if (plan!=null && states==null) {
                    states = new Change[plan.palette().size()];
                    for (int i=1; i<states.length; i++) {
                        String id = data(plan.palette().get(i)).getAsString();
                        if (!id.equals(VoxelBuffer.AIR)) states[i]=new Change(VoxelBuffer.AIR,id);
                    }
                }
                if (batch==null) prepare();
                if (!ready.isDone()) return;
                ready.join();
                if (!restore) {
                    for (ChunkPos c : batch.chunks) {
                        if (coast) coast(plan,c);
                        else recolor(c);
                    }
                    if (!preview && !batch.cells.isEmpty())
                        batch.save(directory.resolve("%06d.gz".formatted(done)),world.getUID());
                }
                for (Cell cell : batch.cells) apply(cell);
                done += restore ? 1 : batch.chunks.size();
                if (done==total) {
                    if (restore && conflicts==0)
                        Files.move(directory,directory.resolveSibling(directory.getFileName()+"-restored-"+System.currentTimeMillis()));
                    finish(conflicts==0?"Gata. ":"Verifica blocurile modificate ulterior. Backup pastrat. ");
                } else {
                    if (done%600==0) plugin.getLogger().info(status());
                    prepare();
                }
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE,status(),e);
                finish("Editare oprita. "+e.getMessage()+" ");
            }
        }

        private void prepare() throws IOException {
            if (restore && !files.isEmpty()) batch = EditBatch.load(files.removeFirst(),world.getUID());
            else {
                batch = new EditBatch();
                while (batch.chunks.size()<BATCH && !chunks.isEmpty()) batch.chunks.add(chunks.removeFirst());
            }
            ready = CompletableFuture.allOf(batch.chunks.stream()
                    .map(c -> world.getChunkAtAsync(c.x(),c.z(),coast && !restore).thenAccept(chunk -> {
                        if (chunk==null) throw new IllegalStateException("Chunk lipsa "+c);
                    })).toArray(CompletableFuture[]::new));
        }

        private BlockData data(String id) { return blocks.computeIfAbsent(id,Bukkit::createBlockData); }

        private void coast(VoxelBuffer plan,ChunkPos c) {
            plan.forChunk(c.x(),c.z(),(x,y,z,id) -> {
                if (states[id]==null) return;
                if (world.getBlockAt(x,y,z).getType()!=org.bukkit.Material.AIR) { occupied++; return; }
                batch.cells.add(new Cell(x,y,z,states[id]));
            });
            for (int x=c.x()*16; x<c.x()*16+16; x+=4) for (int z=c.z()*16; z<c.z()*16+16; z+=4) {
                if (Terrain.inside(x,z) || Terrain.inside(x+3,z+3)) continue;
                for (int y=64; y<=156; y+=4)
                    if (world.getBiome(x,y,z)==Biome.THE_VOID) batch.cells.add(new Cell(x,y,z,BIOME));
            }
        }

        private void recolor(ChunkPos c) {
            for (int x=c.x()*16; x<c.x()*16+16; x++) for (int z=c.z()*16; z<c.z()*16+16; z++) {
                if (!Terrain.inside(x,z)) continue;
                int top = ResortPalette.ceiling(x,z);
                for (int y=ResortPalette.floor(x,z); y<=top; y++) {
                    String old = world.getBlockAt(x,y,z).getBlockData().getAsString();
                    if (!old.startsWith("minecraft:") || old.indexOf('[')>=0) continue;
                    String next = ResortPalette.replace(x,y,z,old.substring(10));
                    if (next!=null) batch.cells.add(new Cell(x,y,z,new Change(old,data("minecraft:"+next).getAsString())));
                }
            }
        }

        private void apply(Cell c) {
            int x=c.x(), y=c.y(), z=c.z();
            Change pair=c.change();
            if (pair.equals(BIOME)) {
                if (restore && world.getBiome(x,y,z)!=resort) {
                    if (world.getBiome(x,y,z)!=Biome.THE_VOID) conflicts++;
                    return;
                }
                if (!preview) world.setBiome(x,y,z,restore ? Biome.THE_VOID : resort);
                biomes++;
            } else {
                var block = world.getBlockAt(x,y,z);
                if (restore) {
                    String now = block.getBlockData().getAsString();
                    if (now.equals(pair.before())) return;
                    if (!now.equals(pair.after())) { conflicts++; return; }
                }
                if (!preview) block.setBlockData(data(restore?pair.before():pair.after()),false);
                count++;
            }
        }

        private void finish(String message) {
            task.cancel();
            job = null;
            sender.sendMessage(message+status());
            ro.nibiru.core.api.path.PathFinder.find().ifPresent(p -> p.changed(world, -800, -800, 800, 800));
            if (sender instanceof org.bukkit.entity.Player) plugin.getLogger().info(message+status());
        }
    }
}
