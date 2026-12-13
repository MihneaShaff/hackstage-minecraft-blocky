package ro.nibiru.events.rides;

import org.bukkit.util.Transformation;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * How a ride model is turned, as {@code turn * stretch * lean} on the authored model (blocks, x east, y up, z south,
 * front to the north). {@link #REST} shows a model exactly as it was drawn.
 */
public record Pose(Quaternionf turn, Vector3f stretch, Quaternionf lean) {
    static final Pose REST = of(new Quaternionf());

    public static Pose of(Quaternionf turn) {
        return new Pose(turn, new Vector3f(1), new Quaternionf());
    }

    /** A right-handed turn around the vertical axis, in radians (positive: east towards north). */
    static Pose spin(double radians) {
        return of(new Quaternionf().rotationY((float) radians));
    }

    /** The model's front turned to a Minecraft yaw. */
    static Pose facing(double yaw) {
        return spin(Math.PI - Math.toRadians(yaw));
    }

    /**
     * A coaster car on a grade: sideways and up stay as drawn, the length follows the rail. The car leans without
     * tipping its seats, so the riders (who always sit upright) stay in them. {@code pitch} is Minecraft's: up is negative.
     */
    static Pose onRail(double yaw, double pitch) {
        double grade = Math.toRadians(-pitch), s = Math.sin(grade);
        return new Pose(facing(yaw).turn.rotateX((float) (Math.PI / 4 + grade / 2)),
                new Vector3f(1, (float) Math.sqrt(1 - s), (float) Math.sqrt(1 + s)),
                new Quaternionf().rotationX((float) (-Math.PI / 4)));
    }

    /** Where a point of the authored model ends up, relative to the model origin. */
    Vector3f apply(Vector3f point) {
        return new Matrix3f().rotation(turn).scale(stretch).rotate(lean).transform(new Vector3f(point));
    }

    /**
     * The display transformation for a model item. BetterModel keeps its pivots with x and z negated, and the client draws
     * display items turned half a circle; both cancel out against one half turn here.
     */
    public Transformation transformation(Vector3f pivot, float scale) {
        var right = new Quaternionf(lean).rotateY((float) Math.PI);
        return new Transformation(apply(new Vector3f(-pivot.x, pivot.y, -pivot.z)), new Quaternionf(turn),
                new Vector3f(stretch).mul(scale), right);
    }
}
