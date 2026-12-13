package ro.nibiru.events.texts;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.util.Text;

/**
 * {@code /ne texts scan|fix}: finds old words and letters with marks in what is already on the server - signs, text
 * displays, names of entities and items in every saved chunk of the build world, and the texts in the files of NibiruEvents
 * and NibiruCore. {@code fix} writes a backup first. Docs: docs/TEXTS.md.
 */
public final class TextsService {

    private static final int IN_FLIGHT = 24, SHOWN = 6;

    private static TextsService running;

    private final NibiruEventsPlugin plugin;
    private final CommandSender who;
    private final boolean fix;
    private final Path backup;
    private final List<String> report = new ArrayList<>();
    private final Map<String, Integer> counts = new TreeMap<>();
    private int chunks, flying, failed;
    private BukkitTask task;

    private TextsService(NibiruEventsPlugin plugin, CommandSender who, boolean fix) {
        this.plugin = plugin;
        this.who = who;
        this.fix = fix;
        this.backup = plugin.getDataFolder().toPath().resolve("data/texts")
                .resolve((fix ? "fix-" : "scan-") + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")));
    }

    public static void attach(NibiruEventsPlugin plugin, LiteralArgumentBuilder<CommandSourceStack> root,
                              Predicate<CommandSourceStack> admin) {
        root.then(Commands.literal("texts").requires(admin)
                .then(Commands.literal("scan").executes(ctx -> start(plugin, ctx.getSource().getSender(), false)))
                .then(Commands.literal("fix").executes(ctx -> start(plugin, ctx.getSource().getSender(), true))));
    }

    private static int start(NibiruEventsPlugin plugin, CommandSender who, boolean fix) {
        if (running != null) {
            who.sendMessage(Text.prefixed("<gold>Deja caut: " + running.chunks + " chunkuri citite.</gold>"));
            return 0;
        }
        TextsService run = new TextsService(plugin, who, fix);
        try {
            run.files();
            run.world(Bukkit.getWorlds().getFirst());
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().log(Level.SEVERE, "Texte: nu pot continua", e);
            who.sendMessage(Text.prefixed("<red>Nu pot continua: " + Text.escape(String.valueOf(e.getMessage())) + "</red>"));
            return 0;
        }
        who.sendMessage(Text.prefixed("<gray>Caut texte vechi in fisiere si in lume...</gray>"));
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------ files

    private void files() throws IOException {
        Path plugins = plugin.getDataFolder().toPath().toAbsolutePath().getParent();
        for (String name : List.of("NibiruEvents", "NibiruCore")) {
            Path root = plugins.resolve(name);
            if (!Files.isDirectory(root)) continue;
            List<Path> files;
            try (var walk = Files.walk(root)) {
                files = walk.filter(Files::isRegularFile).filter(f -> wanted(root.relativize(f).toString().replace('\\', '/')))
                        .sorted().toList();
            }
            for (Path f : files) file(plugins, f);
        }
    }

    private static boolean wanted(String path) {
        if (path.startsWith("data/texts/") || path.startsWith("resourcepack/build/")) return false;
        return path.matches(".*\\.(yml|yaml|mcmeta)") || path.equals("data/wheel/wins.jsonl");
    }

    private void file(Path plugins, Path f) throws IOException {
        String name = plugins.relativize(f).toString(), source = Files.readString(f), text;
        List<String> found = new ArrayList<>();
        try {
            if (name.endsWith(".jsonl")) {
                StringBuilder all = new StringBuilder();
                int line = 0;
                for (String l : source.split("(?<=\n)")) {
                    line++;
                    YamlTexts.Result r = l.isBlank() ? new YamlTexts.Result(l, List.of()) : YamlTexts.fix(l);
                    for (var c : r.changes()) found.add(name + ":" + line + "  " + shown(c.before(), c.after()));
                    all.append(r.text());
                }
                text = all.toString();
            } else {
                YamlTexts.Result r = YamlTexts.fix(source);
                for (var c : r.changes()) found.add(name + ":" + c.line() + "  " + shown(c.before(), c.after()));
                text = r.text();
            }
        } catch (RuntimeException e) {
            failed++;
            note("fisiere necitite", name + "  " + String.valueOf(e.getMessage()).lines().findFirst().orElse(""));
            return;
        }
        for (String line : found) note("texte in fisiere", line);
        if (!fix || found.isEmpty()) return;
        Path copy = backup.resolve("plugins").resolve(name);
        Files.createDirectories(copy.getParent());
        Files.copy(f, copy);
        Files.writeString(f, text);
    }

    // ------------------------------------------------------------------ world

    private void world(World world) throws IOException {
        Iterator<int[]> next = saved(world).iterator();
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            while (flying < IN_FLIGHT && next.hasNext()) {
                int[] c = next.next();
                flying++;
                world.getChunkAtAsync(c[0], c[1], false).whenComplete((chunk, error) -> {
                    try {
                        if (chunk != null) chunk(chunk);
                        if (error != null) throw new IllegalStateException(error);
                    } catch (RuntimeException e) {
                        failed++;
                        note("chunkuri necitite", c[0] + " " + c[1] + "  " + e);
                    }
                    chunks++;
                    flying--;
                });
            }
            if (!next.hasNext() && flying == 0) finish();
        }, 1, 1);
        running = this;
    }

