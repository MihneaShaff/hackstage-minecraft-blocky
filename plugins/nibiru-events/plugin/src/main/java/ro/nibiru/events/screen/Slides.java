package ro.nibiru.events.screen;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import javax.imageio.ImageIO;

/**
 * What a screen can show. A slide is a type plus parameters (straight from screens.yml) and a duration.
 * Drawing is plain Java2D on a {@link BufferedImage} the size of the whole screen (128 pixels per block), so it can
 * run off the main thread and be tested without a server. Types: docs/SCREENS.md.
 */
public final class Slides {

    /** One entry of a playlist. {@code params} are the raw YAML values. */
    public record Slide(String type, Map<String, Object> params, Duration duration) {

        public String string(String key, String fallback) {
            Object value = params.get(key);
            return value == null ? fallback : String.valueOf(value);
        }

        public double number(String key, double fallback) {
            Object value = params.get(key);
            if (value instanceof Number n) {
                return n.doubleValue();
            }
            try {
                return value == null ? fallback : Double.parseDouble(String.valueOf(value));
            } catch (NumberFormatException e) {
                return fallback;
            }
        }

        /** Animated slides are redrawn at the screen's fps; the others once per appearance. */
        public boolean animated() {
            return type.equals("now-playing") || type.equals("next-stage") || type.equals("frames")
                    || type.equals("clock") || type.equals("pulse");
        }
    }

    /** Things a slide may need from the rest of the plugin. */
    public interface Context {
        /** A brand's display name and colour ({@code #RRGGBB}), if it exists. */
        Optional<String[]> brand(String brandId);

        /** The next scheduled event: name and start time; empty when nothing is scheduled. */
        Optional<Map.Entry<String, Instant>> nextEvent();

        default boolean betweenSets() { return false; }

        default String nowPlaying() { return "ARENA A"; }

        default Optional<Map.Entry<String, Instant>> nextStage() { return nextEvent(); }

        Instant now();

        ZoneId zone();

        /** The folder with screen images (plugins/NibiruEvents/screens/). */
        File assets();
    }

    private final Map<String, BufferedImage> images = new HashMap<>();
    private final Function<File, BufferedImage> loader;

    public Slides() {
        this(file -> {
            try {
                return ImageIO.read(file);
            } catch (IOException e) {
                return null;
            }
        });
    }

    /** With a custom image loader (tests). */
    public Slides(Function<File, BufferedImage> loader) {
        this.loader = loader;
    }

    public void clearCache() {
        images.clear();
    }

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

    /** Resolve once per sample so unchanged live text needs no pixel or tile work. */
    static String liveText(Slide slide, Context ctx) {
        return switch (slide.type()) {
            case "clock" -> slide.string("label", "NEBUNIRU") + "\n" + CLOCK.format(ctx.now().atZone(ctx.zone()));
            case "now-playing" -> ctx.nowPlaying();
            case "next-event", "next-stage" -> {
                var next = slide.type().equals("next-stage") ? ctx.nextStage() : ctx.nextEvent();
                yield next.map(e -> slide.string("title", "Urmeaza") + "\n" + e.getKey() + "\n"
                                + CLOCK.format(e.getValue().atZone(ctx.zone())))
                        .orElseGet(() -> {
                            String empty = slide.string("empty", "Ne vedem diseara");
                            // Existing installations keep their old screens.yml on upgrade.
                            return slide.type().equals("next-stage") && empty.equalsIgnoreCase("NEBUNIRU") ? "ARENA A" : empty;
                        });
            }
            default -> null;
        };
    }

    public void draw(Slide slide, BufferedImage canvas, long elapsedMs, Context ctx) {
        draw(slide, canvas, elapsedMs, ctx, liveText(slide, ctx));
    }

    void draw(Slide slide, BufferedImage canvas, long elapsedMs, Context ctx, String live) {
        int bg = color(slide.string("background", "#120a1f"));
        fill(canvas, bg);
        switch (slide.type()) {
            case "text" -> text(canvas, slide.string("text", ""), color(slide.string("color", "#f5f1ea")), 6);
            case "color" -> fill(canvas, color(slide.string("color", "#ffffff")));
            case "image" -> image(slide, canvas, ctx, 0);
            case "frames" -> {
                int fps = Math.max(1, (int) slide.number("fps", 2));
                image(slide, canvas, ctx, (int) (elapsedMs * fps / 1000));
            }
            case "picture" -> { // drawn by another plugin (ScreenBoard.show), never from YAML
                if (slide.params().get("picture") instanceof BufferedImage picture) blitFit(canvas, picture);
            }
            case "brand" -> brand(slide, canvas, ctx);
            case "clock" -> text(canvas, live, color(slide.string("color", "#ffd05a")), 28);
            case "now-playing" -> text(canvas, live, color(slide.string("color", "#ff5fb0")), 22);
            case "next-stage" -> text(canvas, live, color(slide.string("color", "#43e0ff")), 20);
            case "next-event" -> text(canvas, live, color(slide.string("color", "#43e0ff")), 6);
            case "pulse" -> {
                // A colour that breathes: good as a stand-by picture between slides.
                double phase = (elapsedMs % 2000) / 2000.0;
                double k = 0.35 + 0.65 * (0.5 + 0.5 * Math.cos(phase * 2 * Math.PI));
                fill(canvas, scale(color(slide.string("color", "#8a3ffc")), k));
                String label = slide.string("text", "");
                if (!label.isEmpty()) {
                    text(canvas, label, 0xFFF5F1EA, 6);
                }
            }
            default -> text(canvas, "? " + slide.type(), 0xFFFF5FB0, 4);
        }
    }

