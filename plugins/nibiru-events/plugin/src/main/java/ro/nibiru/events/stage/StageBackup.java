package ro.nibiru.events.stage;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** NBS1, world UUID, six inclusive coordinates, UTF block palette and one index per block. */
record StageBackup(UUID world, StageBox box, List<String> palette, int[] indices) {
    private static final int MAGIC = 0x4e425331;

    void write(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        Path tmp = Files.createTempFile(file.getParent(), "stage-", ".tmp");
        try {
            try (var out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(tmp))))) {
                out.writeInt(MAGIC);
                out.writeLong(world.getMostSignificantBits());
                out.writeLong(world.getLeastSignificantBits());
                out.writeInt(box.x0());
                out.writeInt(box.y0());
                out.writeInt(box.z0());
                out.writeInt(box.x1());
                out.writeInt(box.y1());
                out.writeInt(box.z1());
                out.writeInt(palette.size());
                for (String data : palette) {
                    out.writeUTF(data);
                }
                for (int index : indices) {
                    out.writeInt(index);
                }
            }
            Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    static StageBackup read(Path file) throws IOException {
        try (var in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(file))))) {
            if (in.readInt() != MAGIC) {
                throw new IOException("Format necunoscut");
            }
            UUID world = new UUID(in.readLong(), in.readLong());
            StageBox box = new StageBox(in.readInt(), in.readInt(), in.readInt(), in.readInt(), in.readInt(), in.readInt());
            int count = in.readInt();
            if (count < 1 || count > box.size()) {
                throw new IOException("Paleta invalida");
            }
            var palette = new ArrayList<String>(count);
            for (int i = 0; i < count; i++) {
                palette.add(in.readUTF());
            }
            int[] indices = new int[box.size()];
            for (int i = 0; i < indices.length; i++) {
                indices[i] = in.readInt();
                if (indices[i] < 0 || indices[i] >= count) {
                    throw new IOException("Index invalid");
                }
            }
            // Read through the gzip trailer to validate the CRC before touching the world.
            if (in.read() != -1) {
                throw new IOException("Date suplimentare");
            }
            return new StageBackup(world, box, palette, indices);
        } catch (IllegalArgumentException e) {
            throw new IOException("Limite invalide", e);
        }
    }
}
