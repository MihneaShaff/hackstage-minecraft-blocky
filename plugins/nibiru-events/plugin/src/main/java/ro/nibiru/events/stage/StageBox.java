package ro.nibiru.events.stage;

/** Inclusive bounds. Iterate by column, from the ground up. */
record StageBox(int x0, int y0, int z0, int x1, int y1, int z1) {
    StageBox {
        long w = 1L + x1 - x0, h = 1L + y1 - y0, d = 1L + z1 - z0;
        if (w <= 0 || h <= 0 || d <= 0 || Math.abs((long) x0) >= 30000000 || Math.abs((long) x1) >= 30000000
                || Math.abs((long) z0) >= 30000000 || Math.abs((long) z1) >= 30000000
                || w * h > 1000000 || w * h * d > 1000000) {
            throw new IllegalArgumentException("Volum invalid sau peste un milion de blocuri");
        }
    }

    int size() {
        return (x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1);
    }

    int x(int i) {
        return x0 + i / (y1 - y0 + 1) % (x1 - x0 + 1);
    }

    int y(int i) {
        return y0 + i % (y1 - y0 + 1);
    }

    int z(int i) {
        return z0 + i / (y1 - y0 + 1) / (x1 - x0 + 1);
    }

    boolean contains(StageBox b) {
        return b.x0 >= x0 && b.y0 >= y0 && b.z0 >= z0 && b.x1 <= x1 && b.y1 <= y1 && b.z1 <= z1;
    }
}
