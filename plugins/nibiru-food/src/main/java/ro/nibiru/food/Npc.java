package ro.nibiru.food;

import io.papermc.paper.datacomponent.item.ResolvableProfile;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.key.Key;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.data.Openable;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.profile.PlayerTextures;
import ro.nibiru.core.api.path.PathFinder;
import ro.nibiru.core.api.path.RouteOptions;
import ro.nibiru.core.api.path.RoutePoint;

/** A member of staff or a guest: walks, carries, sits and talks. */
final class Npc {
    private static final Set<String> SLIM = Set.of("staff_2", "waiter_2", "bartender_1", "dj_1", "artist_2", "parent_2",
            "teen_2", "teen_4", "kid_2");

    final Mannequin body;
    private final FoodModule m;
    private final Place place;
    double x, y, z;
    private float yaw;
    private List<double[]> path;
    private int next;
    private double[] goal;
    private double reach, stuck, ghost, look;
    private int detours, question;
    /** Waiting for the answer of the resort's route finder. */
    private boolean asking;
    /** The last {@link #go} found no way, or the way was closed while walking. */
    boolean lost;
    private ItemDisplay chair;
    private TextDisplay bubble;
    private double bubbleUntil;
    private Location door;
    private double doorUntil;
    /** A tray with the first dish, in front of the body while it walks. */
    List<Prop> carrying = List.of();

    Npc(FoodModule m, Place place, String skin, Layout.Spot at, String name) {
        this.m = m;
        this.place = place;
        x = at.x();
        z = at.z();
        double floor = place.grid.floor((int) Math.floor(x), (int) Math.floor(z), at.y());
        y = Double.isNaN(floor) ? at.y() : floor;
        yaw = at.yaw();
        body = place.world.spawn(location(), Mannequin.class, b -> {
            m.tag(b);
            skin(b, skin);
            b.setDescription(null);
            b.setInvulnerable(true);
            b.setSilent(true);
            b.setCollidable(false);
            b.setGravity(false);
            b.setImmovable(true);
            b.setRemoveWhenFarAway(false);
            if (name != null) {
                b.customName(Look.mm(name));
                b.setCustomNameVisible(false);
            }
        });
    }

    private void skin(Mannequin b, String skin) {
        try {
            b.setProfile(ResolvableProfile.resolvableProfile()
                    .uuid(UUID.nameUUIDFromBytes(("nibiru-npc:" + skin).getBytes(StandardCharsets.UTF_8)))
                    .skinPatch(patch -> patch.body(Key.key("nibiru:entity/npc/" + skin))
                            .model(SLIM.contains(skin) ? PlayerTextures.SkinModel.SLIM : PlayerTextures.SkinModel.CLASSIC))
                    .build());
            var parts = b.getSkinParts();
            parts.setHatsEnabled(true);
            b.setSkinParts(parts);
        } catch (LinkageError | RuntimeException e) {
            m.warnOnce("NPC skins are not available: " + e);
        }
    }

    /** Apron in the colour of the restaurant. */
    void uniform(String color) {
        var apron = new ItemStack(Material.LEATHER_CHESTPLATE);
        apron.editMeta(LeatherArmorMeta.class, meta -> meta.setColor(Color.fromRGB(Integer.parseInt(color.substring(1), 16))));
        body.getEquipment().setChestplate(apron);
    }

    void hold(ItemStack stack) {
        body.getEquipment().setItemInMainHand(stack);
    }

    Location location() {
        return new Location(place.world, x, y, z, yaw, 0);
    }

    double distance(Layout.Spot to) {
        return Math.abs(y - to.y()) > 2.2 ? 99 : to.flat(x, z);
    }

    boolean walking() {
        return path != null || asking;
    }

    /** Starts walking; false (and {@link #lost}) when there is no way there. */
    boolean go(double tx, double ty, double tz, double reach) {
        goal = new double[]{tx, ty, tz};
        this.reach = reach;
        detours = 0;
        ghost = 0;
        question++;
        asking = false;
        return plan();
    }

    /**
     * Second choice, when the search inside the building finds nothing: the resort's own route finder, which also knows
     * the long way round. It doesn't know chairs and people, so it is never the first choice. False without one.
     */
    boolean ask() {
        var finder = PathFinder.find().orElse(null);
        if (finder == null || goal == null) return false;
        int mine = ++question;
        path = null;
        asking = true;
        lost = false;
        var to = new Location(place.world, goal[0], goal[1], goal[2]);
        finder.route(location(), to, new RouteOptions(Math.clamp(reach, .5, 6), Duration.ofSeconds(3), List.of(), true)).thenAccept(route -> {
            if (mine != question || !body.isValid()) return;
            asking = false;
            lost = !route.found();
            if (lost) return;
            var steps = new ArrayList<double[]>();
            for (double at = 0; at < route.length(); at += .5) steps.add(array(route.at(at)));
            steps.add(array(route.at(route.length())));
            path = steps;
            next = 1;
            stuck = 0;
        });
        return true;
    }

