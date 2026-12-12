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
}
