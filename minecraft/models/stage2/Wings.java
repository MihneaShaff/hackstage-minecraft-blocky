import com.google.gson.*;
import java.util.*;
import java.io.*;
import java.nio.file.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;

// JDK fallback for wings.py. Reuse the single-bone bbkit export and its idle loop.
class Wings {
    static final Gson gson = new GsonBuilder().disableHtmlEscaping().create();
    static final Path dir = Path.of("models/stage2");
    static final BufferedImage sheet = new BufferedImage(1120,620,2);
    static final Graphics2D g = sheet.createGraphics();
    static final String[] sides = {"north","east","south","west","up","down"};
    static String uid(String id) { return UUID.nameUUIDFromBytes(id.getBytes()).toString(); }
    static JsonObject read(String file) throws Exception {
        return JsonParser.parseString(Files.readString(dir.resolve(file))).getAsJsonObject();
    }

    public static void main(String[] args) throws Exception {
        g.setColor(new Color(0x151624));
        g.fillRect(0,0,1120,620);
        int i=0;
        for(var e:read("wings.json").entrySet()) build(e.getKey(),e.getValue().getAsJsonArray(),i++);
        ImageIO.write(sheet,"png",new File("docs/img/stage/changeover.png"));
    }

    static void build(String name, JsonArray parts, int index) throws Exception {
        var model=read("stage_lane.bbmodel");
        model.addProperty("name",name);
        var elements=model.getAsJsonArray("elements");
        var template=elements.get(0).getAsJsonObject();
        elements.asList().clear();
        var children=model.getAsJsonArray("outliner").get(0).getAsJsonObject().getAsJsonArray("children");
        children.asList().clear();
        var tex=model.getAsJsonArray("textures").get(0).getAsJsonObject();
        tex.addProperty("name",name+".png");
        tex.addProperty("uuid",uid(name));
        var atlas=new BufferedImage(512,512,2);
        int u=1,v=1,row=0;
        int cx=280+560*(index%2), cy=228+310*(index/2);
        g.setColor(new Color(0x222438));
        g.fillRoundRect(cx-268,cy-216,536,286,24,24);
        g.setColor(new Color(0x92f4f4));
        g.setFont(new Font("Monospaced",Font.BOLD,18));
        g.drawString(name,cx+(index==2?83:-245),cy-183);
        double[] depth=new double[1120*620];
        Arrays.fill(depth,-10000);
        for(var item:parts) {
            var a=item.getAsJsonArray();
            int light=a.size()>7?a.get(7).getAsInt():0;
            double angle=a.size()>8?a.get(8).getAsDouble():0;
            var cube=template.deepCopy();
            String id=uid(name+elements.size());
            cube.addProperty("uuid",id);
            cube.addProperty("name","frame_"+elements.size());
            cube.addProperty("light_emission",light);
            children.add(id);
            double[] lo=new double[3], hi=new double[3], mid=new double[3];
            int[] size=new int[3];
            for(int k=0;k<3;k++){
                size[k]=a.get(k+3).getAsInt();
                mid[k]=a.get(k).getAsDouble()+size[k]*.5;
                lo[k]=mid[k]-size[k]*.5+.1;
                hi[k]=mid[k]+size[k]*.5-.1;
            }
            cube.add("from",gson.toJsonTree(lo));
            cube.add("to",gson.toJsonTree(hi));
            cube.add("origin",gson.toJsonTree(mid));
            cube.add("rotation",gson.toJsonTree(new double[]{angle,0,0}));
            for(var prior:elements){
                var p=prior.getAsJsonObject();
                boolean overlap=true;
                for(int k=0;k<3;k++)
                    overlap &= lo[k]<=p.getAsJsonArray("to").get(k).getAsDouble()
                            && hi[k]>=p.getAsJsonArray("from").get(k).getAsDouble();
                if(overlap) throw new IllegalStateException(name+" "+p.get("name")+" "+elements.size());
            }
            elements.add(cube);
            var base=Color.decode("#"+a.get(6).getAsString());
            for(int f=0;f<6;f++){
                int w=size[f==1||f==3?2:0], h=size[f>=4?2:1];
                if(u+w>=511){u=1; v+=row+2; row=0;}
                row=Math.max(row,h);
                var face=cube.getAsJsonObject("faces").getAsJsonObject(sides[f]);
                // The lane template omits hidden end caps. This kit is visible from every side.
                face.addProperty("texture",0);
                face.add("uv",gson.toJsonTree(new int[]{u,v,u+w,v+h}));
                for(int y=0;y<h;y++) for(int x=0;x<w;x++){
                    int tone=f==4?15:f==5?-16:f%2==1?-8:0;
                    if(x==0||y==0) tone+=24;
                    else if(x==w-1||y==h-1) tone-=16;
                    else if(w>12 && h>8 && (x==2||x==w-3) && (y==2||y==h-3)) tone+=38;
                    else if(w>20 && h>10 && y>h-6 && y%2==0 && x>4 && x<w-5) tone-=15;
                    int rgb=new Color(channel(base.getRed()+tone),channel(base.getGreen()+tone),
                        channel(base.getBlue()+tone/2)).getRGB();
                    if(light>0 && y==h/2) rgb=0xfffaffef;
                    atlas.setRGB(u+x,v+y,rgb);
                    if(f==0||f==1||f==4){
                        for(int i=0;i<10;i++) for(int j=0;j<10;j++){
                            double s=(x+i*.1)/w,t=(y+j*.1)/h;
                            double X=f==1?hi[0]:lo[0]+s*(hi[0]-lo[0]);
                            double Y=f==4?hi[1]:hi[1]-t*(hi[1]-lo[1]);
                            double Z=f==0?lo[2]:lo[2]+(f==1?s:1-t)*(hi[2]-lo[2]);
                            double r=Math.toRadians(angle),dy=Y-mid[1],dz=Z-mid[2];
                            Y=mid[1]+dy*Math.cos(r)-dz*Math.sin(r);
                            Z=mid[2]+dy*Math.sin(r)+dz*Math.cos(r);
                            int px=(int)(cx+5.1*X+2.4*Z),py=(int)(cy-4.3*Y+1.15*X-2.45*Z);
                            double d=X*2.4+Y*3.55-Z*5.1;
                            int n=py*1120+px;
                            if(d>depth[n]){depth[n]=d; sheet.setRGB(px,py,rgb);}
                        }
                    }
                }
                u+=w+2;
            }
        }
        var png=new ByteArrayOutputStream();
        ImageIO.write(atlas,"png",png);
        tex.addProperty("source","data:image/png;base64,"+Base64.getEncoder().encodeToString(png.toByteArray()));
        String json=gson.toJson(model);
        var ids=java.util.regex.Pattern.compile("[a-f0-9]{8}-(?:[a-f0-9]{4}-){3}[a-f0-9]{12}").matcher(json);
        Files.writeString(dir.resolve(name+".bbmodel"),ids.replaceAll(m->uid(name+m.group()))+"\n");
    }
    static int channel(int x){return Math.clamp(x,0,255);}
}
