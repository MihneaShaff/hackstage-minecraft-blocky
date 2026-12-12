package ro.nibiru.events.cinematic;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/**
 * The cinematic's on-screen layer, drawn with display entities that only the viewer sees instead of the HUD (titles,
 * boss bars, action bar). So F1 hides the game's HUD (boss bars, points, hotbar, chat) while the cinematic's own
 * black bars, framed texts and fades stay. Every element is billboarded (parallel to the screen) and moved with the
 * camera each tick, at a fixed distance in front of it, using the same teleport smoothing as the camera.
 *
 * <p>Screen units: the visible half-height at distance 1 for the default 70 degree FOV is {@link #HALF_H}; layout
 * assumes 16:9. A larger FOV only makes the bars a bit thinner, never leaves a gap (they reach past the edges).
 */
final class Hud {

    static final double HALF_H = Math.tan(Math.toRadians(35)); // 0.700
    static final double HALF_W = HALF_H * 16 / 9;               // 1.245
    /** Half the height of the picture between the black bars (2.39:1 inside 16:9). */
    static final double INNER = HALF_H * (16.0 / 9) / 2.39;     // 0.521
    private static final double PX = 0.025;                     // a font pixel, in blocks, at scale 1

    private final Plugin plugin;
    private final Player viewer;
    private final List<Element> elements = new ArrayList<>();
    private final Element fade;
    private Element title;
    private Element subtitle;
    private Element panel;
    private Element chapter;
    private int teleportTicks;

