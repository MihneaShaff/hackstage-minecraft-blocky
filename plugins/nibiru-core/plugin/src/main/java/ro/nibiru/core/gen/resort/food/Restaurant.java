package ro.nibiru.core.gen.resort.food;

import static java.lang.Math.*;
import static ro.nibiru.core.gen.resort.food.FoodBoulevard.DIR;

/** Depth increases from the entrance towards the kitchen. Local north faces the street. */
final class Restaurant {
    final FoodBoulevard world;
    final String id, main, accent, wood, base, trim;
    final int cx, front, s, yaw;
    static final String Q = "smooth_quartz", L = "ochre_froglight", P = "pearlescent_froglight",
            GOLD = "gold_block", DARK = "black_concrete", LEAF = "flowering_azalea_leaves[persistent=true]";

    Restaurant(FoodBoulevard world, String id, int cx, int front, int s, String main, String accent, String wood) {
        this.world=world; this.id=id; this.cx=cx; this.front=front; this.s=s;
        this.main=main; this.accent=accent; this.wood=wood;
        base=main+"_concrete"; trim=accent+"_concrete"; yaw=s==1 ? 180 : 0;
    }
    int x(int u) { return cx+s*u; }
    int z(int d) { return front+s*d; }
    String facing(int i) { return DIR[(i+(s==1 ? 0 : 2))%4]; }
    void p(int u,int h,int d,String block) { world.put(x(u),h,z(d),block); }
    void fill(int u,int h,int d,int end,int top,int back,String block) {
        for(int i=u;i<=end;i++) for(int y=h;y<=top;y++) for(int j=d;j<=back;j++) p(i,y,j,block);
    }
    void model(String name,int u,double h,double d) {
        world.model(name,x(u)+.5,h,front+s*d+.5,yaw);
    }
    void point(String name,double u,double h,int d,int look) {
        world.points.add("\""+id+"."+name+"\":["+(cx+s*u+.5)+","+(80+h)+","+(z(d)+.5)+","+look+"]");
    }
    void bounds(String name,int w,int h,int a,int top,int b) {
        world.boxes.add("\""+id+"."+name+"\":["+(cx-w)+","+(80+h)+","+min(z(a),z(b))+","+
                (cx+w)+","+(80+top)+","+max(z(a),z(b))+"]");
    }
    String post() {
        return switch (wood) {
            case "bamboo" -> "stripped_bamboo_block";
            case "crimson", "warped" -> "stripped_"+wood+"_hyphae";
            default -> "stripped_"+wood+"_wood";
        };
    }
    String stair(String type,int direction) {
        return type+"_stairs[facing="+facing(direction)+",half=bottom,shape=straight]";
    }
    void build() {
        bounds("inside",14,0,0,6,26);
        bounds("terrace",16,0,-11,5,-1);
        bounds("roof",15,7,-1,22,27);
        shell();
        room();
        deck();
        switch(id) {
            case "minedonalds" -> arches();
            case "kmc" -> bucket();
            case "saorma_cosmica" -> saucer();
            case "springtimid" -> greenhouse();
            case "dunkin_donkey" -> doughnut();
            case "starbarks" -> coffee();
            case "taco_bloc" -> cantina();
            case "subwai" -> train();
            case "pizza_hat" -> fedora();
            case "burger_king_kong" -> jungle();
        }
    }

    int width(int d) {
        int edge = min(d,26-d);
        return switch(id) {
            case "kmc" -> min(14,8+edge);
            case "burger_king_kong" -> min(15,10+edge);
            case "pizza_hat" -> min(14,8+edge);
            case "subwai" -> d<3 || d>23 ? 13 : 14;
            case "taco_bloc" -> min(14,11+edge/2);
            case "starbarks" -> min(15,9+edge);
            case "dunkin_donkey" -> min(15,9+edge);
            case "springtimid" -> min(14,10+edge);
            case "saorma_cosmica" -> min(15,8+edge);
            default -> min(14,12+edge);
        };
    }

