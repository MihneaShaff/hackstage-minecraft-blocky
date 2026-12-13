package ro.nibiru.core.gen.resort.brands;

import static ro.nibiru.core.gen.resort.brands.Pavilion.*;

final class Landmarks {
    private Landmarks() {}

    static void bottle(Pavilion p) {
        // Cherry glass, pinched waist, label and shoulder. The front is cut away below the sign.
        for(int h=0;h<=22;h++) {
            double r=h<2?9.8:h<5?9.5:h<10?9.1:h<13?9.6:h<18?22.5-h:3.6;
            for(int u=-10;u<=10;u++) for(int v=-10;v<=10;v++) {
                double d=Math.hypot(u,v);
                if (d>r || d<r-1.22 || v>=6 && Math.abs(u)<4 && h<5) continue;
                String id=h<2 || h==12 || h==19 ? p.b : h==5 || h==10 ? MILK :
                        h>5 && h<10 ? p.a : p.glass;
                if (h>10 && (u==-3 || u==-4) && v>0) id="white_stained_glass";
                if (h==6+(u+10)/5 && v<0) id=p.f;
                p.p(u,h,v,id);
            }
        }
        p.disc(0,19,0,3.5,"light_blue_stained_glass");
        p.disc(0,22,0,4.4,p.a);
        p.disc(0,23,0,4.1,MILK);
        p.disc(0,23,0,3,p.b);
        for(int s:new int[]{-1,1}) {
            // Frozen jets, suspended droplets and illuminated tasting tanks.
            for(int i=0;i<8;i++) {
                int h=24+(int)Math.round(4*Math.sin(i*.48));
                int last=i==0?24:24+(int)Math.round(4*Math.sin((i-1)*.48));
                p.fill(s*i,h,s*2,s*i,last,s*2,"cyan_stained_glass");
                p.p(s*i,h,s*2+1,i%3==1?LAMP:"light_blue_stained_glass");
            }
            p.orb(7*s,20,s*2,1.6,"light_blue_stained_glass");
            p.p(7*s,20,s*2,LAMP);
            for (int v:new int[]{-3,1}) {
                p.disc(7*s,0,v,1.1,p.b);
                p.fill(7*s,1,v,7*s,4,v,"cyan_stained_glass");
                p.p(7*s,2,v,LAMP);
                p.disc(7*s,5,v,1.1,p.a);
            }
        }
        p.orb(1,30,-1,1.6,p.f);
        p.orb(-4,30,3,1.1,LAMP);
        p.disc(0,13,0,8,"red_stained_glass");
        p.disc(0,13,0,3,"cyan_stained_glass");
    }

    static void castle(Pavilion p) {
        String stone="polished_blackstone_bricks";
        for(int h=0;h<=10;h++) {
            for(int u=-8;u<=8;u++) for(int v=-9;v<=8;v++) {
                if (Math.abs(u)<8 && v!=-9 && v!=8 || v==8 && Math.abs(u)<4 && h<5) continue;
                String id=h==0 || h==9 ? p.a : h==5 ? p.b : stone;
                if ((v+u+18)%4==0 && h>=2 && h<8) id=h==7 ? GOLD : "magenta_stained_glass";
                if (h<10 || (v+u)%2==0) p.p(u,h,v,id);
            }
        }
        for(int s:new int[]{-1,1}) {
            for(int v:new int[]{7,-8}) {
                int height=v==7?14:11;
                for(int h=0;h<height;h++) {
                    p.disc(s*8,h,v,h%5==0 ? 2.9 : 2.5,h%5==0 ? p.a : stone);
                    if (h%5==2 || h%5==3) {
                        p.p(s*8,h,v+2,"ochre_froglight");
                        p.p(s*10,h,v,"ochre_froglight");
                    }
                }
                for(int h=0;h<8;h++) p.disc(s*8,height+h,v,3.3-h*.45,h%2==1?p.a:"purpur_block");
                p.fill(s*8,height+7,v,s*8,height+8,v,GOLD);
                p.p(s*8,height+9,v,LAMP);
            }
            // Gold reserves beneath a gallery of lancet windows.
            for(int v=-5;v<4;v+=3) {
                p.fill(6*s,0,v,7*s,0,v+1,GOLD);
                p.p(7*s,1,v,GOLD);
                p.p(7*s,4,v,"ochre_froglight");
            }
            p.fill(s*2,8,10,s*2,10,10,MILK);
            p.p(s*2,7,10,MILK);
        }
        p.fill(-7,9,-7,7,9,6,"purple_stained_glass");
        p.ring(0,13,8,5.6,0,stone);
        p.ring(0,13,9,5,3.9,GOLD);
        p.ring(0,13,9,3.9,0,p.a);
        p.fill(-2,13,10,2,13,10,MILK);
        p.fill(0,11,10,0,15,10,MILK);
        p.p(0,13,11,"ochre_froglight");
        for(int i=-2;i<=2;i++) p.fill(i,6,-7,i,7,-7,GOLD);
    }


