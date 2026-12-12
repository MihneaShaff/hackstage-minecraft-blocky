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
}
