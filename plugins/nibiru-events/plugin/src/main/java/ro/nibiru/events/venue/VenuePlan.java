package ro.nibiru.events.venue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The block, model and control plan of the venue overlays, in absolute world coordinates that match ey's
 * pasted site ({@code plugins/nibiru-core/.../gen/zones}). Pure data, no Bukkit: {@link VenueOverlay} applies it with
 * a backup, {@link VenueService} spawns the models and controls. Docs: docs/CENTRAL-STAGE.md, docs/VIP.md,
 * docs/ZIPLINES.md, docs/BERARIA.md.
 */
final class VenuePlan {
    record Pos(int x, int y, int z) {}
    record Piece(String model, double x, double y, double z, float yaw) {}
    record Stop(Pos pos, String label, Cable line, boolean bar) {}

    /** West edge (x) of the two Arena A VIP decks; each deck spans x..x+12 and z 84..106 (Arena.vip). */
    static final List<Integer> DECKS = List.of(-88,42);
    /** Inclusive VIP access box of one deck: lounge, deck and the space under it. */
    static final int VIP_WIDTH = 12, VIP_Z1 = 84, VIP_Z2 = 106, VIP_Y1 = 80, VIP_Y2 = 90;

    final Map<Pos,String> blocks = new LinkedHashMap<>();
    /** Cells written only when the block there is still {@link #sandy}; elsewhere the world block is kept. */
    final java.util.Set<Pos> onlyOver = new java.util.HashSet<>();
    final List<Piece> pieces = new ArrayList<>();
    final List<Stop> stops = new ArrayList<>();

    MarketPlan market;

    VenuePlan(String name) {
        switch (name) {
            case "spacetheatre" -> theatre();
            case "fool" -> comedy();
            case "market" -> market=new MarketPlan(this);
            case "fences" -> { } // Loaded from fences.yml
            case "backstage" -> new BackstagePlan(this).build();
            case "central" -> stage();
            case "arena" -> arenaFloor();
            case "vip" -> DECKS.forEach(this::deck);
            case "ziplines" -> Cable.LINES.forEach(this::towers);
            case "beraria" -> new BerariaPlan(this).build();
            case "trampoline" -> new TrampolinePlan(this).build();
            default -> throw new IllegalArgumentException(name);
        }
    }

    void put(int x,int y,int z,String state) {
        blocks.put(new Pos(x,y,z),state);
    }

    void box(int x,int y,int z,int x2,int y2,int z2,String state) {
        for (int i=x; i<=x2; i++)
            for (int k=z; k<=z2; k++)
                for (int j=y; j<=y2; j++) put(i,j,k,state);
    }

    // ------------------------------------------------------------------ ziplines

    private void towers(Cable line) {
        for (boolean start : List.of(true,false)) {
            int x = start ? line.x() : line.endX(), z = start ? line.z() : line.endZ();
            int y = start ? 81+line.height() : 81+Cable.END_HEIGHT;
            // ey's ladder runs into the underside of the deck. Move it one block out, onto a log column that
            // replaces the deck's north-centre block, so the top rung steps straight onto the deck.
            box(x,80,z-2,x,y-1,z-2,"stripped_spruce_log");
            box(x,80,z-3,x,y-1,z-3,"ladder[facing=north]");
            box(x,y,z-2,x,y+2,z,"air");
            box(x-1,80,z-4,x+1,82,z-4,"air");
            box(x-1,79,z-4,x+1,79,z-3,"spruce_planks");
            pieces.add(new Piece(start ? "ride_start" : "ride_exit",x+.5,y+2,z-2.1,180));
            if (start) {
                stops.add(new Stop(new Pos(x,y,z),"Tiroliana - click dreapta ca sa pornesti",line,false));
                pieces.add(new Piece("ride_trolley",x+.5,y+.05,z+.5,(float)Math.toDegrees(Math.atan2(line.x()-line.endX(),line.endZ()-line.z()))));
            }
        }
        // Clear only the swept corridor (rider and harness), keeping both deck surfaces intact.
        for (double d=0; d<line.length(); d+=.2) {
            var p = line.at(d);
            for (double u : new double[]{-.55,.55}) for (double v : new double[]{-.55,.55}) {
                int x=(int)Math.floor(p.x()+u), z=(int)Math.floor(p.z()+v);
                int y=(int)Math.floor(p.y()-1.6);
                if (line.startDeck(x,z)) y=81+line.height();
                if (line.endDeck(x,z)) y=81+Cable.END_HEIGHT;
                box(x,y,z,x,(int)Math.floor(p.y()+1),z,"air");
            }
        }
    }