    private static void parcel(Pavilion p,int u,int h,int v,int r) {
        p.fill(u-r,h,v-r,u+r,h+2*r,v+r,"stripped_oak_log");
        p.fill(u,h,v-r,u,h+2*r,v+r,p.a);
        p.fill(u-r,h+r,v-r,u+r,h+r,v+r,p.b);
        p.fill(u-r,h+r+1,v+r,u-1,h+r+1,v+r,MILK);
    }

    static void depot(Pavilion p) {
        // A cardboard box with folded lid wings, a star escaping from the tape and a sorting belt.
        for(int h=0;h<=10;h++) for(int t=-9;t<=9;t++) {
            String id=h<2 || h==9 ? p.b : Math.abs(t)==7 || h==6 ? p.a :
                    h==4 || h==5 ? "light_blue_stained_glass" : "stripped_oak_log";
            for(int s:new int[]{-1,1}) {
                p.p(9*s,h,t,id);
                if (s<0 || h>=5 || Math.abs(t)>3) p.p(t,h,s*9,id);
            }
        }
        p.fill(-8,10,-8,8,10,8,"orange_stained_glass");
        for(int s:new int[]{-1,1}) for(int i=0;i<5;i++) {
            p.fill(-8,10+i,s*(7+i),8,10+i,s*(8+i),i==4?p.a:"oak_planks");
            p.fill(-1,10+i,s*(7+i),1,10+i,s*(8+i),p.f);
        }
        for(int i=-5;i<=5;i++) {
            int w=5/(Math.abs(i)+1)-1;
            p.fill(-w,18+i,1,w,18+i,2,Math.abs(i)<2 ? LAMP : p.f);
        }
        parcel(p,-5,11,0,2);
        parcel(p,5,11,-4,3);
        parcel(p,4,11,4,1);
        for(int s:new int[]{-1,1}) {
            for(int i=0;i<6;i++) {
                p.fill(s*7,0,i*3-7,s*8,0,i*3-6,i%2==0?p.b:"polished_deepslate");
                p.p(s*8,1,i*3-7,LAMP);
            }
            p.fill(s*8,6,-7,s*8,6,6,p.f);
            p.fill(s*4,1,10,s*4,4,10,p.a);
        }
        for(int v:new int[]{-4,1,6}) parcel(p,7,1,v,1);
        // Return belt and barcode, visible from the street behind the district.
        p.fill(-8,1,-11,8,1,-10,"polished_deepslate");
        for(int u=-8;u<=8;u+=2) p.fill(u,1,-11,u,1,-10,"iron_block");
        for(int u:new int[]{-5,2,6}) parcel(p,u,2,-11,1);
        p.fill(-5,5,-10,5,8,-10,MILK);
        for(int u:new int[]{-4,-3,-1,1,2,4}) p.fill(u,6,-10,u,7,-10,"black_concrete");
    }

