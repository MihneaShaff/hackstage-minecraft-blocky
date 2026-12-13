package ro.nibiru.shop;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;
import java.util.logging.Logger;

/** Reads the new complete lines of a file that another plugin appends to. It is never written to. */
final class Tail {

    private final Path file;
    private final Logger log;
    private long read;

    Tail(Path file, Logger log) {
        this.file = file;
        this.log = log;
    }

    /** {@code restart} runs first when the file became shorter, so what was counted before must be forgotten. */
    void poll(Runnable restart, Consumer<String> line) {
        try {
            long size = Files.exists(file) ? Files.size(file) : 0;
            if (size < read) {
                read = 0;
                restart.run();
            }
            if (size == read) return;
            byte[] fresh = new byte[(int) (size - read)];
            try (RandomAccessFile in = new RandomAccessFile(file.toFile(), "r")) {
                in.seek(read);
                in.readFully(fresh);
            }
            int end = fresh.length;
            while (end > 0 && fresh[end - 1] != '\n') end--;
            read += end;
            for (String s : new String(fresh, 0, end, StandardCharsets.UTF_8).split("\n")) {
                if (s.isBlank()) continue;
                try {
                    line.accept(s);
                } catch (RuntimeException e) {
                    log.fine("Skipped a line of " + file + ": " + e);
                }
            }
        } catch (IOException e) {
            log.warning("Could not read " + file + ": " + e.getMessage());
        }
    }
}
