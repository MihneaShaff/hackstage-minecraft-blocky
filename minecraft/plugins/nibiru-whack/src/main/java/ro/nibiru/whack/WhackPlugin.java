package ro.nibiru.whack;

import static ro.nibiru.whack.Rules.*;

import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.io.*;
import java.time.Duration;
import java.util.*;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.*;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.plugin.java.JavaPlugin;
import ro.nibiru.core.api.*;
import ro.nibiru.core.api.clock.WallTask;
import ro.nibiru.core.api.module.NibiruModule;

public final class WhackPlugin extends JavaPlugin implements NibiruModule, Listener {
  private NibiruCoreApi api;
  private WallTask pulse;
  private File file;
  private final List<Machine> machines = new ArrayList<>();
  private final Map<UUID, Machine> clicks = new HashMap<>();
  private boolean models;

  public void onEnable() {
    Nibiru.api().modules().register(this, this);
  }

  public String id() {
    return "whack";
  }

  long now() {
    return api.clock().now().toEpochMilli();
  }

  static String tr(CommandSender p, String ro, String en) {
    return p instanceof Player player && player.locale().getLanguage().equals("ro") ? ro : en;
  }

  public void enable(NibiruCoreApi api) {
    this.api = api;
    file = api.moduleDataFolder(id()).resolve("machines.yml").toFile();
    models = Bukkit.getPluginManager().isPluginEnabled("BetterModel");
    reload();
    var root = Commands.literal(id()).requires(s -> s.getSender().hasPermission("nibiru.admin"));
    for (String action : List.of("place", "remove", "list"))
      root.then(
          Commands.literal(action).executes(ctx -> command(ctx.getSource().getSender(), action)));
    api.commands().register(id(), root);
    Bukkit.getPluginManager().registerEvents(this, this);
    pulse =
        api.clock()
            .every(
                this,
                api.clock().now(),
                Duration.ofMillis(50),
                () -> {
                  long time = now();
                  for (Machine m : machines) m.update(time);
                });
  }

  public void disable() {
    if (pulse != null) pulse.cancel();
    HandlerList.unregisterAll((Listener) this);
    clear();
  }

  void clear() {
    machines.forEach(Machine::clear);
    machines.clear();
  }

  public void reload() {
    clear();
    var y = YamlConfiguration.loadConfiguration(file);
    for (String key : y.getKeys(false)) {
      var data = y.getConfigurationSection(key);
      if (data == null) continue;
      var m =
          new Machine(
              key,
              data.getString("world", "world"),
              data.getDouble("x"),
              data.getDouble("y"),
              data.getDouble("z"),
              (float) data.getDouble("yaw"));
      for (String row : data.getStringList("top")) {
        try {
          String[] a = row.split(" ");
          rank(m.board, new Result(UUID.fromString(a[0]), a[1], Integer.parseInt(a[2])));
        } catch (RuntimeException e) {
          getLogger().warning("Invalid score for " + key);
        }
      }
      machines.add(m);
    }
  }

  void save() {
    var y = new YamlConfiguration();
    for (Machine m : machines) {
      var data = y.createSection(m.id);
      data.set("world", m.world);
      data.set("x", m.x);
      data.set("y", m.y);
      data.set("z", m.z);
      data.set("yaw", m.yaw);
      data.set(
          "top", m.board.stream().map(r -> r.id() + " " + r.name() + " " + r.score()).toList());
    }
    try {
      y.save(file);
    } catch (IOException e) {
      getLogger().severe("Saving " + file + " failed: " + e);
    }
  }