    // ------------------------------------------------------------------ central stage

    private void stage() {
        // Inverse of ey's Draw.stamp for Landmarks.centralStage(192, -184, 37 degrees): remove the old 61-wide deck
        // and pink arch exactly, without clearing a large square of the park, and pave the footprint like the plaza.
        double c=Math.cos(Math.toRadians(37)), s=Math.sin(Math.toRadians(37));
        for (int x=155;x<=220;x++) for (int z=-210;z<=-150;z++) {
            double dx=x+.5-192, dz=z+.5+184;
            int u=(int)Math.floor(dx*c+dz*s), w=(int)Math.floor(-dx*s+dz*c);
            if (Math.abs(u)<=30 && w>=-1 && w<=16) {
                box(x,80,z,x,107,z,"air");
                put(x,79,z,plaza(x,z));
            }
        }
        box(173,80,-201,211,96,-160,"air");
        for (int x=173;x<=211;x++) for (int z=-201;z<=-160;z++) put(x,79,z,plaza(x,z));
        // Deck: 37 x 14, two blocks high (stand at y 82), lit front edge facing the crowd in the south.
        box(174,80,-187,210,81,-174,"polished_blackstone");
        box(174,81,-187,210,81,-175,"polished_deepslate");
        for (int x=174;x<=210;x++) {
            put(x,80,-174,x%6==0 ? "pearlescent_froglight" : "purple_concrete");
        }
        for (int side : new int[]{-1,1}) {
            // Truss towers on the four roof corners, with warm lamps.
            int x=192+side*16;
            for (int z : new int[]{-186,-175}) {
                box(x-1,82,z,x+1,94,z,"iron_bars[east=true,west=true]");
                for (int dir : new int[]{-1,1}) box(x+dir,82,z,x+dir,94,z,"polished_blackstone");
                for (int y=83;y<94;y+=3) put(x,y,z,"ochre_froglight");
            }
            // Front stairs, five wide, either side of the pit.
            int stair=192+side*11;
            box(stair-2,80,-173,stair+2,80,-173,"polished_blackstone");
            for (int i=0;i<2;i++) box(stair-2,80+i,-172-i,stair+2,80+i,-172-i,"quartz_stairs[facing=north]");
            // Speaker stack on a stand: base, pole, cabinet with a grille front.
            int stack=192+side*14;
            box(stack-1,82,-178,stack+1,82,-176,"black_concrete");
            box(stack,83,-177,stack,85,-177,"polished_basalt");
            for (int y=85;y<91;y++) {
                box(stack-1,y,-178,stack+1,y,-177,"black_concrete");
                box(stack-1,y,-176,stack+1,y,-176,"waxed_oxidized_copper_grate");
            }
            pieces.add(new Piece("venue_stack",stack+.5,85,-175.95,0));
            // Side barriers of the crowd area.
            box(192+side*16,80,-168,192+side*16,80,-161,"iron_bars[north=true,south=true]");
        }
        // Roof with a lit front truss.
        box(174,95,-187,210,95,-174,"black_concrete");
        box(174,94,-174,210,94,-174,"iron_bars[east=true,west=true]");
        box(174,93,-174,210,93,-174,"purple_concrete");
        for (int x=176;x<=208;x+=4) put(x,94,-174,"pearlescent_froglight");
        // Backdrop: three 9 x 10 LED panels (models), lit from behind.
        for (int i=-1;i<=1;i++) {
            int x=192+i*9;
            box(x-4,83,-185,x+4,92,-185,"purple_concrete");
            box(x-3,84,-184,x+3,91,-184,"sea_lantern");
            box(x-3,84,-183,x+3,91,-183,i==0 ? "pink_stained_glass" : "purple_stained_glass");
            pieces.add(new Piece(i==0 ? "venue_sunset" : "venue_orbit",x+.5,84,-182.95,0));
        }
        // DJ riser in the middle of the deck, with the main stage's DJ booth (decks and mixer) facing the crowd.
        box(188,82,-183,196,82,-179,"black_concrete");
        box(189,82,-179,195,82,-179,"magenta_concrete");
        pieces.add(new Piece("stage_dj_booth",192.5,83,-179.5,0));
        // Front barrier with a pit behind it.
        box(184,80,-169,200,80,-169,"iron_bars[east=true,west=true]");
        for (int x=184;x<=200;x+=4) put(x,80,-169,"pearlescent_froglight");
    }

