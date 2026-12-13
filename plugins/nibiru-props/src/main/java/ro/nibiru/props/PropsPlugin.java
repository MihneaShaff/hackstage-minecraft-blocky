package ro.nibiru.props;

import com.mojang.brigadier.arguments.*;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.*;
import io.papermc.paper.entity.TeleportFlag;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.function.*;
import java.util.stream.Collectors;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;
import ro.nibiru.core.api.*;
import ro.nibiru.core.api.clock.WallTask;
import ro.nibiru.core.api.module.NibiruModule;

public final class PropsPlugin extends JavaPlugin implements NibiruModule, Listener {
  /** Distances in blocks: click boxes exist this close, commands reach this far. */
  private static final int CLICK = 24, REACH = 8;

  private NibiruCoreApi api;
  private WallTask pulse;
  private Path dir;
  private String worldName = "world";
  private boolean models;
  private Runnable unsubscribe = () -> {};
  private long nextScan;
  private Map<String, Kind> kinds = Map.of();
  private Map<String, Prop> landmarks = Map.of();
  private final Map<String, Placed> props = new LinkedHashMap<>();
  private final Map<UUID, Consumer<Player>> clicks = new HashMap<>();
  private final Map<UUID, Seat> riders = new HashMap<>();
  private final Set<String> unknown = new HashSet<>();

  public void onEnable() {
    Nibiru.api().modules().register(this, this);
  }

  public String id() {
    return "props";
  }

  static String tr(CommandSender p, String ro, String en) {
    return p instanceof Player player && player.locale().getLanguage().equals("ro") ? ro : en;
  }

  static int say(CommandSender p, String ro, String en, Object... args) {
    p.sendMessage(tr(p, ro, en).formatted(args));
    return 1;
  }

  // --- lifecycle ---

  public void enable(NibiruCoreApi api) {
    this.api = api;
    dir = api.moduleDataFolder(id());
    kinds = Kind.read(yaml("models.yml"));
    var y = yaml("swaps.yml");
    landmarks = new LinkedHashMap<>();
    for (String id : y.getKeys(false)) {
      var m = new HashMap<String, Object>(y.getConfigurationSection(id).getValues(false));
      m.put("id", id);
      landmarks.put(id, Prop.read(m));
    }
    models = Bukkit.getPluginManager().isPluginEnabled("BetterModel");
    if (models) unsubscribe = Models.onReload(() -> Bukkit.getScheduler().runTask(this, this::reload));
    else getLogger().warning("BetterModel is missing, so no props are shown");
    reload();
    commands();
    Bukkit.getPluginManager().registerEvents(this, this);
    pulse = api.clock().every(this, api.clock().now(), Duration.ofMillis(50), this::pulse);
  }

  public void disable() {
    unsubscribe.run();
    if (pulse != null) pulse.cancel();
    HandlerList.unregisterAll((Listener) this);
    clear();
  }

  public void reload() {
    clear();
    unknown.clear();
    var y = YamlConfiguration.loadConfiguration(dir.resolve("props.yml").toFile());
    worldName = y.getString("world", "world");
    for (Prop p : read(y)) if (props.put(p.id(), new Placed(p)) != null) getLogger().warning("Duplicate prop id " + p.id());
    barriers();
  }

  private void clear() {
    props.values().forEach(Placed::close);
    props.clear();
  }

  private YamlConfiguration yaml(String resource) {
    return YamlConfiguration.loadConfiguration(new InputStreamReader(getResource(resource), StandardCharsets.UTF_8));
  }

  private List<Prop> read(YamlConfiguration y) {
    var out = new ArrayList<Prop>();
    for (var m : y.getMapList("props")) {
      try {
        out.add(Prop.read(m));
      } catch (RuntimeException e) {
        getLogger().warning("Skipped a prop: " + e.getMessage() + " in " + m);
      }
    }
    return out;
  }

  private void save() {
    var y = new YamlConfiguration();
    y.set("world", worldName);
    y.set("props", props.values().stream().map(p -> p.prop.write()).toList());
    write("props.yml", List.of(y.saveToString()));
    barriers();
  }