    void shell() {
        for(int d=0;d<=26;d++) {
            int w=width(d);
            for(int u=-w-1;u<=w+1;u++) {
                int a=abs(u);
                boolean rim = a==w+1;
                if(!rim) {
                    String floor = (d>=17 ? ((u+d)%2==0 ? "calcite" : Q)
                        : a<=2 ? (a==2 ? trim : "smooth_sandstone")
                        : (d/3+abs(u)/4)%3==0 ? "birch_planks" : "bamboo_planks");
                    p(u,-1,d,floor);
                    if(a==w || d==0 || d==26) {
                        boolean frame = a==w && (d%5==3 || w<14) || d%26==0 && (a%5==3 || a==w);
                        for(int h=0;h<=5;h++) p(u,h,d,frame ? (h==4 ? L : base)
                                : h==0 || h==5 ? Q : "light_blue_stained_glass_pane");
                        if(frame) {
                            int i = d%26==0 ? u : u+Integer.signum(u);
                            int j = d==0 ? -1 : d==26 ? 27 : d;
                            fill(i,0,j,i,5,j,post());
                            p(i,1,j,trim); p(i,4,j,L);
                        }
                    }
                }
                p(u,6,d,rim ? base : a%6==0 ? "stripped_oak_wood" : (d/4+u)%3==0 ? "oak_planks" : "birch_planks");
                if(rim) {
                    p(u,5,d,trim);
                    p(u,7,d,d%5==3 ? L : main+"_stained_glass_pane");
                } else if(a%5==0 && d%5==2) {
                    p(u,5,d,"sea_lantern");
                    p(u,6,d,Q);
                }
            }
        }
        for(int end : new int[]{0,26}) {
            int dir=end==0 ? -1 : 1;
            for(int u=-width(end)-1;u<=width(end)+1;u++) {
                p(u,6,end+dir,base);
                p(u,7,end+dir,u%5==0 ? L : main+"_stained_glass_pane");
                p(u,5,end+dir,abs(u)%5==3 ? Q : trim);
                if(abs(u)>3 && abs(u)<width(end)) {
                    String cloth = abs(u)%4<2 ? main : "white";
                    p(u,4,end+dir,cloth+"_wool");
                    p(u,3,end+2*dir,cloth+"_wool");
                    p(u,4,end+2*dir,cloth+"_carpet");
                }
            }
        }
        fill(-2,0,0,2,3,0,null);
        fill(-2,3,-2,2,3,0,"smooth_quartz_slab[type=top]");
        fill(-5,4,-2,5,6,-2,base);
        model(id+"_sign",0,4,-2.62);
        point("door",0,0,0,180-yaw);
        for(int i : new int[]{-1,1}) {
            fill(3*i,0,-2,3*i,3,-2,trim);
            p(3*i,2,-2,L);
            for(int d=5;d<=20;d+=5) {
                int u=i*(width(d)+1);
                p(u,0,d,"composter[level=6]");
                p(u,1,d,LEAF);
                p(u,2,d,"azalea_leaves[persistent=true]");
            }
        }
    }

