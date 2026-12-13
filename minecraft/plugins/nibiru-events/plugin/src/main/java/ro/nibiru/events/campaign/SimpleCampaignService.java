package ro.nibiru.events.campaign;

import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import ro.nibiru.events.api.analytics.AnalyticsService;
import ro.nibiru.events.api.campaign.Campaign;
import ro.nibiru.events.api.campaign.CampaignCompleteEvent;
import ro.nibiru.events.api.campaign.CampaignService;
import ro.nibiru.events.api.campaign.Objective;
import ro.nibiru.events.api.campaign.ObjectiveType;
import ro.nibiru.events.api.campaign.Reward;
import ro.nibiru.events.api.zone.ZoneEnterEvent;
import ro.nibiru.events.util.Durations;
import ro.nibiru.events.util.Text;
import ro.nibiru.events.util.EventClock;

/**
 * Campaniile din {@code campaigns.yml} si progresul jucatorilor.
 * Progresul se salveaza in {@code data/campaign-progress.yml} (urmeaza o baza de date - vezi ROADMAP).
 */
public final class SimpleCampaignService implements CampaignService, Listener {

    private final Logger logger;
    private final AnalyticsService analytics;
    private final File progressFile;

    private final Map<String, Campaign> campaigns = new LinkedHashMap<>();
    /** jucator -> campanie -> obiectiv -> progres */
    private final Map<UUID, Map<String, Map<String, Integer>>> progress = new HashMap<>();
    /** jucator -> campanii completate */
    private final Map<UUID, Set<String>> completed = new HashMap<>();

    public SimpleCampaignService(Logger logger, AnalyticsService analytics, File progressFile) {
        this.logger = logger;
        this.analytics = analytics;
        this.progressFile = progressFile;
    }

    // ------------------------------------------------------------------ incarcare / salvare

    public void load(File file, ZoneId zone) {
        campaigns.clear();
        ConfigurationSection root = YamlConfiguration.loadConfiguration(file).getConfigurationSection("campaigns");
        if (root != null) {
            for (String id : root.getKeys(false)) {
                ConfigurationSection section = root.getConfigurationSection(id);
                if (section == null) {
                    continue;
                }
                try {
                    register(parse(id, section, zone));
                } catch (RuntimeException e) {
                    logger.severe("Campania '" + id + "' nu s-a putut incarca: " + e.getMessage());
                }
            }
        }
        logger.info("Campanii incarcate: " + campaigns.size());
    }

    private static Campaign parse(String id, ConfigurationSection section, ZoneId zone) {
        List<Objective> objectives = new ArrayList<>();
        for (Map<?, ?> raw : section.getMapList("objectives")) {
            objectives.add(new Objective(
                    String.valueOf(raw.get("id")),
                    ObjectiveType.valueOf(String.valueOf(raw.get("type")).toUpperCase()),
                    String.valueOf(raw.get("target")),
                    raw.containsKey("amount") ? Integer.parseInt(String.valueOf(raw.get("amount"))) : 1,
                    raw.containsKey("description") ? String.valueOf(raw.get("description")) : ""));
        }
        List<Reward> rewards = new ArrayList<>();
        for (Map<?, ?> raw : section.getMapList("rewards")) {
            rewards.add(new Reward(
                    Reward.Type.valueOf(String.valueOf(raw.get("type")).toUpperCase()),
                    String.valueOf(raw.get("value"))));
        }
        return new Campaign(
                id,
                section.getString("brand", ""),
                section.getString("name", id),
                Durations.toInstant(section.getString("starts", "2000-01-01T00:00"), zone),
                Durations.toInstant(section.getString("ends", "2100-01-01T00:00"), zone),
                objectives,
                rewards);
    }

