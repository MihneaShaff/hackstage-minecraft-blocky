package ro.nibiru.events.grounds;

import java.io.File;
import java.io.IOException;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.block.Block;
import org.bukkit.block.data.Levelled;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.fixture.model.FixtureModels;
import ro.nibiru.events.grounds.maze.MazeLayout;
import ro.nibiru.events.life.NpcSkins;
import ro.nibiru.events.util.EventClock;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/**
 * LABIRINT: a timed run through ey's hedge maze. Walking in starts the clock; three crystals wait in real dead ends
 * (each player sees only their own); the run ends on the lit centre once all three are found. Optional lantern mode
 * (blindness plus a small light that only you see). See docs/CHESS-MAZE.md.
 */
public final class Maze extends Venue {
    static final int GEMS = 3, POINTS = 20, TORCH_BONUS = 10, PAID_PER_DAY = 3, PAY_COOLDOWN_S = 300, BOARD_ROWS = 5;
    static final long MAX_RUN_MS = 15 * 60_000;
    static final double AUDIENCE = 48;
    private static final Color CRYSTAL = Color.fromRGB(0xc77dff);

    private final MazeLayout maze = MazeLayout.generate();
    private final Map<UUID, Run> runs = new HashMap<>();
    private final Set<UUID> torch = new HashSet<>();
    private final Map<UUID, Long> warned = new HashMap<>();
    private final Set<Player> audience = new LinkedHashSet<>();
    private final YamlConfiguration times = new YamlConfiguration();
    private File timesFile;
    private Location corner;
    private Mannequin guide;
    private TextDisplay board;
    private long audienceAt;

    private final class Run {
        final Player player;
        final long start = now();
        final boolean lantern;
        final List<int[]> gems = new ArrayList<>();
        final List<ItemDisplay> shown = new ArrayList<>();
        Location last;
        Block light;
        long hudAt, sparkleAt;

        Run(Player player, boolean lantern) {
            this.player = player;
            this.lantern = lantern;
            last = player.getLocation();
        }
    }

