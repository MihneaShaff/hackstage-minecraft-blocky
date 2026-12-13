package ro.nibiru.events.points;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.kyori.adventure.bossbar.BossBar;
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
 * The top-left HUD (docs/HUD.md): line 1 is the panel (NEBUNIRU logo, the player's points, players online); the boss
 * bars of NibiruEvents (event countdowns, sponsored moments, player shows, Busculada) are the next lines.
 *
 * <p>Vanilla has no free HUD slot in a corner, so every line is the name of a personal boss bar:
 * <ul>
 *   <li>the line has zero width (each piece is followed by negative space of the {@code nibiru:hud} font), so the game
 *       starts it exactly at the middle of the screen, whatever the GUI scale or window size ({@link HudLine});</li>
 *   <li>the pack's text shader ({@code core/text.vsh}, NibiruUI) moves every glyph whose colour is a HUD colour (each
 *       channel 3 modulo 8) from the middle to the top left, row under row;</li>
 *   <li>the bars themselves are invisible: the pack makes the WHITE boss bar sprites transparent. Only HUD lines use
 *       WHITE.</li>
 * </ul>
 * Another part of NibiruEvents shows its bar with {@link #showBar} instead of {@code player.showBossBar}: players with
 * the pack get a per-player copy drawn as a HUD line and kept in step with the original through a bar listener;
 * players without the pack get the original bar. Lines are only re-sent when their text really changes.
 *
 * <p>While a full-screen menu (player metadata {@value #COVER_KEY}, set by NibiruUI) or a cinematic covers the
 * screen, every line is blanked instead of hidden, so the bars keep their rows. The panel stays the first boss bar.
 */
public final class PointsHud implements Listener {

    /** Player metadata that any plugin sets while it covers the whole screen (NibiruUI's full-screen menus). */
    public static final String COVER_KEY = "nebuniru.fullscreen";
    /** Distance from the left edge, in GUI px. Lives in the shader ({@code NB_HUD_LEFT}); here only for docs and tests. */
    static final int MARGIN = 4;

    private static volatile PointsHud active;

    // Glyphs of nibiru:hud (resourcepack/assets/nibiru/font/hud.json, tools/make_hud_textures.py).
    private static final char COIN = '';
    private static final char LOGO = '';
    private static final char BAR = HudLine.BAR;
    private static final char DOT = '';
    /** Advance of each glyph (bitmap width + 1). Must match the PNGs; HudLayoutTest checks it. */
    static final int LOGO_W = 48, BAR_W = HudLine.BAR_W, DOT_W = 6, COIN_W = 10, CAP_W = HudLine.CAP_W;

    // HUD colours: every channel is 3 modulo 8, which is what the shader looks for. Named colours never are.
    static final TextColor INK = HudLine.INK;
    static final TextColor GOLD = TextColor.color(0xFBD35B);
    static final TextColor LABEL = TextColor.color(0xB3B3B3);

    private static final int PAD = HudLine.PAD, GAP = HudLine.GAP;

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
    /** Bars of other parts of NibiruEvents, per player, in the order they were shown. */
    private final Map<UUID, Map<BossBar, Line>> lines = new HashMap<>();
    private final Map<BossBar, BossBar.Listener> listeners = new HashMap<>();
    private final BukkitTask watcher;

    private boolean enabled = true;
    private String onlineLabel = "online";

    /** One bar of another feature as one player sees it: as a HUD line (mirror) or as itself ({@code mirror == null}). */
    private static final class Line {
        BossBar mirror;
        Component last;
    }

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
        active = this;
    }

    // ------------------------------------------------------------------ other bars as HUD lines

    /**
     * Shows a boss bar of another NibiruEvents feature to one player, as a line under the panel when the player has
     * the pack. Use instead of {@code player.showBossBar(bar)}; keep changing {@code bar} as before.
     */
    public static void show(Player player, BossBar bar) {
        PointsHud hud = active;
        if (hud == null) {
            player.showBossBar(bar);
        } else {
            hud.showBar(player, bar);
        }
    }

    /** The counterpart of {@link #show}: use instead of {@code player.hideBossBar(bar)}. */
    public static void hide(Player player, BossBar bar) {
        PointsHud hud = active;
        if (hud == null) {
            player.hideBossBar(bar);
        } else {
            hud.hideBar(player, bar);
        }
    }

    public void showBar(Player player, BossBar bar) {
        Map<BossBar, Line> mine = lines.computeIfAbsent(player.getUniqueId(), k -> new LinkedHashMap<>());
        if (mine.containsKey(bar)) {
            return;
        }
        Line line = new Line();
        mine.put(bar, line);
        listeners.computeIfAbsent(bar, b -> {
            BossBar.Listener l = new BossBar.Listener() {
                @Override
                public void bossBarNameChanged(BossBar source, Component oldName, Component newName) {
                    changed(source);
                }

                @Override
                public void bossBarProgressChanged(BossBar source, float oldProgress, float newProgress) {
                    changed(source);
                }
            };
            b.addListener(l);
            return l;
        });
        present(player, bar, line);
    }

    public void hideBar(Player player, BossBar bar) {
        player.hideBossBar(bar);
        Map<BossBar, Line> mine = lines.get(player.getUniqueId());
        Line line = mine == null ? null : mine.remove(bar);
        if (line != null && line.mirror != null) {
            player.hideBossBar(line.mirror);
        }
        dropListenerIfUnused(bar);
    }

    /** Shows {@code bar} the way this player should see it now: a HUD line with the pack, else the bar itself. */
    private void present(Player player, BossBar bar, Line line) {
        if (enabled && hasPack(player)) {
            player.hideBossBar(bar);
            Component text = lineText(player, bar);
            if (line.mirror == null) {
                line.mirror = BossBar.bossBar(text, 0f, BossBar.Color.WHITE, BossBar.Overlay.PROGRESS);
                player.showBossBar(line.mirror);
            } else if (!text.equals(line.last)) {
                line.mirror.name(text);
            }
            line.last = text;
        } else {
            if (line.mirror != null) {
                player.hideBossBar(line.mirror);
                line.mirror = null;
                line.last = null;
            }
            player.showBossBar(bar);
        }
    }

    private void changed(BossBar bar) {
        for (Map.Entry<UUID, Map<BossBar, Line>> e : lines.entrySet()) {
            Line line = e.getValue().get(bar);
            if (line == null || line.mirror == null) {
                continue;
            }
            Player player = Bukkit.getPlayer(e.getKey());
            if (player == null) {
                continue;
            }
            Component text = lineText(player, bar);
            if (!text.equals(line.last)) {      // a name re-sent with the same text, or a progress inside the same pixel: nothing
                line.mirror.name(text);
                line.last = text;
            }
        }
    }

    private Component lineText(Player player, BossBar bar) {
        return covered.contains(player.getUniqueId()) ? Component.empty() : HudLine.of(bar.name(), bar.progress());
    }

    /** Re-presents every line of one player (pack or cover changed). */
    private void refreshLines(Player player) {
        Map<BossBar, Line> mine = lines.get(player.getUniqueId());
        if (mine != null) {
            mine.forEach((bar, line) -> present(player, bar, line));
        }
    }

    private void dropListenerIfUnused(BossBar bar) {
        for (Map<BossBar, Line> mine : lines.values()) {
            if (mine.containsKey(bar)) {
                return;
            }
        }
        BossBar.Listener l = listeners.remove(bar);
        if (l != null) {
            bar.removeListener(l);
        }
    }

    // ------------------------------------------------------------------ the panel

    /** The {@code points.hud} section of activations.yml. */
    public void load(ConfigurationSection settings) {
        enabled = settings == null || settings.getBoolean("enabled", true);
        onlineLabel = settings == null ? "online" : settings.getString("online-label", "online");
        for (Player player : Bukkit.getOnlinePlayers()) {
            refresh(player);
            refreshLines(player);
        }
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

    /** {@code /ne hud on|off}: the player's own choice, kept on the player. Only the panel; the other lines stay. */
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
        if (active == this) {
            active = null;
        }
        bars.forEach((id, bar) -> {
            Player player = Bukkit.getPlayer(id);
            if (player != null) {
                player.hideBossBar(bar);
            }
        });
        lines.forEach((id, mine) -> {
            Player player = Bukkit.getPlayer(id);
            if (player != null) {
                mine.forEach((bar, line) -> {
                    if (line.mirror != null) {
                        player.hideBossBar(line.mirror);
                    }
                });
            }
        });
        listeners.forEach(BossBar::removeListener);
        listeners.clear();
        lines.clear();
        bars.clear();
        shown.clear();
        visible.clear();
    }

    // ------------------------------------------------------------------ covered screen, row order

    private void watch() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID id = player.getUniqueId();
            if (!bars.containsKey(id) && !lines.containsKey(id)) {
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
                refreshLines(player);
            }
            // A cinematic hides every boss bar and shows them again at its end, in any order: take row 1 back, or keep
            // the panel hidden if the player turned it off meanwhile.
            if (cinematic) {
                wasInCinematic.add(id);
            } else if (wasInCinematic.remove(id)) {
                BossBar bar = bars.get(id);
                if (bar != null && visible.contains(id)) {
                    showFirst(player, bar);
                } else if (bar != null) {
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

    // ------------------------------------------------------------------ the panel line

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
        HudLine.plate(b, plate);
        b.append(space(-plate + PAD));
        b.append(glyph(LOGO)).append(space(GAP)).append(glyph(BAR)).append(space(GAP));
        b.append(glyph(COIN)).append(space(1));
        b.append(text(amount, GOLD)).append(text(unitText, LABEL));
        b.append(space(GAP)).append(glyph(BAR)).append(space(GAP));
        b.append(glyph(DOT)).append(space(2));
        b.append(text(count, INK)).append(text(onlineText, LABEL));
        b.append(space(-PAD - content));
        return b.build();
    }

    static String amount(int balance) {
        return String.format("%,d", balance).replace(',', '.');
    }

    /** Width of a default-font string, as the game measures it (no bold). */
    static int width(String s) {
        return HudLine.width(s);
    }

    private static Component text(String s, TextColor color) {
        return Component.text(s, color).font(HudLine.DEFAULT_FONT).shadowColor(ShadowColor.none());
    }

    private static Component glyph(char c) {
        return HudLine.glyph(c);
    }

    static Component space(int px) {
        return HudLine.space(px);
    }

    static String spaces(int px) {
        return HudLine.spaces(px);
    }

    /** Width of a line made by {@link #panel} or {@link HudLine}, counted like the game does; must be 0. */
    static int advance(Component line) {
        return HudLine.advance(line, Map.of(LOGO, LOGO_W, BAR, BAR_W, DOT, DOT_W, COIN, COIN_W,
                HudLine.PLATE_LEFT, CAP_W, HudLine.PLATE_RIGHT, CAP_W));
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
        refreshLines(event.getPlayer());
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
        Map<BossBar, Line> mine = lines.remove(id);
        if (mine != null) {
            mine.keySet().forEach(this::dropListenerIfUnused);
        }
        // The player is still counted during this event.
        Bukkit.getScheduler().runTask(plugin, this::refreshAll);
    }
}
