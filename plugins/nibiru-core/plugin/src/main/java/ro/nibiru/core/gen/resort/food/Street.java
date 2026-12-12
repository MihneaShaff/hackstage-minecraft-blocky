package ro.nibiru.core.gen.resort.food;

import static java.lang.Math.*;

/** The shell motif in the paving also marks the junctions with the north/south paths. */
final class Street {
    static void build(FoodBoulevard w) {
        for(int x=-90;x<=110;x++) for(int z=236;z<=372;z++) {
            int u=abs(floorMod(x+10,40)-20), v=abs(z-304);
            double wear=sin(x*.39+cos(z*.32))+cos(.43*z+x*.11);
            String tile=wear<-.6 ? "sandstone" : wear<.55 ? "cut_sandstone" : "smooth_sandstone";
            if(v<15 || u>=17) {
                int stripe=min(14-v,u-17);
                if(v<15 && u>=17) stripe=15-v+u-17;
                else stripe=max(14-v,u-17);
                if(stripe==0) tile="magenta_concrete";
                if(stripe==1) tile="pink_concrete";
                if(stripe==2) tile=(x+z)%8==0 ? "pearlescent_froglight" : "smooth_quartz";
                if(v<10 && (u+v)%13==0) tile="white_terracotta";
            }
            double r=hypot(x-10,z-304);
            if(r<14) tile=r>13 ? "purple_concrete" : r>12 ? "pink_concrete" :
                    r>11 ? "smooth_quartz" : r>10 ? "magenta_concrete" : "cherry_planks";
            w.put(x,-2,z,"sandstone");
            w.put(x,-1,z,tile);
        }
        for(int u=-6;u<=6;u++) for(int j=-6;j<=6;j++) {
            double r=hypot(u,j);
            if(r>6.4) continue;
            w.put(10+u,-1,304+j,(u+j)%3==0 ? "sea_lantern" : "cyan_concrete");
            w.put(10+u,0,304+j,r>=5.2 ? "smooth_quartz" : "water");
            if(r<=2.4) w.put(10+u,1,304+j,"prismarine_bricks");
            if(r<=1.5) w.put(10+u,2,304+j,"sea_lantern");
        }
        for(int y=3;y<=6;y++) w.put(10,y,304,"water");
    }
}
