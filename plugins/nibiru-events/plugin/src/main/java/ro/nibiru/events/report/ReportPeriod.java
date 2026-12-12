package ro.nibiru.events.report;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.Locale;

/**
 * The days a report covers, inclusive, in the festival's time zone. {@code from == null} means since the first
 * recorded day, {@code to == null} means up to today. Parsed from {@code /ne report <brand> [days | --from D --to D]}.
 */
public record ReportPeriod(LocalDate from, LocalDate to, String suffix) {

    public static ReportPeriod allTime() {
        return new ReportPeriod(null, null, "");
    }

    public boolean contains(LocalDate day) {
        return (from == null || !day.isBefore(from)) && (to == null || !day.isAfter(to));
    }

    /** Short Romanian label, for messages and the report header. */
    public String label() {
        if (from == null && to == null) return "toata perioada";
        if (from == null) return "pana la " + to;
        if (to == null) return "din " + from;
        return from + " - " + to;
    }

    /**
     * Empty = all time; {@code 7} = the last 7 days including today; {@code --from 2026-07-15 --to 2026-07-19}
     * (either side may be left out).
     */
    public static ReportPeriod parse(String text, Instant now, ZoneId zone) {
        String t = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
        if (t.isEmpty() || t.equals("all")) return allTime();
        LocalDate today = LocalDate.ofInstant(now, zone);
        if (t.matches("\\d{1,4}")) {
            int days = Integer.parseInt(t);
            if (days < 1) throw new IllegalArgumentException("Numarul de zile trebuie sa fie cel putin 1.");
            return new ReportPeriod(today.minusDays(days - 1L), today, "_" + days + "z");
        }
        LocalDate from = null, to = null;
        String[] parts = t.split("\\s+");
        for (int i = 0; i < parts.length; i++) {
            String p = parts[i];
            if ((p.equals("--from") || p.equals("--to")) && i + 1 < parts.length) {
                LocalDate day = date(parts[++i]);
                if (p.equals("--from")) from = day; else to = day;
            } else {
                throw new IllegalArgumentException("Perioada: un numar de zile sau --from AAAA-LL-ZZ --to AAAA-LL-ZZ.");
            }
        }
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("--from e dupa --to.");
        }
        return new ReportPeriod(from, to, "_" + (from == null ? "inceput" : from) + "_" + (to == null ? "azi" : to));
    }

    private static LocalDate date(String text) {
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Data '" + text + "' nu e de forma AAAA-LL-ZZ.");
        }
    }
}
