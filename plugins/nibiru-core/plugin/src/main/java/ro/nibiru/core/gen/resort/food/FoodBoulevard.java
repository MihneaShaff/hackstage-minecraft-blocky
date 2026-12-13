package ro.nibiru.core.gen.resort.food;

import ro.nibiru.core.gen.Canvas;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** World X/Z, heights relative to the promenade. The conversion to Canvas happens only on output. */
public final class FoodBoulevard {
    record Pos(int x, int h, int z) {}
    final Map<Pos, String> blocks = new HashMap<>();
    final List<String> models = new ArrayList<>(), points = new ArrayList<>(), boxes = new ArrayList<>();
    static final String[] DIR = {"north","east","south","west"};
    static final int[] DX = {0,1,0,-1}, DZ = {-1,0,1,0};

    void put(int x, int h, int z, String block) {
        if (x < -90 || x > 110 || z < 236 || z > 372) throw new IllegalArgumentException(x + "," + z);
        Pos p = new Pos(x,h,z);
        if (block == null) blocks.remove(p);
        else blocks.put(p,block);
    }

    private String connected(Pos p, String block) {
        if (!block.endsWith("_pane") && !block.endsWith("_fence") && !block.equals("iron_bars")) return block;
        boolean fence = block.endsWith("_fence");
        var sides = new StringJoiner(",",block+"[","]");
        for (int i=0;i<4;i++) {
            String b = blocks.getOrDefault(new Pos(p.x+DX[i],p.h,p.z+DZ[i]),"");
            if (b.equals(block) || (!fence && (b.endsWith("_pane") || b.equals("iron_bars")))
                    || b.endsWith("_concrete") || b.endsWith("_planks") || b.endsWith("_wood")
                    || b.endsWith("_glass") || b.endsWith("_froglight") || b.endsWith("_block")
                    || b.endsWith("_hyphae") || b.endsWith("_terracotta") || b.endsWith("_log")
                    || b.endsWith("_wool") || b.equals("bricks") || b.equals("glass") || b.endsWith("_bricks") || b.equals("smooth_quartz") || b.equals("sea_lantern")
                    || b.equals("quartz_pillar") || b.equals("smooth_sandstone"))
                sides.add(DIR[i]+"=true");
        }
        return sides.toString().replace("[]","");
    }

    private Canvas canvas() {
        Canvas c = new Canvas();
        blocks.forEach((p,b) -> c.set(-p.x,p.h,-p.z,"minecraft:"+connected(p,b)));
        return c;
    }

    void model(String id, double x, double h, double z, int yaw) {
        models.add("{\"id\":\""+id+"\",\"at\":["+x+","+(80+h)+","+z+"],\"yaw\":"+yaw+"}");
    }

    private FoodBoulevard() {
        Street.build(this);
        new Restaurant(this,"minedonalds",10,278,-1,"red","yellow","mangrove").build();
        new Restaurant(this,"kmc",10,330,1,"red","white","birch").build();
        new Restaurant(this,"burger_king_kong",-30,278,-1,"orange","brown","jungle").build();
        new Restaurant(this,"pizza_hat",50,278,-1,"red","green","acacia").build();
        new Restaurant(this,"subwai",-70,278,-1,"green","yellow","bamboo").build();
        new Restaurant(this,"taco_bloc",90,278,-1,"purple","pink","crimson").build();
        new Restaurant(this,"starbarks",-30,330,1,"cyan","white","dark_oak").build();
        new Restaurant(this,"dunkin_donkey",50,330,1,"pink","orange","cherry").build();
        new Restaurant(this,"springtimid",-70,330,1,"lime","pink","pale_oak").build();
        new Restaurant(this,"saorma_cosmica",90,330,1,"purple","cyan","warped").build();
    }

    public static Canvas build() { return new FoodBoulevard().canvas(); }

    /** Offline export. Optional second path is the final state of every block for route tests. */
    public static void main(String[] args) throws IOException {
        var b = new FoodBoulevard();
        Files.writeString(Path.of(args[0]),"{\n  \"models\":[\n    "+String.join(",\n    ",b.models)
            +"\n  ],\n  \"points\":{\n    "+String.join(",\n    ",b.points)
            +"\n  },\n  \"boxes\":{\n    "+String.join(",\n    ",b.boxes)+"\n  }\n}\n");
        var c = b.canvas();
        if (args.length > 1) {
            var out = new StringBuilder();
            c.forEach((x,h,d,id) -> out.append(-x+" "+(h+80)+" "+(-d)+" "+id.substring(10)+"\n"));
            Files.writeString(Path.of(args[1]),out);
        }
        System.out.printf("%d blocks, %d points, %d models, %d boxes, y %d..%d%n",
                c.size(),b.points.size(),b.models.size(),b.boxes.size(),80+c.minH(),80+c.maxH());
    }
}