    private static double[] array(RoutePoint p) {
        return new double[]{p.x(), p.y(), p.z()};
    }

    boolean go(Layout.Spot to, double reach) {
        return go(to.x(), to.y(), to.z(), reach);
    }

    private boolean plan() {
        stand();
        path = place.grid.path(new double[]{x, y, z}, goal, reach, place.cost(this));
        next = 1;
        stuck = 0;
        lost = path == null;
        if (path != null && path.size() < 2) path = null;
        return !lost;
    }

    void stop() {
        question++;
        asking = false;
        path = null;
    }

    void face(double tx, double tz) {
        yaw = (float) Math.toDegrees(Math.atan2(x - tx, tz - z));
        turn(yaw, 0);
    }

    void face(float to) {
        yaw = to;
        turn(yaw, 0);
    }

    private void turn(float yaw, float pitch) {
        body.setRotation(yaw, pitch);
    }

    void tick(double now, double dt) {
        if (bubble != null && (now > bubbleUntil || !bubble.isValid())) {
            bubble.remove();
            bubble = null;
        }
        if (door != null && now > doorUntil) {
            if (near(door.getX() + .5, door.getZ() + .5) > 1.1) door(false);
            else doorUntil = now + .5;
        }
        if (path == null) {
            if (chair == null && now > look) {
                look = now + .4;
                glance();
            }
            return;
        }
        double[] to = path.get(next);
        double dx = to[0] - x, dz = to[2] - z, flat = Math.hypot(dx, dz);
        if (flat > .01) {
            float wanted = (float) Math.toDegrees(Math.atan2(-dx, dz));
            float d = ((wanted - yaw) % 360 + 540) % 360 - 180;
            yaw += Math.clamp(d, (float) (-540 * dt), (float) (540 * dt));
            if (ghost <= 0 && blocked(dx / flat, dz / flat)) {
                turn(yaw, 0);
                wait(now, dt);
                return;
            }
        }
        ghost -= dt;
        stuck = Math.max(0, stuck - dt);
        double step = m.menu().settings().speed() * dt, whole = Math.sqrt(flat * flat + Math.pow(to[1] - y, 2));
        double h = floorAhead(dx, dz, flat, Math.min(step, flat));
        if (Double.isNaN(h)) {   // somebody built a wall here since the route was made
            place.grid.forget();
            if (++detours > 4 || !plan() && !ask()) {
                path = null;
                lost = true;
            }
            return;
        }
        if (whole <= step) {
            x = to[0];
            y = to[1];
            z = to[2];
            if (++next >= path.size()) path = null;
        } else {
            x += dx / whole * step;
            y += (to[1] - y) / whole * step;
            z += dz / whole * step;
        }
        open(now);
        body.teleport(location());
        carry();
        if (bubble != null) bubble.teleport(location().add(0, 2.35, 0));
    }

    private double floorAhead(double dx, double dz, double flat, double step) {
        if (flat < .01) return y;
        int cx = (int) Math.floor(x + dx / flat * (step + .3)), cz = (int) Math.floor(z + dz / flat * (step + .3));
        if (cx == (int) Math.floor(x) && cz == (int) Math.floor(z)) return y;
        double[] to = path.get(next);
        for (double h : new double[]{y, to[1], y + .5, y - .5}) {
            double f = place.grid.look(cx, cz, h);
            if (!Double.isNaN(f)) return f;
        }
        return Double.NaN;
    }

    /** Someone stands right in front. */
    private boolean blocked(double dx, double dz) {
        for (Player p : place.people) {
            if (p.getGameMode() == GameMode.SPECTATOR || p.isInsideVehicle()) continue;
            var at = p.getLocation();
            double px = at.getX() - x, pz = at.getZ() - z, d = Math.hypot(px, pz);
            if (d < .95 && Math.abs(at.getY() - y) < 1.5 && px * dx + pz * dz > .25 * d) return true;
        }
        return false;
    }

