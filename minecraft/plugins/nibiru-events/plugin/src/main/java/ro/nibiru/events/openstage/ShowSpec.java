package ro.nibiru.events.openstage;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.configuration.ConfigurationSection;
import ro.nibiru.events.programme.ProgrammeSpec;
import ro.nibiru.events.util.Durations;

/** {@code programme/yourshow.yml}. Format: docs/YOUR-SHOW.md. */
record ShowSpec(boolean enabled, int price, int tipMost, int queueMost, int callTicks, int marginSeconds, String fansHold, double[] deck, double[] exit, double[] board,
                Map<String, Instrument> instruments, Map<String, Song> songs, Map<String, List<ProgrammeSpec.Light>> looks, List<Tool> tools,
                List<String> poses, List<ProgrammeSpec.Light> finale, Map<String, List<String>> words) {

    static final Set<String> POSES = Set.of("jump", "spin", "slide", "bow");
    private static final List<String> NOTES = List.of("F#", "G", "G#", "A", "A#", "B", "C", "C#", "D", "D#", "E", "F");
    private static final int[] MINOR_PENTATONIC = {0, 3, 5, 7, 10};

    /** @param rise blocks the player stands above the mark, on a step only they see */
    record Instrument(String id, String name, String hold, String mark, String art, String sound, boolean tuned, int rise, String text) {
    }

    /** @param key semitones of the root above F#, the lowest note of a note block */
    record Song(String track, int key, String level) {

        /** Sound pitch of the {@code step}-th note of the scale, within the two octaves Minecraft can play. */
        float pitch(int step) {
            int note = key + MINOR_PENTATONIC[Math.floorMod(step, 5)] + 12 * Math.floorDiv(step, 5);
            while (note > 24) note -= 12;
            while (note < 0) note += 12;
            return (float) Math.pow(2, (note - 12) / 12.0);
        }
    }

    /** One slot of the hotbar: fixtures, or slides for the screens. */
    record Tool(String id, String name, String icon, int cooldown, List<List<ProgrammeSpec.Light>> variants, List<Map<?, ?>> screens) {
    }

    /** The look for a part of the song: the key its name starts with, else {@code other}. */
    List<ProgrammeSpec.Light> look(String section) {
        return looks.entrySet().stream().filter(e -> section.startsWith(e.getKey())).map(Map.Entry::getValue).findFirst()
                .orElse(looks.getOrDefault("other", List.of()));
    }

    static ShowSpec parse(ConfigurationSection yaml) {
        ConfigurationSection s = yaml.getConfigurationSection("settings");
        if (s == null) s = yaml.createSection("settings");

        Map<String, Instrument> instruments = new LinkedHashMap<>();
        for (String id : keys(yaml, "instruments")) {
            ConfigurationSection i = yaml.getConfigurationSection("instruments." + id);
            instruments.put(id, new Instrument(id, i.getString("name", id), i.getString("hold", ""), i.getString("mark", "front"), i.getString("art", "star"),
                    i.getString("sound", "minecraft:block.note_block.guitar"), i.getBoolean("tuned", true), Math.clamp(i.getInt("rise"), 0, 2), i.getString("text", "")));
        }
        Map<String, Song> songs = new LinkedHashMap<>();
        for (String id : keys(yaml, "songs")) {
            String key = yaml.getString("songs." + id + ".key", "A");
            if (!NOTES.contains(key)) throw new IllegalArgumentException("piesa '" + id + "': key trebuie sa fie una din " + NOTES);
            songs.put(id, new Song(id, NOTES.indexOf(key), yaml.getString("songs." + id + ".level", "")));
        }
        if (instruments.isEmpty() || songs.isEmpty()) throw new IllegalArgumentException("trebuie cel putin un instrument si o piesa");

        Map<String, List<ProgrammeSpec.Light>> looks = new LinkedHashMap<>();
        for (String id : keys(yaml, "looks")) looks.put(id, lights(yaml.getList("looks." + id)));

        List<Tool> tools = new ArrayList<>();
        for (String id : keys(yaml, "tools")) {
            ConfigurationSection t = yaml.getConfigurationSection("tools." + id);
            List<List<ProgrammeSpec.Light>> variants = new ArrayList<>();
            for (Object v : t.getList("variants", List.of())) variants.add(lights((List<?>) v));
            List<Map<?, ?>> screens = t.getMapList("screens");
            if (variants.isEmpty() == screens.isEmpty()) throw new IllegalArgumentException("unealta '" + id + "' are nevoie de variants sau de screens");
            int cooldown = Math.max(20, Durations.toTicks(t.get("cooldown", "4s")));
            for (var variant : variants) for (var light : variant) {
                if (light.action().equals("flash") && (cooldown < 40 || light.params().containsKey("repeat"))) {
                    throw new IllegalArgumentException("unealta '" + id + "': un flash are nevoie de cooldown de cel putin 2s si fara repeat");
                }
            }
            tools.add(new Tool(id, t.getString("name", id), t.getString("icon", "minecraft:paper"), cooldown, variants, screens));
        }
        if (tools.size() > 6) throw new IllegalArgumentException("incap cel mult 6 unelte in bara");
        List<String> poses = yaml.getStringList("poses");
        if (!POSES.containsAll(poses)) throw new IllegalArgumentException("poses poate avea doar " + POSES);
        Map<String, List<String>> words = new LinkedHashMap<>();
        for (String id : keys(yaml, "words")) words.put(id, yaml.getStringList("words." + id));

        return new ShowSpec(s.getBoolean("enabled", true), Math.max(0, s.getInt("price", 500)), Math.max(0, s.getInt("tip-most", 150)), Math.max(1, s.getInt("queue-most", 8)),
                Durations.toTicks(s.get("call", "75s")), Durations.toTicks(s.get("margin", "4m")) / 20, s.getString("fans", ""),
                numbers(s, "deck", 4, new double[]{-23, 23, -22, 12}), numbers(s, "exit", 3, new double[]{0, -5, 17}), numbers(s, "board", 3, null),
                instruments, songs, looks, tools, poses, lights(yaml.getList("finale")), words);
    }

    private static Set<String> keys(ConfigurationSection yaml, String path) {
        ConfigurationSection s = yaml.getConfigurationSection(path);
        return s == null ? Set.of() : s.getKeys(false);
    }

    private static List<ProgrammeSpec.Light> lights(List<?> raw) {
        return raw == null ? List.of() : raw.stream().map(l -> ProgrammeSpec.light((Map<?, ?>) l)).toList();
    }

    private static double[] numbers(ConfigurationSection s, String key, int count, double[] fallback) {
        List<Double> raw = s.getDoubleList(key);
        return raw.size() == count ? raw.stream().mapToDouble(Double::doubleValue).toArray() : fallback;
    }
}
