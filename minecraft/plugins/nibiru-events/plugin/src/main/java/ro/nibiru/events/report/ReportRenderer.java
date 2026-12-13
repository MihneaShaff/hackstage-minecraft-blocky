package ro.nibiru.events.report;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/**
 * Writes a brand report as one self-contained HTML page (inline CSS, inline SVG charts, no scripts or external files)
 * and as Markdown. Text is Romanian without diacritics. Layout: docs/BRAND-REPORTS.md.
 */
public final class ReportRenderer {

    /** What the page needs besides the numbers. */
    public record Header(String brandName, String color, String activationName, String generated, String timezone) {
    }

    private static final String INK = "#1d1a24", MUTED = "#6b6577", GRID = "#e4e0ea", EMPTY = "#f1eef4";
    private static final String[] WEEKDAYS = {"Lu", "Ma", "Mi", "Jo", "Vi", "Sa", "Du"};

    private ReportRenderer() {
    }

    // ------------------------------------------------------------------ numbers shown in both formats

    static Map<String, String> kpis(CampaignMetrics.BrandMetrics m) {
        Map<String, String> k = new LinkedHashMap<>();
        k.put("Jucatori unici", String.valueOf(m.players()));
        k.put("Jocuri", String.valueOf(m.plays()));
        k.put("Jucatori care revin", m.repeatPlayers() + " (" + Summary.pct(m.players() == 0 ? 0 : m.repeatPlayers() / (double) m.players()) + "%)");
        k.put("Rata de finalizare", Summary.pct(m.completionRate()) + "% (" + m.completions() + "/" + m.finished() + ")");
        k.put("Scor mediu / maxim", Summary.pct(m.averageScore()) + "% / " + Summary.pct(m.bestScore()) + "%");
        k.put("Puncte acordate", String.valueOf(m.points()));
        k.put("Timp mediu la stand", m.dwellTracked() ? Math.round(m.averageDwellSeconds()) + " s (" + m.visits() + " vizite)" : "nemasurat");
        k.put("Timp total la stand", m.dwellTracked() ? Math.round(m.dwellSeconds() / 60.0) + " min" : "nemasurat");
        k.put("Timp mediu de joc", m.averagePlaySeconds() > 0 ? Math.round(m.averagePlaySeconds()) + " s" : "nemasurat");
        k.put("Impresii stand", m.impressions() + " (" + m.impressionPlayers() + " jucatori)");
        k.put("Intro-uri / discutii promotor", m.intros() + " / " + m.npcTalks());
        k.put("Brand Quest terminat", m.questPlayers() + " jucatori (" + m.questCompletionsHere() + " aici)");
        return k;
    }

    static String peaks(CampaignMetrics.BrandMetrics m) {
        List<Integer> peaks = m.peakHours();
        if (peaks.isEmpty()) return "niciuna";
        return String.join(", ", peaks.stream().map(h -> String.format(Locale.ROOT, "%02d:00 (%d)", h, m.hours()[h])).toList());
    }

    static String leaderName(CampaignMetrics.Leader l, Function<String, String> nameOf) {
        if (l.name() != null) return l.name();
        String looked = nameOf.apply(l.player());
        return looked != null ? looked : l.player().substring(0, Math.min(8, l.player().length()));
    }

    // ------------------------------------------------------------------ Markdown