    static void market(Pavilion p) {
        // Slatted wooden case with corner straps, recessed handles and scalloped cloth.
        for(int s:new int[]{-1,1}) {
            for(int t=-9;t<=9;t++) for(int h=0;h<=9;h++) {
                String wall=Math.abs(t)>=8?"stripped_spruce_log":h%3==2 ? "green_stained_glass" :
                        h==9?p.b:h%3==1?"bamboo_planks":"oak_planks";
                if (h==7 && Math.abs(t)<4) wall="dark_oak_planks";
                p.p(9*s,h,t,wall);
                if(s<0 || h>=5 || Math.abs(t)>3) p.p(t,h,9*s,wall);
            }
            for(int t:new int[]{-7,7}) {
                p.fill(10*s,0,t,10*s,9,t,p.a);
                p.fill(t,0,10*s,t,9,10*s,p.a);
                for(int h:new int[]{1,8}) {
                    p.p(10*s,h,t,GOLD);
                    p.p(t,h,10*s,GOLD);
                }
            }
            for(int v=-6;v<=2;v+=3) {
                p.fill(6*s,0,v,8*s,0,v+2,"spruce_planks");
                p.fill(6*s,1,v,7*s,1,v+1,v==-6?"melon":v==-3?"pumpkin":"hay_block");
                p.p(8*s,3,v,LAMP);
            }
        }
        for(int u=-8;u<=8;u++) {
            String stripe=(u+8)/2%2==0?p.f:MILK;
            p.fill(u,5,9,u,5,Math.abs(u)<5 ? 9 : 11,stripe);
            p.fill(u,4,9,u,4,10,stripe);
            p.p(u,4,11,stripe);
        }
        p.fill(-8,9,-8,8,9,8,"lime_stained_glass");
        for(int[] fruit:new int[][]{{-5,12,4,4},{4,13,3,5},{-3,14,-4,5},{6,12,-5,3}}) {
            int x=fruit[0],y=fruit[1],z=fruit[2],r=fruit[3];
            p.orb(x,y,z,r+.3,z<0?"orange_concrete":x<0?p.a:p.f);
            p.fill(x,y+r,z,x,y+r+2,z,"stripped_spruce_log");
            p.fill(x+1,y+r+1,z,x+3,y+r+1,z+1,p.b);
            p.fill(x+2,y+r+2,z,x+3,y+r+2,z,p.a);
            p.fill(x-1,y+1,z+r,x-1,y+2,z+r,MILK);
        }
    }


    static void phone(Pavilion p) {
        // A portrait handset standing on a low instant-print studio.
        for(int h=0;h<=8;h++) for(int s:new int[]{-1,1}) for(int t=-8;t<=8;t++) {
            String id=h==0 || h==7?p.b:h==8?p.a:Math.abs(t)%4==0?MILK:"pink_stained_glass";
            p.p(8*s,h,t,id);
            if (s<0 || h>=5 || Math.abs(t)>3) p.p(t,h,s*8,id);
        }
        p.fill(-7,8,-8,7,8,7,"magenta_stained_glass");
        for(int h=7;h<=23;h++) {
            int w=h==23?6:h==22?7:8;
            p.fill(-w,h,5,w,h,8,p.b);
            if(h<23) p.fill(1-w,h,8,w-1,h,8,p.a);
            if(h<22 && h>8) p.fill(1-w,h,5,w-1,h,5,"light_blue_concrete");
        }
        p.fill(9,14,6,9,17,7,p.f);
        p.fill(-9,17,6,-9,18,7,MILK);
        // Two nested lens barrels and a star flash.
        for(int u:new int[]{-4,4}) {
            int y=u<0?17:13;
            p.ring(u,y,9,4,0,MILK);
            p.ring(u,y,10,3.55,0,"black_concrete");
            p.ring(u,y,11,2.7,0,p.b);
            p.ring(u,y,11,1.7,0,"blue_concrete");
            p.fill(u-1,y+1,11,u,y+1,11,LAMP);
        }
        p.fill(2,19,9,6,19,9,p.f);
        p.fill(4,17,9,4,21,9,p.f);
        p.p(4,19,10,LAMP);
        p.fill(-1,21,4,1,21,4,"black_concrete");
        // The seaward face is a full-screen pixel sunset, the sides are vanity mirrors.
        p.ring(0,15,4,4,0,p.f);
        for(int u=-7;u<=7;u++) {
            p.fill(u,9,4,u,11+Math.abs(u)%3,4,"cyan_concrete");
            p.p(u,10+Math.abs(u)%3,4,MILK);
        }
        for(int s:new int[]{-1,1}) for(int v=-5;v<4;v+=4) {
            p.fill(s*7,0,v,s*7,5,v+2,p.b);
            p.fill(s*7,1,v,s*7,4,v+2,"light_blue_stained_glass");
            for(int y=1;y<=5;y+=2) p.p(s*7,y,v,LAMP);
        }
    }

