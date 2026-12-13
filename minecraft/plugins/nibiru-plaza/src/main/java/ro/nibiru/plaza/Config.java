package ro.nibiru.plaza;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** plaza.yml, with the courts of layouts/brands.json and the colours of layouts/brands.yml. */
record Config(String world, double near, int bestSize, Round.Rules rules, Map<String, Booth> booths, List<String> problems) {

    /** {@code ink}, {@code signature}, {@code foil}: the brand's dark, main and bright colour, #rrggbb. */
    record Booth(String id, String brand, String ink, String signature, String foil, String model, Frame court, Frame desk, String title,
                 String how, String art, String sound, Pay pay, String host, String skin, List<String> lines) {
    }

    /** @param points {@code <brand>.<point>} to x, y, z, yaw */
    static Config read(YamlConfiguration y, YamlConfiguration brands, Map<String, double[]> points) {
        List<String> problems = new ArrayList<>();
        Map<String, Booth> booths = new LinkedHashMap<>();
        ConfigurationSection games = y.getConfigurationSection("games");
        for (String id : games == null ? List.<String>of() : games.getKeys(false)) {
            ConfigurationSection g = games.getConfigurationSection(id);
            ConfigurationSection b = brands.getConfigurationSection("brands." + id);
            double[] play = points.get(id + ".play"), desk = points.get(id + ".desk");
            if (g == null || b == null || play == null || desk == null || !Games.ALL.containsKey(id)) {
                problems.add(id + ": no such pavilion");
                continue;
            }
            if (!g.getBoolean("open", true)) continue;
            List<String> colours = b.getStringList("colours");
            booths.put(id, new Booth(id, b.getString("name", id), colours.get(0), colours.get(1), colours.get(2), b.getString("prop", ""),
                    frame(play), frame(desk), g.getString("title", id), g.getString("how", ""), g.getString("art", "brands"), g.getString("sound", "xylophone"),
                    new Pay(g.getInt("points", 8), g.getInt("bonus", 2), g.getInt("daily", 2)), g.getString("host", "Gazda"),
                    g.getString("skin", "staff_1"), g.getStringList("lines")));
        }
        Round.Rules rules = new Round.Rules(y.getDouble("rules.lobby-seconds", 8), y.getDouble("rules.result-seconds", 7), y.getInt("rules.most-players", 8),
                y.getDouble("rules.step-on-seconds", 0.8), y.getDouble("rules.leave-seconds", 4),
                y.getString("rules.start", "host").equals("court"));
        return new Config(y.getString("world", "world"), y.getDouble("rules.near", 40), y.getInt("rules.best-size", 5), rules, booths, problems);
    }

    private static Frame frame(double[] p) {
        return new Frame(p[0], p[1], p[2], p[3]);
    }
}
