package ro.nibiru.ui;

import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import net.kyori.adventure.text.Component;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Display;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import io.netty.buffer.Unpooled;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Shows {@link Sheet}s full screen. Everything exists only on that player's client: text displays that the pack's text
 * shader draws flat on the screen, a seat that holds the camera still, and spectator mode, which hides the hand and the
 * hotbar but still reports clicks. The head rotation is the mouse (same numbers as tools/shaders/canvas.glsl). The
 * server keeps the player standing where they were.
 */
final class Canvas implements Listener {

    interface Listen {
        /** A click on {@code action}, or sneaking with a page that leads back somewhere. */
        void pressed(Player player, Action action);

        void closed(Player player);
    }

    private static final float REACH_YAW = 24f, REACH_PITCH = 13.5f, SLACK = 1.5f;
    private static final double EYE = 1.62, SEAT = 0.6;
    private static final int SPARE = 160;       // new displays need a client tick to show up, so most are made up front
    private static final double NAMES = 64;     // how far the game shows names
    private static final String HANDLER = "nibiru_canvas";
    /** Player metadata while a menu covers the screen; HUDs of other plugins hide meanwhile (docs/HUD.md). */
    static final String COVER = "nebuniru.fullscreen";

    /** What a player does with mouse and keyboard while the menu is open. The server must not act on it. */
    private static final Set<Class<?>> SWALLOWED = Set.of(
            ServerboundMovePlayerPacket.Pos.class, ServerboundMovePlayerPacket.PosRot.class, ServerboundMovePlayerPacket.Rot.class,
            ServerboundMovePlayerPacket.StatusOnly.class, ServerboundMoveVehiclePacket.class, ServerboundPaddleBoatPacket.class,
            ServerboundPlayerInputPacket.class, ServerboundPlayerActionPacket.class, ServerboundPlayerCommandPacket.class,
            ServerboundPunchPacket.class, ServerboundAttackPacket.class, ServerboundInteractPacket.class, ServerboundUseItemPacket.class,
            ServerboundUseItemOnPacket.class, ServerboundSetCarriedItemPacket.class, ServerboundPlayerAbilitiesPacket.class,
            ServerboundSpectatorActionPacket.class, ServerboundTeleportToEntityPacket.class, ServerboundPickItemFromBlockPacket.class,
            ServerboundPickItemFromEntityPacket.class, ServerboundSetCreativeModeSlotPacket.class);

    private final JavaPlugin plugin;
    private final Listen listen;
    private final Map<UUID, Session> sessions = new HashMap<>();
    private final BukkitTask ticker;

    Canvas(JavaPlugin plugin, Listen listen) {
        this.plugin = plugin;
        this.listen = listen;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        ticker = Bukkit.getScheduler().runTaskTimer(plugin, () -> List.copyOf(sessions.values()).forEach(Session::tick), 1, 1);
    }

    void shutdown() {
        ticker.cancel();
        HandlerList.unregisterAll(this);
        List.copyOf(sessions.values()).forEach(s -> s.close(true));
    }

    void show(Player player, Sheet sheet) {
        Session s = sessions.get(player.getUniqueId());
        if (s == null) {
            sessions.put(player.getUniqueId(), s = new Session(player));
            player.setMetadata(COVER, new FixedMetadataValue(plugin, true));
        }
        s.show(sheet);
    }

    void close(Player player) {
        Session s = sessions.get(player.getUniqueId());
        if (s != null) s.close(true);
    }

    boolean isOpen(Player player) {
        return sessions.containsKey(player.getUniqueId());
    }

    /** Id of the page on screen, or null. */
    String page(Player player) {
        Session s = sessions.get(player.getUniqueId());
        return s == null ? null : s.sheet.id;
    }

