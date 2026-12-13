package ro.nibiru.events.report;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import ro.nibiru.events.util.Text;

/**
 * The executive summary and recommendations of a brand report, in Romanian without diacritics. {@link #facts} is the
 * only input either writer gets: the deterministic template ({@link #template}) and the Claude prompt use the same
 * numbers, and {@link #onlyKnownNumbers} rejects an AI text that mentions a number not in the facts.
 */
public record Summary(String text, List<String> recommendations, String source) {

    /** The report's numbers as short Romanian sentences, in a fixed order. */
    public static Map<String, String> facts(CampaignMetrics.BrandMetrics m, String brandName, String activationName) {
        Map<String, String> f = new LinkedHashMap<>();
        f.put("brand", brandName);
        f.put("activare", activationName);
        f.put("perioada", m.period().label() + (m.firstDay() == null ? ", fara date" : ", date din " + m.firstDay() + " pana in " + m.lastDay()));
        f.put("jucatori unici", String.valueOf(m.players()));
        f.put("jocuri", String.valueOf(m.plays()));
        f.put("jucatori care au revenit", m.repeatPlayers() + " (" + pct(m.players() == 0 ? 0 : m.repeatPlayers() / (double) m.players()) + "% din jucatori)");
        f.put("jocuri terminate", m.finished() + ", dintre care complete " + m.completions() + " (rata de finalizare " + pct(m.completionRate()) + "%)");
        f.put("scor", "mediu " + pct(m.averageScore()) + "%, cel mai bun " + pct(m.bestScore()) + "%");
        f.put("puncte acordate", String.valueOf(m.points()));
        f.put("timp de joc", m.averagePlaySeconds() > 0 ? "in medie " + Math.round(m.averagePlaySeconds()) + " secunde pe joc" : "nemasurat");
        f.put("timp la stand", m.dwellTracked() ? m.visits() + " vizite, in total " + minutes(m.dwellSeconds()) + " minute, in medie "
                + Math.round(m.averageDwellSeconds()) + " secunde pe vizita" : "nemasurat in aceasta perioada");
        f.put("impresii", m.impressions() + " treceri pe langa stand (" + m.impressionPlayers() + " jucatori), "
                + m.intros() + " intro-uri de zona, " + m.npcTalks() + " discutii cu promotorul");
        List<Integer> peaks = m.peakHours();
        f.put("ore de varf", peaks.isEmpty() ? "niciuna" : String.join(", ", peaks.stream()
                .map(h -> String.format(Locale.ROOT, "%02d:00 (%d jocuri)", h, m.hours()[h])).toList()));
        f.put("zile", m.daily().isEmpty() ? "niciuna" : String.join(", ", m.daily().entrySet().stream()
                .map(e -> e.getKey() + ": " + e.getValue().plays() + " jocuri").toList()));
        f.put("brand quest", m.questPlayers() + " jucatori ai standului au terminat Brand Quest (toate cele 5 standuri), "
                + m.questCompletionsHere() + " l-au terminat chiar aici");
        return f;
    }

    static int pct(double ratio) {
        return (int) Math.round(ratio * 100);
    }

    private static String during(ReportPeriod period) {
        return period.from() == null && period.to() == null ? "Pe toata perioada" : "In perioada " + period.label();
    }

    private static long minutes(long seconds) {
        return Math.round(seconds / 60.0);
    }

