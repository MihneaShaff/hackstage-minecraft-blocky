package ro.nibiru.ui;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * The module's files. A file nobody touched follows the jar, so new texts reach the server with a new version; a file
 * somebody edited is theirs and stays. text-history.txt knows every version we ever shipped (tools/text_history.py).
 */
record Content(YamlConfiguration config, Festival festival, Lang lang) {

    private static final List<String> FILES = List.of("config.yml", "festival.yml", "menus.yml", "lang/ro.yml", "lang/en.yml");

    static Content load(Path folder, Glyphs glyphs, Consumer<String> log) throws IOException, Festival.Invalid {
        update(folder, log);
        YamlConfiguration config = read(folder, "config.yml"), ro = read(folder, "lang/ro.yml"), en = read(folder, "lang/en.yml");
        config.setDefaults(parse("config.yml", bundledText("config.yml")));
        ro.setDefaults(parse("ro.yml", bundledText("lang/ro.yml")));
        en.setDefaults(parse("en.yml", bundledText("lang/en.yml")));
        return new Content(config, Festival.load(read(folder, "festival.yml"), read(folder, "menus.yml"), glyphs), new Lang(ro, en));
    }

    static void update(Path folder, Consumer<String> log) throws IOException, Festival.Invalid {
        Map<String, List<String>> shipped = bundledText("text-history.txt").lines().filter(l -> !l.startsWith("#")).map(l -> l.split(" "))
                .collect(Collectors.groupingBy(l -> l[1], Collectors.mapping(l -> l[0], Collectors.toList())));
        for (String file : FILES) {
            Path target = folder.resolve(file);
            String ours = bundledText(file);
            if (Files.exists(target)) {
                String theirs = Files.readString(target);
                if (fingerprint(theirs).equals(fingerprint(ours))) continue;
                if (!shipped.getOrDefault(file, List.of()).contains(fingerprint(theirs))) {
                    int from = version(file, theirs), to = version(file, ours);
                    if (from < to) {
                        Path fresh = folder.resolve("new").resolve(file);
                        Files.createDirectories(fresh.getParent());
                        Files.writeString(fresh, ours);
                        log.accept(file + " was edited here, so it stays as it is (version " + from + ", ours is " + to
                                + "). Compare it with new/" + file + " and set file-version: " + to + " when you are done.");
                    }
                    continue;
                }
                log.accept(file + " updated: nobody had edited it");
            }
            Files.createDirectories(target.getParent());
            Files.writeString(target, ours);
        }
    }

    private static int version(String file, String text) throws Festival.Invalid {
        return parse(file, text).getInt("file-version");
    }

    /** Editors and file managers change line ends and the last empty line without anybody editing anything. */
    static String fingerprint(String text) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(text.replace("\r", "").stripTrailing().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash, 0, 8);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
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