    void room() {
        for(int u=-10;u<=10;u++) {
            if (abs(u)<=7) {
                p(u,0,17,abs(u)%4==0 ? L : base);
                p(u,1,17,Q);
                if(abs(u)>2 && u!=6) fill(u,2,17,u,3,17,"glass_pane");
                fill(u,4,17,u,5,17,base);
            }
            p(u,0,24,abs(u)%3==0 ? "smoker[facing="+facing(0)+",lit=true]" : "barrel[facing="+facing(0)+"]");
            p(u,1,24,u%3==0 ? "blast_furnace[facing="+facing(0)+"]" : "smooth_quartz_slab");
            if(u%3==0) {
                p(u,3,24,"iron_block"); fill(u,4,24,u,5,24,"polished_basalt");
                p(u,2,24,"iron_trapdoor[half=top]");
            } else p(u,3,24,"bookshelf");
            if(abs(u)<=6) {
                p(u,0,21,u%3==0 ? "water_cauldron[level=3]" : "bamboo_planks");
                if(u%3!=0) p(u,1,21,u%3==1 ? "cake" : "heavy_weighted_pressure_plate");
            }
        }
        // Open ends into the kitchen. The centre of the counter is one block high.
        fill(-2,1,17,2,1,17,null);
        fill(-2,0,17,2,0,17,Q);
        p(6,1,17,null);
        model(id+"_menu",0,3.85,16.39);
        model("food_numbers",6,1,17);
        point("pass",0,0,16,yaw);
        point("screen",-5,2.45,16,yaw);
        point("staff.1",-2,0,15,yaw);
        point("staff.2",2,0,15,yaw);
        point("locators",6,0,16,180-yaw);
        for(int i=1;i<=3;i++) {
            int u=(i-2)*3;
            model(id.equals("minedonalds") ? "food_kiosk" : "food_kiosk_"+id,u,0,7);
            point("kiosk."+i,u,0,5,180-yaw);
            p(u,-1,7,L);
            p(u,-1,5,base);
        }
        for(int side:new int[]{-1,1}) {
            int u=side*4;
            p(u,0,2,"composter[level=1]");
            p(u,1,2,"iron_trapdoor[half=bottom]");
            for(int d:new int[]{4,10}) table((side==1 ? 3 : 1)+(d==4 ? 0 : 1),side*7,0,d,d==10);
            for(int d:new int[]{3,9,15}) {
                int i=side*12;
                if(side<0 && d>3 || width(d)<=12) continue;
                p(i,0,d,"decorated_pot");
                fill(i,1,d,i,2,d,LEAF);
            }
        }
        // A permanently occupied cubicle.
        fill(8,0,19,12,4,22,base);
        fill(9,0,20,11,3,21,null);
        for(String half:new String[]{"lower","upper"})
            p(10,half.equals("lower") ? 0 : 1,19,"iron_door[half="+half+",facing="+facing(0)+"]");
        model("food_wc",10,2,18.39);
        // Lit tiled splashback, drinks tap and condiment station, clear of the service lane.
        for(int u=-10;u<=10;u++) {
            fill(u,1,25,u,4,25,u%4==0 ? "quartz_pillar" : u%2==0 ? trim : "white_concrete");
            p(u,2,25,u%4==0 ? L : main+"_glazed_terracotta[facing="+facing(0)+"]");
        }
        for(int d=12;d<=16;d++) {
            p(10,0,d,post());
            p(10,1,d,d%2==0 ? "brewing_stand" : "flower_pot");
            p(10,3,d,d%2==0 ? L : trim);
            fill(10,4,d,10,5,d,post());
        }
        // Keep a full-height opening over both stair lanes, and two clear blocks at the landing.
        fill(-10,5,8,-9,6,14,null);
        for(int i=0;i<7;i++) {
            for(int u=-10;u<=-9;u++) {
                fill(u,0,8+i,u,i-1,8+i,base);
                p(u,i,8+i,stair(wood,2));
            }
            for(int u:new int[]{-11,-8}) {
                fill(u,0,8+i,u,i,8+i,trim);
                p(u,i+1,8+i,i%3==0 ? L : Q);
                p(u,7,8+i,main+"_stained_glass_pane");
            }
        }
        fill(-11,7,7,-8,7,7,main+"_stained_glass_pane");
        model("food_up",-10,2.7,7);
    }

    void table(int n,int u,int h,int d,boolean booth) {
        p(u,h,d,wood+"_slab[type=top]");
        point("table."+n,u+(booth ? .5 : 0),h+1,d,yaw);
        for(int j:new int[]{-1,1}) {
            p(u,h,d+j,stair(booth ? wood : "bamboo",j==1 ? 2 : 0));
            point("seat."+n+"."+(j<0 ? 1 : 2),u,h+.5,d+j,j==1 ? yaw : 180-yaw);
            if(booth) {
                p(u+1,h,d+j,stair(wood,j==1 ? 2 : 0));
                point("seat."+n+"."+(j<0 ? 3 : 4),u+1,h+.5,d+j,j==1 ? yaw : 180-yaw);
            }
        }
        if(booth) p(u+1,h,d,wood+"_slab[type=top]");
    }

    void shade(int u,int h,int d) {
        fill(u,h,d,u,h+2,d,wood+"_fence");
        for(int i=-2;i<=2;i++) for(int j=-2;j<=2;j++) {
            int a=abs(i), b=abs(j);
            if(a+b==4) continue;
            p(u+i,h+(max(a,b)==2 ? 3 : 4),d+j,(a==b || i*j==0 ? main : "white")+"_wool");
        }
        p(u,h+3,d,L);
        p(u,h+5,d,wood+"_slab");
    }

