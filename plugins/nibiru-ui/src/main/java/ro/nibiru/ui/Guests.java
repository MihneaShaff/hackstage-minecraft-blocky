package ro.nibiru.ui;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import ro.nibiru.core.api.NibiruCoreApi;
import ro.nibiru.core.api.data.PlayerStore;
import ro.nibiru.core.api.pack.ResourcePackMode;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** What we remember about players: settings, stamps and reminders (saved), and whether the pack is loaded (not). */
final class Guests {

    private final NibiruCoreApi api;
    private final PlayerStore store;
    private final Map<UUID, Set<UUID>> packs = new HashMap<>();
    private final Set<UUID> packAnswered = new HashSet<>();
    private boolean artAllowed = true;

    Guests(NibiruCoreApi api, String namespace) {
        this.api = api;
        this.store = api.playerData().namespace(namespace);
    }

    void artAllowed(boolean allowed) {
        artAllowed = allowed;
    }

    void packStatus(Player player, UUID pack, PlayerResourcePackStatusEvent.Status status) {
        if (status == PlayerResourcePackStatusEvent.Status.ACCEPTED || status == PlayerResourcePackStatusEvent.Status.DOWNLOADED) return;   // still on its way
        boolean loaded = status == PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED;
        Set<UUID> mine = packs.computeIfAbsent(player.getUniqueId(), k -> new HashSet<>());
        if (loaded) mine.add(pack);
        else mine.remove(pack);
        packAnswered.add(player.getUniqueId());
    }

    void forget(Player player) {
        packs.remove(player.getUniqueId());
        packAnswered.remove(player.getUniqueId());
    }

    /** True once the client can draw our font. Other plugins' packs don't count: they'd show empty boxes. */
    boolean art(Player player) {
        if (!artAllowed) return false;
        if (api.resourcePack().mode() == ResourcePackMode.EXTERNAL) return player.hasResourcePack();
        // Same id NibiruCore sends the pack under (ResourcePackManager#send).
        return api.resourcePack().sha1().map(sha1 -> packs.getOrDefault(player.getUniqueId(), Set.of())
                .contains(UUID.nameUUIDFromBytes(("nibiru-pack:" + sha1).getBytes(StandardCharsets.UTF_8)))).orElse(false);
    }

    /** Nothing left to wait for: no pack is sent, or the client has loaded or refused it. */
    boolean packSettled(Player player) {
        boolean sends = switch (api.resourcePack().mode()) {
            case CORE -> api.resourcePack().url().isPresent() && api.resourcePack().sha1().isPresent();
            case EXTERNAL -> true;
            case OFF -> false;
        };
        return !sends || art(player) || packAnswered.contains(player.getUniqueId());
    }

    Viewer viewer(Player player) {
        UUID id = player.getUniqueId();
        Viewer.Settings s = settings(player);
        boolean romanian = s.language().equals("auto") ? player.locale().getLanguage().equals("ro") : s.language().equals("ro");
        Location at = player.getLocation();
        return new Viewer(player.getName(), romanian, art(player), player.hasPermission(UiModule.BACKSTAGE), at.getX(), at.getZ(),
                Set.copyOf(store.getStringList(id, "stamps")), Set.copyOf(store.getStringList(id, "reminders")), s, api.clock().now());
    }

    Viewer.Settings settings(Player player) {
        UUID id = player.getUniqueId();
        return new Viewer.Settings(store.getBoolean(id, "hud", true), store.getBoolean(id, "effects", true), store.getString(id, "language", "auto"));
    }

    void save(Player player, Viewer.Settings s) {
        UUID id = player.getUniqueId();
        store.set(id, "hud", s.hud());
        store.set(id, "effects", s.effects());
        store.set(id, "language", s.language());
    }

    boolean welcomed(Player player) {
        return store.getBoolean(player.getUniqueId(), "welcomed", false);
    }

    void markWelcomed(Player player) {
        store.set(player.getUniqueId(), "welcomed", true);
    }

    boolean hasStamp(Player player, String place) {
        return store.getStringList(player.getUniqueId(), "stamps").contains(place);
    }

    void addStamp(Player player, String place) {
        toggle(player, "stamps", place);
    }

    /** Returns whether the reminder is on afterwards. */
    boolean toggleReminder(Player player, String show) {
        return toggle(player, "reminders", show);
    }

    private boolean toggle(Player player, String key, String value) {
        List<String> list = new ArrayList<>(store.getStringList(player.getUniqueId(), key));
        boolean added = !list.remove(value);
        if (added) list.add(value);
        store.set(player.getUniqueId(), key, list);
        return added;
    }
}
