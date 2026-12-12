package ro.nibiru.events.points;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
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

/**
 * The points counter at the top right of the screen.
 *
 * <p>Vanilla clients have no free HUD slot in the corner, so the counter is a personal boss bar:
 * <ul>
 *   <li>its text is pushed right with the space glyphs of our font {@code nibiru:hud};</li>
 *   <li>the bar itself is invisible, because the pack makes the WHITE boss bar sprites transparent. Only this HUD uses
 *       WHITE; the other bars of the project are PINK.</li>
 * </ul>
 * Players without the pack (it failed or they declined it) get a plain centred counter instead. docs/POINTS.md.
 */
public final class PointsHud implements Listener {

    /** {@code nibiru:hud} space glyphs, from U+E000 (+1 px) up to U+E009 (+512 px). */
    private static final Key FONT = Key.key("nibiru", "hud");
    private static final char COIN = '';
    private static final TextColor GOLD = TextColor.color(0xFFD05A);

    private final Plugin plugin;
    private final PointsService points;
    private final NamespacedKey offKey;
    private final Map<UUID, BossBar> bars = new HashMap<>();
    private final Set<UUID> packLoaded = new HashSet<>();

    private boolean enabled = true;
    private int shift = 160;

    public PointsHud(Plugin plugin, PointsService points) {
        this.plugin = plugin;
        this.points = points;
        this.offKey = new NamespacedKey(plugin, "points_hud_off");
        points.onChange(id -> {
            Player player = Bukkit.getPlayer(id);
            if (player != null) {
                Bukkit.getScheduler().runTask(plugin, () -> refresh(player));
            }
        });
    }

    /** The {@code points.hud} section of activations.yml. */
    public void load(ConfigurationSection settings) {
        enabled = settings == null || settings.getBoolean("enabled", true);
        shift = settings == null ? 160 : Math.max(0, Math.min(1000, settings.getInt("shift", 160)));
        Bukkit.getOnlinePlayers().forEach(this::refresh);
    }

    /** Shows, updates or hides the counter of one player. */
    public void refresh(Player player) {
        BossBar bar = bars.get(player.getUniqueId());
        if (!enabled || isOff(player)) {
            if (bar != null) {
                player.hideBossBar(bar);
                bars.remove(player.getUniqueId());
            }
            return;
        }
        Component text = text(points.balance(player.getUniqueId()), packLoaded.contains(player.getUniqueId()));
        if (bar == null) {
            bar = BossBar.bossBar(text, 0f, BossBar.Color.WHITE, BossBar.Overlay.PROGRESS);
            bars.put(player.getUniqueId(), bar);
            player.showBossBar(bar);
        } else {
            bar.name(text);
        }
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
        bars.forEach((id, bar) -> {
            Player player = Bukkit.getPlayer(id);
            if (player != null) {
                player.hideBossBar(bar);
            }
        });
        bars.clear();
    }

    private Component text(int balance, boolean pack) {
        Component amount = Component.text(String.format("%,d", balance).replace(',', '.'), GOLD, TextDecoration.BOLD)
                .append(Component.text(" " + points.unit(), NamedTextColor.GRAY).decoration(TextDecoration.BOLD, false));
        if (!pack) {
            return Component.text("★ ", GOLD).append(amount);
        }
        // A boss bar title is centred, so a space of 2×shift in front moves the visible text right by shift pixels.
        // Siblings, not children: a child inherits the parent's font, and nibiru:hud has no digits (they showed as boxes).
        return hud(spaces(2 * shift), amount);
    }

    /** The coin in {@code nibiru:hud} after {@code spacer}, then the amount in the default font. */
    static Component hud(String spacer, Component amount) {
        return Component.empty()
                .append(Component.text(spacer + COIN + "\uE000").font(FONT))
                .append(Component.text(" ").append(amount).font(Key.key("minecraft", "default")));
    }

    /** Space glyphs adding up to {@code pixels} (binary: U+E000 = 1 px … U+E009 = 512 px). */
    static String spaces(int pixels) {
        StringBuilder sb = new StringBuilder();
        for (int bit = 9; bit >= 0; bit--) {
            int size = 1 << bit;
            while (pixels >= size) {
                sb.append((char) (0xE000 + bit));
                pixels -= size;
            }
        }
        return sb.toString();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                refresh(player);
            }
        }, 20L);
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
        bars.remove(event.getPlayer().getUniqueId());
        packLoaded.remove(event.getPlayer().getUniqueId());
    }
}