    public Maze(NibiruEventsPlugin plugin, FixtureModels models, ZoneId zone) {
        super(plugin, models, zone, "maze");
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 20, 1);
    }

    private static long now() {
        return EventClock.now().toEpochMilli();
    }

    // ------------------------------------------------------------------ venue

    @Override
    void layout() throws Exception {
        corner = anchor("maze");
        int size = MazeLayout.SIZE * 2;
        origin = corner.clone().add(size / 2.0, 0, size / 2.0);
        // Glowing start mats in the west entrance and the east exit, and a lit pad under ey's centre froglight.
        for (int x = 0; x < 2; x++) {
            for (int z = 0; z < 2; z++) {
                block(corner, x, -1, 2 + z, "verdant_froglight[axis=y]");
                block(corner, size - 2 + x, -1, size - 4 + z, "verdant_froglight[axis=y]");
                block(corner, MazeLayout.GOAL * 2 + x, -1, MazeLayout.GOAL * 2 + z, "pearlescent_froglight[axis=y]");
            }
        }
        timesFile = new File(folder, "times.yml");
        if (timesFile.exists()) times.load(timesFile);
    }

    @Override
    void spawn() {
        Location at = corner.clone().add(-1.5, 0, 0.5);
        at.setYaw(-90);
        guide = world.spawn(at, Mannequin.class, m -> {
            m.setVisibleByDefault(false);
            m.setGravity(false);
            m.setInvulnerable(true);
            m.setSilent(true);
            m.setCollidable(false);
            m.setDescription(null);
            m.customName(Text.mm("<green>Ghidul Labirintului</green>"));
            m.setCustomNameVisible(true);
            NpcSkins.apply(m, "staff_1", false, plugin.getLogger());
        });
        entities.add(Props.tag(guide, id));
        TextDisplay sign = text(corner.clone().add(-1.5, 2.55, 0.5),
                "<gray>Click: reguli • Shift + click: mod lanterna", 0.6f);
        sign.setBackgroundColor(Color.fromARGB(120, 10, 30, 10));
        board = text(corner.clone().add(-2.5, 3.0, 6.0), "", 0.9f);
        leaderboard();
    }

    private TextDisplay text(Location at, String message, float scale) {
        TextDisplay d = world.spawn(at, TextDisplay.class, t -> {
            t.setVisibleByDefault(false);
            t.text(Text.mm(message));
            t.setBillboard(Display.Billboard.VERTICAL);
            t.setBrightness(new Display.Brightness(15, 15));
            t.setLineWidth(240);
            var tr = t.getTransformation();
            tr.getScale().set(scale);
            t.setTransformation(tr);
        });
        entities.add(Props.tag(d, id));
        for (Player p : audience) p.showEntity(plugin, d);
        return d;
    }

    @Override
    void stop() {
        for (Run run : List.copyOf(runs.values())) end(run, "");
        runs.clear();
        audience.clear();
        guide = null;
        board = null;
    }

    // ------------------------------------------------------------------ geometry

    /** Grid square under a location, as {i, j}, or null outside the maze footprint. */
    private int[] cell(Location l) {
        int i = MazeLayout.grid(l.getBlockX() - corner.getBlockX()), j = MazeLayout.grid(l.getBlockZ() - corner.getBlockZ());
        return i < 0 || j < 0 ? null : new int[]{i, j};
    }

    private Location centre(int[] c, double y) {
        return corner.clone().add(c[0] * 2 + 1, y, c[1] * 2 + 1);
    }

    private boolean inFootprint(Block b) {
        int x = b.getX() - corner.getBlockX(), z = b.getZ() - corner.getBlockZ(), y = b.getY() - corner.getBlockY();
        return b.getWorld() == world && x >= -1 && z >= -1 && x <= MazeLayout.SIZE * 2 && z <= MazeLayout.SIZE * 2 && y >= -1 && y <= 3;
    }

    // ------------------------------------------------------------------ players

    @EventHandler(ignoreCancelled = true)
    public void talk(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || guide == null || !e.getRightClicked().equals(guide)) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (p.isSneaking()) {
            boolean on = torch.add(p.getUniqueId());
            if (!on) torch.remove(p.getUniqueId());
            p.playSound(p.getLocation(), on ? "minecraft:item.flintandsteel.use" : "minecraft:block.candle.extinguish", 1, 1);
            p.sendMessage(Text.prefixed(on ? "<gold>Mod lanterna PORNIT.</gold> Vezi doar cativa pasi in jur. +"
                    + TORCH_BONUS + " puncte la final." : "<gray>Mod lanterna oprit."));
            return;
        }
        guide.swingMainHand();
        p.sendMessage(Text.prefixed("<green>LABIRINT</green> • Cronometrul porneste cand intri."));
        p.sendMessage(Text.mm("<gray>• Gaseste cele " + GEMS + " cristale mov din fundaturi. Doar tu le vezi pe ale tale."));
        p.sendMessage(Text.mm("<gray>• Apoi ajunge la lumina din centru. Timpul tau intra in clasament."));
        p.sendMessage(Text.mm("<gray>• Fara zbor, fara sarit peste gard, fara teleport. In creativ nu se cronometreaza."));
        p.sendMessage(Text.mm("<gray>• Shift + click pe mine: mod lanterna (+" + TORCH_BONUS + " puncte)."
                + (torch.contains(p.getUniqueId()) ? " <gold>Acum: pornit." : "")));
        p.sendMessage(Text.mm("<gray>• " + POINTS + " puncte la final, de " + PAID_PER_DAY + " ori pe zi."));
    }

    @EventHandler
    public void quit(PlayerQuitEvent e) {
        audience.remove(e.getPlayer());
        Run run = runs.get(e.getPlayer().getUniqueId());
        if (run != null) end(run, "");
    }

    @EventHandler
    public void death(PlayerDeathEvent e) {
        Run run = runs.get(e.getEntity().getUniqueId());
        if (run != null) end(run, "<gray>Cursa anulata.");
    }

    @EventHandler(ignoreCancelled = true)
    public void teleport(PlayerTeleportEvent e) {
        Run run = runs.get(e.getPlayer().getUniqueId());
        if (run != null && e.getFrom().getWorld() == e.getTo().getWorld() && e.getFrom().distanceSquared(e.getTo()) > 4) {
            end(run, "<red>Teleportul anuleaza cursa.");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void breakHedge(BlockBreakEvent e) {
        if (active && corner != null && e.getPlayer().getGameMode() != GameMode.CREATIVE && inFootprint(e.getBlock())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void placeBlock(BlockPlaceEvent e) {
        if (active && corner != null && e.getPlayer().getGameMode() != GameMode.CREATIVE && inFootprint(e.getBlock())) e.setCancelled(true);
    }

    private static boolean unscored(Player p) {
        return p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR || p.isFlying() || p.isGliding();
    }

    private void begin(Player p) {
        Run run = new Run(p, torch.contains(p.getUniqueId()));
        runs.put(p.getUniqueId(), run);
        for (int[] c : maze.pick(GEMS, ThreadLocalRandom.current())) {
            run.gems.add(c);
            ItemDisplay d = world.spawn(centre(c, 1.15), ItemDisplay.class, item -> {
                item.setVisibleByDefault(false);
                item.setItemStack(new ItemStack(Material.AMETHYST_SHARD));
                item.setBillboard(Display.Billboard.VERTICAL);
                item.setBrightness(new Display.Brightness(15, 15));
                item.setGlowColorOverride(CRYSTAL);
                item.setGlowing(true);
                var tr = item.getTransformation();
                tr.getScale().set(0.9f);
                item.setTransformation(tr);
            });
            Props.tag(d, id);
            p.showEntity(plugin, d);
            run.shown.add(d);
        }
        if (run.lantern) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, PotionEffect.INFINITE_DURATION, 0, true, false, false));
        }
        p.playSound(p.getLocation(), "minecraft:block.note_block.pling", 1, 1.2f);
        p.sendMessage(Text.prefixed("<green>Start!</green> Gaseste " + GEMS + " cristale, apoi lumina din centru."
                + (run.lantern ? " <gold>Mod lanterna.</gold>" : "")));
    }

    /** Ends a run: removes its crystals, light and blindness; {@code message} empty = silent. */
    private void end(Run run, String message) {
        runs.remove(run.player.getUniqueId());
        run.shown.forEach(Entity::remove);
        run.shown.clear();
        Player p = run.player;
        if (run.light != null && p.isOnline()) p.sendBlockChange(run.light.getLocation(), run.light.getBlockData());
        run.light = null;
        if (run.lantern && p.isOnline()) p.removePotionEffect(PotionEffectType.BLINDNESS);
        if (!message.isEmpty() && p.isOnline()) {
            p.sendMessage(Text.prefixed(message));
            p.playSound(p.getLocation(), "minecraft:block.note_block.bass", 1, 0.6f);
        }
    }

    // ------------------------------------------------------------------ clock

    private void tick() {
        if (!active || entities.isEmpty() || corner == null) return;
        long time = now();
        if (time >= audienceAt) {
            refreshAudience();
            audienceAt = time + 250;
        }
        for (Player p : Props.playersNear(origin, 34)) {
            Run run = runs.get(p.getUniqueId());
            int[] c = cell(p.getLocation());
            if (run == null) {
                if (c == null || !maze.open(c[0], c[1]) || p.isDead()) continue;
                if (unscored(p)) {
                    if (time - warned.getOrDefault(p.getUniqueId(), 0L) > 30_000) {
                        warned.put(p.getUniqueId(), time);
                        p.sendActionBar(Text.mm("<gray>Creativ sau zbor: labirintul nu se cronometreaza"));
                    }
                    continue;
                }
                begin(p);
                continue;
            }
            step(run, c, time);
        }
        for (Run run : List.copyOf(runs.values())) {
            Player p = run.player;
            if (!p.isOnline() || p.getWorld() != world || p.getLocation().distanceSquared(origin) > 34 * 34) end(run, "<gray>Cursa anulata.");
        }
    }

    private void step(Run run, int[] c, long time) {
        Player p = run.player;
        Location at = p.getLocation();
        double moved = at.distance(run.last);
        run.last = at;
        if (c == null) {
            end(run, "<gray>Ai iesit din labirint. Cursa anulata.");
            return;
        }
        String cheat = unscored(p) ? "Zborul si modul creativ anuleaza cursa."
                : (!at.clone().subtract(0, 0.1, 0).getBlock().isPassable() && at.getY() >= corner.getY() + 1.9) || at.getY() >= corner.getY() + 3.3
                        ? "Fara scurtaturi peste gardul viu."
                : !maze.open(c[0], c[1]) ? "Prin gardul viu nu se trece."
                : moved > 1.8 ? "Prea rapid: cursa anulata."
                : time - run.start > MAX_RUN_MS ? "Timpul maxim a expirat." : null;
        if (cheat != null) {
            end(run, "<red>" + cheat);
            return;
        }
        for (int k = run.gems.size() - 1; k >= 0; k--) {
            Location gem = centre(run.gems.get(k), 0);
            if (Math.hypot(gem.getX() - at.getX(), gem.getZ() - at.getZ()) > 1.2) continue;
            run.gems.remove(k);
            run.shown.remove(k).remove();
            p.playSound(at, "minecraft:entity.experience_orb.pickup", 1, 1.3f);
            p.spawnParticle(Particle.WITCH, gem.clone().add(0, 1.1, 0), 20, 0.3, 0.3, 0.3, 0.05);
            p.sendActionBar(Text.mm("<light_purple>Cristal " + (GEMS - run.gems.size()) + "/" + GEMS));
            run.hudAt = time + 1_200;
        }
        if (run.lantern) lantern(run);
        boolean atGoal = c[0] == MazeLayout.GOAL && c[1] == MazeLayout.GOAL;
        if (atGoal && run.gems.isEmpty()) {
            finish(run, time);
            return;
        }
        if (time >= run.sparkleAt) {
            for (int[] gem : run.gems) p.spawnParticle(Particle.END_ROD, centre(gem, 1.6), 2, 0.15, 0.3, 0.15, 0.01);
            run.sparkleAt = time + 600;
        }
        if (time >= run.hudAt) {
            String hud = "<green>LABIRINT</green> <white>" + clock(time - run.start) + "</white> • <light_purple>Cristale "
                    + (GEMS - run.gems.size()) + "/" + GEMS + "</light_purple>" + (run.lantern ? " • <gold>Lanterna" : "");
            if (atGoal) hud = "<yellow>Mai ai " + run.gems.size() + " cristal" + (run.gems.size() == 1 ? "" : "e") + " de gasit!";
            p.sendActionBar(Text.mm(hud));
            run.hudAt = time + 100;
        }
    }

    /** A light block only this player sees, at head height, so the lantern lights the hedges around them. */
    private void lantern(Run run) {
        Block head = run.player.getEyeLocation().getBlock();
        if (head.equals(run.light)) return;
        if (run.light != null) run.player.sendBlockChange(run.light.getLocation(), run.light.getBlockData());
        run.light = null;
        if (!head.getType().isAir()) return;
        var light = Material.LIGHT.createBlockData(d -> ((Levelled) d).setLevel(13));
        run.player.sendBlockChange(head.getLocation(), light);
        run.light = head;
    }

    private void finish(Run run, long time) {
        long ms = time - run.start;
        Player p = run.player;
        end(run, "");
        p.sendMessage(Text.prefixed("<green>Ai iesit la lumina!</green> Timp: <white>" + clock(ms) + "</white>"
                + (run.lantern ? " <gold>(lanterna)</gold>" : "")));
        p.playSound(p.getLocation(), "minecraft:ui.toast.challenge_complete", 1, 1);
        Location goal = centre(new int[]{MazeLayout.GOAL, MazeLayout.GOAL}, 2);
        for (Player viewer : Props.playersNear(goal, 32)) viewer.spawnParticle(Particle.FIREWORK, goal, 50, 0.6, 0.8, 0.6, 0.12);
        String key = p.getUniqueId().toString();
        long best = times.getLong(key + ".ms", Long.MAX_VALUE);
        if (ms < best) {
            times.set(key + ".name", p.getName());
            times.set(key + ".ms", ms);
            times.set(key + ".torch", run.lantern);
            try {
                times.save(timesFile);
            } catch (IOException ex) {
                plugin.getLogger().log(Level.WARNING, "maze times", ex);
            }
            if (best != Long.MAX_VALUE) p.sendMessage(Text.prefixed("<gold>Record personal nou!"));
            leaderboard();
        }
        if (!limits.available("maze", p.getUniqueId(), EventClock.now(), PAID_PER_DAY, PAY_COOLDOWN_S)) {
            p.sendMessage(Text.prefixed("<gray>Pauza de puncte sau limita zilnica la labirint."));
        } else if (plugin.points().award(p, POINTS + (run.lantern ? TORCH_BONUS : 0), "games:maze", "Labirint terminat") > 0) {
            mark(p, "maze");
        }
        plugin.analytics().track("labirint.final", p.getUniqueId(), Map.<String, Object>of("ms", ms, "lanterna", run.lantern));
    }

    static String clock(long ms) {
        long tenths = ms / 100;
        return tenths / 600 + ":" + String.format("%02d.%d", tenths / 10 % 60, tenths % 10);
    }

    private void leaderboard() {
        if (board == null || !board.isValid()) return;
        List<String[]> rows = new ArrayList<>();
        for (String key : times.getKeys(false)) {
            rows.add(new String[]{times.getString(key + ".name", "?"), String.valueOf(times.getLong(key + ".ms")),
                    String.valueOf(times.getBoolean(key + ".torch"))});
        }
        rows.sort(Comparator.comparingLong(r -> Long.parseLong(r[1])));
        StringBuilder text = new StringBuilder("<green><b>LABIRINT</b></green>\n<gray>Cele mai bune timpuri");
        for (int i = 0; i < Math.min(BOARD_ROWS, rows.size()); i++) {
            String[] r = rows.get(i);
            text.append("\n<white>").append(i + 1).append(". ").append(Text.escape(r[0])).append(" <yellow>")
                    .append(clock(Long.parseLong(r[1]))).append(Boolean.parseBoolean(r[2]) ? " <gold>*" : "");
        }
        if (rows.isEmpty()) text.append("\n<white>Fii primul!");
        text.append("\n<dark_gray>* = mod lanterna");
        board.text(Text.mm(text.toString()));
    }

    private void refreshAudience() {
        List<Player> near = Props.playersNear(origin, AUDIENCE);
        for (Player p : List.copyOf(audience)) {
            if (near.contains(p) && p.isOnline()) continue;
            audience.remove(p);
            if (p.isOnline()) for (Entity e : entities) p.hideEntity(plugin, e);
        }
        for (Player p : near) if (audience.add(p)) for (Entity e : entities) p.showEntity(plugin, e);
        if (guide != null && guide.isValid()) {
            Player closest = null;
            for (Player p : audience) {
                if (p.getLocation().distanceSquared(guide.getLocation()) < 36
                        && (closest == null || p.getLocation().distanceSquared(guide.getLocation()) < closest.getLocation().distanceSquared(guide.getLocation()))) closest = p;
            }
            if (closest != null) {
                Location look = guide.getLocation();
                look.setDirection(closest.getEyeLocation().toVector().subtract(look.clone().add(0, 1.6, 0).toVector()));
                guide.setRotation(look.getYaw(), look.getPitch());
            }
        }
    }

    @Override
    public String command(String action) {
        String reply = super.command(action);
        if (action.equals("status") && active) {
            reply += " • curse " + runs.size() + " • fundaturi " + maze.deadEnds().size() + " • timpi " + times.getKeys(false).size();
        }
        return reply;
    }
}