    void deck() {
        for(int i=-16;i<=16;i++) for(int d=-11;d<=-1;d++)
            p(i,-1,d,abs(i)<=2 ? (abs(i)==2 ? trim : Q) : abs(i)==16 || d==-11 ? base :
                    (d+i/4)%3==0 ? "bamboo_mosaic" : "birch_planks");
        for(int side:new int[]{-1,1}) {
            for(int i=4;i<=15;i++) {
                p(side*i,0,-11,i%4==0 ? L : post());
                p(side*i,1,-11,i%4==0 ? "potted_cornflower" : LEAF);
            }
            fill(side*16,0,-10,side*16,0,-3,wood+"_fence");
            int n=side==1 ? 52 : 50;
            table(n,side*6,0,-6,false);
            table(n+1,side*12,0,-6,true);
            shade(side*9,0,-6);
            int k=side==1 ? 102 : 100;
            table(k,side*5,7,10,false);
            table(k+1,side*6,7,19,true);
            shade(side*9,7,20);
            for(int d=8;d<23;d+=4) {
                p(side*12,7,d,"composter[level=6]");
                p(side*12,8,d,LEAF);
                p(side*12,9,d,"lantern");
            }
        }
        table(104,0,7,22,false);
    }

    void arches() {
        for(int side:new int[]{-1,1}) {
            // Twin golden pixel arches with a darker rear reveal and a running light on the lip.
            for(int i=0;i<=12;i++) {
                int a=min(i,12-i);
                int y=switch(a) { case 0 -> 9; case 1 -> 12; case 2 -> 14; case 3 -> 15; default -> 16; };
                int low=a<=1 ? 7 : a==2 ? 11 : y-2;
                fill(side*i,low,0,side*i,y,2,"orange_concrete");
                fill(side*i,low,-1,side*i,y,0,trim);
                p(side*i,y,-1,i%2==0 ? L : GOLD);
            }
            for(int d=4;d<=24;d+=5) {
                fill(side*14,7,d,side*14,9,d,base);
                p(side*14,10,d,L);
                for(int j=0;j<4;j++) p(side*14,9,d+j,j%2==0 ? "red_wool" : "yellow_wool");
            }
        }
        fill(-3,9,-2,3,15,0,trim);
        for(int i:new int[]{-2,1}) fill(i,13,-3,i+1,14,-3,DARK);
        fill(-1,11,-3,1,11,-3,DARK); p(0,12,-3,DARK);
        p(-1,10,-3,DARK); p(1,10,-3,DARK);
        model(id+"_mascot",10,15,-2);
    }

    void bucket() {
        // A flared octagonal paper tub. The dashed white rim hides a ring of downlights.
        for(int h=5;h<=10;h++) {
            int r=14+(h-5)/2;
            for(int u=-r;u<=r;u++) for(int j=-r;j<=r;j++) {
                int a=abs(u), b=abs(j);
                if(a+b>r+8 || max(a,b)<r && a+b<r+8) continue;
                if(abs(u)<=5 && j<0 && h<8) continue;
                boolean stripe=(max(a,b)==a ? b : a)%6<3;
                p(u,h,j+13,h==10 ? Q : h==9 ? ( (a+b)%3==0 ? L : "orange_concrete" ) : stripe ? base : Q);
            }
        }
        // Cut viewing windows into the tub on both sides.
        for(int side:new int[]{-1,1}) {
            for(int d=8;d<=18;d++) {
                p(15*side,8,d,"light_blue_stained_glass");
                p(16*side,9,d,"light_blue_stained_glass");
            }
            for(int j=-9;j<=9;j++) {
                int h=12+(int)round(4*cos(j*PI/18));
                fill(16*side,h-1,13+j,16*side,h,13+j,"orange_concrete");
            }
            for(int d:new int[]{4,22}) fill(16*side,9,d,16*side,11,d,GOLD);
            // Drumsticks rising out of the rim, clear of the seating deck.
            for(int n=0;n<3;n++) {
                int u=side*(5+n*3), h=14+n%2*2, d=3+n*2;
                fill(u-1,8,d-1,u+1,h,d+1,"orange_terracotta");
                fill(u-1,11,d-2,u+1,h-1,d+2,"orange_concrete");
                fill(u-2,11,d-1,u+2,h-1,d+1,n==1 ? "yellow_terracotta" : "honeycomb_block");
                fill(u,h+1,d,u,h+2,d,"bone_block");
                fill(u-1,h+3,d,u+1,h+3,d,"bone_block");
            }
        }
        fill(-3,7,-1,3,10,2,base);
        model(id+"_mascot",0,11,0);
    }

