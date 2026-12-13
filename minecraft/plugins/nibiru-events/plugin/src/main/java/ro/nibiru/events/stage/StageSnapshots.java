package ro.nibiru.events.stage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Immutable NBS1 parts. Only the small active-generation pointer ever gets replaced. */
final class StageSnapshots {
    private final Path legacy;
    private final Path pointer;

    StageSnapshots(Path legacy) {
        this.legacy = legacy;
        pointer = legacy.resolveSibling("stage-active");
    }

    static List<StageBox> union(List<StageBox> boxes) {
        var result = new ArrayList<StageBox>();
        long size = 0;
        for (var box : boxes) {
            List<StageBox> parts = List.of(box);
            for (var saved : result) {
                parts = parts.stream().flatMap(p -> p.minus(saved).stream()).toList();
            }
            for (var part : parts) {
                size += part.size();
                if (size > 1_000_000 || result.size() >= 256)
                    throw new IllegalArgumentException("Stage footprint too large");
                result.add(part);
            }
        }
        return List.copyOf(result);
    }

    boolean matches(UUID world, List<StageBox> footprint) throws IOException {
        var parts = read();
        return !parts.isEmpty() && parts.getFirst().world().equals(world)
                && parts.stream().map(StageBackup::box).toList().equals(footprint);
    }

    boolean available() throws IOException {
        if (!Files.exists(pointer) && Files.isDirectory(pointer.getParent())) {
            try (var dirs = Files.newDirectoryStream(pointer.getParent(), "stage-????????-????-????-????-????????????")) {
                if (dirs.iterator().hasNext()) throw new IOException("Missing stage-active, refusing stale fallback");
            }
        }
        return Files.exists(pointer) ? !Files.readString(pointer).equals("restored") : Files.exists(legacy);
    }

    List<StageBackup> read() throws IOException {
        if (!available()) return List.of();
        String key = Files.exists(pointer) ? Files.readString(pointer) : "legacy";
        if (key.equals("legacy")) return List.of(StageBackup.read(legacy));
        if (!key.matches("stage-[a-f0-9-]{36}:[1-9][0-9]{0,2}")) throw new IOException("Invalid stage-active");
        String[] parts = key.split(":");
        Path dir = pointer.resolveSibling(parts[0]);
        int count = Integer.parseInt(parts[1]);
        if (Files.exists(dir.resolve(count + ".dat"))) throw new IOException("Incomplete stage-active");
        var saved = new ArrayList<StageBackup>();
        long size = 0;
        for (int i = 0; i < count; i++) {
            StageBackup part = StageBackup.read(dir.resolve(i + ".dat"));
            size += part.box().size();
            if (size > 1_000_000 || (i > 0 && !part.world().equals(saved.getFirst().world())))
                throw new IOException("Invalid stage snapshot");
            saved.add(part);
        }
        return saved;
    }

    Path begin() throws IOException {
        Files.createDirectories(pointer.getParent());
        if (!Files.exists(pointer)) pointTo(Files.exists(legacy) ? "legacy" : "restored");
        return Files.createDirectory(pointer.resolveSibling("stage-" + UUID.randomUUID()));
    }

    void publish(Path dir, int count) throws IOException {
        pointTo(dir.getFileName() + ":" + count);
    }

    void retire() throws IOException {
        pointTo("restored");
    }

    private void pointTo(String key) throws IOException {
        Path tmp = Files.createTempFile(pointer.getParent(), "active-", ".tmp");
        try {
            Files.writeString(tmp, key);
            Files.move(tmp, pointer, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }
}
