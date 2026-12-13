package ro.nibiru.circus;

import io.papermc.paper.datacomponent.item.ResolvableProfile;
import net.kyori.adventure.key.Key;
import org.bukkit.Location;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.profile.PlayerTextures;
import org.bukkit.util.Vector;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/** The people of the Big Top: the ringmaster, the two vendors, the audience and the winner on the podium. */
final class Cast {

    /** The cast's skins with thin arms, as in NibiruEvents (docs/ZONE-LIFE.md). */
    private static final Set<String> SLIM = Set.of("staff_2", "waiter_2", "bartender_1", "dj_1", "artist_2", "parent_2", "teen_2", "teen_4", "kid_2");

    private final class Person {
        final String name, skin;
        final Location at;
        final Consumer<Player> click;
        Mannequin body;
        TextDisplay bubble;
        double quietAt;

        Person(String name, String skin, Location at, Consumer<Player> click) {
            this.name = name;
            this.skin = skin;
            this.at = at;
            this.click = click;
        }
    }

    private final Stage stage;
    private final Map<String, Person> people = new LinkedHashMap<>();
    private final List<String> audience = new ArrayList<>();
    private Mannequin winner;

    Cast(Stage stage) {
        this.stage = stage;
    }

    void add(String id, String name, String skin, Location at, Consumer<Player> click) {
        people.put(id, new Person(name, skin, at, click));
    }

    void audience(String id, String skin, Location at) {
        add(id, "", skin, at, null);
        audience.add(id);
    }

    void show() {
        for (Person p : people.values()) {
            if (p.body != null && p.body.isValid()) continue;
            p.body = body(p.at, p.name, profile(p.skin));
            if (p.click != null) stage.box(p.at, .9f, 1.9f, p.click);
        }
    }

    private Mannequin body(Location at, String name, ResolvableProfile profile) {
        return stage.spawn(at, Mannequin.class, m -> {
            m.setProfile(profile);
            m.setDescription(null);
            if (!name.isEmpty()) {
                m.customName(Text.mm("<#ffd166>" + Text.esc(name) + "</#ffd166>"));
                m.setCustomNameVisible(true);
            }
            m.setInvulnerable(true);
            m.setSilent(true);
            m.setCollidable(false);
            m.setImmovable(true);
            m.setGravity(false);
            m.setRemoveWhenFarAway(false);
            var parts = m.getSkinParts();
            parts.setHatsEnabled(true);
            m.setSkinParts(parts);
        });
    }

    private static ResolvableProfile profile(String skin) {
        String texture = "nibiru:entity/npc/" + skin;
        return ResolvableProfile.resolvableProfile()
                .uuid(UUID.nameUUIDFromBytes(("nibiru-npc:" + texture).getBytes(StandardCharsets.UTF_8)))
                .skinPatch(p -> p.body(Key.key(texture))
                        .model(SLIM.contains(skin) ? PlayerTextures.SkinModel.SLIM : PlayerTextures.SkinModel.CLASSIC))
                .build();
    }

    /** Puts today's best player on the podium, with their own skin. */
    void winner(Location at, UUID id, String name) {
        stage.remove(winner);
        winner = id == null ? null : body(at, "", ResolvableProfile.resolvableProfile().uuid(id).name(name).build());
    }

    void hide() {
        for (Person p : people.values()) {
            p.body = null;
            p.bubble = null;
        }
        winner = null;
    }

    /** A line in a bubble over the head, for four seconds. */
    void say(String id, String line) {
        Person p = people.get(id);
        if (p == null || p.body == null) return;
        stage.remove(p.bubble);
        p.bubble = stage.sign(p.at.clone().add(0, p.name.isEmpty() ? 2.2 : 2.6, 0), "<white>" + Text.esc(line) + "</white>", .75f);
        p.bubble.setLineWidth(150);
        p.quietAt = stage.now() + 4;
        p.body.swingMainHand();
    }

    /** Arms up, with a shout now and then; a miss makes them shake their heads. */
    void cheer(boolean happy) {
        var random = ThreadLocalRandom.current();
        for (String id : audience) {
            Person p = people.get(id);
            for (int i = 0; i < 5; i++) {
                int n = i;
                stage.later(i * 5 + random.nextInt(4), () -> {
                    if (p.body == null || !p.body.isValid()) return;
                    if (!happy) p.body.setRotation(p.at.getYaw() + (n == 4 ? 0 : n % 2 == 0 ? 20 : -20), 12);
                    else {
                        if (n % 2 == 0) p.body.swingMainHand();
                        else p.body.swingOffHand();
                        p.body.teleport(p.at.clone().add(0, n % 2 == 0 ? .35 : 0, 0));
                    }
                });
            }
            stage.later(30, () -> {
                if (p.body != null && p.body.isValid()) p.body.teleport(p.at);
            });
        }
        String[] lines = happy ? new String[]{"Bravo!", "Inca o data!", "Uraaa!", "Asa da!"} : new String[]{"Aoleu!", "Vai de mine...", "Data viitoare!"};
        say(audience.get(random.nextInt(audience.size())), lines[random.nextInt(lines.length)]);
    }

    /** Twice a second: bubbles go away, heads follow the act or the closest visitor. */
    void tick(Location act) {
        double now = stage.now();
        for (Person p : people.values()) {
            if (p.body == null || !p.body.isValid()) continue;
            if (p.bubble != null && now > p.quietAt) {
                stage.remove(p.bubble);
                p.bubble = null;
            }
            Location look = act != null ? act : stage.near(p.at, 7).stream().map(Player::getEyeLocation)
                    .min(java.util.Comparator.comparingDouble(l -> l.distanceSquared(p.at))).orElse(null);
            float yaw = p.at.getYaw(), pitch = 0;
            if (look != null) {
                Location l = p.at.clone().setDirection(look.toVector().subtract(p.at.toVector().add(new Vector(0, 1.62, 0))));
                yaw = l.getYaw();
                pitch = Math.clamp(l.getPitch(), -60f, 30f);
            }
            p.body.setRotation(yaw, pitch);
        }
    }
}
