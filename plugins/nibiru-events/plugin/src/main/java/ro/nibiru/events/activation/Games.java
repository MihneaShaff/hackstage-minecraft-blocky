package ro.nibiru.events.activation;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import ro.nibiru.events.life.LifeService;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/**
 * The five activation mini-games. Each is short (under a minute), readable by people watching, and scored from 0 to 1.
 * Parameters and examples: docs/ACTIVATIONS.md.
 */
final class Games {

    private Games() {
    }

    static Game create(String type, ActivationService service, Activation a, Player player, Location base) {
        return switch (type) {
            case "clicker" -> new Clicker(service, a, player, base);
            case "reaction" -> new Reaction(service, a, player, base);
            case "memory" -> new Memory(service, a, player, base);
            case "safe" -> new Safe(service, a, player, base);
            case "catch" -> new Catch(service, a, player, base);
            case "conveyor" -> new Signature.Conveyor(service, a, player, base);
            case "vault" -> new Signature.Vault(service, a, player, base);
            case "dispatch" -> new Signature.Dispatch(service, a, player, base);
            case "stack" -> new Signature.Stack(service, a, player, base);
            case "studio" -> new Signature.Studio(service, a, player, base);
            default -> null;
        };
    }

    static final List<String> TYPES = List.of("conveyor", "vault", "dispatch", "stack", "studio",
            "clicker", "reaction", "memory", "safe", "catch");

    private static ItemStack stack(String spec, Material fallback) {
        return LifeService.item(spec).orElse(new ItemStack(fallback));
    }

    // ------------------------------------------------------------------ clicker: shake the bottle

    /** Click the stand {@code clicks} times within {@code time} seconds after a 3-2-1 countdown. */
    static final class Clicker extends Game {
        private final int target;
        private final double time;
        private int clicks;
        private TextDisplay counter;
        private ItemDisplay prop;

        Clicker(ActivationService s, Activation a, Player p, Location b) {
            super(s, a, p, b);
            target = Math.max(1, a.integer("clicks", 20));
            time = a.seconds("time", 8);
        }

        @Override
        void begin() {
            counter = label(at(0, 2.6, 0), "<yellow><b>3</b></yellow>", 2f);
            prop = item(at(0, 1.2, 0.6), stack(activation.string("game-item", activation.prop()), Material.HONEY_BOTTLE), 1.4f);
            sound("minecraft:block.note_block.pling", 0.8f);
        }

        @Override
        void tick() {
            double t = seconds();
            if (t < 3) {
                String n = String.valueOf(3 - (int) t);
                counter.text(Text.mm("<yellow><b>" + n + "</b></yellow>"));
                return;
            }
            double left = time - (t - 3);
            counter.text(Text.mm("<white><b>" + clicks + "</b>/" + target + "</white> <gray>" + String.format("%.1f", Math.max(0, left)) + "s</gray>"));
            actionbar(activation.string("verb", "AGITA!") + " " + bar(clicks, target, 20));
            if (left <= 0) {
                end(0.3 * clicks / target, clicks + "/" + target);
            }
        }

        @Override
        void click(String which, boolean left) {
            if (seconds() < 3 || over) {
                return;
            }
            clicks++;
            prop.setInterpolationDelay(0);
            prop.setTransformation(tilted(1.4f, clicks % 2 == 0 ? 18 : -18));
            sound("minecraft:block.bubble_column.bubble_pop", 0.8f + clicks * 0.03f);
            if (clicks >= target) {
                geyser();
                end(1, clicks + "/" + target);
            }
        }

        private void geyser() {
            Color color = service.brandColor(activation.brand());
            Location bottom = at(0, 1.5, 0.6);
            for (Player p : Props.playersNear(bottom, 40)) {
                for (int i = 0; i < 12; i++) {
                    Location l = bottom.clone().add(0, i * 0.5, 0);
                    p.spawnParticle(Particle.DUST, l, 10, 0.15, 0.2, 0.15, 0, new Particle.DustOptions(color, 1.6f));
                    p.spawnParticle(Particle.BUBBLE_POP, l, 4, 0.2, 0.2, 0.2, 0.05);
                }
                p.spawnParticle(Particle.SPLASH, bottom.clone().add(0, 6, 0), 80, 1, 0.5, 1, 0.3);
            }
            sound("minecraft:entity.generic.splash", 1.2f);
        }
    }