    // ------------------------------------------------------------------ anything that needs the real world back

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        Session s = sessions.get(e.getPlayer().getUniqueId());
        if (s != null) s.close(false);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        Session s = sessions.get(e.getPlayer().getUniqueId());
        if (s != null && !s.closing) s.close(true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMode(PlayerGameModeChangeEvent e) {
        close(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent e) {
        close(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p) close(p);
    }

    // ------------------------------------------------------------------ one open menu

    private static final class Slot {
        final TextDisplay display;
        final Entity handle;
        Sheet.Item shown = Sheet.Item.BLANK;

        Slot(TextDisplay display) {
            this.display = display;
            this.handle = ((CraftEntity) display).getHandle();
        }
    }

    private final class Session extends ChannelInboundHandlerAdapter {
        private final Player player;
        private final ServerPlayer handle;
        private final Channel channel;
        private final Location at;
        private final Entity seat;
        private final List<Slot> slots = new ArrayList<>();
        private final List<org.bukkit.entity.Entity> hidden = new ArrayList<>();
        private Sheet sheet;
        private Sheet.Zone under;
        private int patience;                       // ticks until the client has surely seen our last rotation
        private boolean closing;

        // Written by the network thread.
        private volatile float yaw, pitch;
        private volatile Input input;
        private boolean clicked, sneaking;

        Session(Player player) {
            this.player = player;
            handle = ((CraftPlayer) player).getHandle();
            channel = handle.connection.connection.channel;
            at = player.getLocation();
            sneaking = player.isSneaking();
            seat = ((CraftEntity) player.getWorld().createEntity(at, TextDisplay.class)).getHandle();

            List<Packet<? super ClientGamePacketListener>> packets = new ArrayList<>();
            packets.add(add(seat, at.getY() + SEAT));
            for (int i = 0; i < SPARE; i++) addSlot(packets);
            packets.add(new ClientboundGameEventPacket(ClientboundGameEventPacket.CHANGE_GAME_MODE, 3));
            packets.add(riders(seat.getId(), player.getEntityId()));
            packets.add(new ClientboundPlayerRotationPacket(0, false, 0, false));
            packets.add(new ClientboundSetActionBarTextPacket(net.minecraft.network.chat.Component.empty()));   // hides "press shift to dismount"
            send(packets);
            hideNames();
            patience = roundTrip() + 5;
            channel.pipeline().addBefore("packet_handler", HANDLER, this);
        }

        /** The game draws names through walls, so also through the menu. Whoever wears one near the player is away meanwhile. */
        private void hideNames() {
            for (org.bukkit.entity.Entity e : player.getNearbyEntities(NAMES, NAMES, NAMES)) {
                boolean named = e instanceof Player || e instanceof Mannequin || e.isCustomNameVisible()
                        || e instanceof TextDisplay t && t.isSeeThrough();
                if (!named || !player.canSee(e)) continue;
                player.hideEntity(plugin, e);
                hidden.add(e);
            }
        }

        void show(Sheet next) {
            sheet = next;
            under = next.at(mouseX(), mouseY());
            draw();
        }

        private void draw() {
            List<Sheet.Item> items = sheet.items(under);
            List<Packet<? super ClientGamePacketListener>> packets = new ArrayList<>();
            while (slots.size() < items.size()) addSlot(packets);
            for (int i = 0; i < slots.size(); i++) {
                Slot slot = slots.get(i);
                Sheet.Item item = i < items.size() ? items.get(i) : Sheet.Item.BLANK;
                if (item.equals(slot.shown)) continue;
                apply(slot, item);
                var changes = slot.handle.getEntityData().packDirty();
                if (changes != null) packets.add(new ClientboundSetEntityDataPacket(slot.handle.getId(), changes));
            }
            if (!packets.isEmpty()) send(packets);
        }

        private void addSlot(List<Packet<? super ClientGamePacketListener>> packets) {
            TextDisplay d = player.getWorld().createEntity(at, TextDisplay.class);
            d.setBillboard(Display.Billboard.CENTER);
            d.setTextOpacity((byte) 253);           // what the shader looks for
            d.setDefaultBackground(false);
            d.setBackgroundColor(org.bukkit.Color.fromARGB(0));
            d.setLineWidth(100_000);
            d.setViewRange(1000);
            Slot slot = new Slot(d);
            apply(slot, Sheet.Item.BLANK);
            slots.add(slot);
            packets.add(add(slot.handle, at.getY() + EYE));
            var data = slot.handle.getEntityData().packDirty();
            if (data != null) packets.add(new ClientboundSetEntityDataPacket(slot.handle.getId(), data));
        }

        private static void apply(Slot slot, Sheet.Item item) {
            TextDisplay d = slot.display;
            d.text(item.text());
            d.setShadowed(item.shadow());
            d.setAlignment(item.left() ? TextDisplay.TextAlignment.LEFT : TextDisplay.TextAlignment.CENTER);
            d.setBrightness(new Display.Brightness(item.param(), item.mode().ordinal()));
            // The game draws text at 1/40 block per pixel: 40 makes one font pixel one canvas unit.
            d.setTransformation(new Transformation(new Vector3f(item.x(), item.y(), item.z()), new Quaternionf(),
                    new Vector3f(item.scaleX() * 40, item.scaleY() * 40, 40), new Quaternionf()));
            slot.shown = item;
        }

        // -------------------------------------------------------------- mouse

        private double mouseX() {
            return Sheet.WIDTH * (0.5 + 0.5 * Math.clamp(yaw / REACH_YAW, -1, 1));
        }

        private double mouseY() {
            return Sheet.HEIGHT * (0.5 + 0.5 * Math.clamp(pitch / REACH_PITCH, -1, 1));
        }

        private int roundTrip() {
            return player.getPing() / 50 + 2;
        }

        void tick() {
            if (patience > 0) {
                patience--;
            } else {
                // The mouse stops at the edge of the screen, so the head must not turn on either.
                float dx = over(yaw, REACH_YAW), dy = over(pitch, REACH_PITCH);
                if (dx != 0 || dy != 0) {
                    handle.connection.send(new ClientboundPlayerRotationPacket(dx, true, dy, true));
                    patience = roundTrip();
                }
            }
            Sheet.Zone now = sheet.at(mouseX(), mouseY());
            if (now != under) {
                under = now;
                if (sheet.hintArea != null) draw();
            }
        }

        private static float over(float angle, float reach) {
            return Math.abs(angle) > reach + SLACK ? Math.copySign(reach, angle) - angle : 0;
        }

        private void press() {
            if (closing) return;
            Sheet.Zone zone = sheet.at(mouseX(), mouseY());
            player.resetIdleDuration();
            if (zone != null && zone.action() != null) listen.pressed(player, zone.action());
        }

        private void back() {
            if (!closing) listen.pressed(player, sheet.back == null ? Action.of(Action.Verb.CLOSE) : sheet.back);
        }

        @Override
        public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
            if (msg instanceof ServerboundMovePlayerPacket move && move.hasRotation()) {
                yaw = move.getYRot(yaw);
                pitch = move.getXRot(pitch);
            } else if (msg instanceof ServerboundSpectatorActionPacket) {
                clicked = true;
            } else if (msg instanceof ServerboundClientTickEndPacket && clicked) {
                // The client reports the click before this tick's head rotation, so wait for that one.
                clicked = false;
                main(this::press);
            } else if (msg instanceof ServerboundPlayerInputPacket(Input keys)) {
                input = keys;
                if (keys.shift() && !sneaking) main(this::back);
                sneaking = keys.shift();
            }
            if (!SWALLOWED.contains(msg.getClass())) super.channelRead(ctx, msg);
        }

        private void main(Runnable task) {
            if (plugin.isEnabled()) Bukkit.getScheduler().runTask(plugin, task);
        }

        // -------------------------------------------------------------- end

        void close(boolean restore) {
            if (closing) return;
            closing = true;
            sessions.remove(player.getUniqueId());
            player.removeMetadata(COVER, plugin);
            channel.eventLoop().execute(() -> {
                if (channel.pipeline().get(HANDLER) == this) channel.pipeline().remove(HANDLER);
            });
            if (restore) {
                int[] ids = new int[slots.size() + 1];
                ids[0] = seat.getId();
                for (int i = 0; i < slots.size(); i++) ids[i + 1] = slots.get(i).handle.getId();
                List<Packet<? super ClientGamePacketListener>> packets = new ArrayList<>();
                packets.add(new ClientboundRemoveEntitiesPacket(ids));
                packets.add(new ClientboundGameEventPacket(ClientboundGameEventPacket.CHANGE_GAME_MODE, handle.gameMode.getGameModeForPlayer().getId()));
                packets.add(new ClientboundPlayerAbilitiesPacket(handle.getAbilities()));
                if (handle.getVehicle() != null) packets.add(new ClientboundSetPassengersPacket(handle.getVehicle()));
                send(packets);
                // Also makes the server ignore movement that is still on its way from the menu.
                handle.connection.teleport(handle.getX(), handle.getY(), handle.getZ(), at.getYaw(), at.getPitch());
                if (input != null) handle.connection.handlePlayerInput(new ServerboundPlayerInputPacket(input));
            }
            for (org.bukkit.entity.Entity e : hidden) if (restore && e.isValid()) player.showEntity(plugin, e);
            listen.closed(player);
        }

        // -------------------------------------------------------------- packets

        private void send(List<Packet<? super ClientGamePacketListener>> packets) {
            handle.connection.send(new ClientboundBundlePacket(packets));
        }

        private ClientboundAddEntityPacket add(Entity e, double y) {
            return new ClientboundAddEntityPacket(e.getId(), e.getUUID(), at.getX(), y, at.getZ(), 0, 0, e.getType(), 0, Vec3.ZERO, 0);
        }

        private static ClientboundSetPassengersPacket riders(int vehicle, int rider) {
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            buf.writeVarInt(vehicle);
            buf.writeVarIntArray(new int[]{rider});
            return ClientboundSetPassengersPacket.STREAM_CODEC.decode(buf);
        }
    }
}