    /** Waits politely, then walks around, then squeezes through: nobody can hold a waiter hostage. */
    private void wait(double now, double dt) {
        double before = stuck;
        stuck += dt;
        if (before < .4 && stuck >= .4) say(m.text("blocked_way"), now);
        if (before < 1.1 && stuck >= 1.1 && detours < 3) {
            double keep = stuck;
            detours++;
            if (!plan()) return;
            stuck = keep;
        }
        if (stuck > 2.4) ghost = 1.5;
    }

    private double near(double ox, double oz) {
        return Math.hypot(ox - x, oz - z);
    }

    private void open(double now) {
        var block = place.world.getBlockAt((int) Math.floor(x), (int) Math.floor(y + .1), (int) Math.floor(z));
        if (!(block.getBlockData() instanceof Openable o) || o.isOpen() || !Place.doorway(block.getType())) return;
        if (door != null) door(false);
        door = block.getLocation();
        door(true);
        doorUntil = now + 1;
    }

    private void door(boolean open) {
        var block = door.getBlock();
        if (block.getBlockData() instanceof Openable o && o.isOpen() != open) {
            o.setOpen(open);
            block.setBlockData(o, false);
            if (o instanceof org.bukkit.block.data.type.Door d) {
                var other = block.getRelative(0, d.getHalf() == org.bukkit.block.data.Bisected.Half.BOTTOM ? 1 : -1, 0);
                if (other.getBlockData() instanceof org.bukkit.block.data.type.Door half) {
                    half.setOpen(open);
                    other.setBlockData(half, false);
                }
            }
        }
        if (!open) door = null;
    }

    private void glance() {
        Player best = null;
        double d = 4;
        for (Player p : place.people) {
            double away = near(p.getLocation().getX(), p.getLocation().getZ());
            if (away < d && Math.abs(p.getLocation().getY() - y) < 2 && p.getGameMode() != GameMode.SPECTATOR) {
                d = away;
                best = p;
            }
        }
        if (best == null) turn(yaw, 0);
        else turn((float) Math.toDegrees(Math.atan2(x - best.getLocation().getX(), best.getLocation().getZ() - z)), 0);
    }

    void carry() {
        for (int i = 0; i < carrying.size(); i++) {
            double a = Math.toRadians(yaw);
            var at = location().add(-Math.sin(a) * .5, i == 0 ? 1.0 : 1.06, Math.cos(a) * .5);
            at.setYaw(yaw + 180);
            carrying.get(i).move(at);
        }
    }

    void drop() {
        carrying.forEach(Prop::remove);
        carrying = List.of();
    }

    void sit(Layout.Spot seat, double top, double toX, double toZ) {
        stand();
        path = null;
        x = seat.x();
        z = seat.z();
        y = top;
        face(toX, toZ);
        chair = chair(m, place.world, location());
        body.teleport(location());
        chair.addPassenger(body);
        turn(yaw, 0);
    }

    /** The invisible thing both players and NPCs sit on: the seat of their trousers is where it is. Not a living thing, so the food bar stays. */
    static ItemDisplay chair(FoodModule m, org.bukkit.World world, Location at) {
        return world.spawn(at, ItemDisplay.class, m::tag);
    }

    boolean seated() {
        return chair != null;
    }

    void stand() {
        if (chair == null) return;
        body.leaveVehicle();
        chair.remove();
        chair = null;
        double[] at = place.grid.beside(new double[]{x, y - .5, z}, place.cost(null));
        if (at != null) {
            x = at[0];
            y = at[1];
            z = at[2];
        }
        body.teleport(location());
    }

    void say(String line, double now) {
        if (line == null || line.isEmpty()) return;
        var text = Look.mm(line);
        bubbleUntil = now + 4;
        if (bubble != null && bubble.isValid()) {
            bubble.text(text);
            return;
        }
        bubble = place.world.spawn(location().add(0, seated() ? 1.75 : 2.35, 0), TextDisplay.class, d -> {
            m.tag(d);
            d.text(text);
            d.setBillboard(Display.Billboard.CENTER);
            d.setLineWidth(150);
            d.setBackgroundColor(Color.fromARGB(190, 18, 10, 31));
            d.setShadowed(true);
            d.setTeleportDuration(2);
            d.setViewRange(.35f);
            var t = d.getTransformation();
            t.getScale().set(.62f);
            d.setTransformation(t);
        });
    }

    boolean valid() {
        return body.isValid();
    }

    void remove() {
        if (door != null) door(false);
        drop();
        if (bubble != null) bubble.remove();
        if (chair != null) chair.remove();
        body.remove();
    }
}
