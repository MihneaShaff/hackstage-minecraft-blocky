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
        private final String model;
        private RideModels.Body body;
        private Location at;
        private Pose pose;
        private ItemDisplay display;

        private Piece(String model, Location at, Pose pose) {
            this.model = model;
            this.at = clean(at);
            this.pose = pose;
            body = models.body(model);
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
                d.setItemStack(body.item());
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
        var piece = new Piece(model, at, pose);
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
            var body = models.body(piece.model);
            if (body == null) continue;
            piece.body = body;
            if (piece.display == null) continue;
            piece.display.setItemStack(body.item());
            piece.display.setTransformation(piece.pose.transformation(body.pivot(), body.scale()));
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
