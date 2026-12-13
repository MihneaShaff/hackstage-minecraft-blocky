package ro.nibiru.events.cinematic;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import ro.nibiru.events.util.Text;

/**
 * The cinematic's on-screen layer, drawn in the game's own HUD with the resource pack's {@code nibiru:cine*} fonts,
 * so it is glued to the screen and can never shake (the earlier version used display entities in the world, which the
 * client moved a little out of step with the camera).
 *
 * <ul>
 *   <li><b>Top black bar, chapter tag, fades</b>: the name of a boss bar only the viewer sees. A boss bar's text line
 *   starts 3 px from the top of the screen; glyphs with their own ascent draw the bar (44 px from the top edge), the
 *   chapter centred inside it, and a full-screen black glyph in five opacities for fades.</li>
 *   <li><b>Bottom black bar and info texts</b>: the action bar, re-sent every tick. Its line starts 72 px above the
 *   bottom; glyphs pushed down draw the bar (the bottom 44 px) and up to three text lines inside it, left or right,
 *   with a pink accent.</li>
 *   <li><b>Titles</b>: the vanilla title (the subtitle line, twice the normal size, in the middle of the screen); a
 *   title's second line is shown as a caption in the bottom bar.</li>
 * </ul>
 *
 * Every piece is followed by negative space so the whole line has zero width, which keeps it anchored at the centre
 * of the screen. F1 hides the HUD, so the cinematic is recorded <b>without</b> F1; the viewer's other boss bars are
 * hidden for the duration and shown again at the end. Positions assume the side texts start 206 GUI px from the
 * centre, which fits every GUI scale at 1920x1080 and 2560x1440.
 */
final class Hud {

    private static final Key CINE = Key.key("nibiru", "cine");
    private static final Key TOP = Key.key("nibiru", "cine_top");
    /** Advance of each character from 0x20 to 0x7E in vanilla's ascii.png, as digits ('0' + advance). */
    private static final String ADVANCE =
            "42466662444626266666666666225656766666666466666666666666666464663666665662653666666646666664247";
    private static final int SIDE = 206;
    private static final int TOP_BAR = 1408;    // width of one top-bar glyph (advance + 1)
    private static final int BOTTOM_BAR = 1536; // width of one bottom-bar glyph
    private static final int FADE = 1024;       // width of one fade glyph

    private final Player viewer;
    private final BossBar bar = BossBar.bossBar(Component.empty(), 0f, BossBar.Color.YELLOW, BossBar.Overlay.PROGRESS);
    private final Set<BossBar> hidden = new LinkedHashSet<>();
    private Component chapter;
    private int chapterWidth;
    private List<Line> panel = List.of();
    private boolean panelRight;
    private long panelUntil;
    private List<Line> caption = List.of();
    private long captionFrom;
    private long captionUntil;
    private double black = 1;
    private Component lastName;

    private record Line(Component text, int width) {
    }

    Hud(Plugin plugin, Player viewer, Entity camera, boolean letterbox) {
        this.viewer = viewer;
        viewer.showBossBar(bar);
        tick(null, null, 0);
    }

    /** Nothing rides the camera any more. */
    void mount(Entity camera) {
    }

    // ------------------------------------------------------------------ content

    void title(String title, String sub, long now, double fadeIn, double stay, double fadeOut) {
        Component t = Text.mm(clean(title).replace("<b>", "").replace("</b>", ""), viewer);
        viewer.showTitle(Title.title(Component.empty(), t,
                Title.Times.times(ms(fadeIn), ms(stay), ms(fadeOut))));
        caption = sub == null || sub.isBlank() ? List.of() : lines(sub);
        captionFrom = now + (long) (fadeIn * 1000);
        captionUntil = now + (long) ((fadeIn + stay) * 1000);
    }

    /** Up to three lines in the bottom bar, at the left (or right) of the picture. */
    void panel(String text, long now, double seconds, boolean right) {
        panel = lines(text);
        panelRight = right;
        panelUntil = now + (long) (seconds * 1000);
    }

    /** The chapter tag, centred in the top bar. Stays until the next chapter. */
    void chapter(String text, long now) {
        if (text == null || text.isBlank()) {
            chapter = null;
            return;
        }
        Line l = line(text, TOP);
        chapter = l.text();
        chapterWidth = l.width();
    }

    /** 0 = clear, 1 = black. */
    void black(double alpha) {
        black = Math.max(0, Math.min(1, alpha));
    }

    void teleportTicks(int ticks) {
    }

    // ------------------------------------------------------------------ per tick