    public static String markdown(CampaignMetrics.BrandMetrics m, Header h, Summary s, Function<String, String> nameOf) {
        StringBuilder md = new StringBuilder();
        md.append("# Raport de campanie: ").append(h.brandName()).append("\n\n");
        md.append("Activare: ").append(h.activationName()).append(" · Perioada: ").append(m.period().label());
        if (m.firstDay() != null) md.append(" (date din ").append(m.firstDay()).append(" pana in ").append(m.lastDay()).append(")");
        md.append(" · Generat: ").append(h.generated()).append(" (").append(h.timezone()).append(")\n\n");
        md.append("## Rezumat executiv\n\n").append(s.text()).append("\n\n");
        md.append("## Recomandari\n\n");
        s.recommendations().forEach(r -> md.append("- ").append(r).append('\n'));
        md.append("\n_Text: ").append(s.source()).append("._\n\n");
        md.append("## Cifre\n\n| Indicator | Valoare |\n|---|---|\n");
        kpis(m).forEach((k, v) -> md.append("| ").append(k).append(" | ").append(v).append(" |\n"));
        md.append("| Ore de varf | ").append(peaks(m)).append(" |\n\n");
        md.append("## Pe zile\n\n");
        if (m.daily().isEmpty()) md.append("Nicio zi cu jocuri.\n\n");
        else {
            md.append("| Zi | Jocuri | Jucatori |\n|---|---|---|\n");
            m.daily().forEach((d, v) -> md.append("| ").append(d).append(" | ").append(v.plays()).append(" | ").append(v.players()).append(" |\n"));
            md.append('\n');
        }
        md.append("## Pe ore\n\n");
        StringBuilder hours = new StringBuilder();
        for (int i = 0; i < 24; i++) if (m.hours()[i] > 0) hours.append(String.format(Locale.ROOT, "| %02d:00 | %d |%n", i, m.hours()[i]));
        md.append(hours.isEmpty() ? "Niciun joc.\n\n" : "| Ora | Jocuri |\n|---|---|\n" + hours + "\n");
        md.append("## Clasament (top 5)\n\n");
        if (m.top().isEmpty()) md.append("Niciun joc terminat.\n");
        else {
            md.append("| # | Jucator | Cel mai bun scor | Jocuri |\n|---|---|---|---|\n");
            int i = 1;
            for (CampaignMetrics.Leader l : m.top()) {
                md.append("| ").append(i++).append(" | ").append(leaderName(l, nameOf).replace("|", "/")).append(" | ")
                        .append(Summary.pct(l.best())).append("% | ").append(l.plays()).append(" |\n");
            }
        }
        return md.toString();
    }

    // ------------------------------------------------------------------ HTML

    public static String html(CampaignMetrics.BrandMetrics m, Header h, Summary s, Function<String, String> nameOf) {
        String color = h.color() == null || !h.color().matches("#[0-9a-fA-F]{6}") ? "#ff4fd8" : h.color();
        StringBuilder o = new StringBuilder(32_000);
        o.append("<!DOCTYPE html>\n<html lang=\"ro\"><head><meta charset=\"utf-8\">")
                .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
                .append("<title>Raport ").append(esc(h.brandName())).append(" - ").append(esc(m.period().label())).append("</title><style>")
                .append(":root{--brand:").append(color).append(";--ink:").append(INK).append(";--muted:").append(MUTED).append("}")
                .append("body{margin:0;background:#f7f5fa;color:var(--ink);font:15px/1.5 system-ui,-apple-system,'Segoe UI',Roboto,sans-serif}")
                .append("main{max-width:980px;margin:0 auto;padding:32px 24px 48px}")
                .append("header{border-left:6px solid var(--brand);padding:4px 0 4px 16px;margin-bottom:24px}")
                .append("h1{margin:0;font-size:28px}h2{font-size:18px;margin:32px 0 12px}")
                .append(".sub{color:var(--muted);font-size:13px}")
                .append(".card{background:#fff;border:1px solid ").append(GRID).append(";border-radius:10px;padding:16px 20px}")
                .append(".kpis{display:grid;grid-template-columns:repeat(auto-fill,minmax(210px,1fr));gap:12px}")
                .append(".kpi{background:#fff;border:1px solid ").append(GRID).append(";border-radius:10px;padding:12px 14px}")
                .append(".kpi b{display:block;font-size:22px;font-variant-numeric:tabular-nums}.kpi span{color:var(--muted);font-size:12px}")
                .append("ul{margin:8px 0 0;padding-left:20px}li{margin:4px 0}")
                .append("table{border-collapse:collapse;width:100%;font-variant-numeric:tabular-nums}")
                .append("th,td{text-align:left;padding:6px 10px;border-bottom:1px solid ").append(GRID).append("}th{color:var(--muted);font-weight:600;font-size:12px}")
                .append("svg text{fill:var(--muted);font:11px system-ui,sans-serif}svg rect.m:hover{opacity:.75}")
                .append("details{margin-top:8px}summary{cursor:pointer;color:var(--muted);font-size:13px}")
                .append(".src{color:var(--muted);font-size:12px;margin-top:8px}")
                .append("</style></head><body><main>");
        o.append("<header><h1>").append(esc(h.brandName())).append("</h1><div class=\"sub\">Raport de campanie · ")
                .append(esc(h.activationName())).append(" · ").append(esc(m.period().label()));
        if (m.firstDay() != null) o.append(" (date din ").append(m.firstDay()).append(" pana in ").append(m.lastDay()).append(")");
        o.append(" · generat ").append(esc(h.generated())).append(" (").append(esc(h.timezone())).append(")</div></header>");

        o.append("<section class=\"card\"><h2 style=\"margin-top:0\">Rezumat executiv</h2><p>").append(esc(s.text())).append("</p>")
                .append("<h2>Recomandari</h2><ul>");
        s.recommendations().forEach(r -> o.append("<li>").append(esc(r)).append("</li>"));
        o.append("</ul><div class=\"src\">Text: ").append(esc(s.source())).append("</div></section>");

        o.append("<h2>Cifre</h2><div class=\"kpis\">");
        kpis(m).forEach((k, v) -> o.append("<div class=\"kpi\"><span>").append(esc(k)).append("</span><b>").append(esc(v)).append("</b></div>"));
        o.append("<div class=\"kpi\"><span>Ore de varf</span><b style=\"font-size:16px\">").append(esc(peaks(m))).append("</b></div></div>");

        o.append("<h2>Jocuri pe zile</h2><div class=\"card\">").append(dailyChart(m, color));
        o.append("<details><summary>Tabel</summary><table><tr><th>Zi</th><th>Jocuri</th><th>Jucatori</th></tr>");
        m.daily().forEach((d, v) -> o.append("<tr><td>").append(d).append("</td><td>").append(v.plays()).append("</td><td>").append(v.players()).append("</td></tr>"));
        o.append("</table></details></div>");

        o.append("<h2>Harta orelor</h2><div class=\"card\">").append(heatmap(m, color)).append("</div>");

        o.append("<h2>Clasament (top 5)</h2><div class=\"card\">");
        if (m.top().isEmpty()) o.append("<p class=\"sub\">Niciun joc terminat in perioada aleasa.</p>");
        else {
            o.append("<table><tr><th>#</th><th>Jucator</th><th>Cel mai bun scor</th><th>Jocuri</th></tr>");
            int i = 1;
            for (CampaignMetrics.Leader l : m.top()) {
                o.append("<tr><td>").append(i++).append("</td><td>").append(esc(leaderName(l, nameOf))).append("</td><td>")
                        .append(Summary.pct(l.best())).append("%</td><td>").append(l.plays()).append("</td></tr>");
            }
            o.append("</table>");
        }
        o.append("</div><p class=\"src\">Sursa: analytics NibiruEvents (fisierele analytics/*.jsonl). Definitiile cifrelor: docs/BRAND-REPORTS.md.</p>");
        o.append("</main></body></html>\n");
        return o.toString();
    }

