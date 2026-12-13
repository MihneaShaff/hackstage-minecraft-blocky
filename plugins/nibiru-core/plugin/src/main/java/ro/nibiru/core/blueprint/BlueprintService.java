package ro.nibiru.core.blueprint;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.scheduler.BukkitTask;
import ro.nibiru.core.NibiruCore;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Level;

/**
 * Lays a reference image flat on one Y level: image top = north (-Z), image right = east (+X).
 * Placement runs in tick-sized batches and is recorded so it can be cleared again.
 */
public final class BlueprintService {

    public static final int MAX_BLOCKS = 4_000_000;
    private static final Set<String> EXTENSIONS = Set.of("png", "jpg", "jpeg", "gif", "bmp");

    private final NibiruCore plugin;
    private final File folder;
    private final File recordFile;
    private final Palette palette = new Palette();
    private final Set<BukkitTask> running = new HashSet<>();
    private final Set<String> busy = new HashSet<>();

    public BlueprintService(NibiruCore plugin) {
        this.plugin = plugin;
        this.folder = new File(plugin.getDataFolder(), "blueprints");
        this.recordFile = new File(plugin.getDataFolder(), "blueprints.yml");
        folder.mkdirs();
    }

    public File folder() {
        return folder;
    }

    public List<String> files() {
        String[] names = folder.list((dir, name) -> {
            int dot = name.lastIndexOf('.');
            return dot > 0 && EXTENSIONS.contains(name.substring(dot + 1).toLowerCase(Locale.ROOT));
        });
        if (names == null) return List.of();
        Arrays.sort(names);
        return List.of(names);
    }

    /** Returns null on success or an error message. */
    public String place(CommandSender sender, String fileName, int width, World world, int y, int centerX, int centerZ) {
        File file = new File(folder, fileName);
        if (!file.getParentFile().equals(folder) || !file.isFile()) return "No image " + fileName + " in plugins/NibiruCore/blueprints/";
        if (y < world.getMinHeight() || y >= world.getMaxHeight()) return "Y out of world range";
        BufferedImage source;
        try {
            source = ImageIO.read(file);
        } catch (IOException e) {
            return "Could not read image: " + e.getMessage();
        }
        if (source == null) return "Unsupported image format (use PNG/JPG)";
        int depth = Math.max(1, Math.round(width * (float) source.getHeight() / source.getWidth()));
        if ((long) width * depth > MAX_BLOCKS) return "Too large: " + width + "x" + depth + " (max " + MAX_BLOCKS + " blocks)";

        int[] scaled = boxScale(source, width, depth);

        int minX = centerX - width / 2, minZ = centerZ - depth / 2;
        String key = world.getName() + ":" + y;
        if (!busy.add(key)) return "Another blueprint job is running on that layer";

        YamlConfiguration records = YamlConfiguration.loadConfiguration(recordFile);
        int id = records.getInt("next-id", 1);
        records.set("next-id", id + 1);
        String path = "placed." + id;
        records.set(path + ".file", fileName);
        records.set(path + ".world", world.getName());
        records.set(path + ".min-x", minX);
        records.set(path + ".min-z", minZ);
        records.set(path + ".width", width);
        records.set(path + ".depth", depth);
        records.set(path + ".y", y);
        records.set(path + ".by", sender.getName());
        save(records);

        sender.sendMessage(NibiruCore.msg("<gray>Placing blueprint <light_purple>#" + id + "</light_purple> (" + width + "x" + depth
                + ") at x " + minX + "..." + (minX + width - 1) + ", z " + minZ + "..." + (minZ + depth - 1) + ", y " + y + "..."));
        run(sender, world, minX, minZ, width, depth, y, key, (x, z) -> {
            int argb = scaled[z * width + x];
            return (argb >>> 24) < 128 ? null : palette.nearest(argb);
        }, "Blueprint #" + id + " placed.");
        return null;
    }

    /** Returns null on success or an error message. */
    public String clear(CommandSender sender, int id) {
        YamlConfiguration records = YamlConfiguration.loadConfiguration(recordFile);
        ConfigurationSection s = records.getConfigurationSection("placed." + id);
        if (s == null) return "No blueprint #" + id;
        World world = plugin.getServer().getWorld(s.getString("world", ""));
        if (world == null) return "World " + s.getString("world") + " is not loaded";
        int y = s.getInt("y");
        String key = world.getName() + ":" + y;
        if (!busy.add(key)) return "Another blueprint job is running on that layer";
        records.set("placed." + id, null);
        save(records);
        sender.sendMessage(NibiruCore.msg("<gray>Clearing blueprint <light_purple>#" + id + "</light_purple>..."));
        run(sender, world, s.getInt("min-x"), s.getInt("min-z"), s.getInt("width"), s.getInt("depth"), y, key,
                (x, z) -> Material.AIR, "Blueprint #" + id + " cleared.");
        return null;
    }

