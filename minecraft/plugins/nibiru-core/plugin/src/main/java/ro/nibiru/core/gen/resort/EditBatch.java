package ro.nibiru.core.gen.resort;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Write-ahead log. A published file always describes a complete batch, including both sides of each change. */
final class EditBatch {
    record ChunkPos(int x, int z) {}
    record Change(String before, String after) {}
    record Cell(int x, int y, int z, Change change) {}

    final List<ChunkPos> chunks = new ArrayList<>();
    final List<Cell> cells = new ArrayList<>();

    void save(Path path, UUID world) throws IOException {
        Path tmp = path.resolveSibling("pending.tmp");
        Map<Change,Integer> palette = new LinkedHashMap<>();
        for (Cell cell : cells) palette.computeIfAbsent(cell.change, k -> palette.size());
        try (FileOutputStream stream = new FileOutputStream(tmp.toFile());
             GZIPOutputStream gzip = new GZIPOutputStream(stream);
             DataOutputStream out = new DataOutputStream(new BufferedOutputStream(gzip))) {
            out.writeUTF("NEBUNIRU1/"+world);
            out.writeInt(chunks.size());
            for (var c : chunks) {
                out.writeInt(c.x);
                out.writeInt(c.z);
            }
            out.writeInt(palette.size());
            for (var c : palette.keySet()) {
                out.writeUTF(c.before);
                out.writeUTF(c.after);
            }
            out.writeInt(cells.size());
            for (var cell : cells) {
                out.writeShort(cell.x);
                out.writeByte(cell.y);
                out.writeShort(cell.z);
                out.writeShort(palette.get(cell.change));
            }
            out.flush();
            gzip.finish();
            stream.getFD().sync();
        }
        Files.move(tmp,path,StandardCopyOption.ATOMIC_MOVE);
    }

    static EditBatch load(Path path, UUID world) throws IOException {
        EditBatch batch = new EditBatch();
        try (var in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(path))))) {
            if (!in.readUTF().equals("NEBUNIRU1/"+world)) throw new IOException("Backup din alta lume");
            for (int n=in.readInt(); n>0; n--) batch.chunks.add(new ChunkPos(in.readInt(),in.readInt()));
            Change[] palette = new Change[in.readInt()];
            for (int i=0; i<palette.length; i++) palette[i] = new Change(in.readUTF(),in.readUTF());
            for (int n=in.readInt(); n>0; n--)
                batch.cells.add(new Cell(in.readShort(),in.readUnsignedByte(),in.readShort(),palette[in.readUnsignedShort()]));
            if (in.read()!=-1) throw new IOException("Backup invalid");
        }
        return batch;
    }
}