    /**
     * The main stage arena floor: ey's generator laid a sand-coloured floor (sandstone family and birch planks) across
     * X -86..52, Z 42..159 at Y 79. Repave it like the resort plazas, but only where the floor is still that sand mix
     * (the swirl, the palm roundels and everything built into the ground stay as they are).
     */
    private void arenaFloor() {
        // The VIP decks and the backstage are their own overlays: leave their cells to them.
        var taken=new java.util.HashSet<Pos>();
        for (String other : List.of("vip","backstage")) taken.addAll(new VenuePlan(other).blocks.keySet());
        for (int x=-86;x<=52;x++) for (int z=42;z<=159;z++) {
            if (taken.contains(new Pos(x,79,z))) continue;
            // The stage overlay owns the four delay tower footprints (stage.yml areas), so leave them alone.
            if (z>=79 && z<=85 && (x>=-74 && x<=-66 || x>=-39 && x<=-31 || x>=-3 && x<=5 || x>=32 && x<=40)) continue;
            put(x,79,z,plaza(x,z));
            onlyOver.add(new Pos(x,79,z));
        }
    }

    /** Blocks that {@link #onlyOver} cells may replace: the sand-coloured arena floor mix. */
    static boolean sandy(String state) {
        String n=state.startsWith("minecraft:") ? state.substring(10) : state;
        int i=n.indexOf('[');
        if (i>=0) n=n.substring(0,i);
        return n.equals("sand") || n.equals("sandstone") || n.equals("cut_sandstone") || n.equals("smooth_sandstone")
                || n.equals("birch_planks");
    }

    /** The plaza paving around the old stage: mostly smooth stone with calcite and andesite, fixed per block. */
    static String plaza(int x,int z) {
        double h=hash(37,x,0,z);
        return h<.6 ? "smooth_stone" : h<.9 ? "calcite" : "polished_andesite";
    }

    // ------------------------------------------------------------------ VIP decks

    final List<Pos> lamps = new ArrayList<>();

    private void theatre() {
        // Dark lining inside Kit.dome's inner radius 12.4. Keep its south doorway open.
        for (int x=-12;x<=12;x++) for (int z=-12;z<=12;z++) {
            double r=Math.hypot(x,z);
            if (r<11.8) put(74+x,79,-44+z,Math.abs(x)<=1 ? "purple_concrete" : "black_concrete");
            for (int h=0;h<=12;h++) {
                double d=Math.hypot(r,h);
                if (d>=11.1 && d<12.4 && !(z>0 && Math.abs(x)<=1 && h<3))
                    put(74+x,80+h,-44+z,"black_concrete");
            }
        }
        for (int side : new int[]{-1,1}) {
            for (int z=-45;z<=-36;z+=3) {
                for (int i=2;i<=(z==-36 ? 5 : 6);i++) {
                    int x=74+side*i;
                    seat(x,80,z,"warped_stairs[facing=south]");
                    put(x,80,z-1,"dark_prismarine_slab");
                }
                put(74+side*2,79,z-1,"crying_obsidian");
            }
            for (int z : new int[]{-48,-40}) {
                int x=74+side*7;
                put(x,80,z,"polished_blackstone");
                put(x,81,z,"light[level=14]");
                lamps.add(new Pos(x,81,z));
            }
        }
        box(73,80,-50,75,80,-50,"polished_blackstone");
        put(74,81,-50,"daylight_detector");
        for (int x : new int[]{73,75}) put(x,81,-50,"repeater[facing=north]");
    }

    private void comedy() {
        for (int side : new int[]{-1,1}) {
            for (int row : new int[]{9,13,16}) {
                for (int i=2;i<=8;i++) {
                    int x=86+side*i, z=14-row;
                    int y=80+(int)((Math.hypot(i,row)-8)/2);
                    if (i==5) {
                        put(x,y,z,"dark_oak_planks");
                        put(x,y+1,z,"dark_oak_fence");
                        put(x,y+2,z,"dark_oak_pressure_plate");
                    } else if (i==3 && row!=16 || i==6 && row==13) {
                        put(x,y,z,"red_wool"); // full-height reserved cushions for Life
                        put(x,y+1,z-1,"red_wool");
                    } else seat(x,y,z,"crimson_stairs[facing=north]");
                }
            }
            for (int z : new int[]{4,9,14}) {
                int x=86+side*14;
                int y=81+(int)((Math.hypot(14,14-z)-8)/2);
                box(x,y,z,x,y+1,z,"dark_oak_fence");
                put(x,y+2,z,"lantern");
            }
            int x=86+side*4;
            box(x,80,17,x,87,17,"polished_blackstone_wall");
            put(x,85,16,"lantern[hanging=true]");
            put(x,86,16,"polished_blackstone");
        }
        box(82,88,17,90,88,17,"polished_blackstone");
        box(86,88,13,86,88,17,"polished_blackstone");
        put(86,87,13,"ochre_froglight");
        put(86,86,13,"yellow_stained_glass");
        put(87,81,13,"end_rod[facing=up]");
    }

