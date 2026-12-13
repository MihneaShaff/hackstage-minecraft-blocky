package ro.nibiru.core.gen;

import com.sk89q.worldedit.EditSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.function.mask.ExistingBlockMask;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.regions.CuboidRegion;
import com.sk89q.worldedit.util.SideEffectSet;
import com.sk89q.worldedit.world.block.BlockState;
import com.sk89q.worldedit.world.block.BlockTypes;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ro.nibiru.core.NibiruCore;
import ro.nibiru.core.gen.site.Prop;
import ro.nibiru.core.gen.site.Site;
import ro.nibiru.core.gen.site.SiteBuilder;
import ro.nibiru.core.gen.site.SiteMap;
import ro.nibiru.core.gen.site.VoxelBuffer;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

/**
 * In-game side of the site generator.
 * <ul>
 *   <li>{@code /nebuniru gen site scan}  — count existing blocks in the site volume (outside the v1 stage box)</li>
 *   <li>{@code /nebuniru gen site paste} — clear the v1 stage box, stream the site buffer through FAWE, spawn display props</li>
 *   <li>{@code /nebuniru gen site props} — only respawn the display props</li>
 * </ul>
 */
public final class SiteGen {

    public static final String PROP_TAG = "nibiru_prop";
    /** The first-generation stage (pasted at 0 80 120 on day 1) — cleared before the site goes in. */
    private static final int[] V1_BOX = {-96, 80, -61, 96, 130, 166};
    private static final int Y_MIN = 66, Y_MAX = 200;

    private final NibiruCore plugin;

    public SiteGen(NibiruCore plugin) {
        this.plugin = plugin;
    }

    private void tell(CommandSender to, String mm) {
        Bukkit.getScheduler().runTask(plugin, () -> to.sendMessage(NibiruCore.msg(mm)));
    }

