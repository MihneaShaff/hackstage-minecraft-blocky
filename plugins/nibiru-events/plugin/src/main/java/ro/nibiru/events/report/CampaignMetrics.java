package ro.nibiru.events.report;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * Campaign numbers per brand, computed from the analytics JSONL ({@code analytics/AAAA-LL-ZZ.jsonl}). Pure: no server,
 * so it is unit-tested on a synthetic file. Lines written before a field existed still count where they can (see
 * docs/BRAND-REPORTS.md, "Older data").
 */
public final class CampaignMetrics {

    private CampaignMetrics() {
    }

    /** One player on a brand's leaderboard. {@code name} is null when the analytics never carried it. */
    public record Leader(String player, String name, double best, int plays) {
    }

    /** One day: plays started and distinct players. */
    public record Day(int plays, int players) {
    }

    public record BrandMetrics(
            String brand,
            ReportPeriod period,
            LocalDate firstDay,
            LocalDate lastDay,
            int players,
            int plays,
            int finished,
            int repeatPlayers,
            int completions,
            double completionRate,
            double averageScore,
            double bestScore,
            long points,
            boolean dwellTracked,
            int visits,
            long dwellSeconds,
            double averageDwellSeconds,
            double averagePlaySeconds,
            int impressions,
            int impressionPlayers,
            int intros,
            int npcTalks,
            int questCompletionsHere,
            int questPlayers,
            int[] hours,
            Map<LocalDate, Day> daily,
            Map<LocalDate, int[]> heat,
            List<Leader> top) {

        /** The hours with the most plays, busiest first (at most three, only hours that had plays). */
        public List<Integer> peakHours() {
            List<Integer> order = new ArrayList<>();
            for (int h = 0; h < 24; h++) if (hours[h] > 0) order.add(h);
            order.sort(Comparator.comparingInt((Integer h) -> -hours[h]).thenComparingInt(h -> h));
            return order.subList(0, Math.min(3, order.size()));
        }
    }

    /** Analytics files whose day is in the period, oldest first. */
    public static List<Path> files(Path directory, ReportPeriod period) throws IOException {
        if (!Files.isDirectory(directory)) return List.of();
        try (Stream<Path> list = Files.list(directory)) {
            return list.filter(p -> p.getFileName().toString().matches("\\d{4}-\\d{2}-\\d{2}\\.jsonl"))
                    .filter(p -> period.contains(LocalDate.parse(p.getFileName().toString().substring(0, 10))))
                    .sorted().toList();
        }
    }

    public static List<String> lines(List<Path> files) throws IOException {
        List<String> out = new ArrayList<>();
        for (Path file : files) out.addAll(Files.readAllLines(file, StandardCharsets.UTF_8));
        return out;
    }

    private static final class Acc {
        final Set<String> players = new HashSet<>();
        final Map<String, Integer> playsBy = new HashMap<>();
        final Map<String, Integer> finalsBy = new HashMap<>();
        final Map<String, Double> best = new HashMap<>();
        final Map<String, String> names = new HashMap<>();
        final Set<String> impressionPlayers = new HashSet<>();
        final TreeMap<LocalDate, int[]> heat = new TreeMap<>();
        final TreeMap<LocalDate, Set<String>> dayPlayers = new TreeMap<>();
        final int[] hours = new int[24];
        int starts, finals, completions, visits, impressions, intros, talks, questHere, playTimed;
        double scoreSum, bestScore;
        long points, dwell, playSeconds;
        LocalDate first, last;

        void day(LocalDate day) {
            if (first == null || day.isBefore(first)) first = day;
            if (last == null || day.isAfter(last)) last = day;
        }
    }