    private void seat(int x,int y,int z,String block) {
        put(x,y,z,block);
        stops.add(new Stop(new Pos(x,y,z),"Loc de stat - click dreapta, SHIFT ca sa te ridici",null,false));
    }

    /** ey's arena palms whose trunks grew through the old decks: {x, z, height, lean direction, seed}. */
    static final List<int[]> DECK_PALMS = List.of(new int[]{-86,84,9,20,84}, new int[]{-86,95,13,20,95},
            new int[]{-86,106,11,20,106}, new int[]{52,89,9,160,91}, new int[]{52,100,12,160,102});

    /**
     * Every block of one palm, exactly as ey's {@code Trees.palm} places it (same hash, same rounding). The new decks
     * remove the palms that stood inside the old ones, so no crown is left floating; restore brings them back.
     */
    static List<Pos> palm(int x,int z,int height,double dirDeg,long seed) {
        var out=new ArrayList<Pos>();
        double a=Math.toRadians(dirDeg), lean=2.0+hash(seed,3,0,3)*2.0, tx=x, tz=z;
        for (int i=0;i<height;i++) {
            double t=(double)i/height;
            tx=x+Math.cos(a)*lean*t*t;
            tz=z+Math.sin(a)*lean*t*t;
            out.add(new Pos((int)Math.round(tx),80+i,(int)Math.round(tz)));
        }
        int cx=(int)Math.round(tx), cy=80+height, cz=(int)Math.round(tz);
        out.add(new Pos(cx,cy,cz));
        for (int f=0;f<7;f++) {
            double fa=f*Math.PI*2/7+hash(seed,f,0,1)*.5;
            int len=5+(int)(hash(seed,f,0,2)*3);
            for (int s=1;s<=len;s++) {
                double drop=.12*s*s-.4*s;
                int fx=cx+(int)Math.round(Math.cos(fa)*s), fz=cz+(int)Math.round(Math.sin(fa)*s);
                int fy=cy-(int)Math.round(drop);
                out.add(new Pos(fx,fy,fz));
                if (s>1 && s<len-1) {
                    int px=(int)Math.round(-Math.sin(fa)), pz=(int)Math.round(Math.cos(fa));
                    out.add(new Pos(fx+px,fy-1,fz+pz));
                    out.add(new Pos(fx-px,fy-1,fz-pz));
                }
            }
        }
        for (String face : new String[]{"north","south","east","west"}) {
            if (hash(seed,face.length(),0,5)<.5) continue;
            int ox=face.equals("east") ? 1 : face.equals("west") ? -1 : 0;
            int oz=face.equals("south") ? 1 : face.equals("north") ? -1 : 0;
            out.add(new Pos(cx+ox,cy-1,cz+oz));
        }
        return out;
    }

    /** ey's {@code Noise.hash}: uniform in [0,1) for a lattice point. */
    static double hash(long seed,int x,int y,int z) {
        long h=seed*0x9E3779B97F4A7C15L;
        h^=x*0xC2B2AE3D27D4EB4FL;
        h=Long.rotateLeft(h,31)*0x165667B19E3779F9L;
        h^=y*0x27D4EB2F165667C5L;
        h=Long.rotateLeft(h,27)*0x94D049BB133111EBL;
        h^=z*0xD6E8FEB86659FD93L;
        h^=h>>>33;
        h*=0xFF51AFD7ED558CCDL;
        h^=h>>>33;
        return (h>>>11)*0x1.0p-53;
    }

