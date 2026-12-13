package ro.nibiru.core.service.clock;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.Plugin;
import ro.nibiru.core.api.clock.WallClock;
import ro.nibiru.core.api.clock.WallTask;

import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.logging.Level;

/** {@link WallClock} with the {@code clock.zone} / {@code clock.offset} config, polled every tick. */
public final class WallClockService implements WallClock {

    private final Plugin plugin;
    private final WallScheduler scheduler;
    private volatile ZoneId zone = ZoneId.of("Europe/Bucharest");
    private volatile Duration offset = Duration.ZERO;

    public WallClockService(Plugin plugin) {
        this.plugin = plugin;
        this.scheduler = new WallScheduler(this::now, (owner, e) -> plugin.getLogger().log(Level.SEVERE,
                "Wall-clock task of " + (owner instanceof Plugin p ? p.getName() : owner) + " failed", e));
    }

    public void loadConfig(FileConfiguration config) {
        try {
            zone = ZoneId.of(config.getString("clock.zone", "Europe/Bucharest"));
        } catch (DateTimeException e) {
            plugin.getLogger().warning("clock.zone is not a time zone id; using Europe/Bucharest");
            zone = ZoneId.of("Europe/Bucharest");
        }
        try {
            offset = Duration.parse(config.getString("clock.offset", "PT0S"));
        } catch (DateTimeParseException e) {
            plugin.getLogger().warning("clock.offset must be an ISO-8601 duration like PT-3H; using PT0S");
            offset = Duration.ZERO;
        }
        if (!offset.isZero()) plugin.getLogger().info("Rehearsal clock offset active: " + offset);
    }

    public void start() {
        plugin.getServer().getScheduler().runTaskTimer(plugin, scheduler::tick, 1L, 1L);
    }

    public int cancelOwner(Plugin owner) {
        return scheduler.cancelOwner(owner);
    }

    public Duration offset() {
        return offset;
    }

    @Override
    public Instant now() {
        return Instant.now().plus(offset);
    }

    @Override
    public ZoneId zone() {
        return zone;
    }

    @Override
    public WallTask at(Plugin owner, Instant when, Runnable task) {
        return scheduler.at(owner, when, task);
    }

    @Override
    public WallTask every(Plugin owner, Instant first, Duration period, Runnable task) {
        return scheduler.every(owner, first, period, task);
    }
}