    /** Every chunk in the region files, plus the loaded ones that were never saved. */
    private static List<int[]> saved(World world) throws IOException {
        Map<Long, int[]> out = new TreeMap<>();
        for (Chunk c : world.getLoadedChunks()) out.put(Chunk.getChunkKey(c.getX(), c.getZ()), new int[]{c.getX(), c.getZ()});
        Path folder = world.getWorldFolder().toPath();
        Path region = folder.resolve("dimensions").resolve(world.getKey().namespace()).resolve(world.getKey().value()).resolve("region");
        if (!Files.isDirectory(region)) region = folder.resolve("region");
        try (var files = Files.newDirectoryStream(region, "r.*.mca")) {
            for (Path f : files) {
                String[] name = f.getFileName().toString().split("\\.");
                int rx = Integer.parseInt(name[1]) << 5, rz = Integer.parseInt(name[2]) << 5;
                ByteBuffer head = ByteBuffer.allocate(4096);
                try (FileChannel in = FileChannel.open(f)) {
                    while (head.hasRemaining() && in.read(head) >= 0) { }
                }
                for (int i = 0; i < 1024; i++) {
                    if (head.getInt(i * 4) != 0) out.put(Chunk.getChunkKey(rx + (i & 31), rz + (i >> 5)), new int[]{rx + (i & 31), rz + (i >> 5)});
                }
            }
        }
        return List.copyOf(out.values());
    }

    private void chunk(Chunk chunk) {
        for (BlockState state : chunk.getTileEntities(false)) {
            String at = state.getX() + " " + state.getY() + " " + state.getZ();
            if (state instanceof Sign sign) {
                boolean changed = false;
                for (Side side : Side.values()) {
                    List<Component> lines = sign.getSide(side).lines();
                    for (int i = 0; i < lines.size(); i++) {
                        int line = i;
                        changed |= text("semne", at, side + " " + (i + 1), lines.get(i), c -> sign.getSide(side).line(line, c));
                    }
                }
                if (changed) sign.update(true, false);
            } else if (state instanceof Container box) {
                var items = box.getInventory();
                for (int i = 0; i < items.getSize(); i++) {
                    int slot = i;
                    item(at, "slot " + i, items.getItem(i), s -> items.setItem(slot, s));
                }
            }
        }
        for (Entity e : chunk.getEntities()) {
            if (e instanceof Player) continue;
            String at = "%.1f %.1f %.1f".formatted(e.getX(), e.getY(), e.getZ()), id = e.getType() + " " + e.getUniqueId();
            if (e instanceof TextDisplay t) text("texte plutitoare", at, id, t.text(), t::text);
            text("nume de entitati", at, id, e.customName(), e::customName);
            if (e instanceof ItemFrame f) item(at, id, f.getItem(), s -> f.setItem(s, false));
            if (e instanceof ItemDisplay d) item(at, id, d.getItemStack(), d::setItemStack);
            if (e instanceof LivingEntity l && l.getEquipment() != null) {
                for (EquipmentSlot slot : EquipmentSlot.values()) {
                    if (l.canUseEquipmentSlot(slot)) item(at, id + " " + slot, l.getEquipment().getItem(slot), s -> l.getEquipment().setItem(slot, s));
                }
            }
        }
    }

