package ro.nibiru.events.venue;

/**
 * Prints the runtime Beraria plan (blocks, model pieces, click stops) as JSON for models/beraria/preview.py.
 * Compile alongside VenuePlan, Cable, BackstagePlan and BerariaPlan; preview.py does that for you.
 */
public class BerariaDump {
    public static void main(String[] args) {
        var plan = new VenuePlan("beraria");
        var out = new StringBuilder("{\"blocks\":[");
        String sep = "";
        for (var e : plan.blocks.entrySet()) {
            var p = e.getKey();
            out.append(sep).append('[').append(p.x()).append(',').append(p.y()).append(',').append(p.z()).append(",\"")
                    .append(e.getValue()).append("\"]");
            sep = ",";
        }
        out.append("],\"pieces\":[");
        sep = "";
        for (var p : plan.pieces) {
            out.append(sep).append("[\"").append(p.model()).append("\",").append(p.x()).append(',').append(p.y()).append(',')
                    .append(p.z()).append(',').append(p.yaw()).append(']');
            sep = ",";
        }
        out.append("],\"stops\":[");
        sep = "";
        for (var s : plan.stops) {
            out.append(sep).append('[').append(s.pos().x()).append(',').append(s.pos().y()).append(',').append(s.pos().z())
                    .append(',').append(s.bar()).append(']');
            sep = ",";
        }
        System.out.println(out.append("]}"));
    }
}