    Hud(Plugin plugin, Player viewer, Location at, int smoothing, boolean letterbox) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.teleportTicks = smoothing;
        if (letterbox) {
            double h = 0.8;
            elements.add(bar(at, INNER + h / 2, h));
            elements.add(bar(at, -INNER - h / 2, h));
        }
        fade = text(at, " ", 0, 0, 0.6, 60, 0xFF000000, false);
        fade.offsetY = -18; // a 60x scaled space is about 36 blocks tall at the origin's bottom edge: centre it
        fade.alpha = 1; // start from black
        fade.apply();
    }

    // ------------------------------------------------------------------ content

    void title(Component text, Component sub, long now, double fadeIn, double stay, double fadeOut) {
        remove(title);
        remove(subtitle);
        title = text(viewerLocation(), "", 0, 0.03, 1.0, 0.5, 0, true);
        title.text = text;
        title.timed(now, fadeIn, stay, fadeOut);
        subtitle = text(viewerLocation(), "", 0, -0.075, 1.0, 0.2, 0, true);
        subtitle.text = sub;
        subtitle.timed(now, fadeIn, stay, fadeOut);
    }

    /** A framed text box at the bottom left (or right) of the picture, above the bar. */
    void panel(Component text, long now, double seconds, boolean right) {
        remove(panel);
        double scale = 0.16;
        int lineWidth = 250;
        double width = (Math.min(lineWidth, Measure.width(plain(text))) + 6) * PX * scale;
        double x = right ? HALF_W - 0.08 - width / 2 : -HALF_W + 0.08 + width / 2;
        panel = text(viewerLocation(), "", x, -INNER + 0.05, 1.0, scale, 0xC8140A2A, true);
        panel.lineWidth = lineWidth;
        panel.left = true;
        panel.text = Component.text(" ").append(text).append(Component.text(" "));
        panel.timed(now, 0.35, Math.max(0.5, seconds - 0.7), 0.35);
    }

    /** The small chapter tag at the top left, under the bar. Stays until the next chapter. */
    void chapter(Component text, long now) {
        remove(chapter);
        if (text == null) {
            return;
        }
        double scale = 0.13;
        double width = (Measure.width(plain(text)) + 6) * PX * scale;
        chapter = text(viewerLocation(), "", -HALF_W + 0.08 + width / 2, INNER - 0.05 - 10 * PX * scale, 1.0, scale,
                0x80140A2A, true);
        chapter.text = text;
        chapter.timed(now, 0.5, 1e9, 0.5);
    }

    /** 0 = clear, 1 = black. */
    void black(double alpha) {
        fade.alpha = Math.max(0, Math.min(1, alpha));
    }

    void teleportTicks(int ticks) {
        teleportTicks = ticks;
        for (Element e : elements) {
            e.display.setTeleportDuration(ticks);
        }
    }

    // ------------------------------------------------------------------ per tick

    void tick(CameraTrack.Pose pose, World world, long now) {
        double yaw = Math.toRadians(pose.yaw());
        double pitch = Math.toRadians(pose.pitch());
        double[] f = {-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch)};
        double[] r = {-Math.cos(yaw), 0, -Math.sin(yaw)};
        double[] u = {r[1] * f[2] - r[2] * f[1], r[2] * f[0] - r[0] * f[2], r[0] * f[1] - r[1] * f[0]};
        for (Element e : List.copyOf(elements)) {
            if (e.until > 0 && now > e.until) {
                remove(e);
                continue;
            }
            e.animate(now);
            double d = e.distance;
            double x = pose.x() + f[0] * d + r[0] * e.x * d + u[0] * (e.y + e.offsetY) * d;
            double y = pose.y() + f[1] * d + r[1] * e.x * d + u[1] * (e.y + e.offsetY) * d;
            double z = pose.z() + f[2] * d + r[2] * e.x * d + u[2] * (e.y + e.offsetY) * d;
            if (e.display.isValid()) {
                e.display.teleport(new Location(world, x, y, z, pose.yaw(), pose.pitch()));
            }
        }
    }

    void remove() {
        for (Element e : elements) {
            e.display.remove();
        }
        elements.clear();
    }

    // ------------------------------------------------------------------ elements

    private Location viewerLocation() {
        return fade.display.getLocation();
    }

    private void remove(Element e) {
        if (e != null) {
            e.display.remove();
            elements.remove(e);
        }
    }

    private Element bar(Location at, double y, double height) {
        BlockDisplay d = at.getWorld().spawn(at, BlockDisplay.class, b -> {
            b.setBlock(Material.BLACK_CONCRETE.createBlockData());
            b.setBrightness(new Display.Brightness(0, 0));
            prepare(b);
            double w = HALF_W * 2 + 4;
            b.setTransformation(new Transformation(new Vector3f((float) (-w / 2), (float) (-height / 2), 0),
                    new Quaternionf(), new Vector3f((float) w, (float) height, 0.001f), new Quaternionf()));
        });
        Element e = new Element(d, 0, y, 1.0);
        elements.add(e);
        return e;
    }

    private Element text(Location at, String text, double x, double y, double distance, double scale, int argb,
                         boolean shadow) {
        TextDisplay d = at.getWorld().spawn(at, TextDisplay.class, t -> {
            t.text(Component.text(text));
            t.setDefaultBackground(false);
            t.setBackgroundColor(Color.fromARGB(argb));
            t.setShadowed(shadow);
            t.setSeeThrough(false);
            t.setBrightness(new Display.Brightness(15, 15));
            t.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                    new Vector3f((float) scale, (float) scale, (float) scale), new Quaternionf()));
            prepare(t);
        });
        Element e = new Element(d, x, y, distance);
        e.argb = argb;
        elements.add(e);
        return e;
    }

    private void prepare(Display d) {
        d.setBillboard(Display.Billboard.CENTER);
        d.setVisibleByDefault(false);
        d.setPersistent(false);
        d.setTeleportDuration(teleportTicks);
        d.setViewRange(4f);
        Props.tag(d, Actors.OWNER);
        viewer.showEntity(plugin, d);
    }

    private static String plain(Component c) {
        return PlainTextComponentSerializer.plainText().serialize(c);
    }

    /** One display in front of the camera, with an optional fade in, hold and fade out. */
    private static final class Element {
        final Display display;
        final double x;
        final double y;
        final double distance;
        double offsetY;
        Component text;
        int lineWidth;
        boolean left;
        int argb;
        double alpha = 1;
        long start;
        double fadeIn;
        double stay;
        double fadeOut;
        long until;
        private boolean timed;
        private int lastOpacity = -1;

        Element(Display display, double x, double y, double distance) {
            this.display = display;
            this.x = x;
            this.y = y;
            this.distance = distance;
        }

        void timed(long now, double fadeIn, double stay, double fadeOut) {
            this.timed = true;
            this.start = now;
            this.fadeIn = fadeIn;
            this.stay = stay;
            this.fadeOut = fadeOut;
            this.until = stay >= 1e8 ? 0 : now + (long) ((fadeIn + stay + fadeOut) * 1000);
            if (display instanceof TextDisplay t) {
                if (lineWidth > 0) t.setLineWidth(lineWidth);
                if (left) t.setAlignment(TextDisplay.TextAlignment.LEFT);
                t.text(text);
            }
            alpha = 0;
            apply();
        }

        void animate(long now) {
            if (timed) {
                double t = (now - start) / 1000.0;
                double total = fadeIn + stay + fadeOut;
                alpha = t < fadeIn ? t / Math.max(0.001, fadeIn)
                        : (stay < 1e8 && t > fadeIn + stay) ? Math.max(0, (total - t) / Math.max(0.001, fadeOut)) : 1;
            }
            apply();
        }

        void apply() {
            if (!(display instanceof TextDisplay t)) {
                return;
            }
            int opacity = (int) Math.round(Math.max(0, Math.min(1, alpha)) * 255);
            if (opacity == lastOpacity) {
                return;
            }
            lastOpacity = opacity;
            // Alpha below 4 is drawn fully opaque by the font renderer: hide the text instead.
            t.setTextOpacity((byte) Math.max(4, opacity));
            if (text != null) t.text(opacity < 8 ? Component.empty() : text);
            int bgAlpha = (int) Math.round(((argb >>> 24) & 0xFF) * Math.max(0, Math.min(1, alpha)));
            t.setBackgroundColor(Color.fromARGB((bgAlpha << 24) | (argb & 0xFFFFFF)));
        }
    }

    /** Approximate pixel widths of the default Minecraft font, enough to place a box next to the screen edge. */
    static final class Measure {
        private Measure() {
        }

        /** The widest line, in font pixels. */
        static int width(String s) {
            int best = 0;
            for (String line : s.split("\n", -1)) {
                best = Math.max(best, line(line));
            }
            return best;
        }

        private static int line(String s) {
            int w = 0;
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                w += switch (c) {
                    case 'i', '!', '.', ',', ':', ';', '|', '\'' -> 2;
                    case 'l', '`' -> 3;
                    case 't', 'I', ' ', '[', ']' -> 4;
                    case 'f', 'k', '"', '(', ')', '*', '<', '>', '{', '}' -> 5;
                    case '@', '~' -> 7;
                    default -> 6;
                };
            }
            return w;
        }
    }
}
