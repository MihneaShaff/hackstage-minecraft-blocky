package ro.nibiru.core.gen.resort.brands;

import java.util.function.Consumer;
import ro.nibiru.core.gen.Canvas;

/** Local u to the viewer's right, v towards the viewer. Keep in sync with tools/brand_layout.py. */
final class Pavilion {
    static final String MILK="smooth_quartz", LAMP="sea_lantern", GOLD="gold_block", INK="crying_obsidian";
    final String a,b,f,glass;
    private final Canvas canvas;
    private final int sign,x;

    Pavilion(Canvas canvas, int index, String primary, String secondary, String foil) {
        this.canvas=canvas;
        sign=index<5 ? 1 : -1;
        x=46-index%5*23;
        a=primary+"_concrete";
        b=secondary+"_concrete";
        f=foil+"_concrete";
        glass=primary+"_stained_glass";
    }

    void p(int u,int h,int v,String id) {
        canvas.set(x-sign*u,h,sign*(23-v),"minecraft:"+id);
    }

    void fill(int u,int h,int v,int u2,int h2,int v2,String id) {
        canvas.box(x-sign*u,h,sign*(23-v),x-sign*u2,h2,sign*(23-v2),"minecraft:"+id);
    }

    void disc(int u,int h,int v,double radius,String id) {
        canvas.disc(x-sign*u,sign*(23-v),h,radius,"minecraft:"+id);
    }

    void orb(int u,int h,int v,double radius,String id) {
        for(int dy=-(int)radius;dy<=radius;dy++)
            disc(u,h+dy,v,Math.sqrt(radius*radius-dy*dy),id);
    }

    void ring(int u,int h,int v,double r,double inner,String id) {
        for (int i=-(int)r;i<=r;i++) for (int j=-(int)r;j<=r;j++)
            if(Math.hypot(i,j)<=r && Math.hypot(i,j)>=inner) p(u+i,h+j,v,id);
    }

    void build(Consumer<Pavilion> sculpt) {
        for (int u=-9;u<=9;u++) for (int v=-9;v<=10;v++) {
            int d=Math.max(Math.abs(u), Math.abs(v+1));
            String tile=d==5 ? a : d==6 ? b : "birch_planks";
            if (d<=4) tile=(Math.abs(u)==3 && Math.abs(v+1)==3 || d==0) ? f :
                    (u%3==0 || (v+1)%3==0) ? "quartz_bricks" : MILK;
            if (d==5 && (u==0 || v==-1)) tile=LAMP;
            if (v>=7 && Math.abs(u)<=2) tile=Math.abs(u)==2 ? f : a;
            p(u,-1,v,tile);
        }
        sculpt.accept(this);
        // Map recess and wing lights. Nothing enters the 9x9 court, including the queue.
        fill(-3,0,-8,3,5,-8,b);
        fill(-2,1,-8,2,4,-8,f);
        fill(-1,2,-8,1,3,-8,INK);
        for(int s : new int[]{-1,1}) {
            fill(s*3,1,-8,s*3,4,-8,LAMP);
            fill(s*2,2,-8,s*2,3,-8,a);
            fill(s*3,0,8,s*3,4,8,b);
            fill(s*3,1,9,s*3,3,9,LAMP);
            p(s*3,4,9,f);
        }
        fill(-3,4,8,3,4,8,a);
        // Promoter counter and inlaid numbered positions (front of the line first).
        fill(-6,0,5,-4,0,5,a);
        p(-5,0,5,LAMP);
        p(-6,1,5,"daylight_detector");
        for(int n=0;n<4;n++) p(n-5,-1,6,n==0 ? LAMP : n%2==0 ? f : a);
        // Two-person portrait stage with lit corners flanking the character print.
        fill(4,0,4,6,3,4,b);
        for (int u:new int[]{4,6}) {
            p(u,0,4,f);
            p(u,3,4,LAMP);
        }
        p(5,-1,5,f);
        // Folded team pennant on the edge of the square.
        fill(-9,0,11,-9,6,11,"stripped_birch_log");
        p(-9,7,11,LAMP);
        fill(-8,4,11,-7,6,11,a);
        fill(-6,3,12,-5,5,12,b);
        fill(-7,4,12,-7,5,12,f);
        p(-8,5,11,f);
        fill(-10,0,11,-9,0,11,"moss_block");
        p(-10,1,11,"flowering_azalea");
    }
}