    static void signal(Pavilion p) {
        // A crab-shaped Wi-Fi router. The aerials are eye stalks and the signal is a lit arch.
        for(int h=0;h<=11;h++) {
            int r=h<2?8:h<=8?9:h==9?8:h==10?7:5;
            for(int u=-r;u<=r;u++) for(int v=-r;v<=r;v++) {
                int d=Math.max(Math.abs(u),Math.abs(v));
                if (d<r && Math.abs(u)+Math.abs(v)<r+7 && h<11 || Math.abs(u)+Math.abs(v)>r+7 || v>0 && Math.abs(u)<4 && h<5) continue;
                String skin=h<=1 || h==8 ? p.b : h>=3 && h<=5 ? "light_blue_stained_glass" : p.a;
                p.p(u,h,v,skin);
            }
            if(h==9 || h==10) p.disc(0,h,0,8,p.b);
        }
        for (int s:new int[]{-1,1}) {
            p.fill(4*s,10,4,4*s,15,4,p.f);
            p.orb(4*s,15,4,2.6,p.f);
            p.ring(4*s,15,6,1.6,0,"black_concrete");
            p.p(4*s,16,6,LAMP);
            for(int v=-6;v<=4;v+=5) {
                p.fill(s*10,0,v,s*10,3,v+1,p.b);
                p.p(s*10,3,v,p.f);
            }
            p.fill(s*9,4,8,s*9,9,8,p.a);
            p.orb(s*9,10,8,2.35,p.f);
            p.fill(s*9,11,6,s*9,13,10,"air");
            // Four signal bars inside, ascending towards the back.
            for(int i=0;i<4;i++) {
                p.fill(s*7,0,2-2*i,s*7,i+1,2-2*i,p.b);
                p.p(s*7,i+2,2-2*i,LAMP);
            }
        }
        for (int u=-8;u<=8;u++) {
            for(int y=0;y<10;y++) {
                double d=Math.hypot(u,y);
                if (y>=Math.abs(u)*.6 && (d>=7.8 && d<9.3 || d>=4 && d<5.6))
                    p.fill(u,15+y,-2,u,15+y,-1,d>7?p.a:LAMP);
            }
        }
        p.fill(-1,11,-2,1,15,-1,p.b);
        p.orb(0,15,-1,1.5,p.f);
        for (int i=0;i<5;i++) p.p(i*2-4,2,-9,i==4?p.f:LAMP);
    }


    static void shoe(Pavilion p) {
        // Heel loop, padded ankle and raised tongue, with laces passing from side to side.
        for(int u=-10;u<=10;u++) {
            int roof=u<-8?14:u<=-4?15:u<=2?12-u:u<9?9:8;
            int width=Math.abs(u)==10?6:9;
            for (int v=-width;v<=width;v++) for (int h=0;h<=roof;h++) {
                if (Math.abs(v)<width && Math.abs(u)<10 && h<roof && !(Math.abs(u)==9 && Math.abs(v)>=6)) continue;
                if(v>0 && Math.abs(u)<4 && h<5) continue;
                String skin=h<=1?(u%3==0?p.b:"black_concrete"):h<=3?MILK:
                        h==roof || h>=roof-1?p.b:u>=8?MILK:p.a;
                if (h>4 && h<roof-1 && u%4==0) skin="orange_stained_glass";
                if (h==6+Math.abs(u+5)%4 && u<0) skin=p.f;
                p.p(u,h,v,skin);
            }
            if (u<=-4) p.fill(u,15,-5,u,15,5,INK);
        }
        for (int i=0;i<4;i++) {
            int u=-3+i*2, h=16-i*2;
            p.fill(u,h,-9,u,h,9,MILK);
            for (int s:new int[]{-1,1}) {
                p.fill(u,h-2,s*9,u,h,s*9,MILK);
                p.p(u,h-2,s*10,LAMP);
            }
        }
        for(int u:new int[]{-9,-6}) p.fill(u,15,0,u,19,1,p.f);
        p.fill(-9,19,0,-6,19,1,p.f);
        p.fill(-2,14,-4,-1,17,4,p.a);
        p.fill(-2,17,-4,-1,17,4,p.f);
        for(int s:new int[]{-1,1}) {
            // Display shelves with miniature pairs and a sprint lane along the floor.
            for(int v=-5;v<4;v+=3) {
                p.fill(6*s,0,v,7*s,0,v+1,p.b);
                p.fill(6*s,1,v,7*s,1,v,LAMP);
                p.p(7*s,2,v,p.a);
            }
            p.fill(6*s,-1,-6,6*s,-1,3,p.f);
        }
    }

