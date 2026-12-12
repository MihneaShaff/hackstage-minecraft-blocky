package ro.nibiru.core.gen.zones;

import ro.nibiru.core.gen.site.Draw;
import ro.nibiru.core.gen.site.Site;
import ro.nibiru.core.gen.site.SiteMap.T;
import ro.nibiru.core.gen.site.Terrain;
import ro.nibiru.core.gen.site.Trees;
import ro.nibiru.core.gen.site.VoxelBuffer;
import ro.nibiru.core.gen.tex.Noise;

import static ro.nibiru.core.gen.site.SiteMap.MAX_X;
import static ro.nibiru.core.gen.site.SiteMap.MAX_Z;
import static ro.nibiru.core.gen.site.SiteMap.MIN_X;
import static ro.nibiru.core.gen.site.SiteMap.MIN_Z;
import static ro.nibiru.core.gen.zones.Kit.Y;

/**
 * Runs LAST: trees where the map draws canopies (only where nothing is built), palms near the beach,
 * lamps along path edges (≤ 13 m apart, STYLE.md §4), benches.
 */
public final class Greenery {

    private Greenery() {
    }

    public static void build(Site s, Terrain t) {
        VoxelBuffer o = s.out;
        int trees = 0, lamps = 0;
        // Trees: jittered grid, one candidate per 6×6 cell.
        for (int gx = MIN_X; gx <= MAX_X; gx += 6)
            for (int gz = MIN_Z; gz <= MAX_Z; gz += 6) {
                int x = gx + (int) (Noise.hash(1, gx, gz) * 6), z = gz + (int) (Noise.hash(2, gx, gz) * 6);
                if (!Terrain.inside(x, z)) continue;
                boolean shore = t.at(x,z) == T.BEACH && t.seaDist(x,z) > 10 && x < 280 && Noise.hash(33,x,z)<.18;
                if (!shore && t.at(x, z) != T.TREE) continue;
                if (s.isReserved(x, z, 4) || !clear(o, x, z, 3, 10)) continue;
                VoxelBuffer tree = new VoxelBuffer();
                double r = Noise.hash(3, x, z);
                boolean coastal = x > 150;
                long seed = x * 73856093L ^ z * 19349663L;
                if (shore || coastal && r < 0.6) Trees.palm(tree, x, z, 9 + (int) (r * 8), Noise.hash(4, x, z) * 360, seed);
                else if (r < 0.12) Trees.broadleaf(tree, x, z, 0, Trees.Kind.BUSH, seed);
                else if (r < 0.32) Trees.broadleaf(tree, x, z, 7 + (int) (r * 10), Trees.Kind.BIRCH, seed);
                else if (r < 0.45) Trees.broadleaf(tree, x, z, 6 + (int) (r * 6), Trees.Kind.AZALEA, seed);
                else if (r < 0.52) Trees.pine(tree, x, z, 9 + (int) (r * 6), seed);
                else Trees.broadleaf(tree, x, z, 7 + (int) (r * 6), Trees.Kind.OAK, seed);
                boolean[] fits = {true};
                tree.forEach((tx,y,tz,id) -> {
                    if (!Terrain.inside(tx,tz) || !o.isEmpty(tx,y,tz)) fits[0] = false;
                });
                if (!fits[0]) continue;
                s.object("tree " + x + "," + z);
                tree.forEach((tx,y,tz,id) -> o.set(tx,y,tz,tree.palette().get(id)));
                trees++;
            }
        // Lamps on path edges, ~13 m grid; benches beside every third lamp.
        for (int gx = MIN_X; gx <= MAX_X; gx += 18)
            for (int gz = MIN_Z; gz <= MAX_Z; gz += 18) {
                int bestX = Integer.MIN_VALUE, bestZ = 0;
                for (int dx = 0; dx < 18 && bestX == Integer.MIN_VALUE; dx++)
                    for (int dz = 0; dz < 18; dz++) {
                        int x = gx + dx, z = gz + dz;
                        if (Terrain.inside(x, z) && t.at(x, z) == T.PAVING && t.edgeDist(x, z) == 2 && nearGreen(t, x, z) && !s.isReserved(x, z, 1) && clear(o, x, z, 1, 5)) { bestX = x; bestZ = z; break; }
                    }
                if (bestX == Integer.MIN_VALUE) continue;
                s.object("lamp " + bestX + "," + bestZ);
                Kit.lamp(o, bestX, bestZ, bestX < 100);
                if (lamps % 3 == 0) verge(s,t,bestX,bestZ);
                lamps++;
            }
        s.object("anchor");
        Draw.disc(o, 0, Draw.GROUND, 0, 5, ro.nibiru.core.gen.tex.Palettes.PLAZA);       // spawn roundel around the anchor
        Draw.ring(o, 0, Draw.GROUND, 0, 4, 5, ro.nibiru.core.gen.tex.Palettes.INLAY);
        System.out.println("[nibiru] greenery: " + trees + " trees, " + lamps + " lamps");
    }

    /** Plant the landward edge only. Keep the curb and both walking lanes unobstructed. */
    private static void verge(Site s, Terrain t, int x, int z) {
        for (String face : new String[]{"north","south","west","east"}) {
            int[] d = Kit.dir(face);
            int bx = x+3*d[0], bz = z+3*d[1];
            if (t.at(bx,bz) != T.LAWN || s.isReserved(bx,bz,3) || !clear(s.out,bx,bz,1,2)) continue;
            for (int i = -2; i <= 2; i++) {
                int px = bx+i*d[1], pz = bz+i*d[0];
                if (t.at(px,pz) != T.LAWN || !s.out.isEmpty(px,Y,pz)) continue;
                s.out.set(px,Y,pz,Math.abs(i)==1 ? "minecraft:flowering_azalea_leaves[persistent=true]" : "minecraft:azalea_leaves[persistent=true]");
            }
            break;
        }
    }

    private static boolean nearGreen(Terrain t, int x, int z) {
        for (int[] d : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) {
            T n = t.at(x + d[0], z + d[1]);
            if (n == T.LAWN || n == T.TREE) return true;
        }
        return false;
    }

    /** True if nothing solid has been written in the box around (x, z) from Y+1 to Y+h. */
    static boolean clear(VoxelBuffer o, int x, int z, int r, int h) {
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++) {
                for (int y = Y; y <= Y + h; y++) {
                    String b = o.get(x + dx, y, z + dz);
                    if (b == null || b.equals(VoxelBuffer.AIR)) continue;
                    if (y == Y && isPlant(b)) continue;
                    if (y == Y + 1 && b.contains("tall_grass")) continue;
                    return false;
                }
                String g = o.get(x + dx, Draw.GROUND, z + dz);
                if (g != null && !(g.contains("grass_block") || g.contains("moss") || g.contains("dirt") || g.contains("podzol")
                        || g.contains("sand") || g.contains("stone") || g.contains("diorite") || g.contains("calcite")
                        || g.contains("andesite") || g.contains("concrete") || g.contains("tuff"))) return false;
            }
        return true;
    }

    private static boolean isPlant(String b) {
        return b.contains("grass") || b.contains("fern") || b.contains("flower") || b.contains("leaf_litter") || b.contains("bush")
                || b.contains("poppy") || b.contains("dandelion") || b.contains("tulip") || b.contains("daisy") || b.contains("bluet")
                || b.contains("allium") || b.contains("lily") || b.contains("cornflower");
    }
}