  /** Replaces the file in one step, so a crash leaves either the old or the new one. */
  private boolean write(String name, List<String> lines) {
    Path file = dir.resolve(name), part = dir.resolve(name + ".part");
    try {
      Files.createDirectories(file.getParent());
      Files.write(part, lines);
      Files.move(part, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
      return true;
    } catch (IOException e) {
      getLogger().severe("Saving " + file + " failed: " + e);
      return false;
    }
  }

  private List<String> lines(String name) {
    try {
      return Files.exists(dir.resolve(name)) ? Files.readAllLines(dir.resolve(name)) : List.of();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private World world() {
    return Bukkit.getWorld(worldName);
  }

  private Swap.Grid grid() {
    World w = world();
    return new Swap.Grid() {
      public String get(Swap.Cell c) {
        return w.getBlockAt(c.x(), c.y(), c.z()).getBlockData().getAsString();
      }

      public void set(Swap.Cell c, String state) {
        w.getBlockAt(c.x(), c.y(), c.z()).setBlockData(Bukkit.createBlockData(state), false);
      }
    };
  }

  /** Solid props stand on real barrier blocks. barriers.txt lists the ones we placed, so only those are ever removed. */
  private void barriers() {
    if (world() == null) return;
    var grid = grid();
    var want = new LinkedHashSet<Swap.Cell>();
    for (Placed p : props.values())
      if (p.prop.solid() != null) want.addAll(p.prop.cells(p.prop.solid().length == 0 ? p.kind.solid() : p.prop.solid()));
    var have = Swap.read(lines("barriers.txt"));
    var keep = new LinkedHashMap<Swap.Cell, String>();
    for (var c : want) {
      if (have.containsKey(c)) keep.put(c, have.get(c));
      else if (grid.get(c).equals(Swap.AIR)) keep.put(c, "minecraft:barrier");
    }
    if (keep.keySet().equals(have.keySet())) return;
    var both = new LinkedHashMap<>(have);
    both.putAll(keep);
    if (!write("barriers.txt", Swap.write(both))) return;
    for (var c : both.keySet()) {
      if (!keep.containsKey(c) && Swap.material(grid.get(c)).equals("minecraft:barrier")) grid.set(c, Swap.AIR);
      else if (!have.containsKey(c)) grid.set(c, "minecraft:barrier");
    }
    write("barriers.txt", Swap.write(keep));
  }

  // --- showing ---

  @SuppressWarnings("removal") // RETAIN_PASSENGERS is on its way out, but build 64 still has it.
  private void pulse() {
    for (Seat s : List.copyOf(riders.values()))
      if (s.bone != null) {
        Location at = s.spot();
        if (at != null) s.chair.teleport(at, TeleportFlag.EntityState.RETAIN_PASSENGERS);
      }
    long time = api.clock().now().toEpochMilli();
    if (time < nextScan) return;
    nextScan = time + 500;
    if (world() != null) for (Placed p : List.copyOf(props.values())) p.scan();
  }

  final class Placed {
    final Prop prop;
    final Kind kind;
    final Set<Player> viewers = new HashSet<>();
    final List<Entity> boxes = new ArrayList<>();
    final List<Seat> seats = new ArrayList<>();
    Models model;

    Placed(Prop prop) {
      this.prop = prop;
      kind = kinds.getOrDefault(prop.model(), Kind.PLAIN);
      if (prop.seats())
        for (int i = 0; i < Math.max(1, kind.count()); i++)
          for (double[] s : kind.seats()) seats.add(new Seat(this, s, kind.bone() == null ? null : kind.bone() + "%02d".formatted(i)));
    }

    Location center() {
      return new Location(world(), prop.x(), prop.y(), prop.z(), (float) prop.yaw(), 0);
    }

    void scan() {
      Location at = center();
      // 8 blocks of slack so a model does not flicker for someone walking along the edge.
      var near = api.audiences().near(at, kind.view() + 8);
      for (Player p : List.copyOf(viewers)) if (!near.contains(p)) leave(p);
      var fresh = near.stream().filter(p -> !viewers.contains(p) && p.getLocation().distance(at) <= kind.view()).toList();
      viewers.addAll(fresh);
      if (viewers.isEmpty()) {
        close();
        return;
      }
      if (model == null) model = create(at);
      if (model == null) return;
      fresh.forEach(model::show);
      boxes(viewers.stream().filter(p -> p.getLocation().distance(at) <= CLICK).toList());
    }

    private Models create(Location at) {
      if (!models || unknown.contains(prop.model())) return null;
      try {
        Models m = Models.create(prop, at);
        // While BetterModel is still loading it knows no models at all. That is not a typo in props.yml.
        if (m == null && !Models.ids().isEmpty() && unknown.add(prop.model()))
          getLogger().warning("Unknown model " + prop.model() + " (first used by " + prop.id() + ")");
        if (m != null) viewers.forEach(m::show);
        return m;
      } catch (LinkageError | RuntimeException e) {
        models = false;
        getLogger().warning("BetterModel: " + e);
        return null;
      }
    }

    private void boxes(List<Player> close) {
      if (seats.isEmpty()) return;
      if (close.isEmpty() || boxes.stream().anyMatch(e -> !e.isValid())) removeBoxes();
      if (close.isEmpty()) return;
      if (boxes.isEmpty()) {
        if (kind.bone() != null) box(center(), 6, 3, p -> board(p, this));
        else
          for (Seat s : seats) {
            Location at = s.spot();
            double top = at.getY() + .35, low = Math.max(prop.y(), at.getY() - .6);
            at.setY(low);
            box(at, .9f, (float) (top - low), p -> sit(p, s));
          }
      }
      for (Entity e : boxes) api.audiences().show(PropsPlugin.this, e, close);
    }

    private void box(Location at, float width, float height, Consumer<Player> action) {
      var e =
          api.audiences()
              .spawnFor(
                  PropsPlugin.this,
                  at,
                  Interaction.class,
                  List.<Player>of(),
                  i -> {
                    i.setInteractionWidth(width);
                    i.setInteractionHeight(height);
                    i.setResponsive(true);
                  });
      boxes.add(e);
      clicks.put(e.getUniqueId(), action);
    }

    private void removeBoxes() {
      for (Entity e : boxes) {
        clicks.remove(e.getUniqueId());
        e.remove();
      }
      boxes.clear();
    }

    void leave(Player p) {
      if (viewers.remove(p) && model != null) model.hide(p);
    }

    void close() {
      for (Seat s : seats) if (s.rider != null) free(s);
      removeBoxes();
      if (model != null) model.close();
      model = null;
      viewers.clear();
    }
  }

  // --- sitting ---

  final class Seat {
    final Placed on;
    final double[] place;
    final String bone;
    Player rider;
    Location from;
    Display chair;

    Seat(Placed on, double[] place, String bone) {
      this.on = on;
      this.place = place;
      this.bone = bone;
    }

    Location spot() {
      Location at = on.center();
      if (bone == null) {
        double[] v = on.prop.at(place[0], place[1], place[2]);
        at.set(v[0], v[1], v[2]);
      } else {
        at = on.model == null ? null : on.model.at(bone, place);
        if (at == null) return null;
      }
      at.setYaw((float) (on.prop.yaw() + place[3]));
      return at;
    }
  }

  private void board(Player p, Placed ride) {
    ride.seats.stream()
        .filter(s -> s.rider == null && s.spot() != null)
        .min(Comparator.comparingDouble(s -> s.spot().getY()))
        .filter(s -> s.spot().getY() - ride.prop.y() < 6)
        .ifPresentOrElse(
            s -> sit(p, s),
            () -> p.sendActionBar(Component.text(tr(p, "Asteapta urmatoarea gondola.", "Wait for the next gondola."))));
  }

  private void sit(Player p, Seat s) {
    if (p.isInsideVehicle() || p.isSneaking() || p.isDead()) return;
    if (s.rider != null) {
      p.sendActionBar(Component.text(tr(p, "Ocupat. Te rog!", "Taken. Te rog!")));
      return;
    }
    Location at = s.spot();
    if (at == null) return;
    // The chair is an empty display. Everyone who sees the rider must know it, or they would see them standing.
    var chair =
        at.getWorld()
            .spawn(
                at,
                ItemDisplay.class,
                d -> {
                  d.setPersistent(false);
                  d.setTeleportDuration(2);
                });
    s.from = p.getLocation();
    p.setRotation(at.getYaw(), 0);
    if (!chair.addPassenger(p)) {
      chair.remove();
      return;
    }
    s.rider = p;
    s.chair = chair;
    riders.put(p.getUniqueId(), s);
    p.sendActionBar(Component.text(tr(p, "Shift ca sa te ridici", "Sneak to get up")));
    api.telemetry().track("props.sit", p.getUniqueId(), Map.of("prop", s.on.prop.id(), "model", s.on.prop.model()));
  }

  private void free(Seat s) {
    Player p = s.rider;
    Display chair = s.chair;
    s.rider = null;
    s.chair = null;
    riders.remove(p.getUniqueId());
    Location was = chair.getLocation();
    if (chair.equals(p.getVehicle())) p.leaveVehicle();
    chair.remove();
    // Someone who was teleported away from the seat stays where they went.
    if (p.isDead() || !p.getWorld().equals(was.getWorld()) || p.getLocation().distance(was) > 3) return;
    Location exit = exit(s);
    exit.setYaw(p.getYaw());
    exit.setPitch(p.getPitch());
    p.teleport(exit);
  }

  /** Back to where they came from, or beside the seat if that spot has no floor any more (they may have been flying). */
  private Location exit(Seat s) {
    if (standable(s.from)) return s.from;
    boolean ride = s.bone != null;
    double step = ride ? 5 : 1.4, x = ride ? 0 : s.place[0], z = ride ? 0 : s.place[2];
    for (double[] d : new double[][] {{0, -step}, {step, 0}, {-step, 0}, {0, step}}) {
      double[] v = s.on.prop.at(x + d[0], 0, z + d[1]);
      Location at = new Location(s.from.getWorld(), v[0], v[1], v[2]);
      if (standable(at)) return at;
    }
    return s.from;
  }

  private static boolean standable(Location at) {
    Block feet = at.clone().add(0, .1, 0).getBlock();
    return feet.isPassable()
        && !feet.isLiquid()
        && feet.getRelative(0, 1, 0).isPassable()
        && !feet.getRelative(0, -1, 0).isPassable();
  }

  @EventHandler
  public void use(PlayerInteractEntityEvent e) {
    var action = clicks.get(e.getRightClicked().getUniqueId());
    if (action == null) return;
    e.setCancelled(true);
    if (e.getHand() == EquipmentSlot.HAND) action.accept(e.getPlayer());
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void dismount(EntityDismountEvent e) {
    Seat s = riders.get(e.getEntity().getUniqueId());
    if (s == null || !e.getDismounted().equals(s.chair)) return;
    // Moving a player inside this event is undone by the server, so wait for the next tick.
    Bukkit.getScheduler().runTask(this, () -> {
          if (e.getDismounted().equals(s.chair)) free(s);
        });
  }

  @EventHandler
  public void quit(PlayerQuitEvent e) {
    Seat s = riders.get(e.getPlayer().getUniqueId());
    if (s != null) free(s);
    forget(e.getPlayer());
  }

  // A client drops every model when it changes world or respawns, so show them again on the next scan.
  @EventHandler
  public void world(PlayerChangedWorldEvent e) {
    forget(e.getPlayer());
  }

  @EventHandler
  public void respawn(PlayerRespawnEvent e) {
    forget(e.getPlayer());
  }

  private void forget(Player p) {
    props.values().forEach(x -> x.leave(p));
  }

  // --- commands ---

  private void commands() {
    var root = Commands.literal(id()).requires(s -> s.getSender().hasPermission("nibiru.admin"));
    root.then(Commands.literal("place").then(word("model", this::modelIds).executes(c -> player(c, p -> place(p, arg(c, "model"))))));
    root.then(Commands.literal("remove").executes(c -> player(c, this::remove)));
    root.then(Commands.literal("list").executes(c -> list(c.getSource().getSender())));
    root.then(
        Commands.literal("move")
            .executes(c -> player(c, p -> move(p, q -> q.moved(half(p.getX()), p.getY(), half(p.getZ()), q.yaw()))))
            .then(number("dx").then(number("dy").then(number("dz").executes(c -> player(c, p -> move(p, q ->
                q.moved(q.x() + num(c, "dx"), q.y() + num(c, "dy"), q.z() + num(c, "dz"), q.yaw()))))))));
    root.then(
        Commands.literal("turn")
            .then(number("degrees").executes(c -> player(c, p -> move(p, q ->
                q.moved(q.x(), q.y(), q.z(), Math.floorMod(Math.round(q.yaw() + num(c, "degrees")), 360)))))));
    root.then(Commands.literal("reload").executes(c -> {
          reload();
          return say(c.getSource().getSender(), "Decor reincarcat • %d", "Props reloaded • %d", props.size());
        }));
    root.then(
        Commands.literal("plan")
            .executes(c -> plan(c.getSource().getSender(), null))
            .then(
                Commands.literal("apply")
                    .executes(c -> plan(c.getSource().getSender(), ""))
                    .then(word("group", () -> layout().stream().map(Prop::group).collect(Collectors.toCollection(TreeSet::new)))
                        .executes(c -> plan(c.getSource().getSender(), arg(c, "group"))))));
    for (boolean on : new boolean[] {true, false})
      root.then(Commands.literal(on ? "swap" : "unswap").then(word("landmark", landmarks::keySet).executes(c -> {
            CommandSender s = c.getSource().getSender();
            String id = arg(c, "landmark");
            if (!landmarks.containsKey(id) || world() == null) return say(s, "Alege dintre %s", "Pick one of %s", landmarks.keySet());
            return on ? swap(s, id) : unswap(s, id);
          })));
    api.commands().register(id(), root);
  }

  private static RequiredArgumentBuilder<CommandSourceStack, String> word(String name, Supplier<? extends Collection<String>> all) {
    return Commands.argument(name, StringArgumentType.word()).suggests((c, b) -> {
          all.get().stream().filter(s -> s.startsWith(b.getRemainingLowerCase())).forEach(b::suggest);
          return b.buildFuture();
        });
  }

  private static RequiredArgumentBuilder<CommandSourceStack, Double> number(String name) {
    return Commands.argument(name, DoubleArgumentType.doubleArg());
  }

  private static String arg(CommandContext<?> c, String name) {
    return StringArgumentType.getString(c, name);
  }

  private static double num(CommandContext<?> c, String name) {
    return DoubleArgumentType.getDouble(c, name);
  }

  private int player(CommandContext<CommandSourceStack> c, ToIntFunction<Player> action) {
    CommandSender s = c.getSource().getSender();
    if (!(s instanceof Player p)) return say(s, "Doar jucatori", "Players only");
    if (!p.getWorld().getName().equals(worldName)) return say(p, "Decorul e in lumea %s", "Props live in the world %s", worldName);
    return action.applyAsInt(p);
  }

  private Collection<String> modelIds() {
    var ids = new TreeSet<>(kinds.keySet());
    if (models) ids.addAll(Models.ids());
    return ids;
  }

  private static double half(double v) {
    return Math.round(v * 2) / 2.;
  }

  private int place(Player p, String model) {
    if (models && !Models.ids().contains(model)) return say(p, "BetterModel nu are modelul %s", "BetterModel has no model %s", model);
    Block b = p.getTargetBlockExact(REACH);
    Location at = b == null ? p.getLocation() : b.getLocation().add(.5, b.isPassable() ? 0 : 1, .5);
    int n = 1;
    while (props.containsKey(model + "-" + n)) n++;
    // It looks back at whoever places it.
    double yaw = Math.floorMod(Math.round(p.getYaw() / 15) * 15 + 180, 360);
    var prop = new Prop(model + "-" + n, model, half(at.getX()), at.getY(), half(at.getZ()), yaw, 1, null, null, true);
    props.put(prop.id(), new Placed(prop));
    save();
    return say(p, "Pus • %s", "Placed • %s", prop.id());
  }

  /** Nearest prop in reach. Swapped landmarks are left to unswap. */
  private Placed nearest(Player p) {
    Placed near =
        props.values().stream()
            .filter(x -> !landmarks.containsKey(x.prop.id()))
            .min(Comparator.comparingDouble(x -> x.center().distanceSquared(p.getLocation())))
            .filter(x -> x.center().distance(p.getLocation()) <= REACH)
            .orElse(null);
    if (near == null) say(p, "Niciun obiect la %d blocuri.", "No prop within %d blocks.", REACH);
    return near;
  }

  private int remove(Player p) {
    Placed near = nearest(p);
    if (near == null) return 0;
    near.close();
    props.remove(near.prop.id());
    save();
    return say(p, "Scos • %s", "Removed • %s", near.prop.id());
  }

  private int move(Player p, UnaryOperator<Prop> change) {
    Placed near = nearest(p);
    if (near == null) return 0;
    near.close();
    Prop to = change.apply(near.prop);
    props.put(to.id(), new Placed(to));
    save();
    return say(p, "Mutat • %s • %s", "Moved • %s • %s", to.id(), where(to));
  }

  private static String where(Prop p) {
    return String.format(Locale.ROOT, "%.1f %.1f %.1f yaw %.0f", p.x(), p.y(), p.z(), p.yaw());
  }

  private int list(CommandSender s) {
    var groups = props.values().stream().collect(Collectors.groupingBy(x -> x.prop.group(), TreeMap::new, Collectors.counting()));
    say(s, "Decor • %d • %s", "Props • %d • %s", props.size(), groups);
    var all = props.values().stream();
    if (s instanceof Player p && p.getWorld().getName().equals(worldName))
      all = all.sorted(Comparator.comparingDouble(x -> x.center().distanceSquared(p.getLocation())));
    all.limit(10).forEach(x -> s.sendMessage(x.prop.id() + " • " + x.prop.model() + " • " + where(x.prop)));
    return 1;
  }

  // --- the shipped layout ---

  private List<Prop> layout() {
    return read(yaml("layout.yml"));
  }

  /** Reports the layout against the live world, or (group not null, "" = all) adds what is missing and unobstructed. */
  private int plan(CommandSender s, String group) {
    if (world() == null) return say(s, "Lumea %s lipseste", "World %s is missing", worldName);
    var counts = new TreeMap<String, int[]>();
    var blocked = new ArrayList<String>();
    int added = 0;
    for (Prop p : layout()) {
      if (group != null && !group.isEmpty() && !group.equals(p.group())) continue;
      int[] n = counts.computeIfAbsent(p.group(), k -> new int[2]);
      n[1]++;
      if (props.containsKey(p.id())) n[0]++;
      else if (obstructed(p)) blocked.add(p.id());
      else if (group != null) {
        props.put(p.id(), new Placed(p));
        n[0]++;
        added++;
      }
    }
    if (added > 0) save();
    say(s, "Plan • puse/total", "Plan • placed/total");
    counts.forEach((g, n) -> s.sendMessage(g + " • " + n[0] + "/" + n[1]));
    if (!blocked.isEmpty()) say(s, "Loc ocupat, sarite • %s", "Spot taken, skipped • %s", blocked);
    return group == null ? say(s, "Pune-le cu /nebuniru props plan apply [grup]", "Place them with /nebuniru props plan apply [group]") : 1;
  }

  /** Builders may have changed the spot since the layout was made. */
  private boolean obstructed(Prop p) {
    Block b = world().getBlockAt((int) Math.floor(p.x()), (int) Math.floor(p.y()), (int) Math.floor(p.z()));
    Kind kind = kinds.getOrDefault(p.model(), Kind.PLAIN);
    if (kind.hang())
      return !b.getRelative(0, -1, 0).isPassable() || !b.getRelative(0, -2, 0).isPassable() || b.isPassable();
    return b.getRelative(0, -1, 0).isPassable()
        || !b.getRelative(0, 1, 0).isPassable()
        || !b.isPassable()
        || p.cells(kind.solid()).stream().anyMatch(c -> !world().getBlockAt(c.x(), c.y(), c.z()).isPassable());
  }

  // --- landmarks ---

  private int swap(CommandSender s, String id) {
    String file = "swap/" + id + ".txt";
    if (Files.exists(dir.resolve(file))) return say(s, "%s e deja model.", "%s is already a model.", id);
    Prop prop = landmarks.get(id);
    if (!models || !Models.ids().contains(prop.model()))
      return say(s, "BetterModel nu are modelul %s", "BetterModel has no model %s", prop.model());
    Map<Swap.Cell, String> landmark;
    try (var in = new BufferedReader(new InputStreamReader(getResource(file), StandardCharsets.UTF_8))) {
      landmark = Swap.read(in.lines().toList());
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    var saved = Swap.standing(landmark, grid());
    if (saved.isEmpty()) return say(s, "Nu gasesc blocurile pentru %s", "The blocks of %s are not there", id);
    var signs = signs(landmark.keySet());
    var lines = new ArrayList<String>();
    signs.forEach(t -> lines.add("# sign " + t.getUniqueId() + " " + t.getViewRange()));
    lines.addAll(Swap.write(saved));
    // Nothing is cleared until the copy is on disk and reads back the same.
    if (!write(file, lines) || !Swap.read(lines(file)).equals(saved)) return say(s, "Salvarea a esuat, nimic schimbat.", "Saving failed, nothing changed.");
    Swap.clear(saved, grid());
    signs.forEach(t -> t.setViewRange(0));
    props.put(id, new Placed(prop));
    save();
    return say(s, "%s • %d blocuri salvate si scoase, %d schimbate de altcineva au ramas.",
        "%s • %d blocks saved and cleared, %d changed by someone else were left.", id, saved.size(), landmark.size() - saved.size());
  }

  private int unswap(CommandSender s, String id) {
    String file = "swap/" + id + ".txt";
    if (!Files.exists(dir.resolve(file))) return say(s, "%s e deja din blocuri.", "%s is already made of blocks.", id);
    Placed model = props.remove(id);
    if (model != null) model.close();
    save();
    var lines = lines(file);
    var saved = Swap.read(lines);
    Swap.restore(saved, grid());
    signs(saved.keySet()); // loads their chunks
    for (String line : lines) {
      String[] a = line.split(" ");
      if (line.startsWith("# sign ") && Bukkit.getEntity(UUID.fromString(a[2])) instanceof TextDisplay t) t.setViewRange(Float.parseFloat(a[3]));
    }
    try {
      Files.move(dir.resolve(file), dir.resolve("swap/" + id + ".restored.txt"), StandardCopyOption.REPLACE_EXISTING);
    } catch (IOException e) {
      getLogger().severe("Renaming " + file + " failed: " + e);
    }
    return say(s, "%s • %d blocuri puse la loc.", "%s • %d blocks restored.", id, saved.size());
  }

  /** The generator's text displays on a landmark. The model brings its own lettering, so they are hidden, not deleted. */
  private List<TextDisplay> signs(Set<Swap.Cell> cells) {
    var box = new org.bukkit.util.BoundingBox();
    boolean first = true;
    for (var c : cells) {
      var one = new org.bukkit.util.BoundingBox(c.x(), c.y(), c.z(), c.x() + 1, c.y() + 1, c.z() + 1);
      box = first ? one : box.union(one);
      first = false;
    }
    box.expand(1);
    var out = new ArrayList<TextDisplay>();
    for (int x = (int) Math.floor(box.getMinX()) >> 4; x <= (int) Math.floor(box.getMaxX()) >> 4; x++)
      for (int z = (int) Math.floor(box.getMinZ()) >> 4; z <= (int) Math.floor(box.getMaxZ()) >> 4; z++)
        for (Entity e : world().getChunkAt(x, z).getEntities())
          if (e instanceof TextDisplay t && t.getScoreboardTags().contains("nibiru_prop") && box.contains(t.getLocation().toVector())) out.add(t);
    return out;
  }
}
