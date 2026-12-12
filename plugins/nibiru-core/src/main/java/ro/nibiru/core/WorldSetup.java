package ro.nibiru.core;

import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldLoadEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

/** Anchor block, spawn point and build gamerules for the build world. */
public final class WorldSetup implements Listener {

    private final NibiruCore plugin;

    public WorldSetup(NibiruCore plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        apply(event.getWorld());
    }

    public boolean isBuildWorld(World world) {
        return world.getName().equals(plugin.getConfig().getString("build-world", "world"));
    }

    public void apply(World world) {
        if (!isBuildWorld(world)) return;
        placeAnchor(world, false);
        world.setSpawnLocation(spawn(world));
        applyGamerules(world);
        if (!Boolean.TRUE.equals(ruleValue(world, "advance_time"))) {
            world.setTime(plugin.getConfig().getLong("locked-time", 6000));
        }
        world.setStorm(false);
        world.setThundering(false);
    }

    public Location anchor(World world) {
        var c = plugin.getConfig();
        return new Location(world, c.getInt("anchor.x"), c.getInt("anchor.y", 80), c.getInt("anchor.z"));
    }

    public Location spawn(World world) {
        return anchor(world).add(0.5, 1, 0.5);
    }

    /** Places the anchor block. Only replaces air unless {@code force} is set. */
    public boolean placeAnchor(World world, boolean force) {
        String id = plugin.getConfig().getString("anchor.block", "minecraft:bedrock");
        Material material = Material.matchMaterial(id);
        if (material == null || !material.isBlock()) {
            plugin.getLogger().warning("anchor.block is not a block: " + id + " (using bedrock)");
            material = Material.BEDROCK;
        }
        Block block = anchor(world).getBlock();
        if (!force && !block.getType().isAir()) return false;
        block.setType(material, false);
        return true;
    }

    private void applyGamerules(World world) {
        ConfigurationSection rules = plugin.getConfig().getConfigurationSection("gamerules");
        if (rules == null) return;
        List<String> unknown = new ArrayList<>();
        for (String key : rules.getKeys(false)) {
            GameRule<?> rule = Registry.GAME_RULE.get(NamespacedKey.minecraft(key));
            if (rule == null) {
                unknown.add(key);
                continue;
            }
            Object value = rules.get(key);
            try {
                set(world, rule, value);
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.WARNING, "Could not set gamerule " + key + "=" + value, e);
            }
        }
        if (!unknown.isEmpty()) {
            List<String> valid = new ArrayList<>();
            Registry.GAME_RULE.forEach(r -> valid.add(r.getKey().getKey()));
            plugin.getLogger().warning("Unknown gamerules " + unknown + ". Valid ids: " + valid);
        }
    }

    @SuppressWarnings("unchecked")
    private static void set(World world, GameRule<?> rule, Object value) {
        Class<?> type = rule.getType();
        if (type == Boolean.class) {
            world.setGameRule((GameRule<Boolean>) rule, value instanceof Boolean b ? b : Boolean.parseBoolean(String.valueOf(value)));
        } else if (type == Integer.class) {
            world.setGameRule((GameRule<Integer>) rule, value instanceof Number n ? n.intValue() : Integer.parseInt(String.valueOf(value)));
        } else {
            throw new IllegalArgumentException("Unsupported gamerule type " + type.getSimpleName());
        }
    }

    private static Object ruleValue(World world, String key) {
        GameRule<?> rule = Registry.GAME_RULE.get(NamespacedKey.minecraft(key));
        return rule == null ? null : world.getGameRuleValue(rule);
    }
}