    void jungle() {
        // Castle towers, banana leaf sunshades and the king's observation balcony.
        for(int side:new int[]{-1,1}) {
            for(int d:new int[]{3,23}) {
                int u=side*13;
                for(int h=0;h<=13;h++) {
                    int r=h==5 || h==11 ? 3 : 2;
                    for(int i=-r;i<=r;i++) for(int j=-r;j<=r;j++) {
                        if(abs(i)+abs(j)>r+1 || max(abs(i),abs(j))<r) continue;
                        if(h==13 && (i+j)%2==0) continue;
                        p(u+i,h,d+j,h==11 || h==13 ? GOLD : h%5==0 ? trim :
                                h%4==0 && (i+j)%2==0 ? L : h<6 ? "jungle_planks" : base);
                    }
                }
                fill(u,12,d,u,15,d,"jungle_wood");
                for(int i=-3;i<=3;i++) for(int j=-3;j<=3;j++) if(abs(i*j)<=2)
                    p(u+i,17-max(abs(i),abs(j))/2,d+j,"jungle_leaves[persistent=true]");
            }
            for(int d=7;d<=19;d+=3) {
                int u=side*15;
                fill(u,7,d,u,10,d,"jungle_fence");
                fill(u-2,11,d,u+2,11,d+1,"jungle_leaves[persistent=true]");
                p(u,12,d,L);
                fill(u,3,d,u,4,d,"flowering_azalea_leaves[persistent=true]");
            }
        }
        fill(-5,7,0,5,9,5,"jungle_planks");
        fill(-6,10,-1,6,10,6,GOLD);
        for(int u=-5;u<=5;u+=2) p(u,9,-1,L);
        model(id+"_mascot",0,11,2);
    }

    void fedora() {
        // Broad brim with a curled outer edge. A striped hatband wraps the pinched crown.
        for(int u=-17;u<=17;u++) for(int d=-4;d<=19;d++) {
            double r=hypot(u,(d-7)*1.5);
            if(r>17.5) continue;
            int y=12+(abs(u)>=14 ? (abs(u)-12)/2 : 0);
            p(u,y,d,r>16 ? "yellow_terracotta" : "red_terracotta");
            if(r>16) p(u,y-1,d,base);
            if(r<11) for(int h=13;h<=21;h++) {
                double edge=11-(h-13)*.38;
                if(r<edge && (r>edge-1.6 || h==21)) p(u,h,d,h<16 ? trim :
                        h==16 ? L : h==21 ? "orange_terracotta" : base);
            }
            if(r>14 && (u+d)%6==0) p(u,y-1,d,L);
        }
        for(int side:new int[]{-1,1}) for(int d:new int[]{3,12}) {
            int u=side*10;
            if(u==-10 && d==12) u=-12;
            fill(u,7,d,u,11,d,"brick_wall[up=true]");
            p(u,11,d,L);
        }
        for(int u=-7;u<=7;u++) if(abs(u)>2) {
            fill(u,7,0,u,8,0,"bricks");
            p(u,9,0,u%2==0 ? LEAF : "lantern");
        }
        model(id+"_mascot",0,7,0);
    }

    void train() {
        // Elevated line. Rails stick out beyond the carriage, with buffer lights at the ends.
        for(int u=-17;u<=17;u++) {
            for(int d:new int[]{1,5}) {
                p(u,8,d,"polished_blackstone");
                if(u%3==0) fill(u,7,0,u,7,6,"stripped_spruce_wood");
                if(abs(u)==17) p(u,9,d,L);
            }
            int a=abs(u);
            if(a>15) continue;
            if(a==8 || a==12) fill(u,9,0,u,9,6,DARK);
            for(int d=0;d<=6;d++) {
                fill(u,10,d,u,11,d,base);
                fill(u,15,d,u,15,d,trim);
                if(d>0 && d<6) p(u,16,d,"bamboo_mosaic");
                if(d%6==0 || a==15)
                    fill(u,12,d,u,14,d,(u%4==0 || d==3 && a==15) ? base : "cyan_stained_glass");
                if(a==15 && d%4==1) p(u,11,d,L);
                if(a%4==1 && d==3) p(u,14,d,L);
            }
        }
        for(int i:new int[]{-1,1}) {
            for(int d=1;d<26;d+=4) {
                int u=i*15;
                fill(u,0,d,u,6,d,"bamboo_block");
                p(u,3,d,L);
                p(u,6,d,trim);
            }
            fill(i*13,1,1,i*13,8,5,"stripped_bamboo_block");
            fill(i*12,7,15,i*12,10,15,base);
            fill(i*12,10,12,i*12,10,18,trim);
        }
        model(id+"_mascot",0,10,-1);
    }