    static void ride(Pavilion p) {
        // Side-on taxi, walk through the two central doors.
        for(int h=0;h<=13;h++) {
            int width=h<=7?10:h<=9?7:h<=12?6:5;
            int depth=h<=7?8:h<12?7:6;
            for(int u=-width;u<=width;u++) for(int v=-depth;v<=depth;v++) {
                if (Math.abs(u)<width && Math.abs(v)<depth && h!=7 && h!=13) continue;
                if (v>0 && Math.abs(u)<4 && h<5) continue;
                String id=h<2?p.b:h<8?p.a:h>11?p.f:
                        Math.abs(u)==width || u==0 ? p.b : "cyan_stained_glass";
                if (h==5 || h==6) id=(h+u+v)%2==0?MILK:"black_concrete";
                if (h==7 && Math.abs(u)<6 && Math.abs(v)<6) id="lime_stained_glass";
                p.p(u,h,v,id);
            }
        }
        for(int s:new int[]{-1,1}) {
            for(int u:new int[]{-7,7}) {
                p.ring(u,3,s*9,3.55,0,"black_concrete");
                p.ring(u,3,s*10,2.4,0,p.b);
                p.ring(u,3,s*10,1.55,0,MILK);
                p.p(u,3,s*10,p.f);
            }
            p.fill(10,4,s*4,10,5,s*6,"ochre_froglight");
            p.fill(-10,4,s*4,-10,5,s*6,"redstone_block");
            p.fill(7*s,0,-5,8*s,0,3,p.b);
            p.fill(8*s,1,-5,8*s,2,3,"warped_planks");
            for(int i=-4;i<=2;i+=3) {
                p.p(8*s,3,i,p.f);
                p.p(7*s,5,i,LAMP);
            }
        }
        p.fill(-3,14,-3,3,14,3,p.b);
        p.fill(-2,15,-2,2,16,2,"ochre_froglight");
        // Giant app pin painted through both sides, readable above the taxi.
        for(int v=-1;v<=1;v++) {
            p.ring(0,22,v,4.4,2.1,p.f);
            for(int y=16;y<21;y++) p.fill(16-y,y,v,y-16,y,v,p.f);
        }
        p.p(0,22,0,LAMP);
    }