    // ------------------------------------------------------------------ reaction: flash photo

    /** {@code rounds} rounds: wait for the flash, click within {@code window} seconds. Clicking early loses the round. */
    static final class Reaction extends Game {
        private final int rounds;
        private final double window;
        private int round;
        private int hits;
        private double flashAt;
        private boolean flashing;
        private boolean answered;
        private TextDisplay screen;

        Reaction(ActivationService s, Activation a, Player p, Location b) {
            super(s, a, p, b);
            rounds = Math.max(1, a.integer("rounds", 5));
            window = a.seconds("window", 0.8);
        }

        @Override
        void begin() {
            screen = label(at(0, 2.2, 0.2), "<gray>Pregateste-te...</gray>", 2.4f);
            nextRound();
        }

        private void nextRound() {
            round++;
            flashing = false;
            answered = false;
            flashAt = seconds() + ThreadLocalRandom.current().nextDouble(1.5, 3.5);
            screen.setBackgroundColor(Color.fromARGB(200, 18, 10, 31));
            screen.text(Text.mm("<gray>Runda " + round + "/" + rounds + "\nPregateste-te...</gray>"));
        }

        @Override
        void tick() {
            double t = seconds();
            if (!flashing && t >= flashAt) {
                flashing = true;
                screen.setBackgroundColor(Color.fromARGB(255, 255, 255, 255));
                screen.text(Text.mm("<black><b>" + activation.string("cue", "ACUM!") + "</b></black>"));
                sound("minecraft:block.note_block.hat", 2f);
            }
            if (flashing && !answered && t > flashAt + window) {
                answered = true;
                screen.setBackgroundColor(Color.fromARGB(200, 120, 20, 20));
                screen.text(Text.mm("<white>Prea tarziu</white>"));
                after(t);
            }
            if (answered && t >= pause) {
                if (round >= rounds) {
                    end(hits / (double) rounds, hits + "/" + rounds);
                } else {
                    nextRound();
                }
            }
        }

        private double pause;

        private void after(double t) {
            pause = t + 1.2;
        }

        @Override
        void click(String which, boolean left) {
            if (answered || over) {
                return;
            }
            double t = seconds();
            answered = true;
            if (!flashing) {
                screen.text(Text.mm("<red>Prea devreme!</red>"));
                sound("minecraft:entity.villager.no", 1f);
            } else {
                hits++;
                int ms = (int) ((t - flashAt) * 1000);
                screen.setBackgroundColor(Color.fromARGB(200, 20, 110, 40));
                screen.text(Text.mm("<white><b>Click!</b> " + ms + " ms</white>"));
                sound("minecraft:entity.experience_orb.pickup", 1.4f);
            }
            after(t);
        }
    }

    // ------------------------------------------------------------------ memory: the shopping list

    /** Products light up in order; the player repeats the order. Each round adds one product. */
    static final class Memory extends Game {
        private final List<ItemDisplay> shelf = new ArrayList<>();
        private final List<Integer> list = new ArrayList<>();
        private final int start;
        private final int max;
        private TextDisplay header;
        private int position;
        private boolean showing;
        private double showStarted;
        private int completed;

        Memory(ActivationService s, Activation a, Player p, Location b) {
            super(s, a, p, b);
            start = Math.max(2, a.integer("start", 3));
            max = Math.max(start, a.integer("max", 6));
        }

        @Override
        void begin() {
            List<String> products = activation.strings("products");
            if (products.isEmpty()) {
                products = List.of("minecraft:apple", "minecraft:bread", "minecraft:carrot", "minecraft:milk_bucket",
                        "minecraft:cookie", "minecraft:melon_slice");
            }
            List<double[]> slots = activation.offsets("slots");
            for (int i = 0; i < products.size(); i++) {
                double[] off = i < slots.size() ? slots.get(i) : new double[]{(i - (products.size() - 1) / 2.0) * 1.1, 1.2, 1.2};
                Location at = at(off);
                shelf.add(item(at, stack(products.get(i), Material.APPLE), 0.7f));
                button("slot-" + i, at.clone().subtract(0, 0.35, 0), 0.8f, 0.8f);
            }
            header = label(at(0, 2.8, 1.2), "<yellow>Tine minte lista!</yellow>", 1.6f);
            for (int i = 0; i < start; i++) {
                list.add(ThreadLocalRandom.current().nextInt(shelf.size()));
            }
            show();
        }

