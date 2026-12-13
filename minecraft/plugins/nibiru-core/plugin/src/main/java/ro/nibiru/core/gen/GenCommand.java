package ro.nibiru.core.gen;

import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import ro.nibiru.core.NibiruCore;
import ro.nibiru.core.gen.resort.food.FoodBoulevard;
import ro.nibiru.core.gen.resort.shop.Shop;
import ro.nibiru.core.gen.resort.brands.Brands;
import ro.nibiru.core.gen.resort.skate.SkatePark;
import ro.nibiru.core.gen.resort.zipline.ZiplineCorner;
import ro.nibiru.core.gen.resort.lunapark.BumperArena;
import ro.nibiru.core.gen.resort.lunapark.HighStriker;
import ro.nibiru.core.gen.site.Mural;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.logging.Level;

/**
 * /nebuniru gen                      — list generators
 * /nebuniru gen <name>               — write plugins/WorldEdit/schematics/<schem>.schem
 * /nebuniru gen <name> paste [x y z] — also back up the target area and paste (default origin from config)
 * /nebuniru gen site <scan|paste|props> — the whole festival site from the official map (see SiteGen)
 */
public final class GenCommand {

    private static final Map<String, Supplier<Canvas>> GENERATORS = Map.of("mainstage", MainStage::build, "plaja", GenCommand::plaja,
            "food", FoodBoulevard::build, "shop", Shop::build, "brands", Brands::build, "zipline", ZiplineCorner::build,
            "busculada", BumperArena::build, "ciocan", HighStriker::build);
    private static final Map<String, String> FILES = Map.of("mainstage", MainStage.NAME, "plaja", "nebuniru-plaja",
            "food", "nebuniru-food", "shop", "nebuniru-shop", "brands", "nebuniru-brands", "zipline", ZiplineCorner.NAME,
            "busculada", BumperArena.NAME, "ciocan", HighStriker.NAME);
    /** In world coordinates, with the air they need: they replace plants, so the air has to be written too. */
    private static final java.util.Set<String> EXPLICIT = java.util.Set.of("busculada", "ciocan");

    /** Only the face of the "PLAJA, TE ROG!" beach sign (Landmarks), to repaint its letters in a world that has the old one. */
    private static Canvas plaja() {
        Canvas canvas = new Canvas();
        Mural.place((x, y, z, id) -> canvas.set(-x, y, -z, id), Mural.load("plaja"), 0, 0, 0, "west", null);
        return canvas;
    }

    private final NibiruCore plugin;

    public GenCommand(NibiruCore plugin) {
        this.plugin = plugin;
    }

    public static List<String> names() {
        List<String> all = new java.util.ArrayList<>(GENERATORS.keySet());
        all.add("site");
        all.add("coast");
        all.add("skate");
        return all;
    }

