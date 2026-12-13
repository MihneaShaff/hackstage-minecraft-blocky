package ro.nibiru.ui;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Pictures for the cards of module menus. Any folder in the server pack may hold them as
 * {@code assets/<namespace>/textures/cards/<name>.png}: ours and those of other modules. Each one becomes a font of its
 * own, {@code ui:card/<name>}, with the picture as its only character, so no table of characters has to be shared and an
 * older pack never shows the wrong picture.
 */
final class Cards {

    static final int SIZE = 48;
    private static final String CHARACTER = "A";

    record Art(Key font, int width, int height, int advance) {
        Component glyph() {
            return Component.text(CHARACTER, NamedTextColor.WHITE).font(font).shadowColor(ShadowColor.none());
        }

        int ascent() {
            return Math.min(7, height);
        }
    }

    private Map<String, Art> arts = Map.of();
    private List<String> notes = List.of();

    Art get(String name) {
        return arts.get(name);
    }

    Map<String, Art> all() {
        return arts;
    }

    /** What is wrong with pictures we left out, for {@code /nibiru ui check}. */
    List<String> notes() {
        return notes;
    }

    /**
     * Looks for pictures in pack folders (the first folder wins) and writes their fonts into {@code ours}.
     *
     * @param packed whether a file is in the pack the players have; a picture that is not would show as an empty box
     */
    void scan(List<Path> folders, Path ours, Predicate<String> packed) throws IOException {
        Map<String, Art> found = new HashMap<>();
        List<String> problems = new ArrayList<>();
        for (Path folder : folders) {
            Path assets = folder.resolve("assets");
            if (!Files.isDirectory(assets)) continue;
            for (Path namespace : list(assets)) {
                Path cards = namespace.resolve("textures/cards");
                if (!Files.isDirectory(cards)) continue;
                for (Path file : list(cards)) {
                    String name = file.getFileName().toString();
                    if (!name.endsWith(".png")) continue;
                    name = name.substring(0, name.length() - 4);
                    if (found.containsKey(name)) continue;
                    if (!name.matches("[a-z0-9_-]{1,64}")) {
                        problems.add("card " + name + ": names use a-z 0-9 - _");
                        continue;
                    }
                    BufferedImage im = ImageIO.read(file.toFile());
                    if (im == null || im.getWidth() > SIZE || im.getHeight() > SIZE) {
                        problems.add("card " + name + ": must be a PNG of at most " + SIZE + " x " + SIZE);
                        continue;
                    }
                    Art art = new Art(Key.key("ui", "card/" + name), im.getWidth(), im.getHeight(), opaqueWidth(im) + 1);
                    String font = "assets/ui/font/card/" + name + ".json";
                    Path target = ours.resolve(font);
                    Files.createDirectories(target.getParent());
                    Files.writeString(target, "{\"providers\":[{\"type\":\"bitmap\",\"file\":\"" + namespace.getFileName() + ":cards/" + name
                            + ".png\",\"height\":" + art.height + ",\"ascent\":" + art.ascent() + ",\"chars\":[\"" + CHARACTER + "\"]}]}\n");
                    if (packed.test(font)) found.put(name, art);
                    else problems.add("card " + name + ": not in the server pack yet, run /nebuniru pack build");
                }
            }
        }
        arts = Map.copyOf(found);
        notes = List.copyOf(problems);
    }

    private static List<Path> list(Path folder) throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.sorted().toList();
        }
    }

    /** The client measures a glyph by its last column with something in it. */
    private static int opaqueWidth(BufferedImage im) {
        for (int x = im.getWidth() - 1; x >= 0; x--) {
            for (int y = 0; y < im.getHeight(); y++) if (im.getRGB(x, y) >>> 24 != 0) return x + 1;
        }
        return 0;
    }
}