    private void brand(Slide slide, BufferedImage canvas, Context ctx) {
        String id = slide.string("brand", "");
        Optional<String[]> brand = ctx.brand(id);
        String name = brand.map(b -> b[0]).orElse(id);
        int accent = brand.map(b -> color(b[1])).orElse(0xFFFF5FB0);
        fill(canvas, scale(accent, 0.22));
        // A border in the brand colour, two pixels per block wide, like an LED frame.
        int border = Math.max(2, canvas.getWidth() / 64);
        for (int y = 0; y < canvas.getHeight(); y++) {
            for (int x = 0; x < canvas.getWidth(); x++) {
                if (x < border || y < border || x >= canvas.getWidth() - border || y >= canvas.getHeight() - border) {
                    canvas.setRGB(x, y, accent);
                }
            }
        }
        File logo = new File(ctx.assets(), "brands/" + id + ".png");
        BufferedImage logoImage = logo.isFile() ? cached(logo) : null;
        String tagline = slide.string("tagline", "");
        if (logoImage != null) {
            int w = canvas.getWidth() - 2 * border;
            int h = canvas.getHeight() - 2 * border;
            BufferedImage panel = canvas.getSubimage(border, border, w, h);
            int[] inks = {scale(accent, 0.12), scale(accent, 0.17), scale(accent, 0.22), scale(accent, 0.27)};
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    panel.setRGB(x, y, inks[((x + y / 2) / 32) % inks.length]);
                }
            }
            int badge = w * 2 / 5;
            blitFit(panel.getSubimage(0, 0, badge, h), logoImage);
            int split = tagline.isEmpty() ? h : h * 3 / 5;
            PixelFont.drawCentered(panel.getSubimage(badge, 0, w - badge, split), name, accent, 0xFF211637, 10);
            if (!tagline.isEmpty()) {
                BufferedImage strip = panel.getSubimage(badge, split, w - badge, h - split);
                fill(strip, 0xFF211637);
                PixelFont.drawCentered(strip, tagline, 0xFFF5F1EA, 0, 6);
            }
        } else {
            String body = tagline.isEmpty() ? name : name + "\n" + tagline;
            BufferedImage inner = canvas.getSubimage(border, border, canvas.getWidth() - 2 * border, canvas.getHeight() - 2 * border);
            PixelFont.drawCentered(inner, body, accent, 0xFF000000 | scale(accent, 0.1), 8);
        }
    }

    private void image(Slide slide, BufferedImage canvas, Context ctx, int frame) {
        String file = slide.string("file", "");
        BufferedImage source = file.isEmpty() ? null : cached(new File(ctx.assets(), file));
        if (source == null) {
            text(canvas, "lipseste\n" + file, 0xFFFF5FB0, 3);
            return;
        }
        int frames = Math.max(1, (int) slide.number("frames", 1));
        if (frames > 1) {
            int frameHeight = source.getHeight() / frames;
            source = source.getSubimage(0, (frame % frames) * frameHeight, source.getWidth(), frameHeight);
        }
        blitFit(canvas, source);
    }

    private BufferedImage cached(File file) {
        return images.computeIfAbsent(file.getAbsolutePath(), path -> loader.apply(file));
    }

    private static void text(BufferedImage canvas, String text, int argb, int maxScale) {
        PixelFont.drawCentered(canvas, text, argb, 0xFF000000 | scale(argb, 0.25), maxScale);
    }

    /** Nearest-neighbour scaling, keeping the aspect ratio, centred: pixel art stays crisp. */
    static void blitFit(BufferedImage target, BufferedImage source) {
        double k = Math.min(target.getWidth() / (double) source.getWidth(), target.getHeight() / (double) source.getHeight());
        if (k >= 1) {
            k = Math.floor(k);
        }
        int w = Math.max(1, (int) (source.getWidth() * k));
        int h = Math.max(1, (int) (source.getHeight() * k));
        int ox = (target.getWidth() - w) / 2;
        int oy = (target.getHeight() - h) / 2;
        for (int y = 0; y < h; y++) {
            int sy = Math.min(source.getHeight() - 1, (int) (y / k));
            for (int x = 0; x < w; x++) {
                int sx = Math.min(source.getWidth() - 1, (int) (x / k));
                int argb = source.getRGB(sx, sy);
                if ((argb >>> 24) >= 128) {
                    target.setRGB(ox + x, oy + y, argb | 0xFF000000);
                }
            }
        }
    }

    static void fill(BufferedImage canvas, int argb) {
        int[] row = new int[canvas.getWidth()];
        java.util.Arrays.fill(row, argb);
        for (int y = 0; y < canvas.getHeight(); y++) {
            canvas.setRGB(0, y, row.length, 1, row, 0, row.length);
        }
    }

    /** {@code #RRGGBB} (or {@code RRGGBB}) to opaque ARGB; bad values become white. */
    public static int color(String hex) {
        String h = hex == null ? "" : hex.trim().replace("#", "");
        try {
            return 0xFF000000 | Integer.parseInt(h, 16);
        } catch (NumberFormatException e) {
            return 0xFFFFFFFF;
        }
    }

    static int scale(int argb, double k) {
        int r = (int) Math.min(255, ((argb >> 16) & 0xFF) * k);
        int g = (int) Math.min(255, ((argb >> 8) & 0xFF) * k);
        int b = (int) Math.min(255, (argb & 0xFF) * k);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
