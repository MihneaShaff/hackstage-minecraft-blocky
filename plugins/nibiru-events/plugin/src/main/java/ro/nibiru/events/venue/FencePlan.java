package ro.nibiru.events.venue;

import java.io.File;
import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;
import org.bukkit.configuration.file.YamlConfiguration;
import ro.nibiru.events.venue.VenuePlan.Pos;

final class FencePlan {
    static final Set<String> PRINTS=Set.of("demo-bank","demo-energy","demo-bulbuc","demo-emagie",
            "demo-ladita","demo-opa","demo-transilvampira");

    // Full reservation in the site generator, including the pavilion and totem.
    static boolean inGarden(Pos p) {
        return p.x()>=-288 && p.x()<=-224 && p.z()>=-200 && p.z()<=-112;
    }

    static VenuePlan load(File file, Function<String,Pos> anchor, Predicate<String> known) throws Exception {
        var config=new YamlConfiguration();
        config.load(file);
        var plan=new VenuePlan("fences");
        var rows=config.getMapList("panels");
        if (rows.isEmpty() || rows.size()>256 || rows.size()!=config.getList("panels").size())
            throw new IllegalArgumentException("fences.yml: 1-256 panouri");
        for (var row:rows) {
            if (!(row.get("brand") instanceof String brand) || !PRINTS.contains(brand) || !known.test(brand)
                    || !(row.get("anchor") instanceof String id)
                    || !(row.get("offset") instanceof List<?> d) || d.size()!=3
                    || !d.stream().allMatch(v -> v instanceof Integer i && Math.abs((long)i)<=512)
                    || !(row.get("yaw") instanceof Integer yaw) || !List.of(0,90,-90,180).contains(yaw))
                throw new IllegalArgumentException("fences.yml: "+row);
            Pos a=Objects.requireNonNull(anchor.apply(id),id);
            int x=a.x()+(int)d.get(0), y=a.y()+(int)d.get(1), z=a.z()+(int)d.get(2);
            boolean side=Math.abs(yaw)==90;
            for (int i=0;i<8;i++) for (int h=0;h<3;h++) {
                Pos p=new Pos(x+(side?0:i),y+h,z+(side?i:0));
                if (inGarden(p)) throw new IllegalArgumentException("Zona rezervata: "+p);
                if (plan.blocks.put(p,side ? "iron_bars[north=true,south=true]" : "iron_bars[east=true,west=true]")!=null)
                    throw new IllegalArgumentException("Panouri suprapuse: "+p);
            }
            plan.pieces.add(new VenuePlan.Piece("bs_"+brand.substring(5),x+(side?.5:4),y,z+(side?4:.5),yaw));
        }
        return plan;
    }
}
