package ro.nibiru.core.service;

import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.representer.Representer;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Plain SnakeYAML maps for the core's data files. Bukkit's YamlConfiguration is avoided on purpose: it treats dots as
 * path separators and deserialises {@code ==: org.bukkit.Location} only when the world is loaded, and it needs a
 * running server, which keeps this code unit-testable.
 */
public final class YamlIO {

    private YamlIO() {
    }

    private static Yaml yaml() {
        LoaderOptions loader = new LoaderOptions();
        DumperOptions dumper = new DumperOptions();
        dumper.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        dumper.setIndent(2);
        dumper.setWidth(120);
        dumper.setSplitLines(false);
        return new Yaml(new SafeConstructor(loader), new Representer(dumper), dumper, loader);
    }

    /** Parses YAML text into a map (empty for an empty document). */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> parse(String text) {
        Object root = yaml().load(text);
        if (root == null) return new LinkedHashMap<>();
        if (!(root instanceof Map<?, ?> map)) throw new IllegalArgumentException("YAML root is not a map");
        Map<String, Object> out = new LinkedHashMap<>();
        map.forEach((k, v) -> out.put(String.valueOf(k), v));
        return out;
    }

    /** Reads a file; a missing file is an empty map. */
    public static Map<String, Object> read(Path file) throws IOException {
        if (!Files.exists(file)) return new LinkedHashMap<>();
        return parse(Files.readString(file, StandardCharsets.UTF_8));
    }

    public static String dump(Map<String, ?> data) {
        return yaml().dump(data);
    }

    /** Writes atomically (temp file + move) so a crash never leaves a half-written file. */
    public static void write(Path file, Map<String, ?> data, String header) throws IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        String text = (header == null ? "" : header) + (data.isEmpty() ? "{}\n" : dump(data));
        Files.writeString(tmp, text, StandardCharsets.UTF_8);
        try {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    // --- tolerant value readers ---

    @SuppressWarnings("unchecked")
    public static Map<String, Object> map(Object o) {
        if (!(o instanceof Map<?, ?> m)) return Map.of();
        Map<String, Object> out = new LinkedHashMap<>();
        m.forEach((k, v) -> out.put(String.valueOf(k), v));
        return out;
    }

    public static double num(Object o, double def) {
        if (o instanceof Number n) return n.doubleValue();
        if (o instanceof String s) {
            try {
                return Double.parseDouble(s.trim());
            } catch (NumberFormatException ignored) {
                return def;
            }
        }
        return def;
    }

    public static String str(Object o, String def) {
        return o == null ? def : String.valueOf(o);
    }
}
