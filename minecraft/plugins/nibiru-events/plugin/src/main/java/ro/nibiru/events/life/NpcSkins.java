package ro.nibiru.events.life;

import io.papermc.paper.datacomponent.item.ResolvableProfile;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;
import net.kyori.adventure.key.Key;
import org.bukkit.entity.Mannequin;
import org.bukkit.profile.PlayerTextures;

/** All Paper skin-patch references live behind the optional apply call. Also used by the cinematic crowd and host. */
public final class NpcSkins {
    private static final Set<String> SLIM = Set.of("staff_2", "waiter_2", "bartender_1", "dj_1",
            "artist_2", "parent_2", "teen_2", "teen_4", "kid_2", "bulbuc", "ladita", "opa");
    private static boolean warned;

    public static String choose(String role, String id) {
        int n = id.hashCode();
        return switch (role.toLowerCase(Locale.ROOT).replaceFirst("[-_]?[0-9]+$", "")) {
            case "security", "chef", "lifeguard", "coach", "dj", "bartender" ->
                    role.toLowerCase(Locale.ROOT).replaceFirst("[-_]?[0-9]+$", "") + "_1";
            case "control", "staff", "host", "guide", "barker" -> "staff_" + (1 + Math.floorMod(n, 2));
            case "langos", "waiter" -> "waiter_" + (1 + Math.floorMod(n, 2));
            case "comedian", "artist", "astronomer" -> "artist_" + (1 + Math.floorMod(n, 2));
            case "parent", "family" -> "parent_" + (1 + Math.floorMod(n, 2));
            case "kid" -> "kid_" + (1 + Math.floorMod(n, 2));
            case "promoter", "bulbuc" -> "bulbuc";
            case "banker", "transilvampira" -> "transilvampira";
            case "courier", "emagie" -> "emagie";
            case "cashier", "ladita" -> "ladita";
            case "opa" -> "opa";
            default -> "teen_" + (1 + Math.floorMod(n, 4));
        };
    }

    public static boolean slim(String skin) {
        return SLIM.contains(skin.substring(skin.lastIndexOf('/') + 1));
    }

    public static void apply(Mannequin npc, LifeSpec.Npc spec, Logger log) {
        apply(npc, spec.skin(), spec.slim(), log);
    }

    public static void apply(Mannequin npc, String skin, boolean slim, Logger log) {
        try {
            String texture = skin.contains(":") ? skin : "nibiru:entity/npc/" + skin;
            npc.setProfile(ResolvableProfile.resolvableProfile()
                    .uuid(UUID.nameUUIDFromBytes(("nibiru-npc:" + texture).getBytes(StandardCharsets.UTF_8)))
                    .skinPatch(patch -> patch.body(Key.key(texture))
                            .model(slim ? PlayerTextures.SkinModel.SLIM : PlayerTextures.SkinModel.CLASSIC))
                    .build());
            var parts = npc.getSkinParts();
            parts.setHatsEnabled(true);
            npc.setSkinParts(parts);
        } catch (LinkageError | RuntimeException e) {
            if (!warned) {
                warned = true;
                log.warning("Profil NPC indisponibil, folosesc profilul implicit: " + e);
            }
        }
    }
}