    public void run(CommandSender sender, String mode) {
        World world = plugin.getServer().getWorld(plugin.getConfig().getString("build-world", "world"));
        if (world == null) {
            sender.sendMessage(NibiruCore.msg("<red>build-world not found"));
            return;
        }
        File png = new File(plugin.getDataFolder(), "blueprints/nibiru-map-2026-full.png");
        switch (mode) {
            case "scan" -> scan(sender, world);
            case "paste", "props" -> {
                if (!png.isFile()) {
                    sender.sendMessage(NibiruCore.msg("<red>Missing " + png.getPath()));
                    return;
                }
                sender.sendMessage(NibiruCore.msg("<gray>Building the site buffer..."));
                Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                    try {
                        Site site = SiteBuilder.build(png);
                        tell(sender, "<gray>Buffer: <white>" + site.out.count() + "</white> blocks, <white>"
                                + site.props.size() + "</white> props.");
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            if (mode.equals("paste")) paste(sender, world, site);
                            else respawnProps(sender, world, site.props);
                        });
                    } catch (Exception e) {
                        plugin.getLogger().log(Level.SEVERE, "site build failed", e);
                        tell(sender, "<red>Site build failed: " + e.getMessage());
                    }
                });
            }
            default -> sender.sendMessage(NibiruCore.msg("<gray>/nebuniru gen site <scan|paste|props>"));
        }
    }

    // ------------------------------------------------------------------ scan

    private void scan(CommandSender sender, World world) {
        com.sk89q.worldedit.world.World w = BukkitAdapter.adapt(world);
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try (EditSession edit = WorldEdit.getInstance().newEditSessionBuilder().world(w).maxBlocks(-1).build()) {
                CuboidRegion all = new CuboidRegion(w, BlockVector3.at(SiteMap.MIN_X, Y_MIN, SiteMap.MIN_Z), BlockVector3.at(SiteMap.MAX_X, Y_MAX, SiteMap.MAX_Z));
                CuboidRegion v1 = new CuboidRegion(w, BlockVector3.at(V1_BOX[0], V1_BOX[1], V1_BOX[2]), BlockVector3.at(V1_BOX[3], V1_BOX[4], V1_BOX[5]));
                long total = edit.countBlocks(all, new ExistingBlockMask(edit));
                long inV1 = edit.countBlocks(v1, new ExistingBlockMask(edit));
                CuboidRegion ground = new CuboidRegion(w, BlockVector3.at(SiteMap.MIN_X, 79, SiteMap.MIN_Z), BlockVector3.at(SiteMap.MAX_X, 79, SiteMap.MAX_Z));
                long groundCount = edit.countBlocks(ground, new ExistingBlockMask(edit));
                tell(sender, "<gray>Site volume: <white>" + total + "</white> blocks; v1 stage box: <white>" + inV1
                        + "</white>; outside it: <yellow>" + (total - inV1) + "</yellow> (y=79 layer: " + groundCount + ").");
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "scan failed", e);
                tell(sender, "<red>Scan failed: " + e.getMessage());
            }
        });
    }

    // ------------------------------------------------------------------ paste

    private void paste(CommandSender sender, World world, Site site) {
        // Resolve block states on the main thread; report (and skip) any id the server does not know.
        VoxelBuffer buf = site.out;
        List<String> palette = buf.palette();
        BlockState[] states = new BlockState[palette.size()];
        List<String> bad = new ArrayList<>();
        for (int i = 1; i < palette.size(); i++) {
            try {
                states[i] = BukkitAdapter.adapt(Bukkit.createBlockData(palette.get(i)));
            } catch (IllegalArgumentException e) {
                bad.add(palette.get(i));
            }
        }
        if (!bad.isEmpty()) sender.sendMessage(NibiruCore.msg("<yellow>Skipping unknown states: <white>" + String.join(", ", bad)));
        com.sk89q.worldedit.world.World w = BukkitAdapter.adapt(world);
        long t0 = System.currentTimeMillis();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            long[] n = {0};
            try (EditSession edit = WorldEdit.getInstance().newEditSessionBuilder().world(w).maxBlocks(-1).build()) {
                edit.setSideEffectApplier(SideEffectSet.none()); // no physics: hanging lanterns, ladders, plants stay put
                CuboidRegion v1 = new CuboidRegion(w, BlockVector3.at(V1_BOX[0], V1_BOX[1], V1_BOX[2]), BlockVector3.at(V1_BOX[3], V1_BOX[4], V1_BOX[5]));
                edit.setBlocks(v1, BlockTypes.AIR.getDefaultState());
                buf.forEach((x, y, z, idx) -> {
                    BlockState st = states[idx];
                    if (st == null) return;
                    try {
                        edit.setBlock(BlockVector3.at(x, y, z), st);
                        n[0]++;
                    } catch (Exception ignored) {
                    }
                });
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "site paste failed", e);
                tell(sender, "<red>Site paste failed: " + e.getMessage());
                return;
            }
            // The session is closed (= flushed to the world) here.
            tell(sender, "<green>Site pasted: <white>" + n[0] + "</white> blocks in " + (System.currentTimeMillis() - t0) + " ms. <gray>Spawning props...");
            Bukkit.getScheduler().runTask(plugin, () -> respawnProps(sender, world, site.props));
        });
    }

    // ------------------------------------------------------------------ display props ("models")

    /** Loads every chunk of the site, removes previously spawned props, then spawns the new set in batches. */
    private void respawnProps(CommandSender sender, World world, List<Prop> props) {
        List<CompletableFuture<Chunk>> loads = new ArrayList<>();
        for (int cx = SiteMap.MIN_X >> 4; cx <= SiteMap.MAX_X >> 4; cx++)
            for (int cz = SiteMap.MIN_Z >> 4; cz <= SiteMap.MAX_Z >> 4; cz++)
                loads.add(world.getChunkAtAsync(cx, cz));
        CompletableFuture.allOf(loads.toArray(CompletableFuture[]::new)).thenRun(() -> Bukkit.getScheduler().runTask(plugin, () -> {
            int removed = 0;
            for (CompletableFuture<Chunk> f : loads) {
                for (Entity e : f.join().getEntities())
                    if (e.getScoreboardTags().contains(PROP_TAG)) { e.remove(); removed++; }
            }
            int finalRemoved = removed;
            spawnBatch(sender, world, props, 0, finalRemoved);
        }));
    }

    private void spawnBatch(CommandSender sender, World world, List<Prop> props, int from, int removed) {
        int to = Math.min(props.size(), from + 150);
        for (int i = from; i < to; i++) {
            try {
                spawn(world, props.get(i));
            } catch (Exception e) {
                plugin.getLogger().warning("prop " + i + " failed: " + e.getMessage());
            }
        }
        if (to < props.size()) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> spawnBatch(sender, world, props, to, removed), 1L);
        } else {
            sender.sendMessage(NibiruCore.msg("<green>Props: removed <white>" + removed + "</white>, spawned <white>" + props.size() + "</white>."));
        }
    }

    private static void spawn(World world, Prop p) {
        Location loc = new Location(world, p.x(), p.y(), p.z());
        Quaternionf q = new Quaternionf()
                .rotateY((float) Math.toRadians(p.yaw()))
                .rotateX((float) Math.toRadians(p.pitch()))
                .rotateZ((float) Math.toRadians(p.roll()));
        switch (p.kind()) {
            case BLOCK -> world.spawn(loc, BlockDisplay.class, d -> {
                d.setBlock(Bukkit.createBlockData(p.content()));
                Vector3f t = q.transform(new Vector3f(p.tx(), p.ty(), p.tz()));
                d.setTransformation(new Transformation(t, q, new Vector3f(p.sx(), p.sy(), p.sz()), new Quaternionf()));
                common(d, p);
                float extent = Math.max(p.sx(), Math.max(p.sy(), p.sz()));
                d.setDisplayWidth(extent * 2);
                d.setDisplayHeight(extent * 2);
            });
            case TEXT -> {
                loc.setYaw(p.yaw());
                world.spawn(loc, TextDisplay.class, t -> {
                    t.text(MiniMessage.miniMessage().deserialize(p.content()));
                    t.setBillboard(Display.Billboard.valueOf(p.billboard()));
                    t.setAlignment(TextDisplay.TextAlignment.CENTER);
                    t.setShadowed(true);
                    t.setBackgroundColor(Color.fromARGB(0x90, 0x14, 0x08, 0x22));
                    t.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                            new Vector3f(p.sx(), p.sy(), p.sz()), new Quaternionf()));
                    common(t, p);
                    t.setDisplayWidth(p.sx() * 6);
                    t.setDisplayHeight(p.sy() * 2);
                });
            }
            case ITEM -> {
            }
        }
    }

    private static void common(Display d, Prop p) {
        d.addScoreboardTag(PROP_TAG);
        d.setPersistent(true);
        d.setViewRange(p.viewRange());
        if (p.glow()) d.setBrightness(new Display.Brightness(15, 15));
    }
}
