package ro.nibiru.events.points;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * The panel in the top-left corner of the screen: NEBUNIRU logo, the player's points and how many players are online.
 *
 * <p>Vanilla has no free HUD slot in a corner, so the panel is the name of a personal boss bar (docs/HUD.md):
 * <ul>
 *   <li>the line has zero width (each piece is followed by negative space of the {@code nibiru:hud} font), so the game
 *       starts it exactly at the middle of the screen, whatever the GUI scale or window size;</li>
 *   <li>the pack's text shader ({@code core/text.vsh}, NibiruUI) moves every glyph whose colour is a HUD colour (each
 *       channel 3 modulo 8) and that sits in the top boss bar row, from the middle to {@link #MARGIN} GUI px from the
 *       left edge;</li>
 *   <li>the bar itself is invisible: the pack makes the WHITE boss bar sprites transparent. Only this panel uses WHITE.</li>
 * </ul>
 * The bar stays the first boss bar so nothing else is drawn in its row. While a full-screen menu (player metadata
 * {@value #COVER_KEY}, set by NibiruUI) or a cinematic covers the screen, the name is blanked instead of hiding the
 * bar, so the bar keeps its row. Players without the pack get a plain centred line.
 */
public final class PointsHud implements Listener {

    /** Player metadata that any plugin sets while it covers the whole screen (NibiruUI's full-screen menus). */
    public static final String COVER_KEY = "nebuniru.fullscreen";
    /** Distance from the left edge, in GUI px. Lives in the shader ({@code NB_HUD_LEFT}); here only for docs and tests. */
    static final int MARGIN = 4;

    private static final Key FONT = Key.key("nibiru", "hud");
    private static final Key DEFAULT_FONT = Key.key("minecraft", "default");
    /** Advance of each character from 0x20 to 0x7E in vanilla's ascii.png, as digits ('0' + advance). */
    private static final String ADVANCE =
            "42466662444626266666666666225656766666666466666666666666666464663666665662653666666646666664247";

    // Glyphs of nibiru:hud (resourcepack/assets/nibiru/font/hud.json, drawn by tools/make_hud_glyphs.py).
    private static final char COIN = '';
    private static final char LOGO = '';
    private static final char BAR = '';
    private static final char DOT = '';
    private static final char PLATE_LEFT = '';
    private static final char PLATE_RIGHT = '';
    private static final char PLATE_MID = '';   // +k: 2^k px wide, k = 0..7
    /** Advance of each glyph (bitmap width + 1). Must match the PNGs; HudLayoutTest checks it. */
    static final int LOGO_W = 48, BAR_W = 2, DOT_W = 6, COIN_W = 10, CAP_W = 3;

    // HUD colours: every channel is 3 modulo 8, which is what the shader looks for. Named colours never are.
    static final TextColor INK = TextColor.color(0xFBFBFB);
    static final TextColor GOLD = TextColor.color(0xFBD35B);
    static final TextColor LABEL = TextColor.color(0xB3B3B3);

    private static final int PAD = 4, GAP = 5;

    private final Plugin plugin;
    private final PointsService points;
    private final Predicate<Player> inCinematic;
    private final NamespacedKey offKey;
    private final Map<UUID, BossBar> bars = new HashMap<>();
    private final Map<UUID, Component> shown = new HashMap<>();
    private final Set<UUID> visible = new HashSet<>();
    private final Set<UUID> packLoaded = new HashSet<>();
    private final Set<UUID> covered = new HashSet<>();
    private final Set<UUID> wasInCinematic = new HashSet<>();
    private final BukkitTask watcher;

    private boolean enabled = true;
    private String onlineLabel = "online";

    public PointsHud(Plugin plugin, PointsService points, Predicate<Player> inCinematic) {
        this.plugin = plugin;
        this.points = points;
        this.inCinematic = inCinematic;
        this.offKey = new NamespacedKey(plugin, "points_hud_off");
        points.onChange(id -> {
            Player player = Bukkit.getPlayer(id);
            if (player != null) {
                Bukkit.getScheduler().runTask(plugin, () -> refresh(player));
            }
        });
        // Menus and cinematics open and close without telling us; a look every tick costs a few map lookups per player.
        watcher = Bukkit.getScheduler().runTaskTimer(plugin, this::watch, 1L, 1L);
    }

    /** The {@code points.hud} section of activations.yml. */
    public void load(ConfigurationSection settings) {
        enabled = settings == null || settings.getBoolean("enabled", true);
        onlineLabel = settings == null ? "online" : settings.getString("online-label", "online");
        Bukkit.getOnlinePlayers().forEach(this::refresh);
    }

    /** Shows, updates or hides the panel of one player. The bar object lives as long as the player is online. */
    public void refresh(Player player) {
        UUID id = player.getUniqueId();
        BossBar bar = bars.get(id);
        if (!enabled || isOff(player) || !player.isOnline()) {
            if (bar != null && visible.remove(id)) {
                player.hideBossBar(bar);
            }
            return;
        }
        Component text = covered.contains(id) ? Component.empty() : text(player);
        if (bar == null) {
            bar = BossBar.bossBar(text, 0f, BossBar.Color.WHITE, BossBar.Overlay.PROGRESS);
            bars.put(id, bar);
            shown.put(id, text);
        } else if (!text.equals(shown.get(id))) {
            bar.name(text);
            shown.put(id, text);
        }
        if (visible.add(id)) {
            showFirst(player, bar);
        }
    }

    /** Refreshes everybody (the online count changed). */
    public void refreshAll() {
        Bukkit.getOnlinePlayers().forEach(this::refresh);
    }

    public boolean isOff(Player player) {
        return player.getPersistentDataContainer().has(offKey, PersistentDataType.BYTE);
    }

    /** {@code /ne hud on|off}: the player's own choice, kept on the player. */
    public void setOff(Player player, boolean off) {
        if (off) {
            player.getPersistentDataContainer().set(offKey, PersistentDataType.BYTE, (byte) 1);
        } else {
            player.getPersistentDataContainer().remove(offKey);
        }
        refresh(player);
    }

    public void shutdown() {
        watcher.cancel();
        bars.forEach((id, bar) -> {
            Player player = Bukkit.getPlayer(id);
            if (player != null) {
                player.hideBossBar(bar);
            }
        });
        bars.clear();
        shown.clear();
        visible.clear();
    }

    // ------------------------------------------------------------------ covered screen, row order

    private void watch() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID id = player.getUniqueId();
            if (!bars.containsKey(id)) {
                continue;
            }
            boolean cinematic = inCinematic.test(player);
            boolean cover = cinematic || player.hasMetadata(COVER_KEY);
            if (cover != covered.contains(id)) {
                if (cover) {
                    covered.add(id);
                } else {
                    covered.remove(id);
                }
                refresh(player);
            }
            // A cinematic hides every boss bar and shows them again at its end, in any order: take row 1 back, or keep
            // the panel hidden if the player turned it off meanwhile.
            if (cinematic) {
                wasInCinematic.add(id);
            } else if (wasInCinematic.remove(id)) {
                BossBar bar = bars.get(id);
                if (visible.contains(id)) {
                    showFirst(player, bar);
                } else {
                    player.hideBossBar(bar);
                }
            }
        }
    }

    /**
     * Shows {@code bar} as the player's first boss bar: the game draws bars in the order they were added, and only
     * row 1 never meets the stage's bars, whatever the window width. Others are taken off and put back after it.
     */
    private static void showFirst(Player player, BossBar bar) {
        List<BossBar> others = new ArrayList<>();
        for (BossBar other : player.activeBossBars()) {
            if (other != bar) {
                others.add(other);
            }
        }
        others.forEach(player::hideBossBar);
        player.hideBossBar(bar);
        player.showBossBar(bar);
        others.forEach(player::showBossBar);
    }

    // ------------------------------------------------------------------ the line

    private Component text(Player player) {
        int balance = points.balance(player.getUniqueId());
        int online = online(player);
        return hasPack(player) ? panel(balance, points.unit(), online, onlineLabel) : plain(balance, points.unit(), online, onlineLabel);
    }

    /** Players this player can see (vanished staff and NPC players don't count). */
    private static int online(Player viewer) {
        int n = 0;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!p.hasMetadata("NPC") && (p == viewer || viewer.canSee(p))) {
                n++;
            }
        }
        return n;
    }

    private boolean hasPack(Player player) {
        if (packLoaded.contains(player.getUniqueId())) {
            return true;
        }
        // After /ne reload or a plugin restart the join-time event is gone; Paper remembers the last answer.
        return player.getResourcePackStatus() == PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED;
    }

    /** Without the pack: one centred line in the game's own colours. */
    static Component plain(int balance, String unit, int online, String onlineLabel) {
        return Component.text()
                .append(Component.text("NEBUNIRU", NamedTextColor.LIGHT_PURPLE, TextDecoration.BOLD))
                .append(Component.text("  |  ", NamedTextColor.DARK_GRAY))
                .append(Component.text("★ ", NamedTextColor.GOLD))
                .append(Component.text(amount(balance), NamedTextColor.GOLD))
                .append(Component.text(" " + unit, NamedTextColor.GRAY))
                .append(Component.text("  |  ", NamedTextColor.DARK_GRAY))
                .append(Component.text("● ", NamedTextColor.GREEN))
                .append(Component.text(online + " " + onlineLabel, NamedTextColor.GRAY))
                .build();
    }

    /**
     * With the pack: a dark plate with logo, coin and points, green dot and online count, as a line of zero width.
     * The shader moves it to the top left; without the shader it would start at the middle of the screen.
     */
    static Component panel(int balance, String unit, int online, String onlineLabel) {
        String amount = amount(balance);
        String unitText = " " + unit;
        String count = String.valueOf(online);
        String onlineText = " " + onlineLabel;
        int content = LOGO_W + GAP + BAR_W + GAP + COIN_W + 1 + width(amount) + width(unitText)
                + GAP + BAR_W + GAP + DOT_W + 2 + width(count) + width(onlineText);
        int plate = PAD + content + PAD;

        TextComponent.Builder b = Component.text();
        plate(b, plate);
        b.append(space(-plate + PAD));
        b.append(glyph(LOGO)).append(space(GAP)).append(glyph(BAR)).append(space(GAP));
        b.append(glyph(COIN)).append(space(1));
        b.append(ascii(amount, GOLD)).append(ascii(unitText, LABEL));
        b.append(space(GAP)).append(glyph(BAR)).append(space(GAP));
        b.append(glyph(DOT)).append(space(2));
        b.append(ascii(count, INK)).append(ascii(onlineText, LABEL));
        b.append(space(-PAD - content));
        return b.build();
    }

    /** The plate: rounded left end, middle pieces of 2^k px, rounded right end. Glyphs advance 1 px more than they draw. */
    private static void plate(TextComponent.Builder b, int width) {
        b.append(glyph(PLATE_LEFT)).append(space(-1));
        int middle = Math.max(0, width - 2 * (CAP_W - 1));
        for (int k = 7; k >= 0; k--) {
            while (middle >= 1 << k) {
                b.append(glyph((char) (PLATE_MID + k))).append(space(-1));
                middle -= 1 << k;
            }
        }
        b.append(glyph(PLATE_RIGHT)).append(space(-1));
    }

    static String amount(int balance) {
        return String.format("%,d", balance).replace(',', '.');
    }

    /** Width of a default-font string, as the game measures it (no bold). */
    static int width(String s) {
        int w = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            w += c >= 0x20 && c < 0x7F ? ADVANCE.charAt(c - 0x20) - '0' : 6;
        }
        return w;
    }

    /** Only characters of vanilla's ascii.png, so the measured width is the drawn one. */
    private static Component ascii(String s, TextColor color) {
        StringBuilder clean = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            clean.append(c >= 0x20 && c < 0x7F ? c : '?');
        }
        return Component.text(clean.toString(), color).font(DEFAULT_FONT).shadowColor(ShadowColor.none());
    }

    /** A glyph of nibiru:hud in a HUD colour (white keeps the art's own colours), without shadow. */
    private static Component glyph(char c) {
        return Component.text(String.valueOf(c), INK).font(FONT).shadowColor(ShadowColor.none());
    }

    /** Horizontal space of nibiru:hud: U+E000..E009 = +1..+512 px, U+E010..E019 = -1..-512 px. */
    static Component space(int px) {
        return Component.text(spaces(px)).font(FONT);
    }

    static String spaces(int px) {
        StringBuilder sb = new StringBuilder();
        int v = Math.abs(px);
        int base = px < 0 ? 0xE010 : 0xE000;
        for (int bit = 9; bit >= 0; bit--) {
            while (v >= 1 << bit) {
                sb.append((char) (base + bit));
                v -= 1 << bit;
            }
        }
        return sb.toString();
    }

    /** Width of a line made by {@link #panel}, counted like the game does; must be 0. */
    static int advance(Component line) {
        int[] w = {0};
        walk(line, w);
        return w[0];
    }

    private static void walk(Component c, int[] w) {
        if (c instanceof net.kyori.adventure.text.TextComponent t) {
            boolean hud = FONT.equals(c.font());
            String s = t.content();
            for (int i = 0; i < s.length(); i++) {
                char ch = s.charAt(i);
                if (!hud) {
                    w[0] += width(String.valueOf(ch));
                } else if (ch >= 0xE000 && ch <= 0xE009) {
                    w[0] += 1 << (ch - 0xE000);
                } else if (ch >= 0xE010 && ch <= 0xE019) {
                    w[0] -= 1 << (ch - 0xE010);
                } else if (ch == LOGO) {
                    w[0] += LOGO_W;
                } else if (ch == BAR) {
                    w[0] += BAR_W;
                } else if (ch == DOT) {
                    w[0] += DOT_W;
                } else if (ch == COIN) {
                    w[0] += COIN_W;
                } else if (ch == PLATE_LEFT || ch == PLATE_RIGHT) {
                    w[0] += CAP_W;
                } else if (ch >= PLATE_MID && ch < PLATE_MID + 8) {
                    w[0] += (1 << (ch - PLATE_MID)) + 1;
                }
            }
        }
        for (Component child : c.children()) {
            walk(child, w);
        }
    }

    // ------------------------------------------------------------------ events

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        refresh(player);
        Bukkit.getScheduler().runTask(plugin, this::refreshAll);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPack(PlayerResourcePackStatusEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        switch (event.getStatus()) {
            case SUCCESSFULLY_LOADED -> packLoaded.add(id);
            case DECLINED, FAILED_DOWNLOAD, FAILED_RELOAD, INVALID_URL, DISCARDED -> packLoaded.remove(id);
            default -> {
                return;
            }
        }
        refresh(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        bars.remove(id);
        shown.remove(id);
        visible.remove(id);
        packLoaded.remove(id);
        covered.remove(id);
        wasInCinematic.remove(id);
        // The player is still counted during this event.
        Bukkit.getScheduler().runTask(plugin, this::refreshAll);
    }
}
