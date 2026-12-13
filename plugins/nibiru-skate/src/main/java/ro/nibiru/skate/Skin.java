package ro.nibiru.skate;

import org.bukkit.Color;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * A player skin cut into body parts. Each part is an item model with one small square per skin pixel, coloured by the
 * item's {@code custom_model_data}: any skin works, also a visitor's own, without a shader and without rebuilding the pack.
 */
final class Skin {

    /** w, h, d in pixels; u, v of the part and of its outer layer; the rows used of a limb. */
    private enum Cut {
        TORSO("torso", 8, 12, 4, 16, 16, 16, 32, 0), HEAD("head", 8, 8, 8, 0, 0, 32, 0, 0),
        ARM_L("arm", 4, 12, 4, 32, 48, 48, 48, 0), ARM_R("arm", 4, 12, 4, 40, 16, 40, 32, 0),
        THIGH_L("leg", 4, 6, 4, 16, 48, 0, 48, 0), SHIN_L("leg", 4, 6, 4, 16, 48, 0, 48, 6),
        THIGH_R("leg", 4, 6, 4, 0, 16, 0, 32, 0), SHIN_R("leg", 4, 6, 4, 0, 16, 0, 32, 6);

        final String model;
        final int w, h, d, u, v, u2, v2, row;

        Cut(String model, int w, int h, int d, int u, int v, int u2, int v2, int row) {
            this.model = model;
            this.w = w;
            this.h = h;
            this.d = d;
            this.u = u;
            this.v = v;
            this.u2 = u2;
            this.v2 = v2;
            this.row = row;
        }
    }

    private static final int INK = 0x2a1548, MINT = 0x43e0ff, MANGO = 0xf5b014;

    private final List<List<Color>> parts = new ArrayList<>();

    Skin(BufferedImage image, boolean slim, boolean pads) {
        boolean old = image.getHeight() < 64;
        for (Cut c : Cut.values()) {
            // Skins from before 2014 have one arm and one leg for both sides, and no outer layer but the hat.
            Cut from = old && c == Cut.ARM_L ? Cut.ARM_R : old && c == Cut.THIGH_L ? Cut.THIGH_R : old && c == Cut.SHIN_L ? Cut.SHIN_R : c;
            int width = slim && c.model.equals("arm") ? 3 : c.w;
            List<Color> colors = new ArrayList<>();
            squares(c.w, c.h, c.d, (face, i, j, x, y, z) -> {
                boolean cap = face >= 4, sideways = face == 2 || face == 3;
                int column = sideways ? i : i * width / c.w;
                int du = switch (face) {
                    case 0, 4 -> c.d;
                    case 1 -> 2 * c.d + width;
                    case 2, 5 -> c.d + width;
                    default -> 0;
                } + column;
                int dv = cap ? j : c.d + from.row + j;
                int rgb = image.getRGB(from.u + du, from.v + dv);
                if (!old || c == Cut.HEAD) {
                    int over = image.getRGB(from.u2 + du, from.v2 + dv);
                    if (over >>> 24 > 127) rgb = over;
                }
                if (pads && !cap && c.model.equals("leg") && face != 1) {
                    int below = c.row + j - 4; // the knee: four rows around the joint
                    if (below >= 0 && below < 5) rgb = face == 0 && below > 0 && below < 4 ? (below == 2 && (i == 1 || i == 2) ? MANGO : MINT) : INK;
                }
                colors.add(Color.fromRGB(rgb & 0xffffff));
            });
            parts.add(colors);
        }
    }

    /** Colours for one of the body parts of {@link Pose}. */
    List<Color> colors(int part) {
        return parts.get(part - Pose.TORSO);
    }

    static String model(int part) {
        return Cut.values()[part - Pose.TORSO].model;
    }