    /** Vertical bars, one per day, in the brand colour; every bar has a hover title. */
    static String dailyChart(CampaignMetrics.BrandMetrics m, String color) {
        if (m.daily().isEmpty()) return "<p class=\"sub\">Nicio zi cu jocuri.</p>";
        List<Map.Entry<LocalDate, CampaignMetrics.Day>> days = new ArrayList<>(m.daily().entrySet());
        int width = 920, height = 230, left = 44, right = 12, top = 12, bottom = 34;
        int plotW = width - left - right, plotH = height - top - bottom;
        int max = Math.max(1, days.stream().mapToInt(e -> e.getValue().plays()).max().orElse(1));
        int step = niceStep(max);
        int axisMax = ((max + step - 1) / step) * step;
        double slot = plotW / (double) days.size();
        double bar = Math.max(2, Math.min(48, slot - 2));
        StringBuilder s = new StringBuilder();
        s.append("<svg viewBox=\"0 0 ").append(width).append(' ').append(height)
                .append("\" width=\"100%\" role=\"img\" aria-label=\"Jocuri pe zile\">");
        for (int v = 0; v <= axisMax; v += step) {
            double y = top + plotH - plotH * v / (double) axisMax;
            s.append(String.format(Locale.ROOT, "<line x1=\"%d\" x2=\"%d\" y1=\"%.1f\" y2=\"%.1f\" stroke=\"%s\"/>", left, width - right, y, y, GRID));
            s.append(String.format(Locale.ROOT, "<text x=\"%d\" y=\"%.1f\" text-anchor=\"end\">%d</text>", left - 6, y + 4, v));
        }
        int labelEvery = Math.max(1, (int) Math.ceil(days.size() / 10.0));
        for (int i = 0; i < days.size(); i++) {
            var e = days.get(i);
            double hgt = plotH * e.getValue().plays() / (double) axisMax;
            double x = left + slot * i + (slot - bar) / 2;
            double y = top + plotH - hgt;
            s.append(String.format(Locale.ROOT, "<rect class=\"m\" x=\"%.1f\" y=\"%.1f\" width=\"%.1f\" height=\"%.1f\" rx=\"2\" fill=\"%s\">"
                    + "<title>%s: %d jocuri, %d jucatori</title></rect>", x, y, bar, Math.max(0, hgt), color, e.getKey(),
                    e.getValue().plays(), e.getValue().players()));
            if (i % labelEvery == 0) {
                s.append(String.format(Locale.ROOT, "<text x=\"%.1f\" y=\"%d\" text-anchor=\"middle\">%s</text>",
                        x + bar / 2, height - 12, e.getKey().toString().substring(5)));
            }
        }
        s.append(String.format(Locale.ROOT, "<line x1=\"%d\" x2=\"%d\" y1=\"%d\" y2=\"%d\" stroke=\"%s\"/>", left, width - right, top + plotH, top + plotH, MUTED));
        return s.append("</svg>").toString();
    }