    private void item(String at, String id, ItemStack item, Consumer<ItemStack> set) {
        if (item == null || !item.hasItemMeta()) return;
        var meta = item.getItemMeta();
        boolean changed = meta.hasDisplayName() && text("obiecte", at, id + " nume", meta.displayName(), meta::displayName);
        if (meta.hasItemName()) changed |= text("obiecte", at, id + " tip", meta.itemName(), meta::itemName);
        if (meta.hasLore()) {
            List<Component> lore = new ArrayList<>(meta.lore());
            for (int i = 0; i < lore.size(); i++) {
                int line = i;
                changed |= text("obiecte", at, id + " lore " + i, lore.get(i), c -> lore.set(line, c));
            }
            if (changed) meta.lore(lore);
        }
        if (!changed || !fix) return;
        ItemStack copy = item.clone();
        copy.setItemMeta(meta);
        set.accept(copy);
    }

    /** Notes a wrong text; with {@code fix} writes the old one to the backup, then puts the new one in. True when it changed. */
    private boolean text(String kind, String at, String id, Component before, Consumer<Component> set) {
        if (before == null) return false;
        Component after = ComponentTexts.fix(before);
        if (after == before) return false;
        note(kind, "[" + at + "] " + id + "  " + shown(ComponentTexts.read(before), ComponentTexts.read(after)));
        if (!fix) return false;
        try {
            Files.createDirectories(backup);
            Files.writeString(backup.resolve("world.txt"), at + " | " + id + " | " + GsonComponentSerializer.gson().serialize(before) + "\n",
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        set.accept(after);
        return true;
    }

    // ------------------------------------------------------------------ report

    private static String shown(String before, String after) {
        return ("\"" + before + "\" -> \"" + after + "\"").replace("\n", "\\n");
    }

    private void note(String kind, String line) {
        counts.merge(kind, 1, Integer::sum);
        report.add(kind + ": " + line);
    }

    private void finish() {
        task.cancel();
        running = null;
        Path file = backup.resolve("report.txt");
        try {
            Files.createDirectories(backup);
            Files.write(file, report);
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "Texte: raportul nu se poate scrie", e);
        }
        int found = report.size() - failed;
        for (var kind : counts.entrySet()) {
            report.stream().filter(l -> l.startsWith(kind.getKey() + ": ")).limit(SHOWN)
                    .forEach(l -> who.sendMessage(Component.text(l, NamedTextColor.GRAY)));
            if (kind.getValue() > SHOWN) who.sendMessage(Text.mm("<dark_gray>... inca " + (kind.getValue() - SHOWN) + " in raport</dark_gray>"));
        }
        who.sendMessage(Text.prefixed((found == 0 ? "<green>" : "<yellow>") + found + (fix ? " texte reparate" : " texte de reparat")
                + " <gray>in " + chunks + " chunkuri si in fisiere " + counts + "</gray>"));
        who.sendMessage(Text.mm("<dark_gray>" + Text.escape(plugin.getDataFolder().toPath().relativize(file).toString()) + "</dark_gray>"));
        if (!fix || found == 0) return;
        // The plugins still hold the old texts in memory and would write them back.
        plugin.reloadContent();
        if (Bukkit.getPluginManager().isPluginEnabled("NibiruCore")) Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "nebuniru reload");
        who.sendMessage(Text.mm("<gray>Fisierele au fost reincarcate. Verifica: /ne texts scan</gray>"));
    }
}
