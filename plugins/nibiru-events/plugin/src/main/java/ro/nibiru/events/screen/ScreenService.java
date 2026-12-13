package ro.nibiru.events.screen;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.GlowItemFrame;
import org.bukkit.entity.ItemFrame;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.hanging.HangingBreakEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.MapView;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import ro.nibiru.events.api.screen.ScreenBoard;
import ro.nibiru.events.api.zone.ZoneService;
import ro.nibiru.events.util.Durations;
import ro.nibiru.events.util.Frames;
import ro.nibiru.events.util.Props;

/**
 * LED screens made of maps in invisible glowing item frames: real pixels (128 per block) that any client shows
 * without mods. Each screen plays a playlist from {@code screens.yml}; shows can take a screen over for a moment
 * (cue {@code screen}: a flash on the drop, a text, a picture). Frames exist only while someone is close enough to
 * see them. Format and limits: docs/SCREENS.md.
 */
public final class ScreenService implements Listener, ScreenBoard {

    static final String OWNER = "screen";

    private final Plugin plugin;
    private final Logger logger;
    private final ZoneService zones;
    private final Slides slides = new Slides();
    private final Map<String, Screen> screens = new LinkedHashMap<>();
    private Slides.Context context;
    private File mapsFile;
    private YamlConfiguration maps = new YamlConfiguration();
    private double viewDistance = 96;
    private int maxFps = 4;
    private BukkitTask task;
    private long tick;
    private boolean stageBuilt;

    public void stageBuilt(boolean built) {
        stageBuilt = built;
        if (!built) screens.values().stream().filter(s -> s.stageOnly).forEach(this::despawn);
    }

    /** One screen: where it is, its playlist, its map tiles and (while visible) its item frames. */
    public static final class Screen {
        final String id;
        final String anchor;
        final double[] offset;
        final int width;
        final int height;
        final List<Slides.Slide> playlist;
        final int fps;
        final boolean doubleSided;
        final TileRenderer[] tiles;
        final MapView[] views;
        final List<ItemFrame> frames = new ArrayList<>();
        final BufferedImage canvas;
        int index;
        Instant slideStarted = Instant.EPOCH;
        long lastDraw = -1;
        String lastText;
        boolean dirty = true;
        Location fixedWall;
        boolean stageOnly;
        boolean standby;
        Slides.Slide override;
        Instant overrideStarted;

        Screen(String id, String anchor, double[] offset, int width, int height, List<Slides.Slide> playlist, int fps, boolean doubleSided) {
            this.id = id;
            this.anchor = anchor;
            this.offset = offset;
            this.width = width;
            this.height = height;
            this.playlist = playlist;
            this.fps = fps;
            this.doubleSided = doubleSided;
            this.tiles = new TileRenderer[width * height];
            this.views = new MapView[width * height];
            this.canvas = new BufferedImage(width * 128, height * 128, BufferedImage.TYPE_INT_ARGB);
        }

        public String id() {
            return id;
        }

        public int width() {
            return width;
        }

        public int height() {
            return height;
        }

        public boolean visible() {
            return !frames.isEmpty();
        }

        public List<Slides.Slide> playlist() {
            return playlist;
        }
    }