    private void deck(int x) {
        for (int[] p : DECK_PALMS) if (p[0]>=x && p[0]<=x+VIP_WIDTH)
            for (Pos at : palm(p[0],p[1],p[2],p[3],p[4])) put(at.x(),at.y(),at.z(),"air");
        box(x-1,80,84,x+13,90,106,"air");
        // Ground lounge floor; the entrance row z 83 is kept clear.
        box(x,79,83,x+12,79,106,"spruce_planks");
        box(x,80,83,x+12,82,83,"air");
        // Viewing deck: stand at y 84 (4 blocks above the crowd), z 92..106, on scaffold posts with lamps.
        box(x,83,92,x+12,83,106,"dark_oak_planks");
        for (int i : new int[]{0,6,12}) for (int z : new int[]{92,99,106}) {
            box(x+i,80,z,x+i,82,z,"scaffolding[distance=0]");
            put(x+i,83,z,"ochre_froglight");
        }
        // Accessible ramp: three wide, half a block per step (no jumping), glass rails both sides.
        for (int i=0;i<8;i++) {
            int y=80+i/2;
            if (y>80) box(x+8,80,84+i,x+10,y-1,84+i,"spruce_planks");
            box(x+8,y,84+i,x+10,y,84+i,i%2==0 ? "birch_slab" : "birch_planks");
            for (int dx : new int[]{7,11}) box(x+dx,80,84+i,x+dx,y+1,84+i,"light_blue_stained_glass");
        }
        // Wide stairs, four across, with glass handrails.
        for (int i=0;i<4;i++) {
            if (i>0) box(x+1,80,88+i,x+4,79+i,88+i,"spruce_planks");
            box(x+1,80+i,88+i,x+4,80+i,88+i,"birch_stairs[facing=south]");
            for (int dx : new int[]{0,5}) box(x+dx,80,88+i,x+dx,81+i,88+i,"light_blue_stained_glass");
        }
        // Entrance gate with the wristband check: two posts, lamps and the VIP band sign (model).
        for (int i : new int[]{0,5}) {
            box(x+i,80,84,x+i,83,84,"stripped_dark_oak_log");
            put(x+i,84,84,"ochre_froglight");
        }
        box(x,83,84,x+5,83,84,"purple_concrete");
        pieces.add(new Piece("venue_band",x+3,83,83.95,180));
        // Glass sides, canopy posts, and the front glass with a drink rail facing the stage (south).
        for (int i : new int[]{0,12}) {
            box(x+i,84,92,x+i,84,106,"light_blue_stained_glass");
            for (int z : new int[]{93,99}) box(x+i,84,z,x+i,88,z,"stripped_dark_oak_log");
        }
        box(x,84,106,x+12,84,106,"light_blue_stained_glass");
        box(x,85,106,x+12,85,106,"dark_oak_slab");
        box(x+5,84,92,x+7,84,92,"light_blue_stained_glass");
        // Striped shade canopy with festoon lanterns hanging in a soft curve.
        for (int i=0;i<=12;i++) {
            box(x+i,89,92,x+i,89,100,i%4<2 ? "pink_wool" : "white_wool");
            if (i%2==1) {
                int drop=1+Math.min(i,12-i)/4;
                box(x+i,89-drop,100,x+i,88,100,"iron_bars");
                put(x+i,88-drop,100,"lantern[hanging=true]");
            }
        }
        // Bar counter at the back of the deck (menu on click), keeping the centre aisle open.
        box(x+1,84,96,x+5,84,96,"stripped_cherry_log");
        box(x+1,85,96,x+5,85,96,"dark_oak_slab");
        stops.add(new Stop(new Pos(x+3,85,96),"Bar VIP - click dreapta pentru meniu",null,true));
        pieces.add(new Piece("venue_juice",x+2,85.5,96.5,0));
        // Two high tables with stools, then a tiered seating step facing the stage.
        for (int i : new int[]{8,10}) {
            put(x+i,84,97,"dark_oak_fence");
            put(x+i,85,97,"birch_pressure_plate");
            seat(x+i,84,98,"cherry_slab");
        }
        for (int i=2;i<=4;i++) {
            seat(x+i,84,101,"cherry_stairs[facing=north]");
            put(x+i+6,84,101,"spruce_planks");
            seat(x+i+6,85,101,"birch_stairs[facing=north]");
            seat(x+i+6,84,102,"cherry_stairs[facing=north]");
        }
        for (int i : new int[]{1,11}) for (int z : new int[]{99,105}) {
            put(x+i,84,z,"composter");
            put(x+i,85,z,"flowering_azalea_leaves[persistent=true]");
        }
        // Ground lounge under the deck: two sofas facing the stage, a low table each, warm lights under the planks.
        for (int left : new int[]{2,8}) {
            for (int i=0;i<3;i++) seat(x+left+i,80,103,"cherry_stairs[facing=north]");
            put(x+left+1,80,104,"spruce_trapdoor[half=top]");
            put(x+left+1,82,101,"lantern[hanging=true]");
            put(x+left-1,80,103,"potted_azalea_bush");
        }
    }
}
