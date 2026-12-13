package ro.nibiru.events.report;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import ro.nibiru.events.util.EventClock;

/**
 * Campaign reports per brand activation ({@code /ne report}): reads the analytics, computes {@link CampaignMetrics},
 * writes {@code reports/<brand>/<date>.html} and {@code .md}. The executive summary comes from Claude when an API key
 * is configured, otherwise from {@link Summary#template}. All file and network work runs on a background thread.
 * Format and config: docs/BRAND-REPORTS.md.
 */
public final class BrandReports {

    /** What the reports need from the rest of the plugin, read on the main thread before the work starts. */
    public interface Context {
        /** Brand id -> [name, #colour]. */
        Optional<String[]> brand(String brandId);

        /** Activation id -> brand id. */
        Map<String, String> activationBrands();

        /** Brand id -> activation name. */
        String activationName(String brandId);

        /** Player UUID -> last known name (may be null). */
        String playerName(String uuid);

        List<String> brandIds();
    }

    private final Plugin plugin;
    private final Logger logger;
    private final Path analytics;
    private final ZoneId zone;
    private final Context context;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "nibiru-reports");
        t.setDaemon(true);
        return t;
    });
    private File folder;
    private String apiKey = "";
    private boolean aiEnabled;
    private String model = "claude-opus-5-5";
    private String effort = "medium";
    private Duration timeout = Duration.ofSeconds(120);
    private LocalTime autoTime;
    private String autoPeriod = "";
    private LocalDate lastAuto;
    private BukkitTask autoTask;

    public BrandReports(Plugin plugin, Path analytics, ZoneId zone, Context context) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.analytics = analytics;
        this.zone = zone;
        this.context = context;
        this.folder = new File(plugin.getDataFolder(), "reports");
    }

    public ZoneId zone() {
        return zone;
    }

    /** Reads {@code reports:} from config.yml. The key itself is never logged, only whether one is set. */
    public void load(ConfigurationSection section) {
        ConfigurationSection s = section == null ? new org.bukkit.configuration.MemoryConfiguration() : section;
        folder = new File(plugin.getDataFolder(), s.getString("folder", "reports"));
        ConfigurationSection ai = s.getConfigurationSection("ai");
        String configured = ai == null ? "" : ai.getString("api-key", "").trim();
        String env = System.getenv("ANTHROPIC_API_KEY");
        apiKey = !configured.isEmpty() ? configured : env == null ? "" : env.trim();
        aiEnabled = (ai == null || ai.getBoolean("enabled", true)) && !apiKey.isEmpty();
        if (ai != null) {
            model = ai.getString("model", model);
            effort = ai.getString("effort", effort);
            timeout = Duration.ofSeconds(Math.max(10, ai.getInt("timeout-seconds", 120)));
        }
        String time = s.getString("auto-time", "").trim();
        try {
            autoTime = time.isEmpty() ? null : LocalTime.parse(time);
        } catch (RuntimeException e) {
            autoTime = null;
            logger.warning("reports.auto-time '" + time + "' nu e de forma HH:MM; raportul zilnic e oprit.");
        }
        autoPeriod = s.getString("auto-period", "");
        logger.info("Rapoarte de brand: " + (aiEnabled ? "rezumat AI (" + model + ")" : "rezumat din sablon (fara cheie API)")
                + (autoTime == null ? "" : ", zilnic la " + autoTime));
    }

    public void start() {
        autoTask = Bukkit.getScheduler().runTaskTimer(plugin, this::autoCheck, 20L * 30, 20L * 30);
    }

    public void shutdown() {
        if (autoTask != null) autoTask.cancel();
        worker.shutdownNow();
    }

    private void autoCheck() {
        if (autoTime == null) return;
        ZonedDateTime now = EventClock.now().atZone(zone);
        if (now.toLocalTime().isBefore(autoTime) || now.toLocalDate().equals(lastAuto)) return;
        lastAuto = now.toLocalDate();
        ReportPeriod period;
        try {
            period = ReportPeriod.parse(autoPeriod, EventClock.now(), zone);
        } catch (IllegalArgumentException e) {
            period = ReportPeriod.allTime();
        }
        generate(context.brandIds(), period, files -> logger.info("Raport zilnic de brand: " + files.size() + " fisiere in " + folder),
                error -> logger.warning("Raportul zilnic de brand: " + error));
    }

    /**
     * Builds the reports in the background; {@code done} gets the written files (HTML first, then Markdown, per
     * brand) on the main thread, {@code failed} a short reason.
     */
    public void generate(List<String> brands, ReportPeriod period, Consumer<List<File>> done, Consumer<String> failed) {
        // Everything that touches the server is read here, on the main thread.
        Map<String, String> activationBrands = Map.copyOf(context.activationBrands());
        Map<String, String[]> info = new java.util.HashMap<>();
        Map<String, String> activationNames = new java.util.HashMap<>();
        for (String b : brands) {
            info.put(b, context.brand(b).orElse(new String[]{b, "#ff4fd8"}));
            activationNames.put(b, context.activationName(b));
        }
        Instant now = EventClock.now();
        File out = folder;
        boolean ai = aiEnabled;
        worker.execute(() -> {
            try {
                List<String> lines = CampaignMetrics.lines(CampaignMetrics.files(analytics, period));
                Map<String, CampaignMetrics.BrandMetrics> metrics = CampaignMetrics.compute(lines, period, zone, brands, activationBrands);
                List<File> files = new ArrayList<>();
                String generated = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").format(now.atZone(zone));
                String date = LocalDate.ofInstant(now, zone).toString();
                for (String brand : brands) {
                    CampaignMetrics.BrandMetrics m = metrics.get(brand);
                    String[] b = info.get(brand);
                    Summary summary = summarize(m, b[0], activationNames.get(brand), ai);
                    ReportRenderer.Header header = new ReportRenderer.Header(b[0], b[1], activationNames.get(brand), generated, zone.getId());
                    Function<String, String> names = names();
                    Path dir = out.toPath().resolve(brand);
                    Files.createDirectories(dir);
                    Path html = dir.resolve(date + period.suffix() + ".html");
                    Path md = dir.resolve(date + period.suffix() + ".md");
                    var moments = ro.nibiru.events.sponsor.MomentMetrics.compute(lines, period::contains, zone, brand);
                    Files.writeString(html, ReportRenderer.html(m, header, summary, names).replace("</main>", moments.html() + "</main>"), StandardCharsets.UTF_8);
                    Files.writeString(md, ReportRenderer.markdown(m, header, summary, names) + moments.markdown(), StandardCharsets.UTF_8);
                    files.add(html.toFile());
                    files.add(md.toFile());
                }
                Bukkit.getScheduler().runTask(plugin, () -> done.accept(files));
            } catch (IOException | RuntimeException e) {
                logger.log(Level.WARNING, "Raport de brand esuat", e);
                String reason = e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage());
                if (plugin.isEnabled()) Bukkit.getScheduler().runTask(plugin, () -> failed.accept(reason));
            }
        });
    }

    private Function<String, String> names() {
        return uuid -> {
            try {
                return context.playerName(uuid);
            } catch (RuntimeException e) {
                return null;
            }
        };
    }

    /** Claude when configured; the template when there is no key, the call fails, or the text has unknown numbers. */
    private Summary summarize(CampaignMetrics.BrandMetrics m, String brandName, String activationName, boolean ai) {
        Summary fallback = Summary.template(m, brandName);
        if (!ai || m.plays() == 0 && m.impressions() == 0) return fallback;
        Map<String, String> facts = Summary.facts(m, brandName, activationName);
        try {
            String answer = new ClaudeClient(apiKey, model, effort, timeout).complete(Summary.SYSTEM, Summary.userMessage(facts));
            Summary parsed = Summary.parse(answer, "AI (" + model + ")");
            if (parsed == null) {
                logger.warning("Rezumatul AI pentru " + m.brand() + " nu are formatul cerut; folosesc sablonul.");
                return fallback;
            }
            if (!Summary.onlyKnownNumbers(parsed, facts)) {
                logger.warning("Rezumatul AI pentru " + m.brand() + " contine cifre care nu sunt in date; folosesc sablonul.");
                return fallback;
            }
            return parsed;
        } catch (IOException e) {
            logger.warning("Rezumat AI indisponibil pentru " + m.brand() + " (" + e.getMessage() + "); folosesc sablonul.");
            return fallback;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return fallback;
        }
    }
}
