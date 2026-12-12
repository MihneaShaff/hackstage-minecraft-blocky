package ro.nibiru.core.gen.site;

import ro.nibiru.core.gen.tex.Mix;

/**
 * Block sink in ABSOLUTE WORLD coordinates (x = east, y = up, z = south). Later writes win.
 * Block ids are full block-state strings, e.g. "minecraft:oak_stairs[facing=north,half=top]".
 */
public interface Out {

    void set(int x, int y, int z, String blockState);

    default void set(int x, int y, int z, Mix mix) {
        set(x, y, z, mix.pick(x, y, z));
    }

    /** Reads back what this run already wrote (null if untouched). Optional; used for "only on top of X" logic. */
    default String get(int x, int y, int z) {
        return null;
    }
}
