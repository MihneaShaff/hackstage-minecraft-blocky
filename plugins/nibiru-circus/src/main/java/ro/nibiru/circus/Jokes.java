package ro.nibiru.circus;

import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A click on a funny model: it hops, makes a sound and says one line. Lines, sounds and particles: props.yml. */
final class Jokes {

    record Joke(List<String> lines, String sound, float pitch, Particle particle) {
    }

    private final Stage stage;
    private final Map<String, Joke> jokes = new HashMap<>();
    private final Map<Scene.Prop, Integer> told = new HashMap<>();
    private final Set<Scene.Prop> busy = new HashSet<>();

    Jokes(Stage stage, ConfigurationSection yml) {
        this.stage = stage;
        for (String id : yml.getKeys(false)) {
            ConfigurationSection s = yml.getConfigurationSection(id);
            if (s == null || !s.contains("lines")) continue;
            jokes.put(id, new Joke(s.getStringList("lines"), s.getString("sound", "block.note_block.bit"), (float) s.getDouble("pitch", 1),
                    Particle.valueOf(s.getString("particle", "HAPPY_VILLAGER"))));
        }
    }

    void attach(Scene.Prop p, Footprint size) {
        if (!jokes.containsKey(p.id)) return;
        double w = (size.x1() - size.x0() + size.z1() - size.z0()) / 2;
        p.clickable((float) Math.clamp(w, 1.2, 3), (float) Math.min(size.height(), 3), (player, prop) -> tell(player, prop, size.height()));
    }

    private void tell(Player player, Scene.Prop p, double height) {
        if (player.getLocation().distanceSquared(p.at) > 64 || !busy.add(p)) return;
        Joke j = jokes.get(p.id);
        int n = told.merge(p, 1, Integer::sum) - 1;
        p.hop();
        stage.sound(p.at, 20, j.sound, .9f, j.pitch);
        stage.particle(p.at.clone().add(0, height * .8, 0), j.particle, 10, .5, .05);
        TextDisplay line = stage.sign(p.at.clone().add(0, height + .5, 0), "<white>" + j.lines.get(n % j.lines.size()) + "</white>", .85f);
        line.setLineWidth(170);
        stage.later(50, () -> {
            busy.remove(p);
            stage.remove((Entity) line);
        });
    }
}
