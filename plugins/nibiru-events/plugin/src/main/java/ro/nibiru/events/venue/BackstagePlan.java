package ro.nibiru.events.venue;

import java.util.List;

final class BackstagePlan {
    static final List<String> ARTISTS = List.of("luma","rivo","aura","kito","vela","nori","sola");
    private static final String[] COLORS = {"pink","cyan","purple","orange","lime","blue","yellow"};
    private static final String[] ADS = {"bulbuc","emagie","opa","ladita","transilvampira"};
    private static final String STEEL = "polished_deepslate";
    private final VenuePlan p;
    private int panel;

    BackstagePlan(VenuePlan plan) { p = plan; }

    static boolean inside(int x,int z) {
        return x>=-97 && x<=63 && z<=176 && (z>=160 || z>=144 && (x<-91 || x>57));
    }

    void build() {
        // Replace the generator's service marquees. Never sample the stage or the fireworks buffer.
        for (int x=-97;x<=63;x++) for (int z=144;z<=176;z++) {
            if (!inside(x,z)) continue;
            p.box(x,80,z,x,87,z,"air");
            boolean lane = z>=162 && z<=164 || x>=46 && x<=48 || z<164 && (x<-91 || x>57);
            p.put(x,79,z,lane ? "smooth_stone" : "gray_concrete");
            if (z==161 || z==165) p.put(x,79,z,x%8==0 ? "sea_lantern" : "yellow_concrete");
        }
        // The small side tents straddle the north fence.
        for (int x : new int[]{-73,39}) p.box(x-2,80,156,x+2,85,159,"air");
        fence(-97,176,20,0);
        fence(-97,160,20,180);
        fence(-97,144,4,90);
        fence(63,144,4,-90);
        p.box(-91,80,160,-90,82,160,STEEL);
        p.box(55,80,160,57,82,160,STEEL);
        p.box(63,80,176,63,82,176,STEEL);
        for (int x : new int[]{-94,60}) wing(x);

        p.box(45,79,177,49,79,179,"smooth_stone");
        p.box(45,80,177,49,83,179,"air");
        p.box(39,80,176,54,82,176,STEEL);
        for (int x : new int[]{40,51}) {
            p.box(x,81,176,x+2,81,176,"yellow_concrete");
            p.put(x+1,82,176,"ochre_froglight");
        }
        p.box(46,80,176,48,82,176,"iron_bars[east=true,west=true]");
        p.box(44,83,176,50,83,176,"yellow_concrete");
        for (int x : new int[]{45,49}) p.box(x,80,176,x,82,176,"ochre_froglight");
        model("pass",47.5,83,177.1,0);

        for (int i=0;i<ARTISTS.size();i++) cabin(i,-47+10*i);
        container(-76,false);
        container(30,true);
        for (int x : new int[]{-85,-61,-55,19,40,55}) {
            model("cases",x+.5,80,168.5,180);
            p.box(x,80,173,x,81,173,"stripped_spruce_log");
            p.box(x-1,82,172,x+1,83,174,"azalea_leaves[persistent=true]");
            p.put(x,82,173,"ochre_froglight");
        }
    }

    private void model(String id,double x,double y,double z,int yaw) {
        p.pieces.add(new VenuePlan.Piece("bs_"+id,x,y,z,yaw));
    }

    private void fence(int x,int z,int count,int yaw) {
        boolean side = Math.abs(yaw)==90;
        for (int i=0;i<count;i++,x+=side?0:8,z+=side?8:0) {
            if (!side && (z==160 && (i==0 || i==19) || z==176 && (x==39 || x==47))) continue;
            p.box(x,80,z,x+(side?0:7),82,z+(side?7:0),
                    side ? "iron_bars[north=true,south=true]" : "iron_bars[east=true,west=true]");
            model(ADS[panel++%ADS.length],x+(side?(yaw==90?-.2:1.2):4),80,z+(side?4:.5),yaw);
        }
    }

