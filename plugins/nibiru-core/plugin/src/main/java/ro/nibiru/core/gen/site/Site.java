package ro.nibiru.core.gen.site;

import java.util.ArrayList;
import java.util.List;

/** Everything a zone generator writes into: blocks, display props, and the decoded site plan. */
public final class Site {

    public final VoxelBuffer out = new VoxelBuffer();
    public final List<Prop> props = new ArrayList<>();
    public final SiteMap map;

    public Site(SiteMap map) {
        this.map = map;
    }

    public void object(String name) { out.object = name; }

    public void prop(Prop p) {
        props.add(p);
    }

    /** Footprints that greenery must keep clear of (rides, plazas, arenas). */
    public final List<int[]> reserved = new ArrayList<>();

    public void reserve(int x1, int z1, int x2, int z2) {
        reserved.add(new int[]{Math.min(x1, x2), Math.min(z1, z2), Math.max(x1, x2), Math.max(z1, z2)});
    }

    public void reserveDisc(int cx, int cz, int r) {
        reserve(cx - r, cz - r, cx + r, cz + r);
    }

    public boolean isReserved(int x, int z, int margin) {
        for (int[] r : reserved)
            if (x >= r[0] - margin && x <= r[2] + margin && z >= r[1] - margin && z <= r[3] + margin) return true;
        return false;
    }
}