    public void loadProgress() {
        progress.clear();
        completed.clear();
        if (!progressFile.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(progressFile);
        for (String uuidText : yaml.getKeys(false)) {
            UUID uuid;
            try {
                uuid = UUID.fromString(uuidText);
            } catch (IllegalArgumentException e) {
                continue;
            }
            ConfigurationSection player = yaml.getConfigurationSection(uuidText);
            if (player == null) {
                continue;
            }
            completed.put(uuid, new HashSet<>(player.getStringList("completed")));
            ConfigurationSection perCampaign = player.getConfigurationSection("progress");
            if (perCampaign == null) {
                continue;
            }
            for (String campaignId : perCampaign.getKeys(false)) {
                ConfigurationSection perObjective = perCampaign.getConfigurationSection(campaignId);
                if (perObjective == null) {
                    continue;
                }
                for (String objectiveId : perObjective.getKeys(false)) {
                    progress.computeIfAbsent(uuid, k -> new HashMap<>())
                            .computeIfAbsent(campaignId, k -> new HashMap<>())
                            .put(objectiveId, perObjective.getInt(objectiveId));
                }
            }
        }
    }

    public void saveProgress() {
        YamlConfiguration yaml = new YamlConfiguration();
        Set<UUID> players = new HashSet<>(progress.keySet());
        players.addAll(completed.keySet());
        for (UUID uuid : players) {
            String base = uuid.toString();
            yaml.set(base + ".completed", new ArrayList<>(completed.getOrDefault(uuid, Set.of())));
            progress.getOrDefault(uuid, Map.of()).forEach((campaignId, objectives) ->
                    objectives.forEach((objectiveId, value) ->
                            yaml.set(base + ".progress." + campaignId + "." + objectiveId, value)));
        }
        try {
            progressFile.getParentFile().mkdirs();
            yaml.save(progressFile);
        } catch (IOException e) {
            logger.log(Level.WARNING, "Nu am putut salva progresul campaniilor", e);
        }
    }

    // ------------------------------------------------------------------ API

    @Override
    public Collection<Campaign> all() {
        return Collections.unmodifiableCollection(campaigns.values());
    }

    @Override
    public Optional<Campaign> get(String campaignId) {
        return Optional.ofNullable(campaigns.get(campaignId));
    }

    @Override
    public void register(Campaign campaign) {
        campaigns.put(campaign.id(), campaign);
    }

    @Override
    public void progress(Player player, ObjectiveType type, String target) {
        Instant now = EventClock.now();
        UUID uuid = player.getUniqueId();
        for (Campaign campaign : campaigns.values()) {
            if (!campaign.isActiveAt(now) || isCompleted(uuid, campaign.id())) {
                continue;
            }
            boolean advanced = false;
            for (Objective objective : campaign.objectives()) {
                if (!objective.matches(type, target)) {
                    continue;
                }
                Map<String, Integer> perObjective = progress
                        .computeIfAbsent(uuid, k -> new HashMap<>())
                        .computeIfAbsent(campaign.id(), k -> new HashMap<>());
                int before = perObjective.getOrDefault(objective.id(), 0);
                if (before >= objective.amount()) {
                    continue;
                }
                perObjective.put(objective.id(), before + 1);
                advanced = true;
                analytics.track("campanie.progres", uuid, Map.of(
                        "campanie", campaign.id(), "obiectiv", objective.id(), "valoare", before + 1));
                if (before + 1 >= objective.amount() && !objective.description().isEmpty()) {
                    player.sendMessage(Text.prefixed("<green>✔</green> " + objective.description()));
                }
            }
            if (advanced && allDone(uuid, campaign)) {
                complete(player, campaign);
            }
        }
    }

    @Override
    public int progressOf(UUID playerId, String campaignId, String objectiveId) {
        return progress.getOrDefault(playerId, Map.of())
                .getOrDefault(campaignId, Map.of())
                .getOrDefault(objectiveId, 0);
    }

    @Override
    public boolean isCompleted(UUID playerId, String campaignId) {
        return completed.getOrDefault(playerId, Set.of()).contains(campaignId);
    }

    private boolean allDone(UUID uuid, Campaign campaign) {
        return campaign.objectives().stream()
                .allMatch(o -> progressOf(uuid, campaign.id(), o.id()) >= o.amount());
    }

    private void complete(Player player, Campaign campaign) {
        completed.computeIfAbsent(player.getUniqueId(), k -> new HashSet<>()).add(campaign.id());
        for (Reward reward : campaign.rewards()) {
            grant(player, reward);
        }
        analytics.track("campanie.completa", player.getUniqueId(), Map.of(
                "campanie", campaign.id(), "brand", campaign.brandId()));
        Bukkit.getPluginManager().callEvent(new CampaignCompleteEvent(player, campaign));
    }

    private void grant(Player player, Reward reward) {
        switch (reward.type()) {
            case COMMAND -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                    reward.value().replace("{player}", player.getName()));
            case MESSAGE -> player.sendMessage(Text.mm(reward.value(), player));
            case COSMETIC -> {
                NamespacedKey model = NamespacedKey.fromString(reward.value());
                if (model == null) {
                    logger.warning("Recompensa COSMETIC cu model invalid: " + reward.value());
                    return;
                }
                ItemStack item = new ItemStack(Material.PAPER);
                item.editMeta(meta -> {
                    meta.setItemModel(model);
                    meta.displayName(Component.text(model.getKey()));
                });
                player.getInventory().addItem(item).values()
                        .forEach(rest -> player.getWorld().dropItem(player.getLocation(), rest));
            }
        }
    }

    // ------------------------------------------------------------------ surse de progres din core

    @EventHandler
    public void onZoneEnter(ZoneEnterEvent event) {
        progress(event.getPlayer(), ObjectiveType.VISIT_ZONE, event.zone().id());
    }
}