        private void show() {
            showing = true;
            showStarted = seconds();
            position = 0;
            header.text(Text.mm("<yellow>Tine minte lista! (" + list.size() + ")</yellow>"));
        }

        @Override
        void tick() {
            if (!showing) {
                return;
            }
            double t = seconds() - showStarted - 1;
            int step = (int) Math.floor(t / 0.9);
            for (int i = 0; i < shelf.size(); i++) {
                boolean lit = t >= 0 && step < list.size() && list.get(step) == i && (t % 0.9) < 0.6;
                ItemDisplay d = shelf.get(i);
                d.setGlowing(lit);
                d.setTransformation(scaled(lit ? 1.0f : 0.7f));
            }
            if (t >= 0 && (t % 0.9) < 0.1 && step < list.size()) {
                sound("minecraft:block.note_block.bell", 0.6f + list.get(step) * 0.15f);
            }
            if (step >= list.size()) {
                showing = false;
                shelf.forEach(d -> d.setGlowing(false));
                header.text(Text.mm("<aqua>Acum tu: in aceeasi ordine</aqua>"));
            }
        }

        @Override
        void click(String which, boolean left) {
            if (showing || over || !which.startsWith("slot-")) {
                return;
            }
            int slot = Integer.parseInt(which.substring(5));
            ItemDisplay d = shelf.get(slot);
            d.setTransformation(scaled(0.95f));
            if (list.get(position) != slot) {
                sound("minecraft:entity.villager.no", 1f);
                end(completed / (double) (max - start + 1), "lista de " + list.size() + " gresita");
                return;
            }
            sound("minecraft:block.note_block.bell", 0.6f + slot * 0.15f);
            position++;
            if (position >= list.size()) {
                completed++;
                if (list.size() >= max) {
                    end(1, "toate listele");
                    return;
                }
                list.add(ThreadLocalRandom.current().nextInt(shelf.size()));
                sound("minecraft:entity.experience_orb.pickup", 1.2f);
                show();
            }
        }
    }

    // ------------------------------------------------------------------ safe: crack the code

    /** Three dials (right click +1, left click -1) and a handle; each try says higher, lower or right per digit. */
    static final class Safe extends Game {
        private final int[] code = new int[3];
        private final int[] dial = new int[3];
        private final TextDisplay[] digits = new TextDisplay[3];
        private final TextDisplay[] hints = new TextDisplay[3];
        private final int attempts;
        private final double time;
        private int tries;

        Safe(ActivationService s, Activation a, Player p, Location b) {
            super(s, a, p, b);
            attempts = Math.max(1, a.integer("attempts", 6));
            time = a.seconds("time", 90);
        }

        @Override
        void begin() {
            for (int i = 0; i < 3; i++) {
                code[i] = ThreadLocalRandom.current().nextInt(10);
                Location at = at((i - 1) * 0.9, 1.6, 0.2);
                digits[i] = label(at, "<white><b>0</b></white>", 2.4f);
                hints[i] = label(at.clone().add(0, 0.8, 0), "<gray>?</gray>", 1.4f);
                button("dial-" + i, at.clone().subtract(0, 0.2, 0), 0.8f, 0.9f);
            }
            Location handle = at(2.0, 1.4, 0.2);
            label(handle.clone().add(0, 0.5, 0), "<gold><b>DESCHIDE</b></gold>", 1.2f);
            button("open", handle.clone().subtract(0, 0.3, 0), 0.9f, 0.9f);
            actionbar("<gray>Click dreapta +1 · click stanga -1 · apoi DESCHIDE</gray>");
        }

        @Override
        void tick() {
            if (seconds() > time) {
                end(0, "timpul a expirat");
            }
        }

