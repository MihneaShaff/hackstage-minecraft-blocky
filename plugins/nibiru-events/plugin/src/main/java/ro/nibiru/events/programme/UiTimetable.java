package ro.nibiru.events.programme;

import java.io.File;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Reads NibiruUI's own files: {@code festival.yml} for the plan and {@code state.yml} for what organisers changed in
 * /backstage (Start now, End now, +10 min). Both are read again when they change on disk, so the stage follows the menu
 * within a second and there is still one timetable.
 */
public final class UiTimetable implements Timetable {

    record Entry(String id, String title, String place, LocalTime daily, LocalDateTime once, Duration length) {
    }

    private final File folder;
    private final ZoneId fallbackZone;
    private final Logger logger;
    private long festivalStamp = -1;
    private long stateStamp = -1;
    private ZoneId zone;
    private List<Entry> entries = List.of();
    private Map<String, Instant[]> changes = Map.of();

    /** @param folder NibiruUI's data folder, {@code plugins/NibiruCore/modules/ui} */
    public UiTimetable(File folder, ZoneId zone, Logger logger) {
        this.folder = folder;
        this.fallbackZone = zone;
        this.zone = zone;
        this.logger = logger;
    }

    private void refresh() {
        File festival = new File(folder, "festival.yml");
        File state = new File(folder, "state.yml");
        if (festival.lastModified() != festivalStamp) {
            festivalStamp = festival.lastModified();
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(festival);
            zone = fallbackZone;
            entries = entries(yaml.getConfigurationSection("shows"), logger);
        }
        if (state.lastModified() != stateStamp) {
            stateStamp = state.lastModified();
            changes = changes(YamlConfiguration.loadConfiguration(state).getConfigurationSection("changes"));
        }
    }

    static List<Entry> entries(ConfigurationSection shows, Logger logger) {
        List<Entry> out = new ArrayList<>();
        if (shows == null) return out;
        for (String id : shows.getKeys(false)) {
            ConfigurationSection s = shows.getConfigurationSection(id);
            if (s == null) continue;
            try {
                String start = String.valueOf(s.get("start"));
                boolean daily = start.matches("\\d{1,2}:\\d{2}");
                String title = s.isConfigurationSection("title") ? s.getString("title.ro", id) : s.getString("title", id);
                out.add(new Entry(id, title, s.getString("place", ""),
                        daily ? LocalTime.parse(start.length() == 4 ? "0" + start : start) : null,
                        daily ? null : LocalDateTime.parse(start.trim().replace(' ', 'T')), Duration.ofMinutes(s.getInt("minutes", 60))));
            } catch (RuntimeException e) {
                logger.warning("Programul: show-ul '" + id + "' din festival.yml are ora gresita (" + e.getMessage() + ")");
            }
        }
        return out;
    }

    static Map<String, Instant[]> changes(ConfigurationSection all) {
        Map<String, Instant[]> out = new LinkedHashMap<>();
        if (all == null) return out;
        for (String key : all.getKeys(false)) {
            out.put(key, new Instant[]{Instant.ofEpochSecond(all.getLong(key + ".start")), Instant.ofEpochSecond(all.getLong(key + ".end"))});
        }
        return out;
    }

    /** The same arithmetic as NibiruUI's Schedule: planned runs, then the changes on top, then runs started by hand. */
    static List<Slot> slots(List<Entry> entries, Map<String, Instant[]> changes, ZoneId zone, Instant from, Instant to) {
        Map<String, Slot> out = new LinkedHashMap<>();
        for (Entry e : entries) {
            if (e.once != null) {
                put(out, e, e.once.atZone(zone).toInstant(), changes);
                continue;
            }
            LocalDate last = to.atZone(zone).toLocalDate().plusDays(1);
            for (LocalDate d = from.atZone(zone).toLocalDate().minusDays(1); !d.isAfter(last); d = d.plusDays(1)) {
                put(out, e, d.atTime(e.daily).atZone(zone).toInstant(), changes);
            }
        }
        for (String key : changes.keySet()) {
            int at = key.lastIndexOf('@');
            if (at < 1 || out.containsKey(key)) continue;
            String id = key.substring(0, at);
            for (Entry e : entries) {
                if (e.id.equals(id)) put(out, e, Instant.ofEpochSecond(Long.parseLong(key.substring(at + 1))), changes);
            }
        }
        return out.values().stream().filter(s -> s.end().isAfter(from) && s.start().isBefore(to))
                .sorted(Comparator.comparing(Slot::start).thenComparing(Slot::act)).toList();
    }

    private static void put(Map<String, Slot> out, Entry e, Instant planned, Map<String, Instant[]> changes) {
        String key = e.id + "@" + planned.getEpochSecond();
        Instant[] c = changes.get(key);
        out.put(key, new Slot(e.id, e.title, e.place, c == null ? planned : c[0], c == null ? planned.plus(e.length) : c[1]));
    }

    @Override
    public List<Slot> between(Instant from, Instant to) {
        refresh();
        return slots(entries, changes, zone, from, to);
    }

    @Override
    public String source() {
        return "NibiruUI festival.yml";
    }
}
