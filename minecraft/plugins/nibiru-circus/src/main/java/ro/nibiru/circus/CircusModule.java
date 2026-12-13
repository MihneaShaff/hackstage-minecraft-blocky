package ro.nibiru.circus;

import com.mojang.brigadier.Command;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInputEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import ro.nibiru.core.api.NibiruCoreApi;
import ro.nibiru.core.api.module.NibiruModule;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Puts the tent and the beach scenes together, and sends clicks and keys to the game a player is in. */
final class CircusModule implements NibiruModule, Listener {

    /** The middle of the tent floor; people and games are there while somebody is inside this radius. */
    private static final double X = -257.5, Z = 132.5, OPEN = 46, SHUT = 56;
    private static final double BEACH = 60;
    /** The attendants: beside the cannon's step, and under the trapeze west of the swing. */
    private static final double[] GUNNER = {-260.2, 80, 147.6, 125}, ACROBAT = {-254.2, 80, 129.2, 60}, TRAPEZE_EXIT = {-254.6, 80, 131.4, 90};
    private static final List<String> AUDIENCE = List.of("kid_1", "teen_2", "parent_2", "teen_3", "kid_2", "parent_1", "teen_4", "teen_1");

    private final JavaPlugin plugin;
    private NibiruCoreApi api;
    private Stage stage;
    private Scene scene;
    private Cast cast;
    private DayRecord record;
    private Cannon cannon;
    private Hammer hammer;
    private Trapeze trapeze;
    private Popcorn popcorn;
    private Check check;
    private Lights lights;
    private List<Game> games = List.of();
    private Runnable unhook;
    private BukkitTask ticker;
    private Location middle, act;
    private boolean open;
    private int ticks, quiet, line;
    private final Map<UUID, Integer> pressed = new HashMap<>();
    private final Set<UUID> jumping = new HashSet<>();
    private final Map<UUID, Integer> soft = new HashMap<>();

    CircusModule(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "circus";
    }

    @Override
    public void enable(NibiruCoreApi api) {
        this.api = api;
        Bukkit.getPluginManager().registerEvents(this, plugin);
        api.commands().register(id(), Commands.literal(id()).requires(s -> s.getSender().hasPermission("nibiru.admin"))
                .executes(this::status)
                .then(Commands.literal("check").executes(c -> {
                    CommandSender to = c.getSource().getSender();
                    to.sendMessage("Verific decorul de pe plaje...");
                    check.run(to::sendMessage);
                    return Command.SINGLE_SUCCESS;
                }).then(Commands.literal("here").then(Commands.argument("model", com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c -> {
                    if (!(c.getSource().getExecutor() instanceof Player p)) return 0;
                    check.here(com.mojang.brigadier.arguments.StringArgumentType.getString(c, "model"), p.getLocation(), c.getSource().getSender()::sendMessage);
                    return Command.SINGLE_SUCCESS;
                })))));
        start();
    }

    @Override
    public void reload() {
        end();
        start();
    }

    @Override
    public void disable() {
        end();
        HandlerList.unregisterAll(this);
    }

