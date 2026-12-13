package ro.nibiru.events.sponsor;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;

/** The sponsored moments of one brand, from the analytics lines, as a section of its campaign report. Pure, unit-tested. */
public record MomentMetrics(int moments, int audience, int participants, int catches, int points, Map<String, int[]> byMoment) {

    /** @param days days of the report */
    public static MomentMetrics compute(Collection<String> lines, Predicate<LocalDate> days, ZoneId zone, String brand) {
        int moments = 0;
        int audience = 0;
        int catches = 0;
        int points = 0;
        Set<String> players = new HashSet<>();
        Map<String, int[]> byMoment = new TreeMap<>();
        for (String raw : lines) {
            if (!raw.contains("\"sponsor.")) continue;
            try {
                JsonObject line = JsonParser.parseString(raw).getAsJsonObject();
                JsonObject props = line.getAsJsonObject("props");
                if (!brand.equals(props.get("brand").getAsString()) || !days.test(LocalDate.ofInstant(Instant.parse(line.get("ts").getAsString()), zone))) continue;
                switch (line.get("event").getAsString()) {
                    case "sponsor.final" -> {
                        int[] row = byMoment.computeIfAbsent(props.get("moment").getAsString(), k -> new int[4]);
                        int[] values = {1, props.get("jucatori").getAsInt(), props.get("participanti").getAsInt(), props.get("prinse").getAsInt()};
                        for (int i = 0; i < row.length; i++) row[i] += values[i];
                        moments++;
                        audience += values[1];
                        catches += values[3];
                        points += props.get("puncte").getAsInt();
                    }
                    case "sponsor.participare" -> players.add(line.get("player").getAsString());
                    default -> {
                    }
                }
            } catch (RuntimeException e) {
                // a half-written line at the end of a file
            }
        }
        return new MomentMetrics(moments, audience, players.size(), catches, points, byMoment);
    }

    public String markdown() {
        if (moments == 0) return "";
        StringBuilder md = new StringBuilder("\n## Momente pe scena principala\n\n")
                .append("Momente: ").append(moments).append(" · Public (suma pe momente): ").append(audience).append(" · Participanti unici: ").append(participants)
                .append(" · Prinse / poze: ").append(catches).append(" · Puncte acordate: ").append(points)
                .append("\n\n| Moment | Rulari | Public | Participari | Prinse |\n|---|---|---|---|---|\n");
        byMoment.forEach((id, r) -> md.append("| ").append(id).append(" | ").append(r[0]).append(" | ").append(r[1]).append(" | ").append(r[2]).append(" | ").append(r[3]).append(" |\n"));
        return md.toString();
    }

    /** Uses the classes of ReportRenderer's page. Moment ids are YAML keys chosen by the team, still escaped. */
    public String html() {
        if (moments == 0) return "";
        StringBuilder o = new StringBuilder("<h2>Momente pe scena principala</h2><div class=\"kpis\">");
        kpi(o, "Momente", moments);
        kpi(o, "Public (suma pe momente)", audience);
        kpi(o, "Participanti unici", participants);
        kpi(o, "Prinse / poze", catches);
        kpi(o, "Puncte acordate", points);
        o.append("</div><div class=\"card\" style=\"margin-top:12px\"><table><tr><th>Moment</th><th>Rulari</th><th>Public</th><th>Participari</th><th>Prinse</th></tr>");
        byMoment.forEach((id, r) -> {
            o.append("<tr><td>").append(id.replace("&", "&amp;").replace("<", "&lt;")).append("</td>");
            for (int v : r) o.append("<td>").append(v).append("</td>");
            o.append("</tr>");
        });
        return o.append("</table></div>").toString();
    }

    private static void kpi(StringBuilder o, String name, int value) {
        o.append("<div class=\"kpi\"><span>").append(name).append("</span><b>").append(value).append("</b></div>");
    }
}