    static BufferedImage bundled(String name) {
        try (InputStream in = Objects.requireNonNull(Skin.class.getResourceAsStream("/skins/" + name + ".png"), name)) {
            return ImageIO.read(in);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Off the main thread. */
    static BufferedImage download(URI url) throws IOException {
        var connection = URI.create(url.toString().replace("http://", "https://")).toURL().openConnection();
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(5000);
        try (InputStream in = connection.getInputStream()) {
            BufferedImage image = ImageIO.read(in);
            if (image == null || image.getWidth() != 64 || image.getHeight() != 64 && image.getHeight() != 32) throw new IOException("Not a skin: " + url);
            return image;
        }
    }

    private interface Square {
        /** Faces: 0 front (+z), 1 back, 2 left (+x), 3 right, 4 top, 5 bottom. i runs right, j down, as seen from outside. */
        void at(int face, int i, int j, int x, int y, int z);
    }

    private static void squares(int w, int h, int d, Square use) {
        for (int face = 0; face < 6; face++) {
            int columns = face == 2 || face == 3 ? d : w, rows = face >= 4 ? d : h;
            for (int j = 0; j < rows; j++) {
                for (int i = 0; i < columns; i++) {
                    switch (face) {
                        case 0 -> use.at(face, i, j, i, h - 1 - j, d);
                        case 1 -> use.at(face, i, j, w - 1 - i, h - 1 - j, 0);
                        case 2 -> use.at(face, i, j, w, h - 1 - j, d - 1 - i);
                        case 3 -> use.at(face, i, j, 0, h - 1 - j, i);
                        case 4 -> use.at(face, i, j, i, h, j);
                        default -> use.at(face, i, j, i, 0, j);
                    }
                }
            }
        }
    }

    /** Writes the four part models into a pack folder for {@code ResourcePackService#contribute}. */
    static void writePack(Path root) throws IOException {
        Path assets = root.resolve("assets/skate");
        Files.createDirectories(assets.resolve("textures/item/limb"));
        Files.createDirectories(assets.resolve("models/item/limb"));
        Files.createDirectories(assets.resolve("items/limb"));
        BufferedImage white = new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < 256; i++) white.setRGB(i % 16, i / 16, 0xffffff);
        ImageIO.write(white, "png", assets.resolve("textures/item/limb/white.png").toFile());
        for (Cut c : List.of(Cut.TORSO, Cut.HEAD, Cut.ARM_L, Cut.THIGH_L)) {
            StringBuilder model = new StringBuilder("{\"textures\":{\"w\":\"skate:item/limb/white\",\"particle\":\"#w\"},\"elements\":[");
            StringBuilder item = new StringBuilder("{\"model\":{\"type\":\"minecraft:model\",\"model\":\"skate:item/limb/" + c.model + "\",\"tints\":[");
            String[] names = {"south", "north", "east", "west", "up", "down"};
            int[] n = {0};
            double ox = 8 - c.w / 2.0, oy = 8 - c.h / 2.0, oz = 8 - c.d / 2.0;
            squares(c.w, c.h, c.d, (face, i, j, x, y, z) -> {
                String comma = n[0] == 0 ? "" : ",";
                int lx = face == 2 || face == 3 ? 0 : 1, ly = face >= 4 ? 0 : 1, lz = face < 2 ? 0 : 1;
                model.append(comma).append("{\"from\":[").append(ox + x).append(',').append(oy + y).append(',').append(oz + z)
                        .append("],\"to\":[").append(ox + x + lx).append(',').append(oy + y + ly).append(',').append(oz + z + lz)
                        .append("],\"faces\":{\"").append(names[face]).append("\":{\"texture\":\"#w\",\"uv\":[4,4,12,12],\"tintindex\":").append(n[0]).append("}}}");
                item.append(comma).append("{\"type\":\"minecraft:custom_model_data\",\"index\":").append(n[0]).append(",\"default\":16777215}");
                n[0]++;
            });
            Files.writeString(assets.resolve("models/item/limb/" + c.model + ".json"), model.append("]}"));
            Files.writeString(assets.resolve("items/limb/" + c.model + ".json"), item.append("]}}"));
        }
    }
}
