package ro.nibiru.events.stage;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Objects;
import org.bukkit.configuration.file.YamlConfiguration;

/** Upgrade the original Arena A preset only on an explicit build. Keep all source files for rollback. */
final class StageUpgrade {
    private StageUpgrade() {}

    static boolean legacy(StagePlan plan) {
        return plan.world().equals("world") && plan.footprint().size() == 1
                && plan.clear().equals(new StageBox(-65, 80, 126, 31, 108, 152))
                && plan.pieces().size() == 20
                && plan.pieces().stream().anyMatch(p -> p.model().equals("stage_truss_arch"))
                && plan.pieces().stream().anyMatch(p -> p.model().equals("stage_deck"));
    }

    static void install(Path folder) throws Exception {
        Path archive = Files.createTempDirectory(folder, "stage-v1-");
        // Stage last. A failed merge is safe to repeat and cannot publish a half-upgraded layout.
        for (String file : List.of("zones.yml", "screens.yml", "fixtures.yml", "tracks.yml", "stage.yml")) {
            Path path = folder.resolve(file);
            Files.copy(path, archive.resolve(file));
            var live = new YamlConfiguration();
            live.load(path.toFile());
            var defaults = new YamlConfiguration();
            try (var stream = Objects.requireNonNull(StageUpgrade.class.getResourceAsStream("/" + file))) {
                defaults.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
            }
            switch (file) {
                case "stage.yml" -> {
                    for (String key : List.of("clear", "floor", "pieces", "areas", "restricted", "gates", "edges"))
                        live.set(key, defaults.get(key));
                    live.set("stage.pending", true);
                    StagePlan.parse(live);
                }
                case "tracks.yml" -> {
                    if (live.contains("tracks.demo-128") && !live.contains("tracks.demo-128.artist"))
                        live.set("tracks.demo-128.artist", defaults.get("tracks.demo-128.artist"));
                }
                default -> {
                    String group = switch (file) {
                        case "zones.yml" -> "anchors";
                        case "screens.yml" -> "screens";
                        default -> "arrays";
                    };
                    for (String id : defaults.getConfigurationSection(group).getKeys(false)) {
                        String key = group + "." + id;
                        if (!live.contains(key)) live.set(key, defaults.get(key));
                    }
                }
            }
            Path tmp = Files.createTempFile(folder, "upgrade-", ".tmp");
            try {
                live.save(tmp.toFile());
                Files.move(tmp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(tmp);
            }
        }
    }
}