  int command(CommandSender sender, String action) {
    if (action.equals("list")) {
      sender.sendMessage(tr(sender, "Aparate • ", "Machines • ") + machines.size());
      for (Machine m : machines)
        sender.sendMessage(
            m.id
                + " • "
                + m.world
                + " "
                + Math.floor(m.x)
                + " "
                + Math.floor(m.y)
                + " "
                + Math.floor(m.z));
      return 1;
    }
    if (!(sender instanceof Player p)) {
      sender.sendMessage("Players only");
      return 0;
    }
    Location l = p.getLocation();
    Machine near =
        machines.stream()
            .filter(m -> m.world.equals(l.getWorld().getName()))
            .min(Comparator.comparingDouble(m -> m.center().distanceSquared(l)))
            .orElse(null);
    if (action.equals("remove")) {
      if (near == null || near.center().distance(l) > 6) {
        p.sendMessage(tr(p, "Niciun aparat aici.", "No machine here."));
        return 0;
      }
      near.clear();
      machines.remove(near);
      p.sendMessage(tr(p, "Aparat scos • ", "Removed • ") + near.id);
    } else {
      if (near != null && near.center().distance(l) < 5.5) {
        p.sendMessage(tr(p, "Prea aproape de alt aparat.", "Too close to another machine."));
        return 0;
      }
      Machine m =
          new Machine(
              UUID.randomUUID().toString().substring(0, 8),
              l.getWorld().getName(),
              l.getX(),
              l.getY(),
              l.getZ(),
              90 * Math.round(l.getYaw() / 90));
      machines.add(m);
      p.sendMessage(tr(p, "Aparat instalat • ", "Placed • ") + m.id);
    }
    save();
    return 1;
  }

  @EventHandler
  public void use(PlayerInteractEntityEvent e) {
    Machine m = clicks.get(e.getRightClicked().getUniqueId());
    if (m == null) return;
    e.setCancelled(true);
    if (e.getHand() == EquipmentSlot.HAND) m.click(e.getPlayer(), e.getRightClicked(), true);
  }

  @EventHandler
  public void useAt(PlayerInteractAtEntityEvent e) {
    use(e);
  }

  @EventHandler
  public void attack(PrePlayerAttackEntityEvent e) {
    Machine m = clicks.get(e.getAttacked().getUniqueId());
    if (m != null) {
      e.setCancelled(true);
      m.click(e.getPlayer(), e.getAttacked(), false);
    }
  }

  @EventHandler
  public void quit(PlayerQuitEvent e) {
    for (Machine m : machines) {
      if (m.player == e.getPlayer()) m.finish(false);
      m.leave(e.getPlayer());
    }
  }

  final class Machine {
    final String id, world;
    final double x, y, z;
    final float yaw;
    final List<Result> board = new ArrayList<>();
    final Set<Player> viewers = new HashSet<>();
    final List<Visual> visuals = new ArrayList<>();
    final List<Entity> entities = new ArrayList<>();
    final List<Target> targets = new ArrayList<>();
    Player player;
    TextDisplay label;
    Rules rules;
    Deque<Pop> queue;
    long start, nextScan;
    int countdown;

    Machine(String id, String world, double x, double y, double z, float yaw) {
      this.id = id;
      this.world = world;
      this.x = x;
      this.y = y;
      this.z = z;
      this.yaw = yaw;
    }

    Location center() {
      return new Location(Bukkit.getWorld(world), x, y, z, yaw, 0);
    }

    Location at(double dx, double dy, double dz) {
      double a = Math.toRadians(yaw);
      return center()
          .add(
              (dx * Math.cos(a) - dz * Math.sin(a)) / 16,
              dy / 16,
              (dx * Math.sin(a) + dz * Math.cos(a)) / 16);
    }

    <E extends Entity> E spawn(Location at, Class<E> type, Consumer<E> setup) {
      E e = api.audiences().spawnFor(WhackPlugin.this, at, type, viewers, setup);
      entities.add(e);
      return e;
    }

    Interaction box(Location at, float width, float height) {
      Interaction e =
          spawn(
              at,
              Interaction.class,
              i -> {
                i.setInteractionWidth(width);
                i.setInteractionHeight(height);
                i.setResponsive(true);
              });
      clicks.put(e.getUniqueId(), this);
      return e;
    }

    void remove(Entity e) {
      clicks.remove(e.getUniqueId());
      entities.remove(e);
      e.remove();
    }

    Visual model(String name, Location at) {
      if (!models) return null;
      Visual v = null;
      try {
        v = Models.create(name, at);
        if (v != null) {
          visuals.add(v);
          for (Player viewer : viewers) v.show(viewer);
        }
        return v;
      } catch (LinkageError | RuntimeException e) {
        if (v != null) {
          visuals.remove(v);
          v.close();
        }
        models = false;
        getLogger().warning("BetterModel: " + e);
        return null;
      }
    }

    ItemDisplay item(Location at, Material material, float w, float h, float depth) {
      return spawn(
          at,
          ItemDisplay.class,
          d -> {
            d.setItemStack(ItemStack.of(material));
            var transform = d.getTransformation();
            transform.getScale().set(w, h, depth);
            d.setTransformation(transform);
          });
    }