        @Override
        void click(String which, boolean left) {
            if (over) {
                return;
            }
            if (which.startsWith("dial-")) {
                int i = Integer.parseInt(which.substring(5));
                dial[i] = Math.floorMod(dial[i] + (left ? -1 : 1), 10);
                digits[i].text(Text.mm("<white><b>" + dial[i] + "</b></white>"));
                sound("minecraft:block.note_block.basedrum", 1.5f);
                return;
            }
            if (!which.equals("open")) {
                return;
            }
            tries++;
            boolean all = true;
            for (int i = 0; i < 3; i++) {
                if (dial[i] == code[i]) {
                    hints[i].text(Text.mm("<green>✔</green>"));
                } else {
                    all = false;
                    hints[i].text(Text.mm(dial[i] < code[i] ? "<yellow>▲</yellow>" : "<aqua>▼</aqua>"));
                }
            }
            if (all) {
                sound("minecraft:block.iron_door.open", 0.8f);
                sound("minecraft:entity.player.levelup", 1f);
                end(1 - 0.7 * (tries - 1) / Math.max(1, attempts - 1), "cod gasit din " + tries + " incercari");
            } else if (tries >= attempts) {
                sound("minecraft:block.iron_door.close", 0.6f);
                end(0, "codul era " + code[0] + code[1] + code[2]);
            } else {
                sound("minecraft:block.chain.place", 1f);
                actionbar("<gray>Incercari ramase: <white>" + (attempts - tries) + "</white></gray>");
            }
        }
    }

    // ------------------------------------------------------------------ catch: flash deals

    /** Packages pop up on spots for a moment; click them before they vanish. Gold ones count triple. */
    static final class Catch extends Game {
        private final List<Location> spots = new ArrayList<>();
        private final ItemDisplay[] packages;
        private final double[] until;
        private final boolean[] gold;
        private final double time;
        private final double life;
        private final int goal;
        private double nextPop = 1;
        private int score;
        private TextDisplay header;

        Catch(ActivationService s, Activation a, Player p, Location b) {
            super(s, a, p, b);
            List<double[]> offs = a.offsets("spots");
            if (offs.isEmpty()) {
                offs = List.of(new double[]{-2, 1, 2}, new double[]{0, 1, 2}, new double[]{2, 1, 2},
                        new double[]{-2, 2.2, 2}, new double[]{0, 2.2, 2}, new double[]{2, 2.2, 2});
            }
            offs.forEach(o -> spots.add(at(o)));
            packages = new ItemDisplay[spots.size()];
            until = new double[spots.size()];
            gold = new boolean[spots.size()];
            time = a.seconds("time", 20);
            life = a.seconds("window", 1.2);
            goal = Math.max(1, a.integer("goal", 12));
        }

        @Override
        void begin() {
            for (int i = 0; i < spots.size(); i++) {
                button("spot-" + i, spots.get(i).clone().subtract(0, 0.4, 0), 0.9f, 0.9f);
            }
            header = label(at(0, 3.4, 2), "<yellow>Prinde ofertele!</yellow>", 1.6f);
        }

        @Override
        void tick() {
            double t = seconds();
            for (int i = 0; i < packages.length; i++) {
                if (packages[i] != null && t > until[i]) {
                    remove(packages[i]);
                    packages[i] = null;
                }
            }
            if (t >= nextPop && t < time) {
                int i = ThreadLocalRandom.current().nextInt(spots.size());
                if (packages[i] == null) {
                    gold[i] = ThreadLocalRandom.current().nextDouble() < 0.15;
                    packages[i] = item(spots.get(i), new ItemStack(gold[i] ? Material.GOLD_BLOCK : Material.BARREL), 0.6f);
                    packages[i].setGlowing(gold[i]);
                    until[i] = t + life;
                }
                nextPop = t + Math.max(0.35, 0.9 - t / time * 0.5);
            }
            header.text(Text.mm("<yellow>Prinse: <white>" + score + "</white>/" + goal + "</yellow> <gray>"
                    + String.format("%.0f", Math.max(0, time - t)) + "s</gray>"));
            if (t >= time) {
                end(score / (double) goal, score + " oferte");
            }
        }

        @Override
        void click(String which, boolean left) {
            if (over || !which.startsWith("spot-")) {
                return;
            }
            int i = Integer.parseInt(which.substring(5));
            if (packages[i] == null) {
                return;
            }
            score += gold[i] ? 3 : 1;
            sound(gold[i] ? "minecraft:entity.player.levelup" : "minecraft:entity.item.pickup", 1.3f);
            remove(packages[i]);
            packages[i] = null;
        }
    }
}
