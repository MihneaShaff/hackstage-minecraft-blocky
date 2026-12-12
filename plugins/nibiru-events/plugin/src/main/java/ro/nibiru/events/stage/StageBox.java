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

    boolean contains(int x, int y, int z) {
        return x0 <= x && x <= x1 && y0 <= y && y <= y1 && z0 <= z && z <= z1;
    }

    // Peel up to six disjoint slabs from the intersection, in X, Y, Z order.
    java.util.List<StageBox> minus(StageBox b) {
        int l = Math.max(x0, b.x0), r = Math.min(x1, b.x1);
        int d = Math.max(y0, b.y0), u = Math.min(y1, b.y1);
        int n = Math.max(z0, b.z0), f = Math.min(z1, b.z1);
        if (l > r || d > u || n > f) return java.util.List.of(this);
        var out = new java.util.ArrayList<StageBox>();
        if (x0 < l) out.add(new StageBox(x0, y0, z0, l - 1, y1, z1));
        if (r < x1) out.add(new StageBox(r + 1, y0, z0, x1, y1, z1));
        if (y0 < d) out.add(new StageBox(l, y0, z0, r, d - 1, z1));
        if (u < y1) out.add(new StageBox(l, u + 1, z0, r, y1, z1));
        if (z0 < n) out.add(new StageBox(l, d, z0, r, u, n - 1));
        if (f < z1) out.add(new StageBox(l, d, f + 1, r, u, z1));
        return out;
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