    public void run(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(NibiruCore.msg("<gray>Generators: <white>" + String.join(", ", names())
                    + "</white>. <gray>/nebuniru gen <name> [paste [x y z]]"));
            return;
        }
        String name = args[1].toLowerCase();
        if (name.equals("coast")) {
            plugin.resortEdits().run(sender, name, args.length == 3 ? args[2].toLowerCase(java.util.Locale.ROOT) : "preview");
            return;
        }
        if (name.equals("skate")) {
            skate(sender, args);
            return;
        }
        if (name.equals("site")) {
            new SiteGen(plugin).run(sender, args.length >= 3 ? args[2].toLowerCase() : "");
            return;
        }
        Supplier<Canvas> generator = GENERATORS.get(name);
        if (generator == null) {
            sender.sendMessage(NibiruCore.msg("<red>Unknown generator " + name));
            return;
        }
        long start = System.nanoTime();
        Canvas canvas = generator.get();
        String file = FILES.get(name);
        String size = (canvas.maxX() - canvas.minX() + 1) + "×" + (canvas.maxD() - canvas.minD() + 1)
                + "×" + (canvas.maxH() - canvas.minH() + 1);
        try {
            if (args.length >= 3 && args[2].equalsIgnoreCase("paste")) {
                int[] origin = EXPLICIT.contains(name) ? new int[3] : origin(sender, name, args);
                if (origin == null) return;
                World world = sender instanceof Player p ? p.getWorld()
                        : plugin.getServer().getWorld(plugin.getConfig().getString("build-world", "world"));
                Player actor = sender instanceof Player p ? p : null;
                var result = EXPLICIT.contains(name) ? StructureService.pasteExplicit(canvas, file, world, actor)
                        : StructureService.paste(canvas, file, world, origin[0], origin[1], origin[2], actor);
                sender.sendMessage(NibiruCore.msg("<green>Pasted <white>" + name + "</white> (" + size + ", "
                        + result.changed() + " blocks) at " + origin[0] + " " + origin[1] + " " + origin[2]
                        + " in " + (System.nanoTime() - start) / 1_000_000 + " ms."));
                sender.sendMessage(NibiruCore.raw("<gray> schematic: <white>" + result.schematic().getName()
                        + "</white>, backup: <white>" + result.backup().getName()
                        + "</white> <dark_gray>(restore: //schem load it, then //paste -o)"));
            } else {
                var saved = StructureService.saveOnly(canvas, file);
                sender.sendMessage(NibiruCore.msg("<green>Wrote <white>" + saved.getName() + "</white> (" + size + ", "
                        + canvas.size() + " blocks). <gray>Use //schem load " + file + " then //paste (origin = centre of the stage lip, front faces north)."));
            }
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Generator " + name + " failed", e);
            sender.sendMessage(NibiruCore.msg("<red>Generator failed: " + e.getMessage()));
        }
    }

    private void skate(CommandSender sender, String[] args) {
        try {
            var displays = plugin.skate();
            if (args.length == 2) {
                var saved = StructureService.saveOnly(SkatePark.build(), "skate");
                sender.sendMessage(NibiruCore.msg("<green>Salvat " + saved.getName() + ". /nebuniru gen skate paste"));
                return;
            }
            if (displays == null) {
                sender.sendMessage(NibiruCore.msg("<red>Lipseste BetterModel."));
                return;
            }
            if (args.length == 3 && args[2].equalsIgnoreCase("hide")) {
                displays.remove();
                sender.sendMessage(NibiruCore.msg("<green>Modelele au fost ascunse. Blocurile raman pe loc."));
                return;
            }
            if (args.length != 3 || !args[2].equalsIgnoreCase("paste")) {
                sender.sendMessage(NibiruCore.msg("<gray>/nebuniru gen skate paste|hide"));
                return;
            }
            World world = plugin.getServer().getWorld(plugin.getConfig().getString("build-world", "world"));
            if (world == null) throw new IllegalStateException("build-world");
            var missing = displays.missing();
            if (!missing.isEmpty()) {
                sender.sendMessage(NibiruCore.msg("<red>Lipsesc modele BetterModel " + missing));
                return;
            }
            var result = StructureService.pasteExplicit(SkatePark.build(), "skate", world,
                    sender instanceof Player p && p.getWorld() == world ? p : null);
            sender.sendMessage(NibiruCore.msg("<green>Skatepark construit. Backup " + result.backup().getName()));
            displays.pasted(world);
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Skatepark", e);
            sender.sendMessage(NibiruCore.msg("<red>Eroare la skatepark. Verifica jurnalul."));
        }
    }

    private int[] origin(CommandSender sender, String name, String[] args) {
        if (name.equals("food")) return new int[]{0, 80, 0};
        if (name.equals("shop")) return new int[]{137, 80, 247};
        if (name.equals("brands")) return new int[]{172, 80, 336};
        try {
            if (args.length >= 6) {
                return new int[]{Integer.parseInt(args[3]), Integer.parseInt(args[4]), Integer.parseInt(args[5])};
            }
        } catch (NumberFormatException e) {
            sender.sendMessage(NibiruCore.msg("<red>Coordinates must be integers."));
            return null;
        }
        List<Integer> list = plugin.getConfig().getIntegerList("structures." + name + ".origin");
        if (list.isEmpty() && name.equals("plaja")) return new int[]{284, 86, -76}; // where Landmarks puts it
        if (list.size() != 3) {
            sender.sendMessage(NibiruCore.msg("<red>Give x y z or set structures." + name + ".origin in config.yml"));
            return null;
        }
        return new int[]{list.get(0), list.get(1), list.get(2)};
    }
}