    /** The summary written without AI: the same facts, fixed sentences, rule-based advice. */
    public static Summary template(CampaignMetrics.BrandMetrics m, String brandName) {
        if (m.plays() == 0 && m.impressions() == 0) {
            return new Summary(during(m.period()) + " nu exista date pentru " + brandName + ".",
                    List.of("Verificati ca standul e pe harta (/ne brands check) si ca analytics.enabled e true in config.yml."),
                    "sablon");
        }
        StringBuilder s = new StringBuilder();
        s.append(during(m.period())).append(", standul ").append(brandName).append(" a avut ")
                .append(m.players()).append(" jucatori unici si ").append(m.plays()).append(" jocuri. ");
        s.append(m.repeatPlayers()).append(" jucatori au revenit sa joace din nou. ");
        s.append("Rata de finalizare este ").append(pct(m.completionRate())).append("%, cu un scor mediu de ")
                .append(pct(m.averageScore())).append("% si un maxim de ").append(pct(m.bestScore())).append("%. ");
        s.append("S-au acordat ").append(m.points()).append(" puncte. ");
        List<Integer> peaks = m.peakHours();
        if (!peaks.isEmpty()) {
            int h = peaks.getFirst();
            s.append(String.format(Locale.ROOT, "Ora de varf este %02d:00, cu %d jocuri. ", h, m.hours()[h]));
        }
        if (m.dwellTracked()) {
            s.append("Vizitatorii au stat in medie ").append(Math.round(m.averageDwellSeconds())).append(" secunde la stand. ");
        }
        if (m.questPlayers() > 0) {
            s.append(m.questPlayers()).append(" dintre jucatori au terminat Brand Quest.");
        }
        List<String> advice = new ArrayList<>();
        double repeatRate = m.players() == 0 ? 0 : m.repeatPlayers() / (double) m.players();
        double conversion = m.impressionPlayers() == 0 ? -1 : m.players() / (double) m.impressionPlayers();
        if (m.finished() > 0 && m.completionRate() < 0.5) {
            advice.add("Sub jumatate din jocuri se termina complet: scurtati explicatia de start sau usurati primul nivel.");
        }
        if (conversion >= 0 && conversion < 0.25) {
            advice.add("Doar " + pct(conversion) + "% din cei care trec pe langa stand joaca: promotorul sa invite trecatorii si semnul sa arate premiul in puncte.");
        }
        if (m.players() > 0 && repeatRate < 0.2) {
            advice.add("Putini jucatori revin: anuntati un premiu pentru scorul zilei sau un clasament afisat pe ecranul standului.");
        }
        if (!peaks.isEmpty() && m.plays() >= 10 && m.hours()[peaks.getFirst()] * 4 >= m.plays()) {
            advice.add(String.format(Locale.ROOT, "Un sfert din jocuri sunt la %02d:00: puneti promotorul si ecranul pe continut nou la ora aceea.", peaks.getFirst()));
        }
        if (m.averageScore() > 0.85) {
            advice.add("Scorul mediu e foarte mare: un nivel bonus mai greu ar tine jucatorii mai mult la stand.");
        }
        if (advice.isEmpty()) {
            advice.add("Cifrele sunt echilibrate: pastrati jocul si comparati raportul urmator cu acesta.");
        }
        return new Summary(s.toString().trim(), List.copyOf(advice), "sablon");
    }

    // ------------------------------------------------------------------ AI text

    /** The system prompt for the Claude call. The facts go in the user message. */
    static final String SYSTEM = """
            Esti analist de marketing pentru NEBUNIRU, o statiune de vacanta construita in Minecraft. Scrii rapoarte pentru branduri.
            Scrie in limba romana FARA diacritice (a, i, s, t simple). Ton factual, la obiect, pentru un director de marketing.
            Foloseste DOAR cifrele din datele primite, exact cum apar. Nu calcula cifre noi, nu estima, nu inventa procente.
            Daca o informatie lipseste sau e "nemasurat", spune asta pe scurt.
            Raspunde exact in formatul:
            REZUMAT:
            <un paragraf de 3-5 propozitii>
            RECOMANDARI:
            - <recomandare concreta>
            (3-5 recomandari, fiecare pe un rand care incepe cu "- ")""";

    static String userMessage(Map<String, String> facts) {
        StringBuilder s = new StringBuilder("Datele activarii de brand:\n");
        facts.forEach((k, v) -> s.append("- ").append(k).append(": ").append(v).append('\n'));
        s.append("\nScrie rezumatul executiv si recomandarile.");
        return s.toString();
    }

    /** Splits the model's answer into summary and recommendations; null when the format is not respected. */
    static Summary parse(String answer, String source) {
        String text = Text.romanian(answer).replace("\r", "");
        int r = text.indexOf("REZUMAT:");
        int k = text.indexOf("RECOMANDARI:");
        if (r < 0 || k < r) return null;
        String summary = text.substring(r + 8, k).trim().replaceAll("\\s*\n\\s*", " ");
        List<String> recs = new ArrayList<>();
        for (String line : text.substring(k + 12).split("\n")) {
            String l = line.trim();
            if (l.startsWith("- ") || l.startsWith("* ")) recs.add(l.substring(2).trim());
        }
        if (summary.isEmpty() || recs.isEmpty()) return null;
        return new Summary(summary, List.copyOf(recs), source);
    }

    private static final Pattern NUMBER = Pattern.compile("\\d+(?:[.,]\\d+)?");

    /** True when every number in the AI text also appears in the facts (small counts 1-10 are allowed as words). */
    static boolean onlyKnownNumbers(Summary summary, Map<String, String> facts) {
        Set<String> known = new HashSet<>();
        facts.values().forEach(v -> numbers(v, known));
        for (int i = 0; i <= 10; i++) known.add(String.valueOf(i));
        Set<String> used = new HashSet<>();
        numbers(summary.text(), used);
        summary.recommendations().forEach(r -> numbers(r, used));
        return known.containsAll(used);
    }

    private static void numbers(String text, Set<String> out) {
        Matcher m = NUMBER.matcher(text);
        while (m.find()) {
            String n = m.group().replace(',', '.');
            if (n.contains(".")) n = n.replaceAll("0+$", "").replaceAll("\\.$", "");
            out.add(n.replaceFirst("^0+(?=\\d)", ""));
        }
    }
}
