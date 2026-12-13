package ro.nibiru.core.gen.tex;

/**
 * The project's shared material palettes (see docs/STYLE.md). Tune textures HERE so every zone stays consistent.
 * Rule of thumb: 3–6 blocks per material, one dominant (40–60%), clumped patches rather than static.
 */
public final class Palettes {

    private Palettes() {
    }

    // ------------------------------------------------------------------ ground
    /** Promenade pavers: warm light grey + cream (real site: light grey pavers with a sand-coloured strip). */
    public static final Mix PAVING = Mix.of(
            "smooth_stone", 60, "calcite", 40).clump(0.7, 4);
    /** Darker triangular inlays and kerbs in the paving. */
    public static final Mix INLAY = Mix.of("polished_tuff", 60, "tuff_bricks", 25, "polished_andesite", 15).clump(0.3, 2);
    /** Plaza / feature paving (pale, slightly pink-warm). */
    public static final Mix PLAZA = Mix.of(
            "smooth_quartz", 30, "calcite", 25, "white_terracotta", 15, "smooth_sandstone", 15, "polished_diorite", 15).clump(0.5, 3);
    public static final Mix LAWN = Mix.of("grass_block", 93, "moss_block", 7).clump(0.85, 9);
    public static final Mix TREE_FLOOR = Mix.of(
            "grass_block", 55, "podzol", 15, "coarse_dirt", 10, "rooted_dirt", 8, "moss_block", 12).clump(0.6, 3);
    public static final Mix MEADOW = Mix.of("grass_block", 84, "moss_block", 10, "coarse_dirt", 6).clump(0.7, 6);
    public static final Mix BEACH = Mix.of("sand", 80, "sandstone", 10, "smooth_sandstone", 5, "white_concrete_powder", 5).clump(0.6, 4);
    public static final Mix WET_SAND = Mix.of("sand", 55, "sandstone", 25, "gravel", 10, "smooth_sandstone", 10).clump(0.5, 3);
    public static final Mix SEABED = Mix.of("sand", 70, "gravel", 15, "clay", 10, "sandstone", 5).clump(0.6, 5);
    /** Worn centre of wide walkways (darker clusters). */
    public static final Mix PAVING_WORN = Mix.of("smooth_stone", 50, "light_gray_concrete", 30, "polished_andesite", 20).clump(0.9, 5);
    /** Edge band on the lawn side of a path (grass cannot spread back onto coarse dirt). */
    public static final Mix LAWN_EDGE = Mix.of("grass_block", 50, "coarse_dirt", 30, "rooted_dirt", 20).clump(0.3, 2);
    public static final Mix DEEP_BED = Mix.of("gravel", 40, "sand", 25, "clay", 25, "mud", 10).clump(0.6, 5);
    /** Stage deck and fascia. */
    public static final Mix STAGE_DECK = Mix.of("black_concrete", 60, "polished_blackstone", 25, "polished_deepslate", 15).clump(0.4, 2);
    public static final Mix STAGE_FASCIA = Mix.of("deepslate_tiles", 50, "smooth_basalt", 25, "black_concrete", 25).clump(0.4, 2);
    public static final Mix SUB_DIRT = Mix.of("dirt", 80, "coarse_dirt", 20);
    public static final Mix SUB_STONE = Mix.of("stone", 70, "andesite", 30);

    // ------------------------------------------------------------------ architecture
    /** White modern resort facade (render/plaster). */
    public static final Mix WHITE_FACADE = Mix.of(
            "white_concrete", 70, "smooth_quartz", 15, "calcite", 10, "polished_diorite", 5).clump(0.6, 3);
    /** Stage steel / truss frames (dark). */
    public static final Mix STEEL_DARK = Mix.of("polished_deepslate", 45, "deepslate_tiles", 25, "gray_concrete", 20, "polished_basalt", 10).clump(0.3, 2);
    public static final Mix STEEL_LIGHT = Mix.of("iron_block", 40, "light_gray_concrete", 30, "polished_andesite", 20, "smooth_stone", 10).clump(0.3, 2);
    /** Natural stone (local material per the masterplan). */
    public static final Mix STONE = Mix.of("stone_bricks", 30, "andesite", 20, "cobblestone", 15, "mossy_stone_bricks", 10,
            "polished_andesite", 15, "tuff", 10).clump(0.45, 2);
    /** Timber decks. */
    public static final Mix DECK = Mix.of("birch_planks", 55, "pale_oak_planks", 30, "stripped_birch_wood", 15).clump(0.95, 6);
    /** Reed / thatch roofs (local material). */
    public static final Mix THATCH = Mix.of("hay_block[axis=x]", 55, "stripped_bamboo_block", 20, "bamboo_block", 10, "dried_kelp_block", 15).clump(0.5, 3);

    // ------------------------------------------------------------------ brand accents (hot pink / purple / cyan)
    public static final Mix PINK = Mix.of("magenta_concrete", 45, "pink_concrete", 30, "magenta_terracotta", 15, "pink_terracotta", 10).clump(0.4, 3);
    public static final Mix PURPLE = Mix.of("purple_concrete", 55, "purple_terracotta", 25, "purpur_block", 20).clump(0.4, 3);
    public static final Mix CYAN = Mix.of("cyan_concrete", 45, "light_blue_concrete", 25, "prismarine_bricks", 15, "warped_planks", 15).clump(0.4, 3);
}
