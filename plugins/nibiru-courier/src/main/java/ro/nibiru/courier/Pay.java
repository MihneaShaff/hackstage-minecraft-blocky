package ro.nibiru.courier;

import ro.nibiru.courier.Config.TourType;

/** What a tour earns. Delivered parcels always count; tips and combos only while the courier travels on foot. */
final class Pay {

    private final TourType tour;
    private final double walkSpeed;
    private final int comboMax;

    int delivered, tips, combo, comboPoints;
    private boolean bonus = true;

    Pay(TourType tour, double walkSpeed, int comboMax) {
        this.tour = tour;
        this.walkSpeed = walkSpeed;
        this.comboMax = comboMax;
    }

    /** @return the tip for this parcel */
    int deliver(double metres, double seconds) {
        delivered++;
        // Finding the way out of a crowd takes a moment: four seconds are free.
        double late = Math.max(0, seconds - 4) / Math.max(1, metres / walkSpeed);
        int tip = bonus ? (int) Math.round(tour.tip() * Math.clamp(2 - late, 0, 1)) : 0;
        if (bonus && late <= 1.3) {
            comboPoints += Math.min(comboMax, combo);
            combo++;
        } else combo = 0;
        tips += tip;
        return tip;
    }

    /** Teleports and wings cancel what was paid for speed, not the parcels. False if it was already cancelled. */
    boolean cancelBonus() {
        boolean had = bonus;
        bonus = false;
        tips = combo = comboPoints = 0;
        return had;
    }

    boolean bonus() {
        return bonus;
    }

    int total() {
        return delivered * tour.parcel() + (delivered >= tour.parcels() ? tour.finish() : 0) + tips + comboPoints;
    }
}
