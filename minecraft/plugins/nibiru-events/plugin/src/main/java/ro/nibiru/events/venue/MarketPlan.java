package ro.nibiru.events.venue;

import java.util.*;
import ro.nibiru.events.venue.VenuePlan.Pos;
import ro.nibiru.events.venue.VenuePlan.Piece;

/** Mirrors FoodCourt and Kit.stall, including the two projecting rows of wool. */
final class MarketPlan {
    record Sign(double x, double y, double z, String text) {}
    final List<Sign> signs = new ArrayList<>();
    final Map<Pos,Set<String>> expected = new HashMap<>();
    private final VenuePlan plan;
    private static final String[] NAMES = ("SHAORMA,PIZZA,BURGER,LANGOSI,CLATITE,GOGOSI,PORUMB,MICI,"
            + "KURTOS,GELATO,SUSHI,TACOS,WAFFLES,FRESH,COCKTAILS,PASTA,HOT DOG,POKE,"
            + "SMOOTHIE,COVRIGI,FRIES,KEBAB,NOODLES,CHURROS").split(",");
    private static final String[] GOODS = "melon pumpkin hay_block honey_block dried_kelp_block barrel cake bee_nest".split(" ");
    private static final String[] COLORS = "magenta pink purple cyan yellow lime orange light_blue red magenta".split(" ");

    MarketPlan(VenuePlan plan) {
        this.plan = plan;
        int n = 0;
        for (int x=-138; x<=70; x+=7) stall(x,-186,0,1,n++);
        n = 3;
        for (int r=0; r<2; r++) {
            for (double t=Math.toRadians(202); t<=Math.toRadians(322); t+=Math.toRadians(r==0 ? 6.4 : 8),n++) {
                double a=Math.cos(t), b=Math.sin(t);
                int x=(int)Math.round(8+(64-r*14)*a), z=(int)Math.round(-38+(74-r*14)*b);
                int dir=r==0 ? 1 : -1;
                if (Math.abs(a)>Math.abs(b)) stall(x,z,a>0 ? dir : -dir,0,n);
                else stall(x,z,0,b>0 ? dir : -dir,n);
            }
        }
        n=11;
        for (int z=-104; z<=-14; z+=7) stall(132,z,-1,0,n++);
        counter("coffee",-138,-187,0);
        counter("pizza",-75,-187,0);
        counter("langos",-12,-187,0);
        counter("gelato",58,-187,0);
        counter("burger",-46,-80,90);
        counter("kurtos",4,-111,180);
        counter("smoothie",44,-98,180);
        counter("coffee",25,-95,0);
        counter("lemonade",133,-90,90);
        counter("pizza",133,-55,90);
        counter("gelato",133,-20,90);
        counter("burger",111,46,-90);
        counter("lemonade",152,124,90);
        counter("langos",161,-143,-90);
        piece("food_garden",111,53,-90);
        piece("food_garden",152,132,90);
    }

    private void piece(String model,int x,int z,int yaw) {
        plan.pieces.add(new Piece(model,x+.5,80,z+.5,yaw));
    }

    private void counter(String id,int x,int z,int yaw) {
        piece("food_"+id,x,z,yaw);
        for (int u=-2; u<=2; u++) for (int v=-1; v<=1; v++) {
            int dx=Math.abs(yaw)==90 ? v : u, dz=Math.abs(yaw)==90 ? u : v;
            plan.put(x+dx,79,z+dz,u==0 && v==0 ? "ochre_froglight" : "cherry_planks");
        }
    }

    private void old(int x,int y,int z,String... materials) {
        var p=new Pos(x,y,z);
        expected.put(p,Set.of(materials));
        plan.put(x,y,z,y==79 ? VenuePlan.plaza(x,z) : "air");
    }

    private void stall(int cx,int cz,int fx,int fz,int n) {
        signs.add(new Sign(cx+.5+fx*.55,84.25,cz+.5+fz*.55,NAMES[n%NAMES.length]));
        for (int u=-3; u<=3; u++) {
            int a=cx-fz*u, b=cz+fx*u;
            String wool=(u%2==0 ? COLORS[n%10] : n%10==9 ? "purple" : "white")+"_wool";
            old(a+fx,83,b+fz,wool);
            old(a+2*fx,82,b+2*fz,wool);
            if (Math.abs(u)>2) continue;
            for (int w=0; w<=3; w++) {
                int x=a-fx*w,z=b-fz*w;
                old(x,79,z,"birch_planks","pale_oak_planks","stripped_birch_wood");
                old(x,83,z,w==0 ? "smooth_quartz_slab" : "smooth_quartz");
                if (Math.abs(u)==2 || w==3) {
                    for (int y=80; y<=(w==1 || w==2 ? 81 : 82); y++) {
                        if (Math.abs(u)==2 && (w==0 || w==3)) old(x,y,z,"stripped_birch_log");
                        else old(x,y,z,"white_concrete","smooth_quartz","calcite","polished_diorite");
                    }
                } else if (w==0) {
                    old(x,80,z,"barrel");
                    old(x,81,z,"smooth_quartz_slab");
                    old(x+fx,80,z+fz,"spruce_trapdoor");
                } else if (w==2) old(x,80,z,u<0 ? "smoker" : u==0 ? "campfire" : GOODS[n%8]);
                else if (u==0) old(x,82,z,"lantern");
            }
        }
    }
}
