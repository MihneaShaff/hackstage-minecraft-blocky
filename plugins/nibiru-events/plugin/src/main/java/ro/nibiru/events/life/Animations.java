package ro.nibiru.events.life;

import java.util.Locale;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;
import ro.nibiru.events.util.Props;

/**
 * NPC gestures used by scene beats ({@code anim:} in life.yml). Built from what a mannequin can do in vanilla:
 * arm swings, crouching, jumps and turning.
 */
public final class Animations {

    public static final Set<String> NAMES = Set.of("swing", "wave", "jump", "cheer", "clap", "dance", "sneak", "spin",
            "eat", "nod", "bow");

    private Animations() {
    }

    public static void play(Plugin plugin, LivingEntity npc, String name) {
        switch (name.toLowerCase(Locale.ROOT)) {
            case "swing" -> npc.swingMainHand();
            case "wave" -> repeat(plugin, npc, 3, 5, (n, i) -> n.swingOffHand());
            case "jump" -> jump(npc);
            case "cheer" -> {
                jump(npc);
                npc.swingMainHand();
                npc.swingOffHand();
            }
            case "clap" -> repeat(plugin, npc, 4, 4, (n, i) -> {
                if (i % 2 == 0) {
                    n.swingMainHand();
                } else {
                    n.swingOffHand();
                }
            });
            case "dance" -> repeat(plugin, npc, 8, 5, (n, i) -> {
                n.setPose(i % 2 == 0 ? Pose.SNEAKING : Pose.STANDING, true);
                n.setRotation(n.getYaw() + (i % 2 == 0 ? 25 : -25), 0);
                if (i % 2 == 1) {
                    n.swingMainHand();
                }
                if (i == 7) {
                    n.setPose(Pose.STANDING, false);
                }
            });
            case "sneak" -> {
                npc.setPose(Pose.SNEAKING, true);
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (npc.isValid()) {
                        npc.setPose(Pose.STANDING, false);
                    }
                }, 20L);
            }
            case "nod", "bow" -> repeat(plugin, npc, name.equals("bow") ? 2 : 4, 5,
                    (n, i) -> n.setRotation(n.getYaw(), i % 2 == 0 ? (name.equals("bow") ? 50 : 25) : 0));
            case "spin" -> repeat(plugin, npc, 10, 2, (n, i) -> n.setRotation(n.getYaw() + 36, 0));
            case "eat" -> repeat(plugin, npc, 4, 4, (n, i) -> {
                n.swingMainHand();
                ItemStack food = n.getEquipment() == null ? null : n.getEquipment().getItemInMainHand();
                Location mouth = n.getEyeLocation().add(n.getLocation().getDirection().multiply(0.3)).subtract(0, 0.2, 0);
                for (Player p : Props.playersNear(mouth, 20)) {
                    if (food != null && !food.getType().isAir()) {
                        p.spawnParticle(Particle.ITEM, mouth, 4, 0.08, 0.08, 0.08, 0.05, food);
                    }
                    p.playSound(mouth, org.bukkit.Sound.ENTITY_GENERIC_EAT, 0.6f, 1f);
                }
            });
            default -> {
                // unknown gesture: nothing
            }
        }
    }

    private static void jump(LivingEntity npc) {
        if (npc.isOnGround()) {
            npc.setVelocity(new Vector(0, 0.42, 0));
        }
    }

    private interface Step {
        void run(LivingEntity npc, int index);
    }

    private static void repeat(Plugin plugin, LivingEntity npc, int times, long every, Step step) {
        for (int i = 0; i < times; i++) {
            int index = i;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (npc.isValid()) {
                    step.run(npc, index);
                }
            }, i * every);
        }
    }
}
