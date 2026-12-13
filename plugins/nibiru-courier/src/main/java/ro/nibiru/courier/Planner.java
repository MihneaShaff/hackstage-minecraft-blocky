package ro.nibiru.courier;

import ro.nibiru.courier.Config.Address;
import ro.nibiru.courier.Config.Spot;
import ro.nibiru.courier.Config.TourType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Random;

/** Picks the people of a tour: each the right distance from the one before, nobody twice, and rather somebody new. */
final class Planner {

    private Planner() {
    }

    /**
     * @param open    people who can be reached
     * @param recent  ids this courier just went to, avoided while there is a choice
     * @return as many stops as there are parcels, or fewer when there are not enough people
     */
    static List<Address> pick(TourType tour, Spot from, Collection<Address> open, Collection<String> recent, Random random) {
        List<Address> left = new ArrayList<>(open), tourStops = new ArrayList<>();
        Spot at = from;
        while (tourStops.size() < tour.parcels() && !left.isEmpty()) {
            Address best = null;
            double bestScore = Double.MAX_VALUE;
            for (Address a : left) {
                double d = distance(at, a.at());
                double off = d < tour.near() ? tour.near() - d : Math.max(0, d - tour.far());
                // Inside the range everybody is as good; outside, the closest to the range. Recent ones only if nobody else.
                double score = off * 4 + (recent.contains(a.id()) ? 120 : 0) + random.nextDouble() * 60;
                if (score < bestScore) {
                    bestScore = score;
                    best = a;
                }
            }
            left.remove(best);
            tourStops.add(best);
            at = best.at();
        }
        return tourStops;
    }

    static double distance(Spot a, Spot b) {
        return Math.hypot(a.x() - b.x(), a.z() - b.z());
    }
}
