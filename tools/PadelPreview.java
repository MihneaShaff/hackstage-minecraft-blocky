package ro.nibiru.events.grounds;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Draw two actual simulation traces. Run from the repository root, see docs/SPORTS.md. */
public class PadelPreview {
    static final Color LIME = new Color(0xc3ef43);
    static int x(double offset) { return 544+(int)Math.round(40*offset); }

    public static void main(String[] args) throws Exception {
        BufferedImage image = new BufferedImage(1048,830,BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0x101833));
        g.fillRect(0,0,1048,830);
        g.setFont(new Font("SansSerif",Font.BOLD,22));
        g.setColor(Color.WHITE);
        g.drawString("PADEL    /    COURT P                                      TOP VIEW     +X EAST",84,50);
        g.setColor(new Color(0x2053ae));
        g.fillRect(124,100,800,400);
        g.setColor(new Color(0xbde3ff));
        g.setStroke(new BasicStroke(3));
        for (int line : new int[]{-6,5}) g.drawLine(x(line),100,x(line),500);
        g.drawLine(x(-6),320,x(5),320);
        g.drawRect(104,80,840,440);
        g.setColor(new Color(0x101833));
        g.drawLine(104,260,104,380);
        g.setColor(Color.WHITE);
        g.fillRect(540,100,8,400);
        g.fillRect(104,746,840,3);
        g.fillRect(540,701,8,45);
        g.drawString("W",x(-6)-10,346);
        g.drawString("E",x(6)-8,346);
        g.drawString("SIDE VIEW     /     SERVE AND REBOUND",104,590);
        for (boolean low : new boolean[]{false,true}) {
            Padel b = new Padel();
            b.ready(-1);
            b.strike(low ? 0 : .72,low);
            g.setColor(low ? new Color(0xff865d) : LIME);
            for (int i=0;i<80;i++) {
                if (!low) g.fillOval(x(b.x)-5,315+(int)(40*b.z),10,10);
                g.fillOval(x(b.x)-5,741-(int)(40*b.y),10,10);
                if (b.advance(.05)!=0) break;
            }
            g.drawString(low ? "Low drive hits net" : "Normal serve", low ? 540 : 104,796);
        }
        g.dispose();
        ImageIO.write(image,"png",new File("docs/img/sports/padel.png"));
    }
}