    private void wing(int x) {
        int left=x<0?-97:58, right=left+5;
        p.box(left,80,144,right,87,144,STEEL);
        p.box(left,80,145,right,84,150,STEEL);
        p.box(left,85,145,right,85,147,"yellow_concrete");
        for (int i=0;i<5;i++) {
            if (i>0) p.box(x-1,80,155-i,x+1,79+i,155-i,STEEL);
            p.box(x-1,80+i,155-i,x+1,80+i,155-i,"polished_deepslate_stairs[facing=north]");
            for (int rail : new int[]{x-2,x+2}) {
                p.box(rail,80,155-i,rail,80+i,155-i,STEEL);
                p.put(rail,81+i,155-i,"ochre_froglight");
            }
        }
        int inner=x<0?right:left;
        p.box(inner,80,153,inner,82,159,"iron_bars[north=true,south=true]");
        int outer=x<0?left:right;
        p.box(outer,83,145,outer,86,155,STEEL);
        model("stage",x+.5,86,147.98,0);
    }

    private void cabin(int i,int x) {
        String color=COLORS[i], trim=color+"_concrete";
        p.box(x-4,79,166,x+4,79,174,i%2==0?"birch_planks":"spruce_planks");
        for (int side : new int[]{-4,4}) {
            p.box(x+side,80,166,x+side,83,174,STEEL);
            p.box(x+side,83,168,x+side,83,172,trim);
            p.box(x+side,80,166,x+side,83,166,trim);
        }
        p.box(x-3,80,174,x+3,83,174,"stripped_birch_log");
        p.box(x-3,80,166,x+3,82,166,"stripped_spruce_log");
        p.put(x,80,166,"dark_oak_door[facing=south,half=lower]");
        p.put(x,81,166,"dark_oak_door[facing=south,half=upper]");
        // A return behind the door keeps the room private even when left open.
        p.box(x-1,80,168,x+1,82,168,trim);
        p.box(x-4,83,166,x+4,83,166,trim);
        p.box(x-4,84,165,x+4,84,174,STEEL);
        p.box(x-2,84,165,x+2,84,165,"ochre_froglight");
        p.put(x,84,170,"pearlescent_froglight");
        p.box(x-2,80,169,x+2,80,170,color+"_carpet");
        for (int dx : new int[]{-2,2}) p.put(x+dx,80,168,color+"_carpet");
        for (int dx=-2;dx<=2;dx++) for (int dz=-1;dz<=1;dz++) {
            boolean pattern=switch (i) {
                case 0 -> Math.abs(dx)+Math.abs(dz)==1;
                case 1 -> Math.abs(dx)==1;
                case 2 -> dx==0 || dz==0;
                case 3 -> (dx+dz)%2==0;
                case 4 -> Math.abs(dx)==2 && dz!=0;
                case 5 -> dz==0;
                default -> Math.abs(dx)==Math.abs(dz);
            };
            if (pattern && (dz!=-1 || Math.abs(dx)==2))
                p.put(x+dx,80,169+dz,i%2==0?"white_carpet":"black_carpet");
        }
        for (int side : new int[]{-3,3}) {
            p.put(x+side,80,167,"terracotta");
            p.put(x+side,81,167,i%2==0?"flowering_azalea_leaves[persistent=true]":"azalea_leaves[persistent=true]");
        }
        model(ARTISTS.get(i),x+.5,80,172.5,180);
    }

    private void container(int x,boolean catering) {
        String steel=catering?"orange_concrete":"cyan_concrete";
        p.box(x-6,80,167,x+6,84,174,steel);
        p.box(x-5,80,167,x+5,83,173,"air");
        for (int i=-6;i<=6;i+=2) p.box(x+i,80,174,x+i,83,174,STEEL);
        p.box(x-6,84,166,x+6,84,167,STEEL);
        model(catering?"catering":"production",x+.5,84,165.95,180);
        for (int dx : new int[]{-4,0,4}) {
            p.put(x+dx,84,169,"ochre_froglight");
            p.box(x+dx-1,80,171,x+dx+1,80,171,catering?"oak_planks":STEEL);
            model(catering?"rider":"cases",x+dx+.5,81,171.5,180);
        }
    }
}
