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
        // Reflecting pools, warm strings and little shaded pauses along the two colonnades.
        for(int x=-80;x<=100;x+=20) {
            for(int z:new int[]{293,315}) {
                int side=z<304 ? -1 : 1;
                if(x!=0 && x!=20) {
                    garden(w,x,z,side);
                    for(int i=-2;i<=2;i++)
                        w.put(x+i,0,z-side*3,"cherry_stairs[shape=straight,facing="+(side<0?"north":"south")+"]");
                }
                for(int h=0;h<=7;h++)
                    w.put(x,h,z,h==0 ? "cut_sandstone" : h==6 ? "ochre_froglight" : "stripped_dark_oak_wood");
                w.put(x,8,z,"lantern");
                if(x<100) for(int i=1;i<20;i++) {
                    int h=abs(i-10)>6 ? 7 : abs(i-10)>2 ? 6 : 5;
                    w.put(x+i,h,z,"iron_chain[axis=x]");
                    if(i%4==2) w.put(x+i,h-1,z,"lantern[hanging=true]");
                    if(i==4 || i==8 || i==12 || i==16) w.put(x+i,h+1,z,"iron_chain[axis=x]");
                }
            }
        }
        for(int x=-70;x<=90;x+=40) for(int side:new int[]{-1,1}) {
            int z=304+side*61;
            for(int i:new int[]{-11,11}) {
                garden(w,x+i,z,side);
                for(int j=-2;j<=2;j++) w.put(x+i+j,0,z-side*3,
                    "bamboo_stairs[facing="+(side<0 ? "north" : "south")+",shape=straight]");
            }
            booth(w,x,z,side);
        }
        for(int x:new int[]{-49,69}) booth(w,x,304,x<0 ? 1 : -1);
        stage(w);
        // Lit paving studs and the four converging routes to the fountain.
        for(int x=-86;x<=106;x+=8) for(int z=240;z<=368;z+=8)
            if(hypot(x-10,z-304)>14) w.put(x,-1,z,"ochre_froglight");
        for(int x:new int[]{-14,34}) for(int z:new int[]{300,308}) {
            for(int y=0;y<4;y++) w.put(x,y,z,y==0 ? "bamboo_mosaic" : "dark_oak_fence");
            w.put(x,4,z,"pearlescent_froglight");
            w.model("food_map",x+.5,1.3,z+(z<304 ? 1.2 : -.2),z<304 ? 0 : 180);
        }
    }

    private static void garden(FoodBoulevard w,int x,int z,int side) {
        String leaf=floorMod(x+z,3)==0 ? "cherry_leaves[persistent=true]" : "azalea_leaves[persistent=true]";
        int height=6+floorMod(x+z,4), tx=x+(side<0 ? -3 : 3);
        for(int i=-5;i<=5;i++) for(int j=-2;j<=2;j++) {
            if(abs(i)+abs(j)>6) continue;
            boolean rim=abs(j)==2 || abs(i)==5 || abs(i)+abs(j)==6;
            w.put(x+i,0,z+j,rim ? "smooth_sandstone" : "moss_block");
            if(!rim) w.put(x+i,1,z+j,(i+j)%3==0 ? "pink_tulip" : (i+j)%2==0 ? "short_grass" : "azure_bluet");
        }
        for(int h=1;h<=height;h++) w.put(tx,h,z,"cherry_wood");
        for(int i=-3;i<=3;i++) for(int j=-3;j<=3;j++) for(int y=-2;y<=2;y++) {
            if(i*i+j*j+y*y*2>10+sin(i*1.6+j)*2 || (i==0 && j==0 && y<=0)) continue;
            w.put(tx+i,height+y,z+j,leaf);
        }
        w.put(tx,height+1,z,"ochre_froglight");
        for(int i:new int[]{-2,2}) w.put(tx+i,height-2,z,"lantern[hanging=true]");
    }

    private static void booth(FoodBoulevard w,int x,int z,int side) {
        String color=x<0 ? "cyan" : x==10 ? "orange" : "magenta";
        for(int i=-3;i<=3;i++) {
            for(int j=-2;j<=2;j++) {
                w.put(x+i,-1,z+j,"bamboo_mosaic");
                w.put(x+i,4,z+j,i%2==0 ? color+"_wool" : "white_wool");
                if(abs(i)==3 && abs(j)==2)
                    for(int y=0;y<=3;y++) w.put(x+i,y,z+j,"stripped_birch_log");
            }
            w.put(x+i,3,z-side*3,i%2==0 ? color+"_wool" : "white_wool");
            if(abs(i)<3) {
                w.put(x+i,0,z-side*2,i%2==0 ? "barrel" : "birch_planks");
                w.put(x+i,0,z+side*2,i%2==0 ? "smoker" : "bookshelf");
                if(i%2==0) w.put(x+i,1,z-side*2,i==0 ? "cake" : "potted_azalea_bush");
            }
        }
        w.put(x,3,z,"ochre_froglight");
        w.model("food_snack",x+.5,3,z+.5-side*3.65,side<0 ? 0 : 180);
    }

    private static void stage(FoodBoulevard w) {
        // Busker facing east. The coloured equaliser is built into the curved back wall.
        for(int j=-6;j<=6;j++) {
            int a=abs(j), back=-89+a/3;
            for(int x=back;x<=-81;x++) {
                w.put(x,0,304+j,"mangrove_planks");
                if(a>4 || x<=back+2) w.put(x,7,304+j,"purple_concrete");
            }
            w.put(-80,0,304+j,"mangrove_stairs[facing=west,shape=straight]");
            for(int y=1;y<=6;y++) w.put(back,y,304+j,y>2+floorMod(j*3,5) ? "purple_concrete" :
                    y%3==0 ? "pearlescent_froglight" : j%2==0 ? "cyan_concrete" : "pink_concrete");
            if(a==5) for(int y=1;y<=6;y++) w.put(-82,y,304+j,y<4 ? "note_block" : "stripped_mangrove_log");
            w.put(-81,7,304+j,j%3==0 ? "sea_lantern" : "magenta_concrete");
        }
        w.put(-85,1,304,"jukebox");
        w.put(-83,1,304,"iron_bars");
        w.put(-83,2,304,"lightning_rod[facing=east]");
        for(int j:new int[]{-3,3}) w.put(-85,1,304+j,"note_block");
    }
}