    void build() {
      if (model("cabinet", center()) == null) {
        item(at(0, 6, 0), Material.PURPLE_CONCRETE, 5, .75f, 4);
        item(at(0, 36, 28), Material.MAGENTA_CONCRETE, 5, 1, .25f);
        for (int i = 0; i < 9; i++) {
          Location spot = hole(i);
          item(spot.clone().subtract(0, .14, 0), Material.CYAN_CONCRETE, 1, .25f, 1);
          item(spot.clone().subtract(0, .03, 0), Material.BLACK_CONCRETE, .85f, .06f, .85f);
        }
      }
      // Separate low start pads leave every target unobstructed.
      for (int i = 0; i < 9; i++) box(hole(i).subtract(0, .85, 0), 1.25f, .85f);
      for (int i = -2; i <= 2; i++) {
        box(at(i * 16, 31, 28), 1, 1.35f);
        box(at(i * 16, 0, -23), 1, .78f);
      }
      label =
          spawn(
              at(0, 55, 23),
              TextDisplay.class,
              d -> {
                d.setBillboard(Display.Billboard.CENTER);
                d.setAlignment(TextDisplay.TextAlignment.CENTER);
              });
      display();
    }

    Location hole(int i) {
      return at((i % 3 - 1) * 21, 14 + 3 * (i / 3), -20 + 18 * (i / 3));
    }

    void leave(Player p) {
      if (viewers.remove(p)) {
        visuals.forEach(v -> v.hide(p));
        entities.forEach(e -> api.audiences().hide(WhackPlugin.this, e, List.of(p)));
      }
    }

    void scan() {
      var nearby =
          Bukkit.getWorld(world) == null ? List.<Player>of() : api.audiences().near(center(), 32);
      for (Player p : List.copyOf(viewers)) if (!nearby.contains(p)) leave(p);
      if (nearby.isEmpty() || entities.stream().anyMatch(e -> !e.isValid())) {
        if (label != null) clear();
        if (nearby.isEmpty()) return;
      }
      for (Player p : nearby)
        if (viewers.add(p)) {
          visuals.forEach(v -> v.show(p));
          entities.forEach(e -> api.audiences().show(WhackPlugin.this, e, List.of(p)));
        }
      if (label == null) build();
    }

    void clear() {
      player = null;
      targets.clear();
      visuals.forEach(Visual::close);
      visuals.clear();
      List.copyOf(entities).forEach(this::remove);
      viewers.clear();
      label = null;
    }

    // The shared display uses symbols so every client sees the same score.
    void display() {
      String s =
          player == null
              ? "§e▶ 45s  §f+1  §6★ +5  §c! -3"
                  + (board.isEmpty()
                      ? ""
                      : "\n§b♛ " + board.getFirst().name() + " • " + board.getFirst().score())
              : "§e"
                  + player.getName()
                  + "  §f"
                  + (countdown > 0
                      ? "▶ " + countdown
                      : "★ "
                          + rules.score
                          + "   ⏱ "
                          + Math.max(0, (ROUND - (now() - start) + 999) / 1000)
                          + "s   ×"
                          + rules.combo);
      Component text = LegacyComponentSerializer.legacySection().deserialize(s);
      if (!text.equals(label.text())) label.text(text);
    }

    void click(Player p, Entity e, boolean right) {
      if (!viewers.contains(p) || !inRange(p)) return;
      if (player == null) {
        if (!right) return;
        if (machines.stream().anyMatch(m -> m.player == p)) return;
        player = p;
        rules = new Rules();
        queue = new ArrayDeque<>(schedule(new Random()));
        start = now() + 3000;
        countdown = 0;
        p.sendMessage(
            tr(
                p,
                "Da-i la cap! Cartita +1, aur +5, crab -3. La fiecare 5 la rand primesti +2!",
                "Bonk away! Mole +1, gold +5, crab -3. Every 5 in a row earns +2!"));
        update(now());
      } else if (player != p) {
        p.sendActionBar(
            Component.text(tr(p, "Joaca acum • ", "Now playing • ") + player.getName()));
      } else
        for (Target t : targets)
          if (t.box == e && now() - start < t.pop.end()) {
            rules.hit(t.pop.kind());
            t.retire(true, now());
            boolean bomb = t.pop.kind() == Kind.BOMB;
            effect(
                t.pos,
                bomb ? "entity.villager.no" : "entity.slime.squish",
                bomb ? Particle.SMOKE : Particle.CRIT);
            display();
            break;
          }
    }