    /**
     * @param brands          brand ids to report ({@code demo-bulbuc}...)
     * @param activationBrand activation id -> brand id, for lines that name only the activation
     */
    public static Map<String, BrandMetrics> compute(Collection<String> lines, ReportPeriod period, ZoneId zone,
                                                    Collection<String> brands, Map<String, String> activationBrand) {
        Map<String, Acc> acc = new LinkedHashMap<>();
        brands.forEach(b -> acc.put(b, new Acc()));
        Set<String> questDone = new HashSet<>();
        for (String raw : lines) {
            if (raw.isBlank()) continue;
            JsonObject line;
            try {
                line = JsonParser.parseString(raw).getAsJsonObject();
            } catch (RuntimeException e) {
                continue; // a half-written line at the end of a file
            }
            String event = str(line, "event");
            String player = str(line, "player");
            JsonObject props = line.has("props") && line.get("props").isJsonObject() ? line.getAsJsonObject("props") : new JsonObject();
            Instant ts;
            try {
                ts = Instant.parse(str(line, "ts"));
            } catch (RuntimeException e) {
                continue;
            }
            ZonedDateTime local = ts.atZone(zone);
            LocalDate day = local.toLocalDate();
            if (!period.contains(day) || event == null) continue;
            if (event.equals("brand.quest") || (event.equals("puncte.castig") && "brand-quest".equals(str(props, "sursa")))) {
                if (player != null) questDone.add(player);
            }
            String brand = str(props, "brand");
            if (brand == null) {
                String activation = str(props, "activare");
                if (activation != null) brand = activationBrand.get(activation);
            }
            if (brand == null) {
                String zona = str(props, "zona");
                if (zona != null && zona.startsWith("corner-")) brand = "demo-" + zona.substring(7);
            }
            Acc a = brand == null ? null : acc.get(brand);
            if (a == null) continue;
            switch (event) {
                case "activare.start" -> {
                    a.day(day);
                    a.starts++;
                    a.hours[local.getHour()]++;
                    a.heat.computeIfAbsent(day, d -> new int[24])[local.getHour()]++;
                    if (player != null) {
                        a.players.add(player);
                        a.playsBy.merge(player, 1, Integer::sum);
                        a.dayPlayers.computeIfAbsent(day, d -> new HashSet<>()).add(player);
                    }
                }
                case "activare.final" -> {
                    a.day(day);
                    a.finals++;
                    double score = num(props, "scor", 0);
                    a.scoreSum += score;
                    a.bestScore = Math.max(a.bestScore, score);
                    a.points += (long) num(props, "puncte", 0);
                    boolean done = props.has("complet") ? props.get("complet").getAsBoolean() : score > 0;
                    if (done) a.completions++;
                    if (props.has("secunde")) {
                        a.playSeconds += (long) num(props, "secunde", 0);
                        a.playTimed++;
                    }
                    if (player != null) {
                        a.players.add(player);
                        a.finalsBy.merge(player, 1, Integer::sum);
                        a.best.merge(player, score, Math::max);
                        String name = str(props, "nume");
                        if (name != null) a.names.put(player, name);
                    }
                }
                case "activare.vizita" -> {
                    a.visits++;
                    a.dwell += (long) num(props, "secunde", 0);
                }
                case "activare.impresie" -> {
                    a.impressions++;
                    if (player != null) a.impressionPlayers.add(player);
                }
                case "zona.intro" -> a.intros++;
                case "npc.vorbit" -> a.talks++;
                case "brand.quest" -> {
                    a.questHere++;
                    String name = str(props, "nume");
                    if (player != null && name != null) a.names.putIfAbsent(player, name);
                }
                default -> { }
            }
        }
        Map<String, BrandMetrics> out = new LinkedHashMap<>();
        acc.forEach((brand, a) -> out.put(brand, finish(brand, period, a, questDone)));
        return out;
    }

    private static BrandMetrics finish(String brand, ReportPeriod period, Acc a, Set<String> questDone) {
        int plays = Math.max(a.starts, a.finals);
        Map<String, Integer> perPlayer = a.starts > 0 ? a.playsBy : a.finalsBy;
        int repeat = (int) perPlayer.values().stream().filter(n -> n >= 2).count();
        Map<LocalDate, Day> daily = new TreeMap<>();
        a.heat.forEach((day, h) -> {
            int n = 0;
            for (int v : h) n += v;
            daily.put(day, new Day(n, a.dayPlayers.getOrDefault(day, Set.of()).size()));
        });
        List<Leader> top = a.best.entrySet().stream()
                .map(e -> new Leader(e.getKey(), a.names.get(e.getKey()), e.getValue(),
                        Math.max(a.playsBy.getOrDefault(e.getKey(), 0), a.finalsBy.getOrDefault(e.getKey(), 0))))
                .sorted(Comparator.comparingDouble(Leader::best).reversed().thenComparing(Comparator.comparingInt(Leader::plays).reversed())
                        .thenComparing(Leader::player))
                .limit(5).toList();
        int questPlayers = (int) a.players.stream().filter(questDone::contains).count();
        return new BrandMetrics(brand, period, a.first, a.last, a.players.size(), plays, a.finals, repeat, a.completions,
                a.finals == 0 ? 0 : a.completions / (double) a.finals,
                a.finals == 0 ? 0 : a.scoreSum / a.finals, a.bestScore, a.points,
                a.visits > 0, a.visits, a.dwell, a.visits == 0 ? 0 : a.dwell / (double) a.visits,
                a.playTimed == 0 ? 0 : a.playSeconds / (double) a.playTimed,
                a.impressions, a.impressionPlayers.size(), a.intros, a.talks, a.questHere, questPlayers,
                a.hours.clone(), daily, new TreeMap<>(a.heat), top);
    }

    private static String str(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e == null || e.isJsonNull() || !e.isJsonPrimitive() ? null : e.getAsString();
    }

    private static double num(JsonObject o, String key, double fallback) {
        JsonElement e = o.get(key);
        try {
            return e == null || e.isJsonNull() ? fallback : e.getAsDouble();
        } catch (RuntimeException ex) {
            return fallback;
        }
    }
}
