package ro.nibiru.courier;

import io.papermc.paper.datacomponent.item.ResolvableProfile;
import net.kyori.adventure.key.Key;
import org.bukkit.entity.Mannequin;
import org.bukkit.profile.PlayerTextures;

import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;

/** The cast of the resort, from the server pack: the same skins and arm widths as NibiruEvents (docs/ZONE-LIFE.md). */
final class Skins {

    private static final Set<String> SLIM = Set.of("staff_2", "waiter_2", "bartender_1", "dj_1", "artist_2", "parent_2", "teen_2",
            "teen_4", "kid_2", "bulbuc", "ladita", "opa");

    private Skins() {
    }

    static void wear(Mannequin npc, String skin) {
        String texture = "nibiru:entity/npc/" + skin;
        npc.setProfile(ResolvableProfile.resolvableProfile()
                .uuid(UUID.nameUUIDFromBytes(("nibiru-npc:" + texture).getBytes(StandardCharsets.UTF_8)))
                .skinPatch(p -> p.body(Key.key(texture))
                        .model(SLIM.contains(skin) ? PlayerTextures.SkinModel.SLIM : PlayerTextures.SkinModel.CLASSIC))
                .build());
        var parts = npc.getSkinParts();
        parts.setHatsEnabled(true);
        npc.setSkinParts(parts);
    }
}
