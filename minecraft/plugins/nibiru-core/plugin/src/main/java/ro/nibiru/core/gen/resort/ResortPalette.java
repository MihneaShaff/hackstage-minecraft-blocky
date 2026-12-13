package ro.nibiru.core.gen.resort;

import ro.nibiru.core.gen.tex.Noise;

/** Coordinates are those of the active overlays, not a reconstruction of SiteBuilder's ground. */
final class ResortPalette {
    private ResortPalette() {}

    private record Box(int x1,int z1,int x2,int z2) {
        boolean has(int x,int z) { return x>=x1 && z>=z1 && x<=x2 && z<=z2; }
    }

    private static final Box HALL = new Box(117,57,141,103);
    private static final Box[] KEEP = {
            new Box(95,124,185,228),                  // skate
            new Box(-244,-279,-113,-192), new Box(-291,-94,-247,-50), // rides and rink
            new Box(-115,-163,-56,-109),              // pitches
            new Box(58,98,80,120), new Box(92,70,111,89), // maze and chess
            new Box(64,68,91,96), new Box(81,29,113,56), // disco and trampoline park
            new Box(103,62,115,82),                   // Hype court
            new Box(-91,120,57,153), new Box(-30,87,-8,126), new Box(-27,70,-7,88),
            new Box(-75,78,-65,86), new Box(-40,78,-30,86),
            new Box(-4,78,6,86), new Box(31,78,41,86), // stage, runway, FOH, delay pads
            new Box(151,-209,233,-171), new Box(75,3,98,23), // other stages
            new Box(-290,-258,-284,-248), new Box(-51,58,-39,62), // screens
            new Box(-150,-91,-137,-77), new Box(-87,-31,-73,-17),
            new Box(117,-193,131,-179), new Box(203,-87,217,-73) // ziplines
    };
    // Only masonry on known buildings is eligible above ground. No truss, sculpture or screen scans.
    private static final Box[] FACADES = {
            new Box(-326,-114,-290,-80), new Box(-142,-200,74,-192),
            new Box(210,-142,248,-112), new Box(116,56,142,104),
            new Box(56,-62,92,-26), new Box(201,162,227,170),
            new Box(-322,-263,-314,-230)
    };

    static int floor(int x, int z) {
        // The entire playable interior stays untouched, including both floors and ceiling.
        return HALL.has(x,z) ? 88 : 79;
    }

    static int ceiling(int x, int z) {
        for (Box b : KEEP) if (b.has(x,z)) return 78;
        for (Box b : FACADES) if (b.has(x,z)) return 96;
        return 79;
    }

    private enum Scheme {
        MARINA("light_blue_concrete","cyan_concrete","prismarine_bricks"),
        SUN("yellow_concrete","orange_concrete","bamboo_mosaic"),
        BERRY("pink_concrete","magenta_concrete","cherry_planks"),
        ORBIT("purpur_block","purple_concrete","magenta_terracotta"),
        CORAL("orange_concrete","pink_concrete","white_terracotta");

        final String bright, trim, tint;
        Scheme(String bright,String trim,String tint) {
            this.bright=bright; this.trim=trim; this.tint=tint;
        }
    }

    private static Scheme scheme(int x,int z) {
        if (x>=150 || z>=190) return Scheme.MARINA;
        if (x<-110) return z<-112 ? Scheme.SUN : Scheme.ORBIT;
        if (z<-95) return Scheme.CORAL;
        if (x>55 || z>32) return Scheme.BERRY;
        return Scheme.SUN;
    }

    /** Return a bare id, or null for a material we must leave alone. Never accept stateful ids. */
    static String replace(int x, int y, int z, String block) {
        boolean edge = switch(block) {
            case "polished_tuff", "polished_andesite", "tuff_bricks", "gray_concrete" -> true;
            default -> false;
        };
        if (!edge && !switch(block) {
            case "smooth_stone", "calcite", "polished_diorite", "light_gray_concrete" -> true;
            case "light_gray_concrete_powder", "gravel" -> y==84 || y==88;
            default -> false;
        }) return null;
        Scheme s = scheme(x,z);
        if (y>79) {
            if (edge || y==80) return s.trim;
            if (block.equals("light_gray_concrete")) return s.bright;
            return Math.floorMod(x+z,12)<3 ? s.tint : "smooth_sandstone";
        }
        if (x>=188 && x<=200 && z>=130) {
            if (x==193 || x==199) return "cyan_concrete";
            if (x==196 && z%8<3) return "yellow_concrete";
            return x<193 || x>199 ? "cherry_planks" : "bamboo_mosaic";
        }
        if (edge) return s.trim;
        // Nested stepped sunbursts on a staggered lattice, woven through the actual kerbs.
        int u = Math.abs(Math.floorMod(x+17 + 12*Math.floorDiv(z+12,24)+12,24)-12);
        int v = Math.abs(Math.floorMod(z+12,24)-12);
        int star = Math.max(u,v)+2*Math.min(u,v);
        if (star<=2) return "yellow_concrete";
        if (star<=6) return s.bright;
        if (star==7) return s.trim;
        if (u+v==12 || u+v==13) return s.tint;
        if (u+v>=21) return s.bright;
        double wear = Noise.fbm(912, x,z,9);
        if (wear<.27) return "white_terracotta";
        return wear>.55 ? "cut_sandstone" : "smooth_sandstone";
    }
}