    void cantina() {
        // Stepped adobe bell towers with open belfries and a pepper-shaped finial.
        for(int side:new int[]{-1,1}) {
            int u=side*10;
            for(int y=6;y<=18;y++) {
                int r=y<12 ? 3 : y<17 ? 2 : 1;
                for(int i=-r;i<=r;i++) for(int j=-r;j<=r;j++) {
                    if(y>=13 && y<=15 && (abs(i)!=r || abs(j)!=r)) continue;
                    p(u+i,y,2+j,y==11 || y==16 ? trim : y==12 || y==17 ? "orange_terracotta" : base);
                }
            }
            p(u,15,2,"iron_chain");
            p(u,14,2,"bell[attachment=ceiling]");
            p(u,19,2,L);
            for(int d=7;d<=23;d+=4) {
                int x=side*14;
                fill(x,7,d,x,9,d,"pink_terracotta");
                fill(x,10,d,x,10,d+2,base);
                p(x,9,d+1,L);
                p(x,10,d+3,trim);
                p(x,8,d+2,"potted_cactus");
                p(x,7,d+2,"terracotta");
            }
        }
        for(int u=-7;u<=7;u++) {
            int y=9+(7-abs(u))/2;
            fill(u,7,0,u,y,1,"orange_terracotta");
            p(u,y,-1,trim);
            p(u,8,-1,u%2==0 ? L : base);
            p(u,7,-1,"magenta_glazed_terracotta[facing="+facing((u+8)%4)+"]");
        }
        model(id+"_mascot",0,10,-2.5);
    }

    void coffee() {
        // Giant espresso mug and rising steam, backed by a planted timber arcade.
        for(int h=7;h<=15;h++) for(int u=-7;u<=7;u++) for(int j=-5;j<=5;j++) {
            double r=hypot(u,j*1.35);
            if(r>7.5 || h<15 && r<6.2) continue;
            p(u,h,3+j,h==15 && r<6.2 ? "brown_terracotta" :
                    h==7 || h>=14 ? Q : h==10 ? "warped_planks" : base);
        }
        for(int h=9;h<=14;h++) {
            int u=h==9 || h==14 ? 9 : 11;
            fill(u==9 ? 7 : 10,h,2,u+1,h,4,Q);
        }
        for(int i=0;i<3;i++) for(int h=0;h<5;h++)
            p(-4+i*4+(h/2)%2,16+h+i%2,5,"white_stained_glass");
        for(int side:new int[]{-1,1}) {
            for(int d=7;d<=23;d++) {
                int u=side*14;
                if(d%4==3) {
                    fill(u,7,d,u,11,d,post());
                    p(u-side,10,d,"lantern[hanging=true]");
                }
                fill(u-1,11,d,u+1,11,d,post());
                p(u,12,d,LEAF);
                if(d%3==0) fill(u-1,12,d,u+1,12,d,LEAF);
            }
            for(int d:new int[]{6,12,18}) {
                int u=side*16;
                fill(u,0,d,u,3,d,post());
                fill(u,4,d-1,u,4,d+1,LEAF);
                p(u,5,d,LEAF);
            }
        }
        model(id+"_mascot",0,8,-2.5);
    }