    public ScreenService(Plugin plugin, ZoneService zones) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.zones = zones;
    }

    public void setContext(Slides.Context context) {
        this.context = context;
    }

    // ------------------------------------------------------------------ load

    public void load(File file, File mapsFile) {
        despawnAll();
        screens.clear();
        slides.clearCache();
        this.mapsFile = mapsFile;
        this.maps = YamlConfiguration.loadConfiguration(mapsFile);

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection settings = yaml.getConfigurationSection("settings");
        if (settings != null) {
            viewDistance = settings.getDouble("view-distance", 96);
            maxFps = Math.max(1, Math.min(10, settings.getInt("max-fps", 4)));
        }
        ConfigurationSection root = yaml.getConfigurationSection("screens");
        if (root != null) {
            for (String id : root.getKeys(false)) {
                try {
                    screens.put(id, parse(id, root.getConfigurationSection(id)));
                } catch (RuntimeException e) {
                    logger.severe("Ecranul '" + id + "' din screens.yml e invalid: " + e.getMessage());
                }
            }
        }
        boolean changed = false;
        for (Screen screen : screens.values()) {
            changed |= bindMaps(screen);
        }
        if (changed) {
            saveMaps();
        }
        logger.info("Ecrane LED: " + screens.size());
    }

    /** A single-sided 3 x 2 wall from the resort layout. An explicit screens.yml entry wins. */
    public void addPlazaWall(String brand, Location at) {
        String id = "plaza-" + brand;
        var title = new Slides.Slide("image", Map.of("file", "plaza/" + brand + "-title.png"), Duration.ofHours(1));
        Screen wall = new Screen(id, id, new double[3], 3, 2, List.of(title), 1, false);
        wall.fixedWall = at;
        screens.putIfAbsent(id, wall);
    }

    private Screen parse(String id, ConfigurationSection section) {
        String anchor = section.getString("anchor");
        if (anchor == null) {
            throw new IllegalArgumentException("lipseste 'anchor'");
        }
        int width = Math.max(1, Math.min(16, section.getInt("width", 4)));
        int height = Math.max(1, Math.min(10, section.getInt("height", 2)));
        List<Double> off = section.getDoubleList("offset");
        double[] offset = off.size() == 3 ? new double[]{off.get(0), off.get(1), off.get(2)} : new double[3];
        List<Slides.Slide> playlist = new ArrayList<>();
        for (Map<?, ?> raw : section.getMapList("playlist")) {
            playlist.add(slide(raw));
        }
        if (playlist.isEmpty()) {
            playlist.add(new Slides.Slide("pulse", Map.of("text", section.getBoolean("stage-only") ? "ARENA A" : "NEBUNIRU"), Duration.ofSeconds(10)));
        }
        int fps = Math.max(1, Math.min(maxFps, section.getInt("fps", 2)));
        var screen = new Screen(id, anchor, offset, width, height, List.copyOf(playlist), fps, section.getBoolean("double-sided", id.startsWith("brand-")));
        screen.stageOnly = section.getBoolean("stage-only");
        return screen;
    }

    /** A slide from a YAML map: {@code {type: text, text: ..., duration: 8s}}. */
    public static Slides.Slide slide(Map<?, ?> raw) {
        Map<String, Object> params = new LinkedHashMap<>();
        raw.forEach((k, v) -> params.put(String.valueOf(k), v));
        String type = String.valueOf(params.getOrDefault("type", "text"));
        Duration duration = Durations.toDuration(String.valueOf(params.getOrDefault("duration", "8s")));
        return new Slides.Slide(type, Collections.unmodifiableMap(params), duration);
    }

    /** Reuses the map ids saved in data/screen-maps.yml, so restarts don't create new maps. */
    private boolean bindMaps(Screen screen) {
        boolean created = false;
        List<Integer> ids = maps.getIntegerList("screens." + screen.id);
        List<Integer> updated = new ArrayList<>();
        for (int i = 0; i < screen.tiles.length; i++) {
            MapView view = i < ids.size() ? Bukkit.getMap(ids.get(i)) : null;
            if (view == null) {
                view = Bukkit.createMap(Bukkit.getWorlds().getFirst());
                created = true;
            }
            for (var renderer : List.copyOf(view.getRenderers())) {
                view.removeRenderer(renderer);
            }
            view.setTrackingPosition(false);
            view.setUnlimitedTracking(false);
            view.setLocked(true);
            TileRenderer renderer = new TileRenderer();
            view.addRenderer(renderer);
            screen.tiles[i] = renderer;
            screen.views[i] = view;
            updated.add(view.getId());
        }
        if (!updated.equals(ids)) {
            maps.set("screens." + screen.id, updated);
            created = true;
        }
        return created;
    }

    private void saveMaps() {
        try {
            maps.save(mapsFile);
        } catch (IOException e) {
            logger.log(Level.WARNING, "Nu am putut salva " + mapsFile.getName(), e);
        }
    }

    // ------------------------------------------------------------------ runtime

    public void start() {
        Props.removeAll(OWNER);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 2L);
    }

    public void shutdown() {
        if (task != null) {
            task.cancel();
        }
        despawnAll();
    }

    private void tick() {
        tick++;
        Instant now = context == null ? Instant.now() : context.now();
        for (Screen screen : screens.values()) {
            if (tick % 10 == 0) {
                presence(screen);
            }
            if (screen.visible()) {
                advance(screen, now);
            }
        }
    }

    private void presence(Screen screen) {
        if (screen.stageOnly && !stageBuilt) return;
        Optional<Location> base = screen.fixedWall == null ? zones.anchor(screen.anchor) : Optional.of(screen.fixedWall);
        if (base.isEmpty()) {
            return;
        }
        Location at = Frames.offset(base.get(), screen.offset);
        boolean wanted = Props.loaded(at) && Props.anyPlayerNear(at, screen.fixedWall == null ? viewDistance : Math.min(20, viewDistance));
        if (wanted && screen.fixedWall != null) {
            Location backing = at.clone().subtract(Frames.face(at.getYaw()).getDirection());
            wanted = Props.loaded(backing) && backing.getBlock().getType() == Material.CRYING_OBSIDIAN;
            if (wanted && screen.views[0] == null && bindMaps(screen)) saveMaps();
        }
        screen.frames.removeIf(frame -> !frame.isValid());
        if (wanted && screen.frames.size() < screen.tiles.length * (screen.doubleSided ? 2 : 1)) {
            despawn(screen);
            spawn(screen, at);
            screen.dirty = true;
        } else if (!wanted && screen.visible()) {
            despawn(screen);
        }
    }

    private void spawn(Screen screen, Location base) {
        BlockFace face = Frames.face(base.getYaw());
        // Both faces share the same maps. Reverse tile positions, never the pixels in a tile.
        Vector right = new Vector(face.getModZ(), 0, -face.getModX());
        spawnFace(screen, base, face, right, false);
        if (screen.doubleSided) {
            spawnFace(screen, base.clone().subtract(face.getDirection().multiply(2)),
                    face.getOppositeFace(), right, true);
        }
    }

    static int column(int col, int width, boolean rear) {
        return (rear ? width - 1 - col : col) - width / 2;
    }

    private void spawnFace(Screen screen, Location base, BlockFace face, Vector viewerRight, boolean rear) {
        for (int row = 0; row < screen.height; row++) {
            for (int col = 0; col < screen.width; col++) {
                int index = row * screen.width + col;
                Location at = base.clone()
                        .add(viewerRight.clone().multiply(column(col, screen.width, rear)))
                        .add(0, screen.height - 1 - row, 0);
                Location block = at.getBlock().getLocation();
                ItemStack map = new ItemStack(Material.FILLED_MAP);
                MapMeta meta = (MapMeta) map.getItemMeta();
                meta.setMapView(screen.views[index]);
                map.setItemMeta(meta);
                GlowItemFrame frame = block.getWorld().spawn(block, GlowItemFrame.class, f -> {
                    f.setFacingDirection(face, true);
                    f.setVisible(false);
                    f.setFixed(true);
                    f.setInvulnerable(true);
                    f.setSilent(true);
                    f.setItem(map, false);
                    Props.tag(f, OWNER);
                });
                screen.frames.add(frame);
            }
        }
    }

    private void despawn(Screen screen) {
        screen.frames.forEach(ItemFrame::remove);
        screen.frames.clear();
    }

    private void despawnAll() {
        screens.values().forEach(this::despawn);
    }

    private void advance(Screen screen, Instant now) {
        Slides.Slide slide;
        long elapsed;
        if (screen.override != null) {
            elapsed = Duration.between(screen.overrideStarted, now).toMillis();
            if (elapsed >= screen.override.duration().toMillis()) {
                screen.override = null;
                screen.dirty = true;
                screen.slideStarted = now;
                return;
            }
            slide = screen.override;
        } else {
            if (screen.slideStarted.equals(Instant.EPOCH)) {
                screen.slideStarted = now;
            }
            slide = screen.playlist.get(screen.index % screen.playlist.size());
            elapsed = Duration.between(screen.slideStarted, now).toMillis();
            if (elapsed >= slide.duration().toMillis()) {
                screen.index = (screen.index + 1) % screen.playlist.size();
                screen.slideStarted = now;
                screen.dirty = true;
                slide = screen.playlist.get(screen.index);
                elapsed = 0;
            }
        }
        // Rotate a single sponsor slot in place of the standby artist, never over a show cue.
        if (screen.stageOnly && screen.override == null && slide.type().equals("now-playing") && context != null) {
            boolean standby = context.betweenSets();
            if (standby != screen.standby) screen.dirty = true;
            screen.standby = standby;
            if (standby) {
                var ids = List.of("bulbuc", "transilvampira", "emagie", "ladita", "opa");
                String id = ids.get(Math.floorMod(screen.slideStarted.getEpochSecond() / 26, ids.size()));
                slide = new Slides.Slide("brand", Map.of("brand", "demo-" + id, "tagline", "Brand Quest /ne brands"), slide.duration());
            }
        }
        long frame = elapsed * screen.fps / 1000;
        if (!screen.dirty && !(slide.animated() && frame != screen.lastDraw)) {
            return;
        }
        screen.lastDraw = frame;
        String live = context == null ? null : Slides.liveText(slide, context);
        if (!screen.dirty && live != null && live.equals(screen.lastText)) return;
        screen.lastText = live;
        screen.dirty = false;
        if (context != null) {
            slides.draw(slide, screen.canvas, elapsed, context, live);
        }
        push(screen);
    }

    private void push(Screen screen) {
        for (int row = 0; row < screen.height; row++) {
            for (int col = 0; col < screen.width; col++) {
                BufferedImage tile = screen.canvas.getSubimage(col * 128, row * 128, 128, 128);
                screen.tiles[row * screen.width + col].update(rgb(tile));
            }
        }
    }

    /** The tile's pixels as opaque RGB. */
    private static int[] rgb(BufferedImage tile) {
        int[] out = new int[128 * 128];
        tile.getRGB(0, 0, 128, 128, out, 0, 128);
        for (int i = 0; i < out.length; i++) {
            out[i] &= 0xFFFFFF;
        }
        return out;
    }
    // ------------------------------------------------------------------ control (commands and show cues)

    /** Shows a slide on a screen (or "all") for its duration, then the playlist resumes. Returns screens hit. */
    public int takeOver(String screenId, Slides.Slide slide) {
        int hit = 0;
        Instant now = context == null ? Instant.now() : context.now();
        for (Screen screen : targets(screenId)) {
            screen.override = slide;
            screen.overrideStarted = now;
            screen.dirty = true;
            hit++;
        }
        return hit;
    }

    // The hook for other plugins (ScreenBoard): a picture they drew, through the same override as takeOver.

    @Override
    public boolean show(String screen, BufferedImage picture, Duration time) {
        return screens.containsKey(screen) && takeOver(screen, new Slides.Slide("picture", Map.of("picture", picture), time)) > 0;
    }

    @Override
    public void release(String screen) {
        Screen s = screens.get(screen);
        if (s == null || s.override == null || !s.override.type().equals("picture")) return;
        s.override = null;
        s.slideStarted = context == null ? Instant.now() : context.now();
        s.dirty = true;
    }

    @Override
    public void write(BufferedImage area, String text, int argb, int maxScale) {
        PixelFont.drawCentered(area, text, argb, 0, maxScale);
    }

    /** Jumps a screen's playlist to the next slide. */
    public boolean next(String screenId) {
        Screen screen = screens.get(screenId);
        if (screen == null) {
            return false;
        }
        screen.index = (screen.index + 1) % screen.playlist.size();
        screen.slideStarted = context == null ? Instant.now() : context.now();
        screen.override = null;
        screen.dirty = true;
        return true;
    }

    /** Takes down the screens on an anchor; they come back at the anchor's new place on the next presence check. */
    public int respawnAt(String anchor) {
        int hit = 0;
        for (Screen screen : screens.values()) {
            if (screen.anchor.equals(anchor)) {
                despawn(screen);
                hit++;
            }
        }
        return hit;
    }

    private Collection<Screen> targets(String screenId) {
        if (screenId == null || screenId.equals("all") || screenId.equals("*")) {
            return screens.values();
        }
        Screen screen = screens.get(screenId);
        return screen == null ? List.of() : List.of(screen);
    }

    public Collection<Screen> all() {
        return Collections.unmodifiableCollection(screens.values());
    }

    public ZoneId zone() {
        return context == null ? ZoneId.systemDefault() : context.zone();
    }

    // ------------------------------------------------------------------ protection

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(HangingBreakEvent event) {
        if (Props.isOurs(event.getEntity(), OWNER)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (Props.isOurs(event.getEntity(), OWNER)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteract(PlayerInteractEntityEvent event) {
        if (Props.isOurs(event.getRightClicked(), OWNER)) {
            event.setCancelled(true);
        }
    }
}
