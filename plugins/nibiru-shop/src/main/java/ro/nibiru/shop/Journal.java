package ro.nibiru.shop;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * Append-only file with one JSON object per line. Everything the shop knows is rebuilt from it, so a line counts only
 * once it is on the disk. Main thread only.
 */
final class Journal implements AutoCloseable {

    private final Path file;
    private final Logger log;
    private final Deque<String> waiting = new ArrayDeque<>();
    private FileChannel out;

    Journal(Path file, Logger log) {
        this.file = file;
        this.log = log;
    }

    /** Reads every line, then opens the file for writing. A line that a crash cut in half is skipped. */
    void open(Consumer<JsonObject> each) throws IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        boolean torn = false;
        if (Files.exists(file)) {
            byte[] all = Files.readAllBytes(file);
            torn = all.length > 0 && all[all.length - 1] != '\n';
            int number = 0;
            for (String line : new String(all, StandardCharsets.UTF_8).split("\n")) {
                number++;
                if (line.isBlank()) continue;
                try {
                    each.accept(JsonParser.parseString(line).getAsJsonObject());
                } catch (RuntimeException e) {
                    log.warning(file.getFileName() + " line " + number + " is not readable, skipped: " + e.getMessage());
                }
            }
        }
        out = FileChannel.open(file, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.APPEND);
        if (torn) append("\n");
    }

    /** On the disk when this returns, or an exception and nothing written. Lines that were waiting go first. */
    void write(JsonObject line) throws IOException {
        flush();
        append(line + "\n");
    }

    /** For facts that are already true: written now, or as soon as the disk takes them. */
    void later(JsonObject line) {
        waiting.add(line + "\n");
        retry();
    }

    void retry() {
        boolean was = !waiting.isEmpty();
        try {
            flush();
        } catch (IOException e) {
            if (was) log.severe("Shop journal: " + waiting.size() + " line(s) wait for the disk: " + e.getMessage());
        }
    }

    int waiting() {
        return waiting.size();
    }

    private void flush() throws IOException {
        while (!waiting.isEmpty()) {
            append(waiting.peek());
            waiting.remove();
        }
    }

    private void append(String text) throws IOException {
        if (out == null || !out.isOpen()) throw new IOException("journal is closed");
        long before = out.size();
        ByteBuffer bytes = ByteBuffer.wrap(text.getBytes(StandardCharsets.UTF_8));
        try {
            while (bytes.hasRemaining()) out.write(bytes);
            out.force(false);
        } catch (IOException e) {
            try {
                out.truncate(before);       // a full disk may take half a line
            } catch (IOException ignored) {
                // the half line is skipped when the file is read again
            }
            throw e;
        }
    }

    @Override
    public void close() {
        retry();
        waiting.forEach(line -> log.severe("Shop journal, NOT saved, add this line by hand: " + line.strip()));
        try {
            if (out != null) out.close();
        } catch (IOException e) {
            log.warning("Shop journal: " + e.getMessage());
        }
    }
}