    static void sunscreen(Pavilion p) {
        // Ribbed flip cap around the court. The tube above tapers to a crimped seam.
        for(int h=0;h<=8;h++) for(int u=-8;u<=8;u++) for(int v=-9;v<=8;v++) {
            int edge=Math.abs(u)+Math.abs(v);
            if(edge>15 || (Math.abs(u)<8 && v>-9 && v<8 && edge<15 && h<8)) continue;
            if(v>0 && Math.abs(u)<4 && h<5) continue;
            String id=h==0 || h==7?p.b:h==8?p.f:h>1 && h<6 && (u+v)%3!=0?"yellow_stained_glass":p.a;
            p.p(u,h,v,id);
        }
        for(int h=9;h<=26;h++) {
            int depth=7-(h-9)/3, width=h<=12?7:h<20?8:9;
            for(int u=-width;u<=width;u++) {
                int r=depth-Math.max(0,Math.abs(u)-width+2)/2;
                String id=h==9 || h==10 || h==25?p.f:Math.abs(u)==width?p.b:
                        h==12+(u+10)/5 || h==13+(u+10)/5?p.a:MILK;
                p.fill(u,h,-r,u,h,r,id);
                if (h>24 && u%2==0) p.fill(u,h,-r,u,h,r,p.a);
            }
        }
        // Pufi in sunglasses on the label, a sunburst on the reverse.
        for(int s:new int[]{-1,1}) {
            p.ring(0,18,6*s,5.3,0,p.a);
            p.ring(0,18,7*s,4.5,0,p.f);
            for (int u:new int[]{-2,2}) {
                p.fill(u-1,18,8*s,u+1,19,8*s,p.b);
                p.p(u-1,19,8*s,LAMP);
            }
            p.p(0,19,8*s,p.b);
            p.fill(-1,16,8*s,1,16,8*s,p.b);
            p.p(2,17,8*s,p.b);
            for(int v=-5;v<4;v+=4) {
                p.fill(6*s,0,v,7*s,0,v+2,p.b);
                p.fill(6*s,1,v,7*s,1,v+2,p.f);
                p.fill(6*s,2,v,7*s,2,v,MILK);
                p.p(7*s,5,v,LAMP);
            }
        }
        // Two lanes of blue ice. Climb up the adjacent rear ladder, then walk onto the chute.
        for(int v=-9;v<=10;v++) {
            int h=Math.max(-1,8-(v+9)/2);
            p.fill(9,h,v,10,h,v,"blue_ice");
            for(int u:new int[]{8,11}) {
                p.fill(u,h,v,u,h+1,v,v%4==0?LAMP:p.f);
                if(v%4==0 && h>0) p.fill(u,0,v,u,h-1,v,p.b);
            }
        }
        p.fill(9,0,-9,10,7,-9,p.a);
        p.fill(9,0,-10,10,8,-10,"ladder[facing=south]");
    }

    static void cinema(Pavilion p) {
        // An old twin-reel projector with perforated film wrapped around the room.
        for(int h=0;h<=10;h++) for(int u=-9;u<=9;u++) for(int v=-9;v<=9;v++) {
            int edge=Math.abs(u)+Math.abs(v);
            if(edge>16 || (Math.abs(u)<9 && Math.abs(v)<9 && edge<16 && h<10)) continue;
            if(v>0 && Math.abs(u)<4 && h<5) continue;
            String id=h==1 || h==8 ? ((u+v)%2==0?LAMP:INK) :
                    h<=2 || h>=7 ? p.b : Math.abs(u)==9 ? "purple_stained_glass" : p.a;
            if(h==10 && Math.abs(u)<6 && Math.abs(v)<6) id="magenta_stained_glass";
            p.p(u,h,v,id);
        }
        for(int s:new int[]{-1,1}) {
            int x=5*s;
            p.fill(x-1,10,-2,x+1,17,0,p.b);
            for(int v:new int[]{-3,1}) {
                p.ring(x,17,v,5,0,p.a);
                p.ring(x,17,v+(v>0?1:-1),4.7,4,p.f);
                for(int[] hole:new int[][]{{0,3},{3,0},{-3,0},{0,-3}}) {
                    p.ring(x+hole[0],17+hole[1],v,1.2,0,INK);
                }
                p.p(x,17,v,LAMP);
            }
            p.fill(x-3,11,-7,x+3,11,-6,p.f);
            for(int v=-5;v<=2;v+=3) {
                p.fill(6*s,0,v,8*s,0,v+1,p.a);
                p.fill(8*s,1,v,8*s,2,v+1,p.b);
                p.p(7*s,1,v,p.f);
            }
            // Perforated leaders and glowing dots at the side of the projection booth.
            for(int h=3;h<=6;h++) p.p(s*7,h,-8,h%2==0?p.f:LAMP);
        }
        for(int v=3;v<=11;v++) p.ring(0,12,v,v<8?3.5:4.4,0,v%2==0?p.b:INK);
        p.ring(0,12,11,3.8,0,p.f);
        p.ring(0,12,11,2.7,0,"cyan_stained_glass");
        p.ring(0,12,10,2.7,0,LAMP);
        for(int i=-2;i<=2;i++) p.fill(-1,12+i,12,1-Math.abs(i),12+i,12,MILK);
        // An equalizer on the back of the case.
        for(int i=-6;i<=6;i+=2) p.fill(i,3,-10,i,4+Math.abs(i*3+2)%4,-10,p.f);
    }
}
