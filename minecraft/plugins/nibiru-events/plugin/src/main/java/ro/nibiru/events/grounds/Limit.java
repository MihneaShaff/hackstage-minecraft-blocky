package ro.nibiru.events.grounds;

import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.bukkit.configuration.file.YamlConfiguration;

/** Cooldowns cross midnight, daily allowances do not. Shared by the grounds venues and the Beraria bars. */
public final class Limit {
    private final YamlConfiguration data = new YamlConfiguration();
    private final File file;
    private final ZoneId zone;

    public Limit(File file, ZoneId zone) throws Exception {
        this.zone = zone;
        this.file = file;
        if (file.exists()) data.load(file);
    }

    private int count(String key, Instant now) {
        return LocalDate.ofInstant(now, zone).toString().equals(data.getString(key + ".day"))
                ? data.getInt(key + ".count") : 0;
    }

    public boolean available(String activity, UUID player, Instant now, int cap, int seconds) {
        String key = activity + "." + player;
        return count(key, now) < cap && (!data.contains(key + ".last")
                || now.getEpochSecond() - data.getLong(key + ".last") >= seconds);
    }

    public void mark(String activity, UUID player, Instant now) throws IOException {
        String key = activity + "." + player;
        data.set(key + ".count", count(key, now) + 1);
        data.set(key + ".day", LocalDate.ofInstant(now, zone).toString());
        data.set(key + ".last", now.getEpochSecond());
        data.save(file);
    }
}