    public List<String> describe() {
        YamlConfiguration records = YamlConfiguration.loadConfiguration(recordFile);
        ConfigurationSection placed = records.getConfigurationSection("placed");
        List<String> out = new ArrayList<>();
        if (placed == null) return out;
        for (String id : placed.getKeys(false)) {
            ConfigurationSection s = placed.getConfigurationSection(id);
            out.add("#" + id + " " + s.getString("file") + " " + s.getInt("width") + "x" + s.getInt("depth")
                    + " @ " + s.getInt("min-x") + "," + s.getInt("min-z") + " y" + s.getInt("y") + " by " + s.getString("by"));
        }
        return out;
    }

    public List<String> ids() {
        ConfigurationSection placed = YamlConfiguration.loadConfiguration(recordFile).getConfigurationSection("placed");
        return placed == null ? List.of() : new ArrayList<>(placed.getKeys(false));
    }

    public void cancelAll() {
        running.forEach(BukkitTask::cancel);
        running.clear();
        busy.clear();
    }

    /** Area-average resample (headless-safe; no AWT toolkit images). Returns ARGB, row-major. */
    static int[] boxScale(BufferedImage src, int w, int h) {
        int sw = src.getWidth(), sh = src.getHeight();
        int[] pixels = src.getRGB(0, 0, sw, sh, null, 0, sw);
        int[] out = new int[w * h];
        for (int ty = 0; ty < h; ty++) {
            int y0 = (int) ((long) ty * sh / h), y1 = Math.max(y0 + 1, (int) ((long) (ty + 1) * sh / h));
            for (int tx = 0; tx < w; tx++) {
                int x0 = (int) ((long) tx * sw / w), x1 = Math.max(x0 + 1, (int) ((long) (tx + 1) * sw / w));
                long a = 0, r = 0, g = 0, b = 0, n = 0;
                for (int sy = y0; sy < y1 && sy < sh; sy++) {
                    for (int sx = x0; sx < x1 && sx < sw; sx++) {
                        int p = pixels[sy * sw + sx];
                        int pa = p >>> 24;
                        a += pa;
                        r += (long) ((p >> 16) & 0xFF) * pa;
                        g += (long) ((p >> 8) & 0xFF) * pa;
                        b += (long) (p & 0xFF) * pa;
                        n++;
                    }
                }
                if (a == 0) continue; // fully transparent stays 0
                out[ty * w + tx] = (int) (a / n) << 24 | (int) (r / a) << 16 | (int) (g / a) << 8 | (int) (b / a);
            }
        }
        return out;
    }

    private interface Cell {
        Material at(int x, int z);
    }

    /** Walks the rectangle in 16-row strips so each chunk is visited in one contiguous run. */
    private void run(CommandSender sender, World world, int minX, int minZ, int width, int depth, int y, String key, Cell cell, String done) {
        int perTick = Math.max(1000, plugin.getConfig().getInt("blueprint.blocks-per-tick", 40000));
        long total = (long) width * depth;
        BukkitTask[] self = new BukkitTask[1];
        self[0] = plugin.getServer().getScheduler().runTaskTimer(plugin, new Runnable() {
            long index = 0;
            int lastPercent = -1;

            @Override
            public void run() {
                int budget = perTick;
                while (budget-- > 0 && index < total) {
                    long stripSize = 16L * width;
                    int strip = (int) (index / stripSize);
                    long inStrip = index % stripSize;
                    int stripRows = Math.min(16, depth - strip * 16);
                    int x = (int) (inStrip / stripRows);
                    int z = strip * 16 + (int) (inStrip % stripRows);
                    if (x >= width) { // last, shorter strip ends early
                        index = (long) (strip + 1) * stripSize;
                        continue;
                    }
                    index++;
                    Material m = cell.at(x, z);
                    if (m != null) world.getBlockAt(minX + x, y, minZ + z).setType(m, false);
                }
                int percent = (int) (Math.min(index, total) * 100 / total);
                if (percent / 25 != lastPercent / 25 && percent < 100) {
                    lastPercent = percent;
                    sender.sendMessage(NibiruCore.msg("<dark_gray>" + percent + "%"));
                }
                if (index >= total) {
                    self[0].cancel();
                    running.remove(self[0]);
                    busy.remove(key);
                    sender.sendMessage(NibiruCore.msg("<green>" + done));
                }
            }
        }, 1L, 1L);
        running.add(self[0]);
    }

    private void save(YamlConfiguration records) {
        try {
            records.save(recordFile);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not save blueprints.yml", e);
        }
    }
}
