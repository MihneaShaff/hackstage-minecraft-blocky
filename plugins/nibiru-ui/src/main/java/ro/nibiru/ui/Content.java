package ro.nibiru.ui;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

/** The module's files: copied out of the jar once, then owned by the server. */
record Content(YamlConfiguration config, Festival festival, Lang lang, Desk desk) {

    private static final List<String> FILES = List.of("config.yml", "festival.yml", "menus.yml", "desk.yml", "lang/ro.yml", "lang/en.yml");

    static Content load(Path folder, Glyphs glyphs) throws IOException, Festival.Invalid {
        for (String file : FILES) {
            Path target = folder.resolve(file);
            if (Files.exists(target)) continue;
            Files.createDirectories(target.getParent());
            Files.writeString(target, bundledText(file));
        }
        YamlConfiguration config = read(folder, "config.yml"), ro = read(folder, "lang/ro.yml"), en = read(folder, "lang/en.yml");
        config.setDefaults(parse("config.yml", bundledText("config.yml")));
        ro.setDefaults(parse("ro.yml", bundledText("lang/ro.yml")));
        en.setDefaults(parse("en.yml", bundledText("lang/en.yml")));
        return new Content(config, Festival.load(read(folder, "festival.yml"), read(folder, "menus.yml"), glyphs), new Lang(ro, en),
                Desk.load(read(folder, "desk.yml")));
    }

    private static YamlConfiguration read(Path folder, String file) throws IOException, Festival.Invalid {
        return parse(file, Files.readString(folder.resolve(file)));
    }

    static YamlConfiguration parse(String name, String text) throws Festival.Invalid {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(text);
        } catch (InvalidConfigurationException e) {
            throw new Festival.Invalid(List.of(name + " is not valid YAML: " + e.getMessage()));
        }
        return yaml;
    }

    static String bundledText(String file) throws IOException {
        return new String(bundled(file), StandardCharsets.UTF_8);
    }

    static byte[] bundled(String file) throws IOException {
        try (InputStream in = Content.class.getResourceAsStream("/" + file)) {
            if (in == null) throw new IOException(file + " is missing from the jar");
            return in.readAllBytes();
        }
    }

    /** Writes the module's resource-pack folder fresh, so files dropped from the jar don't linger. */
    static Path extractPack(Path folder) throws IOException {
        Path pack = folder.resolve("pack");
        if (Files.isDirectory(pack)) {
            try (var old = Files.walk(pack)) {
                for (Path p : old.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(p);
            }
        }
        for (String file : bundledText("pack/index.txt").lines().toList()) {
            Path target = pack.resolve(file);
            Files.createDirectories(target.getParent());
            Files.write(target, bundled("pack/" + file));
        }
        return pack;
    }

    // ------------------------------------------------------------------ organisers' live changes (state.yml)

    static void loadChanges(Path folder, Schedule schedule) throws Festival.Invalid, IOException {
        Path file = folder.resolve("state.yml");
        if (!Files.exists(file)) return;
        ConfigurationSection all = read(folder, "state.yml").getConfigurationSection("changes");
        if (all == null) return;
        for (String key : all.getKeys(false)) {
            if (key.matches("[a-z0-9_-]+@\\d+")) {
                schedule.changes().put(key, new Schedule.Change(Instant.ofEpochSecond(all.getLong(key + ".start")), Instant.ofEpochSecond(all.getLong(key + ".end"))));
            }
        }
    }

    static void saveChanges(Path folder, Schedule schedule) throws IOException {
        YamlConfiguration yaml = new YamlConfiguration();
        schedule.changes().forEach((key, c) -> {
            yaml.set("changes." + key + ".start", c.start().getEpochSecond());
            yaml.set("changes." + key + ".end", c.end().getEpochSecond());
        });
        Files.writeString(folder.resolve("state.yml"), yaml.saveToString());
    }
}
