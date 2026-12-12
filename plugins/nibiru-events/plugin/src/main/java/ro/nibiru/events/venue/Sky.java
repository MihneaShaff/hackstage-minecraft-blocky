package ro.nibiru.events.venue;

import java.util.ArrayList;
import java.util.List;
import static java.lang.Math.*;

/** Seconds since first admission. Local axes are right, up and forward from dome_sky. */
final class Sky {
    record Spark(double x,double y,double z,int rgb,float size) {}
    record Cube(double x,double y,double z,double width,double height,double depth,String material) {}
    record Frame(int cue,String line,int light,List<Spark> sparks,List<Cube> body) {}

    static boolean inside(double x,double y,double z) {
        return y>=-.1 && x*x+y*y+z*z<121;
    }

    private static final String[] LINES={
        "Lasa ochii sa se obisnuiasca cu intunericul.",
        "Fiecare punct de lumina este un soare indepartat.",
        "Priveste cum se aduna stelele in brate de spirala.",
        "Si noi calatorim intr-un astfel de brat al Caii Lactee.",
        "Dincolo de Marte si Jupiter ne asteapta Saturn.",
        "Inelele lui sunt facute din nenumarate bucati de gheata.",
        "Iar aici, sub norii albi, este casa noastra.",
        "Din spatiu, toate marile par o singura mare.",
        "O cometa se apropie de Soare.",
        "In urma ei stralucesc fire de praf si gaz.",
        "In norii colorati ai nebuloaselor se nasc alte stele.",
        "Respira incet. Ne intoarcem pe plaja, sub acelasi cer.",
        "Proiectia se reia in cateva clipe."
    };

    static Frame at(long elapsedMillis) {
        double t=floorMod(elapsedMillis,128000)/1000.0;
        int cue=(int)t/10;
        int light=(int)round(clamp(max(14-3*t,2+3*(t-116)),2,14));
        var sparks=new ArrayList<Spark>();
        var body=new ArrayList<Cube>();
        if (t<120) {
            // Interleaved bands on a Fibonacci hemisphere.
            for (int i=0;i<48;i++) {
                double h=2+8.1*i/48, r=sqrt(104-h*h), a=i*2.39996;
                sparks.add(new Spark(r*cos(a),h,r*sin(a),i%4==0 ? 0x8ddfff : 0xe9edff,.72f));
            }
        }
        if (t>=18 && t<40) {
            for (int i=0;i<54;i++) {
                double r=.067*i, a=t*.45+r*1.35+i%3*2*PI/3;
                sparks.add(new Spark(r*cos(a),6+r*sin(a)*.62,4+r*sin(a)*.72,
                        i<10 ? 0xffedba : i%2==0 ? 0x87ceff : 0xca94ff,1.25f));
            }
        } else if (t>=40 && t<80) {
            double x=(t%20-10)*.34, y=5.8+.6*cos(x);
            if (t<60) {
                for (int i=-2;i<=2;i++) {
                    double w=abs(i)==2 ? 1.65 : abs(i)==1 ? 2.45 : 2.75;
                    body.add(new Cube(x,y+i*.54,4,w,.55,w,i%2==0 ? "SANDSTONE" : "ORANGE_TERRACOTTA"));
                }
                for (int i=0;i<44;i++) {
                    double a=i*PI/22;
                    sparks.add(new Spark(x+2.55*cos(a),y+.65*cos(a)+.38*sin(a),4+2.55*sin(a),0xffcf84,1.45f));
                }
            } else {
                body.add(new Cube(x,y,4,2.6,2.6,2.6,"BLUE_CONCRETE"));
                body.add(new Cube(x-.72,y+.58,2.67,1,.75,.14,"LIME_TERRACOTTA"));
                body.add(new Cube(x-.38,y-.07,2.67,.52,.85,.14,"GREEN_CONCRETE"));
                body.add(new Cube(x+.75,y-.38,2.67,.8,1.2,.14,"MOSS_BLOCK"));
                body.add(new Cube(x+.65,y+.32,2.67,1.12,.4,.14,"LIME_TERRACOTTA"));
                body.add(new Cube(x,y-1.28,4,2.5,.16,2.5,"SNOW_BLOCK"));
                for (int i=0;i<3;i++)
                    body.add(new Cube(x+.74*sin(t*.4+i*3),y+.88-i*.8,2.54,.94,.13,.12,"WHITE_WOOL"));
            }
        } else if (t>=80 && t<100) {
            double x=(t-90)*.39;
            body.add(new Cube(x,6-.32*x,4,.54,.54,.54,"SEA_LANTERN"));
            for (int i=0;i<28;i++) {
                double d=i*.065;
                sparks.add(new Spark(x-d,6-.32*x+d*.35+d*.14*sin(i+t*4),4-d*.25,
                        i%2==0 ? 0x50caff : 0xffffff,1.8f-i*.045f));
            }
        } else if (t>=100 && t<120) {
            for (int i=0;i<45;i++) {
                double x=(i-22)*.28;
                sparks.add(new Spark(x,5+1.6*sin(.6*x+t*.5)+cos(i*4),4+sin(i),
                        i%3==0 ? 0x38bfff : i%3==1 ? 0xb051ff : 0xff5898,3.8f));
            }
        }
        return new Frame(cue,LINES[cue],light,sparks,body);
    }
}