    void tick(CameraTrack.Pose pose, World world, long now) {
        for (BossBar other : List.copyOf(collect(viewer.activeBossBars()))) {
            if (other != bar) {
                hidden.add(other);
                viewer.hideBossBar(other);
            }
        }
        // Top: bar, chapter, fade.
        TextComponent.Builder top = Component.text();
        top.append(space(-TOP_BAR)).append(glyph('')).append(space(-1)).append(glyph(''))
                .append(space(-TOP_BAR - 1));
        if (chapter != null) {
            int half = chapterWidth / 2;
            top.append(space(-half)).append(chapter).append(space(half - chapterWidth));
        }
        int level = (int) Math.round(black * 5);
        if (level > 0) {
            char g = (char) (0xE210 + level);
            top.append(space(-FADE)).append(glyph(g)).append(space(-1)).append(glyph(g)).append(space(-FADE - 1));
        }
        Component name = top.build();
        if (!name.equals(lastName)) {
            bar.name(name);
            lastName = name;
        }
        // Bottom: bar and texts.
        TextComponent.Builder bottom = Component.text();
        bottom.append(space(-BOTTOM_BAR)).append(glyph('')).append(space(-1)).append(glyph(''))
                .append(space(-BOTTOM_BAR - 1));
        if (black < 0.5) {
            if (now < panelUntil && !panel.isEmpty()) {
                texts(bottom, panel, panelRight ? 1 : -1);
            } else if (now >= captionFrom && now < captionUntil && !caption.isEmpty()) {
                texts(bottom, caption, 0);
            }
        }
        viewer.sendActionBar(bottom.build());
    }

    /** side: -1 left, 0 centred, 1 right. */
    private void texts(TextComponent.Builder b, List<Line> lines, int side) {
        int n = Math.min(3, lines.size());
        int top = switch (n) {
            case 1 -> 46;
            case 2 -> 41;
            default -> 36;
        };
        if (side != 0) {
            int ax = side < 0 ? -SIDE - 7 : SIDE + 4;
            b.append(space(ax)).append(glyph((char) (0xE220 + n))).append(space(-ax - 3));
        }
        for (int i = 0; i < n; i++) {
            Line l = lines.get(i);
            Component text = Component.text().font(Key.key("nibiru", "cine_d" + (top + 10 * i))).append(l.text()).build();
            int x = side < 0 ? -SIDE : side > 0 ? SIDE - l.width() : -l.width() / 2;
            b.append(space(x)).append(text).append(space(-x - l.width()));
        }
    }

    void remove() {
        viewer.hideBossBar(bar);
        viewer.clearTitle();
        viewer.sendActionBar(Component.empty());
        for (BossBar other : hidden) {
            viewer.showBossBar(other);
        }
        hidden.clear();
    }

    // ------------------------------------------------------------------ helpers

    private List<Line> lines(String text) {
        List<Line> out = new ArrayList<>();
        for (String part : clean(text).split("<newline>|<br>|\n")) {
            out.add(line(part, null));
        }
        return out;
    }

    private Line line(String mini, Key font) {
        Component c = Text.mm(clean(mini).replace("<b>", "").replace("</b>", ""), viewer);
        int w = width(PlainTextComponentSerializer.plainText().serialize(c));
        if (font != null) {
            c = Component.text().font(font).append(c).build();
        }
        return new Line(c, w);
    }

    /** Only characters the ascii font has. */
    private static String clean(String s) {
        return s.replace('•', '-').replace('—', '-').replace('–', '-').replace('’', '\'')
                .replace('„', '"').replace('”', '"');
    }

    static int width(String s) {
        int w = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            w += c >= 0x20 && c < 0x7F ? ADVANCE.charAt(c - 0x20) - '0' : 6;
        }
        return w;
    }

    private static Component glyph(char c) {
        return Component.text(String.valueOf(c)).font(CINE).color(NamedTextColor.WHITE).shadowColor(ShadowColor.none());
    }

    /** Horizontal space from the {@code nibiru:cine} font (powers of two, both ways). */
    static Component space(int px) {
        StringBuilder sb = new StringBuilder();
        int v = Math.abs(px);
        int base = px < 0 ? 0xE120 : 0xE100;
        for (int k = 11; k >= 0; k--) {
            while (v >= 1 << k) {
                sb.append((char) (base + k));
                v -= 1 << k;
            }
        }
        return Component.text(sb.toString()).font(CINE);
    }

    private static Duration ms(double seconds) {
        return Duration.ofMillis(Math.round(seconds * 1000));
    }

    private static <T> List<T> collect(Iterable<? extends T> it) {
        List<T> out = new ArrayList<>();
        it.forEach(out::add);
        return out;
    }
}
