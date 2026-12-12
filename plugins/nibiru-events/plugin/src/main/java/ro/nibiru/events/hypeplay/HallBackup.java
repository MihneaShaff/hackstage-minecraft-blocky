package ro.nibiru.events.hypeplay;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import ro.nibiru.events.hypeplay.HallPlan.Pos;

/** Preserve absolute positions even if the anchors are subsequently changed. */
record HallBackup(UUID world, Map<Pos, String> original) {
    private static final int MAGIC = 0x48503031;

    HallBackup {
        original = Map.copyOf(original);
    }

    void save(Path path) throws IOException {
        Files.createDirectories(path.getParent());
        Path temp = Files.createTempFile(path.getParent(), "hall", ".tmp");
        try {
            try (var out = new DataOutputStream(Files.newOutputStream(temp))) {
                out.writeInt(MAGIC);
                out.writeUTF(world.toString());
                out.writeInt(original.size());
                for (var entry : original.entrySet()) {
                    Pos p = entry.getKey();
                    out.writeInt(p.x());
                    out.writeInt(p.y());
                    out.writeInt(p.z());
                    out.writeUTF(entry.getValue());
                }
            }
            Files.move(temp, path);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    static HallBackup load(Path path) throws IOException {
        try (var in = new DataInputStream(Files.newInputStream(path))) {
            if (in.readInt() != MAGIC) throw new IOException("Format invalid");
            UUID world = UUID.fromString(in.readUTF());
            int count = in.readInt();
            if (count < 1 || count > 10000) throw new IOException("Dimensiune invalida");
            Map<Pos, String> data = new LinkedHashMap<>();
            for (int i = 0; i < count; i++) {
                data.put(new Pos(in.readInt(), in.readInt(), in.readInt()), in.readUTF());
            }
            if (data.size() != count || in.read() != -1) throw new IOException("Copie invalida");
            return new HallBackup(world, data);
        }
    }
}