    void doughnut() {
        // Standing glazed doughnut with sugar rods. The central hole frames the donkey.
        for(int u=-10;u<=10;u++) for(int v=-10;v<=10;v++) {
            double r=hypot(u,v);
            if(r>10.4 || r<5.4) continue;
            int k=r<6 || r>9.6 ? 1 : 2;
            fill(u,16+v,1-k,u,16+v,1+k,"yellow_terracotta");
            if(v> -4+2*sin(u*1.6)) {
                p(u,16+v,-k,base);
                if(floorMod(u*3+v*5,11)==0) p(u,16+v,-k-1,
                        switch(floorMod(u,4)) { case 0 -> L; case 1 -> "cyan_concrete"; case 2 -> trim; default -> Q; });
            }
        }
        for(int side:new int[]{-1,1}) {
            for(int d:new int[]{6,13,20}) {
                int u=side*14;
                for(int h=1;h<=11;h++) p(u,h,d,h%3==0 ? Q : base);
                for(int i=-2;i<=2;i++) for(int j=-2;j<=2;j++) if(i*i+j*j<=5)
                    p(u+i,11+(i*i+j*j<3 ? 1 : 0),d+j,"cherry_leaves[persistent=true]");
                p(u,11,d,P);
            }
            fill(side*11,7,0,side*11,10,5,"orange_terracotta");
            for(int d=1;d<6;d+=2) p(side*11,11,d,"cake");
        }
        // Illuminated bakery case along the east window.
        for(int d=6;d<=13;d++) {
            fill(11,0,d,12,0,d,d%3==0 ? P : "cherry_planks");
            p(11,1,d,"pink_stained_glass_pane");
            p(12,1,d,"cake[bites="+(d%4)+"]");
            fill(11,2,d,12,2,d,"glass");
            p(12,4,d,d%2==0 ? "end_rod[facing=down]" : "pink_wool");
        }
        model(id+"_mascot",0,11,-1);
    }

    void greenhouse() {
        // Two petal-shaped greenhouse roofs. Their sides stay open towards the sea.
        for(int side:new int[]{-1,1}) {
            int mid=side*8;
            for(int j=-7;j<=7;j++) {
                int h=12+(int)round(5*cos(j*PI/15));
                for(int d=1;d<=17;d++) {
                    boolean rib=d%4==1;
                    p(mid+j,h,d,rib ? "stripped_pale_oak_wood" : abs(j)%3==0 ? "pink_stained_glass" : "lime_stained_glass");
                    if(rib && j%4==0) p(mid+j,h-1,d,L);
                    if(rib && abs(j)==7 && (mid+j)*side>1) fill(mid+j,7,d,mid+j,h-1,d,post());
                }
            }
            // Flower medallions on the two ends of the gables.
            for(int i=-4;i<=4;i++) for(int j=-4;j<=4;j++) {
                double r=hypot(i,j), angle=atan2(i,j);
                if(r<3.6+cos(angle*5)) p(mid+i,14+j,0,r<1.6 ? L : r<2.6 ? Q : trim);
            }
            fill(mid,7,1,mid,12,1,base);
            for(int i=1;i<=3;i++) p(mid+side*i,8+i,1,"moss_block");
            for(int d=5;d<=15;d++) {
                p(11,0,d,"moss_block");
                p(11,1,d,d%3==0 ? "pink_tulip" : d%3==1 ? "lily_of_the_valley" : "allium");
            }
        }
        fill(-3,7,-1,3,7,1,LEAF);
        model(id+"_mascot",0,8,-1.7);
    }

    void saucer() {
        // Docked saucer. A transparent cockpit overlooks the diners below the light ring.
        for(int u=-18;u<=18;u++) for(int d=-5;d<=29;d++) {
            double r=hypot(u,(d-12)*1.07);
            if(r>18.3) continue;
            if(r>=15.8) {
                int h=r>17 ? 11 : 12;
                p(u,h,d,r>17.5 ? trim : "purpur_block");
                p(u,h-1,d,(abs(u)+abs(d))%4==0 ? "sea_lantern" : base);
            } else if(r>=11) p(u,13,d,r>=15 ? P : "light_blue_stained_glass");
            else {
                int y=14+(int)round(6*sqrt(1-r*r/121));
                p(u,y,d,abs(u)<=1 || abs(d-12)<=1 ? base : "cyan_stained_glass");
                if(r>=10) fill(u,13,d,u,y-1,d,"blue_stained_glass");
            }
        }
        for(int side:new int[]{-1,1}) for(int d:new int[]{5,19}) {
            int u=side*14;
            fill(u,0,d,u,11,d,"purpur_pillar");
            for(int i=1;i<=4;i++) {
                int x=u+side*i;
                fill(x,8-i*2,d-1,x,10-i*2,d+1,trim);
                p(x,9-i*2,d-1,"sea_lantern");
            }
        }
        fill(-2,7,-1,2,7,1,"sea_lantern");
        model(id+"_mascot",0,8,-1);
        for(int d=5;d<15;d++) {
            p(11,0,d,"dark_prismarine");
            fill(11,1,d,11,3,d,d%3==0 ? "sea_lantern" : "cyan_stained_glass");
            p(11,4,d,base);
        }
    }
}
