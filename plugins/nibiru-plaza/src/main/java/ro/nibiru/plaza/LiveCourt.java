package ro.nibiru.plaza;

import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/** A {@link Court} in the world: displays that are never saved, and particles and sounds for the people nearby. */
final class LiveCourt implements Court {

    private static final List<Color> CONFETTI = List.of(Color.fromRGB(0xff4f9a), Color.fromRGB(0xffd23e), Color.fromRGB(0x3fd8ff),
            Color.fromRGB(0x9dff4a), Color.fromRGB(0xb26bff), Color.fromRGB(0xff8a3d));
    private static final List<Material> FRUIT = List.of(Material.APPLE, Material.CARROT, Material.MELON_SLICE, Material.GLOW_BERRIES);

    private final Plugin plugin;
    private final NamespacedKey key;
    private final World world;
    private final Frame frame;
    private final String instrument;
    private final Color glow;
    private final Set<Thing> things = new HashSet<>();
    /** The people who see and hear this court right now, kept by {@link Booth}. */
    private Collection<Player> audience = List.of();
    private int layer;

    LiveCourt(Plugin plugin, NamespacedKey key, World world, Frame frame, String instrument, String glow) {
        this.plugin = plugin;
        this.key = key;
        this.world = world;
        this.frame = frame;
        this.instrument = "block.note_block." + instrument;
        this.glow = Color.fromRGB(TextColor.fromHexString(glow).value());
    }

    void audience(Collection<Player> audience) {
        this.audience = audience;
    }

    Location at(double u, double y, double v) {
        return new Location(world, frame.worldX(u, v), frame.y() + y, frame.worldZ(u, v));
    }

    // ---- things ---------------------------------------------------------------------------------------------------

    private final class Thing implements Prop {
        final Display display;
        final int born = Bukkit.getCurrentTick();
        final Transformation made;

        Thing(Display display) {
            this.display = display;
            this.made = display.getTransformation();
            things.add(this);
        }

