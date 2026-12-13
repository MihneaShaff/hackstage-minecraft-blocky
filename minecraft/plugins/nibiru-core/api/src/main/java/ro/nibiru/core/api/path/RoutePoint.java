package ro.nibiru.core.api.path;

/**
 * A corner of a {@link Route}: where the feet are, not a block corner.
 *
 * @param at metres walked from the start of the route to here
 */
public record RoutePoint(double x, double y, double z, double at) {
}
