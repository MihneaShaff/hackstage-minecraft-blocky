package ro.nibiru.events.venue;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Comparator;
import javax.imageio.ImageIO;
import ro.nibiru.events.venue.VenuePlan.Pos;

/** Orthographic block study from the runtime plan. Compile alongside VenuePlan and Cable. */
public class VipPreview {
    static BufferedImage image = new BufferedImage(1440,800,BufferedImage.TYPE_INT_RGB);
    static Graphics2D g = image.createGraphics();

    static int palette(String s) {
        if (s.contains("glass")) return 0x75dfef;
        if (s.contains("lantern") || s.contains("light")) return 0xffd26a;
        if (s.contains("leaves") || s.contains("azalea")) return 0x79b672;
        if (s.contains("cherry")) return 0xef988f;
        if (s.contains("pink")) return 0xed5498;
        if (s.contains("white")) return 0xffead9;
        if (s.contains("birch")) return 0xe9c687;
        if (s.contains("purple")) return 0x9b58de;
        if (s.contains("dark")) return 0x805046;
        if (s.contains("bars")) return 0x748198;
        if (s.contains("scaffolding")) return 0xe6a24c;
        return 0xb67951;
    }

    static void face(Color c,int[] x,int[] y) {
        g.setColor(c);
        g.fillPolygon(x,y,4);
        g.setColor(new Color(25,12,43,60));
        g.drawPolygon(x,y,4);
    }

    static void block(Pos p,String s,int center) {
        int side=center==360?-1:1;
        int i=side*(p.x()+82), j=side*(p.z()-95);
        int x=center+(i-j)*18, y=457+(i+j)*10-(p.y()-79)*26;
        int h=s.contains("slab")?13:s.contains("plate")?3:26;
        int w=s.matches(".*(lantern|bars|fence|potted).*")?7:18;
        int d=w*10/18;
        Color c=new Color(palette(s));
        if(s.contains("glass")) c=new Color(c.getRed(),c.getGreen(),c.getBlue(),145);
        face(c.darker(),new int[]{x-w,x,x,x-w},new int[]{y-h,y+d-h,y+d,y});
        face(c.darker().darker(),new int[]{x,x+w,x+w,x},new int[]{y+d-h,y-h,y,y+d});
        face(c,new int[]{x-w,x,x+w,x},new int[]{y-h,y-d-h,y-h,y+d-h});
    }

    public static void main(String[] args) throws Exception {
        g.setPaint(new GradientPaint(0,0,new Color(0x16142e),0,800,new Color(0x35224c)));
        g.fillRect(0,0,1440,800);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0xffc767));
        g.setFont(new Font("SansSerif",Font.BOLD,22));
        g.drawString("ARENA A    /    VIP",48,54);
        var plan=new VenuePlan("vip");
        for(int center:new int[]{360,1080}) {
            g.setColor(new Color(0xfce6f8));
            g.setFont(new Font("SansSerif",Font.BOLD,20));
            g.drawString(center==360?"01    Entrance and shade canopy":"02    Viewing deck with roof removed",center-190,757);
            plan.blocks.keySet().stream().filter(p->p.x()<0 && !plan.blocks.get(p).equals("air"))
                .filter(p->center==360 || p.y()<=85)
                .sorted(Comparator.comparingInt(p->(center==360?-1:1)*(p.x()+p.z())+p.y()))
                .forEach(p->block(p,plan.blocks.get(p),center));
        }
        g.dispose();
        File file=new File("docs/img/vip/decks.png");
        file.getParentFile().mkdirs();
        ImageIO.write(image,"png",file);
    }
}