        /** A change in the same tick as the birth arrives as if it had always been so, without any glide. */
        private void later(int ms, Consumer<Integer> change) {
            int ticks = Math.clamp(Math.round(ms / 50f), 0, 59);
            if (ticks == 0 || Bukkit.getCurrentTick() - born >= 2) change.accept(ticks);
            else Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (display.isValid()) change.accept(Math.max(1, ticks - 2));
            }, 2);
        }

        @Override
        public Prop to(double u, double y, double v, int ms) {
            if (ms > 2900) { // a display glides for 59 ticks at most: go there in legs
                leg(display.getLocation(), at(u, y, v), ms, 0);
                return this;
            }
            later(ms, ticks -> {
                display.setTeleportDuration(ticks);
                display.teleport(at(u, y, v));
            });
            return this;
        }

        private void leg(Location from, Location to, int ms, int done) {
            int step = Math.min(2500, ms - done);
            if (step <= 0) return;
            double k = (done + step) / (double) ms;
            later(step, ticks -> {
                display.setTeleportDuration(ticks);
                display.teleport(from.clone().add(to.clone().subtract(from).multiply(k)));
            });
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (display.isValid()) leg(from, to, ms, done + step);
            }, step / 50);
        }

        @Override
        public Prop size(double times, int ms) {
            later(ms, ticks -> {
                display.setInterpolationDelay(0);
                display.setInterpolationDuration(ticks);
                float k = (float) times;
                display.setTransformation(new Transformation(new Vector3f(made.getTranslation()).mul(k), made.getLeftRotation(),
                        new Vector3f(made.getScale()).mul(k), made.getRightRotation()));
            });
            return this;
        }

        @Override
        public Prop look(String look) {
            switch (display) {
                case BlockDisplay b -> b.setBlock(block(look));
                case ItemDisplay i -> i.setItemStack(item(look));
                case TextDisplay t -> t.text(Text.mm(look));
                default -> {
                }
            }
            return this;
        }

        @Override
        public void remove() {
            things.remove(this);
            display.remove();
        }
    }

    private static BlockData block(String id) {
        return Bukkit.createBlockData("minecraft:" + id);
    }

    private static ItemStack item(String id) {
        return ItemStack.of(Material.valueOf(id.toUpperCase(Locale.ROOT)));
    }

    private <T extends Display> Thing spawn(Class<T> type, double u, double y, double v, Consumer<T> dress) {
        return new Thing(world.spawn(at(u, y, v), type, d -> {
            d.setPersistent(false);
            d.setViewRange(0.45f); // about 30 blocks: the neighbours across the square see a little, the beach nothing
            d.setBrightness(new Display.Brightness(15, 15));
            d.getPersistentDataContainer().set(key, PersistentDataType.STRING, "court");
            dress.accept(d);
        }));
    }

    /** Centred on its point: {@code turn} in radians around the vertical, from south. */
    private static Transformation box(double width, double height, double depth, double turn) {
        Quaternionf q = new Quaternionf().rotationY((float) turn);
        Vector3f corner = q.transform(new Vector3f((float) -width / 2, 0, (float) -depth / 2));
        return new Transformation(corner, q, new Vector3f((float) width, (float) height, (float) depth), new Quaternionf());
    }

    private double turn() {
        return -Math.toRadians(frame.yaw());
    }

    /** Patches that overlap must not be at the same height, or they flicker. */
    private double lift() {
        return 0.012 + (layer++ % 24) * 0.002;
    }

    @Override
    public Prop panel(double u, double v, double width, double depth, String block) {
        double lift = lift();
        Thing t = spawn(BlockDisplay.class, u, 0, v, d -> {
            d.setBlock(block(block));
            Transformation flat = box(width, 0.03, depth, turn());
            flat.getTranslation().y = (float) lift;
            d.setTransformation(flat);
        });
        return t;
    }

    @Override
    public Prop block(String block, double u, double y, double v, double width, double height, double depth) {
        return spawn(BlockDisplay.class, u, y, v, d -> {
            d.setBlock(block(block));
            d.setTransformation(box(width, height, depth, turn()));
        });
    }

    @Override
    public Prop ribbon(double u1, double v1, double u2, double v2, double width, String block) {
        Location a = at(u1, 0, v1), b = at(u2, 0, v2);
        double dx = b.getX() - a.getX(), dz = b.getZ() - a.getZ();
        return spawn(BlockDisplay.class, (u1 + u2) / 2, 0.09 + lift(), (v1 + v2) / 2, d -> {
            d.setBlock(block(block));
            d.setTransformation(box(width, 0.06, Math.hypot(dx, dz) + width, Math.atan2(dx, dz)));
        });
    }

    @Override
    public Prop item(String item, double u, double y, double v, double size) {
        return spawn(ItemDisplay.class, u, y, v, d -> {
            d.setItemStack(item(item));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setBillboard(Display.Billboard.VERTICAL);
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f((float) size), new Quaternionf()));
        });
    }

    @Override
    public Prop text(String mini, double u, double y, double v, double size) {
        return spawn(TextDisplay.class, u, y, v, d -> {
            d.text(Text.mm(mini));
            d.setBillboard(Display.Billboard.CENTER);
            d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            d.setShadowed(true);
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f((float) size), new Quaternionf()));
        });
    }

    @Override
    public Prop only(Runner who, Prop prop) {
        if (prop instanceof Thing t) {
            t.display.setVisibleByDefault(false);
            Player p = Bukkit.getPlayer(who.id);
            if (p != null) p.showEntity(plugin, t.display);
        }
        return prop;
    }

    @Override
    public void clear() {
        List.copyOf(things).forEach(Thing::remove);
        layer = 0;
    }

    int size() {
        return things.size();
    }

    // ---- feeling ---------------------------------------------------------------------------------------------------

    @Override
    public void spark(Spark kind, double u, double y, double v, int count, double spread) {
        Location l = at(u, y, v);
        for (Player p : audience) spark(p, kind, l, count, spread);
    }

    @Override
    public void spark(Runner only, Spark kind, double u, double y, double v, int count, double spread) {
        Player p = Bukkit.getPlayer(only.id);
        if (p != null) spark(p, kind, at(u, y, v), count, spread);
    }

    private void spark(Player p, Spark kind, Location l, int n, double s) {
        switch (kind) {
            case BUBBLE -> {
                p.spawnParticle(Particle.BUBBLE_POP, l, n, s, s, s, 0.03);
                p.spawnParticle(Particle.DUST, l, n / 2, s, s, s, 0, new Particle.DustOptions(Color.fromRGB(0x8ff3ff), 1.1f));
            }
            case COIN -> p.spawnParticle(Particle.ITEM, l, n, s, s, s, 0.08, ItemStack.of(Material.GOLD_NUGGET));
            case CONFETTI -> {
                for (int i = 0; i < n; i++) p.spawnParticle(Particle.DUST, l, 1, s * 1.5, s, s * 1.5, 0,
                        new Particle.DustOptions(CONFETTI.get(i % CONFETTI.size()), 1.4f));
            }
            case STAR -> p.spawnParticle(Particle.FIREWORK, l, n, s, s, s, 0.06);
            case SMOKE -> p.spawnParticle(Particle.POOF, l, n, s, s, s, 0.02);
            case SPLASH -> {
                p.spawnParticle(Particle.SPLASH, l, n * 2, s, s / 2, s, 0.1);
                p.spawnParticle(Particle.FALLING_WATER, l, n, s, s, s, 0);
            }
            case FLASH -> {
                if (Particle.FLASH.getDataType() == Color.class) p.spawnParticle(Particle.FLASH, l, 1, 0, 0, 0, 0, Color.WHITE);
                else p.spawnParticle(Particle.FLASH, l, 1);
            }
            case FRUIT -> p.spawnParticle(Particle.ITEM, l, n, s, s, s, 0.1, ItemStack.of(FRUIT.get(ThreadLocalRandom.current().nextInt(FRUIT.size()))));
            case HEART -> p.spawnParticle(Particle.HEART, l, n, s, s / 2, s, 0);
            case SIGNAL -> p.spawnParticle(Particle.ELECTRIC_SPARK, l, n, s, s, s, 0.15);
            case GLOW -> p.spawnParticle(Particle.DUST, l, n, s, s / 4, s, 0, new Particle.DustOptions(glow, 1.2f));
        }
    }

    @Override
    public void note(int step) {
        play(step > 10 ? "block.note_block.bell" : instrument, 0.8f, Scale.pitch(step));
    }

    @Override
    public void note(Runner only, int step) {
        Player p = Bukkit.getPlayer(only.id);
        if (p != null) p.playSound(p, step > 10 ? "block.note_block.bell" : "block.note_block.pling", SoundCategory.RECORDS, 0.8f, Scale.pitch(step));
    }

    @Override
    public void thud(Runner only) {
        Player p = only == null ? null : Bukkit.getPlayer(only.id);
        if (only == null) play("block.note_block.bass", 0.8f, 0.55f);
        else if (p != null) p.playSound(p, "block.note_block.bass", SoundCategory.RECORDS, 0.8f, 0.6f);
    }

    @Override
    public void sound(String key, double volume, double pitch) {
        play(key, (float) volume, (float) pitch);
    }

    private void play(String key, float volume, float pitch) {
        Location middle = at(0, 1.5, 0);
        for (Player p : audience) p.playSound(middle, key, SoundCategory.RECORDS, volume, pitch);
    }

    @Override
    public void push(Runner who, double u, double y, double v) {
        Player p = Bukkit.getPlayer(who.id);
        if (p == null) return;
        Location zero = at(0, 0, 0), to = at(u, 0, v);
        p.setVelocity(new Vector(to.getX() - zero.getX(), y, to.getZ() - zero.getZ()));
    }
}