    boolean inRange(Player p) {
      return p.isOnline()
          && !p.isDead()
          && p.getWorld() == Bukkit.getWorld(world)
          && center().distanceSquared(p.getLocation()) <= 36;
    }

    void effect(Location pos, String sound, Particle particle) {
      var crowd = api.audiences().near(pos, 16);
      for (Player p : crowd) p.playSound(pos, "minecraft:" + sound, .7f, 1.4f);
      if (particle != null)
        api.audiences()
            .particle(crowd, particle, pos.clone().add(0, .6, 0), 10, .2, .2, .2, .04, null);
    }

    void update(long time) {
      if (time >= nextScan) {
        nextScan = time + 500;
        scan();
      }
      if (player == null) return;
      if (!inRange(player)) {
        finish(false);
        return;
      }
      long elapsed = time - start;
      if (elapsed >= ROUND) {
        finish(true);
        return;
      }
      if (elapsed < 0) {
        int n = (int) ((-elapsed + 999) / 1000);
        if (countdown != n) {
          countdown = n;
          effect(center(), "block.note_block.hat", null);
          display();
        }
        return;
      }
      if (countdown > 0) {
        countdown = 0;
        effect(center(), "block.note_block.pling", Particle.HAPPY_VILLAGER);
      }
      targets.removeIf(t -> t.update(time, elapsed));
      while (!queue.isEmpty() && queue.peek().start() <= elapsed) {
        Pop pop = queue.remove();
        if (elapsed < pop.end()) targets.add(new Target(pop));
        else rules.miss(pop.kind());
      }
      display();
    }

    void finish(boolean complete) {
      for (Target t : targets) t.close();
      targets.clear();
      Player p = player;
      player = null;
      if (complete) {
        rank(board, new Result(p.getUniqueId(), p.getName(), rules.score));
        save();
        effect(center(), "entity.player.levelup", Particle.FIREWORK);
        p.sendMessage(
            tr(p, "Concediu pentru cartite! Scor • ", "Moles on vacation! Score • ")
                + rules.score
                + "\n♛ Top 10");
        int i = 0;
        for (Result r : board) p.sendMessage(++i + ". " + r.name() + " • " + r.score());
      } else if (p.isOnline()) p.sendMessage(tr(p, "Ai iesit din joc.", "You left the game."));
      display();
    }

    final class Target {
      final Pop pop;
      final Location pos;
      final Visual visual;
      Interaction box;
      ItemDisplay fallback;
      boolean idle;
      long until;

      Target(Pop pop) {
        this.pop = pop;
        pos = hole(pop.hole());
        box = box(pos, .82f, .9f);
        visual =
            model(
                switch (pop.kind()) {
                  case MOLE -> "mole";
                  case GOLD -> "mole_gold";
                  case BOMB -> "bomb";
                },
                pos);
        if (visual != null) visual.animate("pop");
        else
          fallback =
              item(
                  pos.clone().add(0, .4, 0),
                  switch (pop.kind()) {
                    case MOLE -> Material.BROWN_WOOL;
                    case GOLD -> Material.GOLD_BLOCK;
                    case BOMB -> Material.TNT;
                  },
                  .78f,
                  .8f,
                  .78f);
      }

      boolean update(long time, long elapsed) {
        if (box == null) {
          if (time >= until) {
            close();
            return true;
          }
        } else if (elapsed >= pop.end()) {
          rules.miss(pop.kind());
          retire(false, time);
        } else if (!idle && elapsed >= pop.start() + 180) {
          idle = true;
          if (visual != null) visual.animate("idle");
        }
        return false;
      }

      void retire(boolean hit, long time) {
        remove(box);
        box = null;
        until = time + (hit ? 340 : 200);
        if (visual != null) visual.animate(hit ? "hit" : "hide");
        if (fallback != null) {
          remove(fallback);
          fallback = null;
        }
      }

      void close() {
        if (box != null) remove(box);
        if (fallback != null) remove(fallback);
        if (visual != null) {
          visuals.remove(visual);
          visual.close();
        }
      }
    }
  }
}
