package ro.nibiru.events.rides;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import ro.nibiru.events.util.Props;

/**
 * The models of one ride, standing in the world all the time. Like every other prop they are never saved; a piece whose
 * chunk was unloaded comes back with {@link #keep()}. Everyone sees them: they are the ride, not an effect.
 */
final class Scene {
    /** One model at one place. Only real changes reach the clients, which glide over two ticks like the seats do. */
    final class Piece {
        private final String model, bone;
        private RideModels.Body body;
        private Location at;
        private Pose pose;
        private ItemDisplay display;
        private boolean shown = true;

        private Piece(String model, String bone, Location at, Pose pose) {
            this.model = model;
            this.bone = bone;
            this.at = clean(at);
            this.pose = pose;
            load();
        }

        private void load() {
            var found = bone == null ? models.body(model) : models.body(model, bone);
            // A part turns about its own pivot, which is where its display stands.
            if (found != null) body = bone == null ? found
                    : new RideModels.Body(found.item(), new org.joml.Vector3f(), found.scale());
        }

        /** Hides or shows a part (lamps). */
        void show(boolean show) {
            if (shown == show) return;
            shown = show;
            if (display != null && display.isValid()) display.setItemStack(show ? body.item() : null);
        }

        void move(Location to, Pose turned) {
            var next = clean(to);
            boolean moved = !next.equals(at), posed = !turned.equals(pose);
            at = next;
            pose = turned;
            if (display == null || !display.isValid()) return;
            if (moved) display.teleport(at);
            if (posed) {
                display.setInterpolationDelay(0);
                display.setTransformation(pose.transformation(body.pivot(), body.scale()));
            }
        }

        private void keep() {
            if (body == null || display != null && display.isValid() || !Props.loaded(at)) return;
            display = at.getWorld().spawn(at, ItemDisplay.class, d -> {
                Props.tag(d, Seat.TAG);
                d.setItemStack(shown ? body.item() : null);
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                d.setTeleportDuration(2);
                d.setInterpolationDuration(2);
                d.setBrightness(new Display.Brightness(15, 15));
                d.setViewRange(4);
                d.setVisibleByDefault(!hidden);
                d.setTransformation(pose.transformation(body.pivot(), body.scale()));
            });
        }

        void remove() {
            if (display != null) display.remove();
            display = null;
            pieces.remove(this);
        }
    }

    private final RideModels models;
    private final boolean hidden;
    private final List<Piece> pieces = new ArrayList<>();

    Scene(RideModels models) {
        this(models, false);
    }

    /** Hidden pieces are only for the audience of the ride ({@link #displays()}). */
    Scene(RideModels models, boolean hidden) {
        this.models = models;
        this.hidden = hidden;
    }

    Piece add(String model, Location at, Pose pose) {
        return add(model, null, at, pose);
    }

    /** One moving part of a model; {@code at} is where its pivot is. */
    Piece add(String model, String bone, Location at, Pose pose) {
        var piece = new Piece(model, bone, at, pose);
        pieces.add(piece);
        piece.keep();
        return piece;
    }

    /** Puts back the pieces that went away with their chunk. */
    void keep() {
        pieces.forEach(Piece::keep);
    }

    /** New items after BetterModel reloaded its models. A model that disappeared keeps its last body. */
    void refresh() {
        for (Piece piece : pieces) {
            piece.load();
            if (piece.body == null || piece.display == null) continue;
            piece.display.setItemStack(piece.shown ? piece.body.item() : null);
            piece.display.setTransformation(piece.pose.transformation(piece.body.pivot(), piece.body.scale()));
        }
    }

    void close() {
        List.copyOf(pieces).forEach(Piece::remove);
    }

    int size() {
        return pieces.size();
    }

    List<org.bukkit.entity.Display> displays() {
        List<org.bukkit.entity.Display> all = new ArrayList<>();
        for (Piece piece : pieces) if (piece.display != null) all.add(piece.display);
        return all;
    }

    /** The turn is in the transformation, so the entity itself always looks south. */
    private static Location clean(Location at) {
        return new Location(at.getWorld(), at.getX(), at.getY(), at.getZ());
    }
}