    private static int niceStep(int max) {
        for (int step : new int[]{1, 2, 5, 10, 20, 25, 50, 100, 200, 250, 500, 1000, 2000, 5000}) {
            if (max / step <= 5) return step;
        }
        return Math.max(1, max / 5);
    }

    /**
     * Plays by hour: one row per day (up to 14 days) or per weekday (longer periods), 24 columns. One hue, light to
     * dark; empty cells stay grey. Every cell has a hover title.
     */
    static String heatmap(CampaignMetrics.BrandMetrics m, String color) {
        if (m.heat().isEmpty()) return "<p class=\"sub\">Niciun joc.</p>";
        List<String> labels = new ArrayList<>();
        List<int[]> rows = new ArrayList<>();
        if (m.heat().size() <= 14) {
            m.heat().forEach((d, h) -> {
                labels.add(d.toString().substring(5) + " " + WEEKDAYS[d.getDayOfWeek().getValue() - 1]);
                rows.add(h);
            });
        } else {
            int[][] week = new int[7][24];
            m.heat().forEach((d, h) -> {
                for (int i = 0; i < 24; i++) week[d.getDayOfWeek().getValue() - 1][i] += h[i];
            });
            for (DayOfWeek d : DayOfWeek.values()) {
                labels.add(WEEKDAYS[d.getValue() - 1]);
                rows.add(week[d.getValue() - 1]);
            }
        }
        int max = 1;
        for (int[] r : rows) for (int v : r) max = Math.max(max, v);
        int left = 72, top = 8, cell = 34, gap = 2, rowH = 24;
        int width = left + 24 * cell + 8, height = top + rows.size() * rowH + 26;
        StringBuilder s = new StringBuilder();
        s.append("<svg viewBox=\"0 0 ").append(width).append(' ').append(height)
                .append("\" width=\"100%\" role=\"img\" aria-label=\"Jocuri pe ore\">");
        for (int r = 0; r < rows.size(); r++) {
            int y = top + r * rowH;
            s.append(String.format(Locale.ROOT, "<text x=\"%d\" y=\"%d\" text-anchor=\"end\">%s</text>", left - 8, y + 15, labels.get(r)));
            for (int hour = 0; hour < 24; hour++) {
                int v = rows.get(r)[hour];
                String fill = v == 0 ? EMPTY : color;
                double opacity = v == 0 ? 1 : 0.18 + 0.82 * v / (double) max;
                s.append(String.format(Locale.ROOT, "<rect class=\"m\" x=\"%d\" y=\"%d\" width=\"%d\" height=\"%d\" rx=\"3\" fill=\"%s\" fill-opacity=\"%.2f\">"
                        + "<title>%s, %02d:00: %d jocuri</title></rect>", left + hour * cell, y, cell - gap, rowH - gap, fill, opacity,
                        labels.get(r), hour, v));
            }
        }
        for (int hour = 0; hour < 24; hour += 3) {
            s.append(String.format(Locale.ROOT, "<text x=\"%d\" y=\"%d\" text-anchor=\"middle\">%02d</text>",
                    left + hour * cell + (cell - gap) / 2, height - 8, hour));
        }
        return s.append("</svg><div class=\"src\">Culoarea mai inchisa = mai multe jocuri (maxim ").append(max).append(" intr-o ora).</div>").toString();
    }

    static String esc(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
