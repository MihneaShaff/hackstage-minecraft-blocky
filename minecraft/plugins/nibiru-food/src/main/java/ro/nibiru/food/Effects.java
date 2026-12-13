package ro.nibiru.food;

import java.util.List;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** The small, harmless joke after a bite. Others near see and hear it too. */
final class Effects {

    private Effects() {}

    static void play(FoodModule m, Player p, List<Menu.Effect> effects, int bonus) {
        Location mouth = p.getEyeLocation().add(p.getLocation().getDirection().multiply(.4)).subtract(0, .15, 0);
        var near = m.near(mouth, 20);
        for (var e : effects) {
            PotionEffectType potion = switch (e.kind()) {
                case "speed" -> PotionEffectType.SPEED;
                case "jump" -> PotionEffectType.JUMP_BOOST;
                case "glow" -> PotionEffectType.GLOWING;
                case "slowfall" -> PotionEffectType.SLOW_FALLING;
                case "haste" -> PotionEffectType.HASTE;
                case "night" -> PotionEffectType.NIGHT_VISION;
                case "regen" -> PotionEffectType.REGENERATION;
                case "dolphin" -> PotionEffectType.DOLPHINS_GRACE;
                default -> null;
            };
            if (potion != null) {
                p.addPotionEffect(new PotionEffect(potion, 20 * (Math.max(3, e.seconds()) + bonus), 0, true, false, true));
                continue;
            }
            var audiences = m.api().audiences();
            switch (e.kind()) {
                case "burp" -> {
                    near.forEach(v -> v.playSound(mouth, Sound.ENTITY_PLAYER_BURP, .8f, .7f));
                    audiences.particle(near, Particle.CLOUD, mouth, 6, .05, .05, .05, .04, null);
                }
                case "hearts" -> audiences.particle(near, Particle.HEART, mouth.clone().add(0, .5, 0), 5, .4, .2, .4, 0, null);
                case "flames" -> {
                    near.forEach(v -> v.playSound(mouth, Sound.ITEM_FIRECHARGE_USE, .5f, 1.3f));
                    var d = p.getLocation().getDirection();
                    for (int i = 0; i < 14; i++) for (Player v : near)
                        v.spawnParticle(Particle.FLAME, mouth, 0, d.getX() + spread(), d.getY() + spread(), d.getZ() + spread(), .16);
                }
                case "sparkle" -> audiences.particle(near, Particle.END_ROD, mouth, 14, .4, .5, .4, .03, null);
                case "donkey" -> near.forEach(v -> v.playSound(mouth, Sound.ENTITY_DONKEY_AMBIENT, .8f, 1.1f));
                default -> { }
            }
        }
    }

    private static double spread() {
        return (Math.random() - .5) * .35;
    }
}