    private void start() {
        World world = Bukkit.getWorlds().getFirst();
        Layout tent = Layout.read("circus"), beach = Layout.read("decor");
        var props = YamlConfiguration.loadConfiguration(new InputStreamReader(plugin.getResource("props.yml"), StandardCharsets.UTF_8));
        stage = new Stage(plugin, api, world);
        stage.sweep();
        scene = new Scene(stage);
        cast = new Cast(stage);
        Purse purse = new Purse(stage);
        Jokes jokes = new Jokes(stage, props);
        Map<String, Footprint> sizes = Check.sizes(props);
        Map<String, Scene.Prop> named = new HashMap<>();
        for (Layout.Model m : tent.models()) {
            Scene.Prop p = scene.add(m, OPEN);
            named.put(m.id(), p);
            if (sizes.containsKey(m.id())) jokes.attach(p, sizes.get(m.id()));
        }
        for (Layout.Model m : beach.models()) jokes.attach(scene.add(m, BEACH), sizes.get(m.id()));
        check = new Check(stage, beach.models(), sizes);

        record = new DayRecord(stage, cast, api.moduleDataFolder(id()).resolve("record.yml"), stage.at(tent.point("record")));
        cannon = new Cannon(stage, cast, purse, record, named.get("circus_cannon"), tent);
        hammer = new Hammer(stage, cast, purse, named.get("circus_hammer"), tent);
        trapeze = new Trapeze(stage, cast, purse, named.get("circus_trapeze"), tent.box("play")[1], stage.at(TRAPEZE_EXIT));
        popcorn = new Popcorn(stage, cast, purse, named.get("circus_popcorn").at);
        games = List.of(cannon, hammer, trapeze);

        cast.add("ringmaster", "Domnul Aplauze", "artist_1", stage.at(tent.point("npc.ringmaster")), p -> talk());
        cast.add("popcorn", "Porumbita", "waiter_2", stage.at(tent.point("npc.popcorn")), popcorn::serve);
        cast.add("hammer", "Nea Ciocan", "coach_1", stage.at(tent.point("npc.hammer")), p -> {
            if (hammer.player() == null) cast.say("hammer", "Click pe mine cand linia e in auriu. Simplu, zic eu!");
            hammer.hit(p);
        });
        // Every game starts at somebody you can see (organizers, 2026-12-13). Apart from the visitors of life.yml under the swing.
        cast.add("gunner", "Tunarul Bum", "security_1", stage.at(GUNNER), cannon::board);
        cast.add("acrobat", "Acrobata Lili", "staff_2", stage.at(ACROBAT), p -> {
            if (trapeze.player() == null) cast.say("acrobat", "Hop sus! Tine-te de mine si apasa SPACE jos de tot.");
            trapeze.board(p);
        });
        for (int i = 0; i < AUDIENCE.size(); i++) cast.audience("spectator." + (i + 1), AUDIENCE.get(i), stage.at(tent.point("spectator." + (i + 1))));

        middle = stage.at(X, 82, Z);
        lights = new Lights(stage, X, Z);
        if (Bukkit.getPluginManager().isPluginEnabled("BetterModel")) {
            try {
                unhook = Models.onReload(() -> Bukkit.getScheduler().runTask(plugin, () -> {
                    if (scene != null) scene.refresh();
                }));
            } catch (LinkageError | RuntimeException e) {
                plugin.getLogger().warning("BetterModel: " + e);
            }
        }
        ticker = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20, 1);
        plugin.getLogger().info(tent.models().size() + " models in the Big Top, " + beach.models().size() + " scenes on the beaches");
    }

    private void end() {
        if (ticker != null) ticker.cancel();
        if (unhook != null) unhook.run();
        ticker = null;
        unhook = null;
        games.forEach(Game::stop);
        games = List.of();
        if (lights != null) lights.close();
        open = false;
        if (cast != null) cast.hide();
        if (scene != null) scene.close();
        if (stage != null) stage.close();
        scene = null;
        pressed.clear();
        jumping.clear();
        soft.clear();
    }

    private void tick() {
        ticks++;
        double now = stage.now();
        for (Game g : games) {
            Player before = g.player();
            g.tick(now);
            // Whoever just came down doesn't get hurt by the last bit of the fall.
            if (before != null && g.player() == null) soft.put(before.getUniqueId(), ticks + 60);
        }
        scene.tick(now);
        if (ticks % 10 != 0) return;
        scene.scan();
        soft.values().removeIf(t -> t < ticks);
        boolean near = !stage.near(middle, open ? SHUT : OPEN).isEmpty();
        if (near != open) {
            open = near;
            if (near) open();
            else shut();
        }
        if (!open) return;
        if (ticks % 100 == 0) lights.refresh(stage.near(middle, OPEN));
        act = cannon.act();
        cast.tick(act);
        if (ticks % 200 == 0) record.midnight();
        if (act != null) quiet = 0;
        else if (++quiet % 50 == 0) talk();
    }

    private void open() {
        lights.refresh(stage.near(middle, OPEN));
        cast.show();
        record.show();
        hammer.show();
        stage.sign(stage.at(GUNNER).add(0, 2.9, 0), "<b><#ff4fd8>TUNUL CU OAMENI</#ff4fd8></b>\n<white>Click pe Tunarul Bum</white>", .9f);
        stage.sign(stage.at(ACROBAT).add(0, 2.9, 0), "<b><#4fd8ff>TRAPEZUL</#4fd8ff></b>\n<white>Click pe Acrobata Lili</white>", .9f);
        Location cart = scene.props.stream().filter(p -> p.id.equals("circus_popcorn")).findFirst().orElseThrow().at;
        stage.sign(cart.clone().add(0, 3.4, 0), "<b><#ffd166>POPCORN</#ffd166></b>\n<white>Click pe Porumbita, e gratis</white>", .8f);
    }

    /** Nobody is near: every person, sign and click box goes away. The models close by themselves. */
    private void shut() {
        lights.close();
        games.forEach(Game::stop);
        cast.hide();
        record.hide();
        hammer.hide();
        stage.close();
    }

    private void talk() {
        List<String> lines = Cannon.idle();
        cast.say("ringmaster", lines.get(line++ % lines.size()));
    }

    private int status(com.mojang.brigadier.context.CommandContext<CommandSourceStack> c) {
        c.getSource().getSender().sendMessage("Circul: cort " + (open ? "deschis" : "gol") + ", modele vizibile "
                + scene.props.stream().filter(p -> p.model() != null).count() + " din " + scene.props.size() + ", jucatori "
                + games.stream().map(Game::player).filter(java.util.Objects::nonNull).map(Player::getName).toList());
        return Command.SINGLE_SUCCESS;
    }

    // ---- input ---------------------------------------------------------------------------------------------------

    private Game game(Player p) {
        for (Game g : games) if (g.player() == p) return g;
        return null;
    }

    /** One press of a mouse button can arrive as two events. */
    private boolean first(Player p) {
        Integer last = pressed.put(p.getUniqueId(), Bukkit.getCurrentTick());
        return last == null || Bukkit.getCurrentTick() - last > 2;
    }

    private boolean click(Player p, org.bukkit.entity.Entity on) {
        var action = stage.clicked(on);
        if (action == null) return false;
        if (!first(p)) return true;
        Game g = game(p);
        if (g != null) g.click();
        else action.accept(p);
        return true;
    }

    @EventHandler
    public void onUse(PlayerInteractEntityEvent e) {
        if (!stage.ours(e.getRightClicked())) return;
        e.setCancelled(true);
        if (e.getHand() == EquipmentSlot.HAND) click(e.getPlayer(), e.getRightClicked());
    }

    @EventHandler
    public void onAttack(PrePlayerAttackEntityEvent e) {
        if (!stage.ours(e.getAttacked())) return;
        e.setCancelled(true);
        click(e.getPlayer(), e.getAttacked());
    }

    @EventHandler
    public void onSwing(PlayerAnimationEvent e) {
        Game g = game(e.getPlayer());
        if (g != null && first(e.getPlayer())) g.click();
    }

    @EventHandler
    public void onInput(PlayerInputEvent e) {
        Player p = e.getPlayer();
        boolean down = e.getInput().isJump();
        if (down ? !jumping.add(p.getUniqueId()) : !jumping.remove(p.getUniqueId())) return;
        Game g = game(p);
        // The hammer is played standing, where SPACE is just a jump.
        if (g != null && g != hammer) g.space(down);
    }

    // ---- getting off, leaving ------------------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDismount(EntityDismountEvent e) {
        if (!(e.getEntity() instanceof Player p) || !stage.ours(e.getDismounted())) return;
        Game g = game(p);
        if (g == null) return;
        if (g.locked() && p.isOnline() && !p.isDead() && e.isCancellable()) {
            e.setCancelled(true);
            return;
        }
        // Moving a player inside this event is undone by the server, so the game ends on its next tick.
        soft.put(p.getUniqueId(), ticks + 60);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Game g = game(p);
        if (g != null && g != hammer || e.getCause() == EntityDamageEvent.DamageCause.FALL && soft.containsKey(p.getUniqueId())) e.setCancelled(true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        Game g = game(p);
        if (g != null) g.stop();
        pressed.remove(p.getUniqueId());
        jumping.remove(p.getUniqueId());
        scene.forget(p);
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent e) {
        scene.forget(e.getPlayer());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        scene.forget(e.getPlayer());
    }
}
