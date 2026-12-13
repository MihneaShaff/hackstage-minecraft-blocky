package ro.nibiru.events.arena;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Where the people of the crowd stand, in the frame of the stage's anchor ({@code [right, forward]}). Pure, so it can be tested:
 * the service turns the points into places on the ground and drops the ones where nobody can stand.
 */
final class CrowdPlan {

    /** {@code [right from, right to, forward from, forward to]} */
    record Box(double right0, double right1, double forward0, double forward1) {
        boolean contains(double right, double forward) {
            return right >= Math.min(right0, right1) && right <= Math.max(right0, right1) && forward >= Math.min(forward0, forward1) && forward <= Math.max(forward0, forward1);
        }

        double area() {
            return Math.abs(right1 - right0) * Math.abs(forward1 - forward0);
        }
    }

    private CrowdPlan() {
    }

    /**
     * @param count  how many, at most
     * @param pull   0 spreads evenly, 1 packs them against the near edge ({@code forward0}) of each box
     * @param keep   boxes nobody may stand in (walkways, the crew lane, the runway)
     * @param apart  the smallest distance between two people
     */
    static List<double[]> spots(List<Box> boxes, int count, double pull, List<Box> keep, double apart, long seed) {
        List<double[]> out = new ArrayList<>();
        double total = boxes.stream().mapToDouble(Box::area).sum();
        if (count <= 0 || total <= 0) return out;
        SplittableRandom random = new SplittableRandom(seed);
        for (int tries = 0; tries < count * 40 && out.size() < count; tries++) {
            Box box = pick(boxes, total, random.nextDouble());
            double deep = Math.pow(random.nextDouble(), 1 + 2 * pull);
            double right = box.right0() + random.nextDouble() * (box.right1() - box.right0());
            double forward = box.forward0() + deep * (box.forward1() - box.forward0());
            if (keep.stream().anyMatch(k -> k.contains(right, forward))) continue;
            if (out.stream().anyMatch(o -> (o[0] - right) * (o[0] - right) + (o[1] - forward) * (o[1] - forward) < apart * apart)) continue;
            out.add(new double[]{right, forward});
        }
        return out;
    }

    private static Box pick(List<Box> boxes, double total, double roll) {
        double at = roll * total;
        for (Box box : boxes) {
            at -= box.area();
            if (at <= 0) return box;
        }
        return boxes.getLast();
    }
}
