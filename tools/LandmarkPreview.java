package ro.nibiru.events.venue;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Run after plugin:classes. Layout and projection samples from production data. */
public class LandmarkPreview {
    static BufferedImage image=new BufferedImage(1120,700,BufferedImage.TYPE_INT_RGB);
    static Graphics2D g=image.createGraphics();

    static void rect(int rgb,int x,int y,int w,int h) {
        g.setColor(new Color(rgb));
        g.fillRect(x,y,w,h);
    }
    static void label(String text,int x,int y,int rgb,int size) {
        g.setFont(new Font("SansSerif",Font.BOLD,size));
        g.setColor(new Color(rgb));
        g.drawString(text,x,y);
    }
    static void panel(boolean dome,int cx) {
        int accent=dome?0x72e7f2:0xffbd70;
        int cz=dome?271:355;
        int scale=dome?16:14;
        var plan=new VenuePlan(dome?"spacetheatre":"fool");
        label(dome?"SPACE THEATRE":"THE FOOL",cx-204,40,accent,23);
        label(plan.stops.size()+" guest seats",cx+83,39,0xdedff2,15);
        for(int i=-19;i<=19;i++) for(int k=-19;k<=13;k++) {
            double r=Math.hypot(i,k);
            int x=cx+i*scale-scale/2, z=cz+k*scale-scale/2;
            if(dome && r<=13 && !(k>11 && Math.abs(i)<2))
                rect(r>=12.4?0x9ca6c3:0x242743,x,z,scale-1,scale-1);
            if(!dome && k<=2 && r>=8 && r<=19)
                rect((int)((r-8)/2)%2==0?0x524054:0x443347,x,z,scale-1,scale-1);
            if(!dome && r<=5) rect(0x443044,x,z,scale-1,scale-1);
            for (int h=79;h<89;h++) {
                String b=plan.blocks.get(new VenuePlan.Pos(i+(dome?74:86),h,k+(dome?-44:14)));
                if(b==null || b.equals("black_concrete") || h>85) continue;
                int color=b.contains("stairs")?accent:b.contains("light")||b.contains("lantern")?0xfff3bd:
                    b.contains("red_wool")?0xf45570:b.contains("dark_oak")?0xb98059:
                    b.contains("purple")?0x473978:0x406078;
                rect(color,x+1,z+1,scale-3,scale-3);
                if(b.contains("stairs")) rect(0x241c32,x+2,z+(dome?scale-5:2),scale-5,3);
            }
        }
        if (!dome) {
            g.setColor(new Color(0xffda98));
            g.fillOval(cx-10,cz-24,20,20);
            label("MIC",cx-14,cz+14,0xffffff,13);
            label("Red pairs mark six reserved seats and backs",cx-182,475,0xf78591,16);
        } else label("SOUTH ENTRY",cx-55,485,accent,15);
    }
    public static void main(String[] args) throws Exception {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        rect(0x111222,0,0,1120,700);
        panel(true,275);
        panel(false,842);
        for (int n=0;n<5;n++) {
            int sec=30+n*20, x=112+n*224;
            rect(0x070817,x-108,507,216,185);
            var frame=Sky.at(sec*1000);
            for (var c:frame.body())
                rect(switch(c.material()) {
                    case "SANDSTONE" -> 0xffcf84;
                    case "ORANGE_TERRACOTTA" -> 0xc97443;
                    case "BLUE_CONCRETE" -> 0x226ada;
                    case "GREEN_CONCRETE","MOSS_BLOCK","LIME_TERRACOTTA" -> 0x7dc667;
                    default -> 0xe9f9ff;
                },x+(int)((c.x()-c.width()/2)*15),667-(int)((c.y()+c.height()/2)*15),
                   (int)Math.ceil(c.width()*15),(int)Math.ceil(c.height()*15));
            for(var s:frame.sparks()) if(Math.abs(s.x())<7 && s.z()>0) {
                int r=(int)Math.ceil(s.size());
                g.setColor(new Color(s.rgb()));
                g.fillOval(x+(int)(s.x()*15)-r,667-(int)(s.y()*15)-r,r*2,r*2);
            }
            label(String.format("%02d:%02d",sec/60,sec%60),x-20,678,0xcac9ff,15);
        }
        ImageIO.write(image,"png",new File("docs/img/landmarks.png"));
    }
}
