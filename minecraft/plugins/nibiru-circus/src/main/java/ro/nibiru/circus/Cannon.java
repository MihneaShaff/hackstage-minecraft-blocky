package ro.nibiru.circus;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.joml.Quaternionf;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** The human cannon: climb in, aim by looking, hold SPACE (or click twice) for the power, drum roll, three hoops, net. */
final class Cannon implements Game {

    private enum Step {AIM, CHARGE, DRUM, FLY, DOWN}

    static final int DAILY = 30;
    private static final double DRUM = 2.4, PATIENCE = 40, DOWN = 2.2;
    /** The hips of a seated rider are this far under the middle of the body. */
    private static final double HIPS = -.35;

    private final Stage stage;
    private final Cast cast;
    private final Purse purse;
    private final DayRecord record;
    private final Scene.Prop model;
    private final Flight.Field field;
    private final Location entry;
    /** The seat in the barrel: along it and across it, from the pivot. */
    private final double along, across;

    private volatile double yaw = Flight.NORTH, elevation = Flight.REST;
    private Seat seat;
    private Step step;
    private double since, power;
    private boolean held;
    private int drums, count, seen, ticks;
    private Flight flight;

    Cannon(Stage stage, Cast cast, Purse purse, DayRecord record, Scene.Prop model, Layout layout) {
        this.stage = stage;
        this.cast = cast;
        this.purse = purse;
        this.record = record;
        this.model = model;
        this.field = Flight.Field.of(layout);
        this.entry = stage.at(layout.point("cannon.entry"));
        double[] s = layout.point("cannon.seat");
        double up = s[1] - field.pivot().y(), out = field.pivot().z() - s[2], r = Math.sqrt(.5);
        // The layout's seat leaves the eyes behind the lip in first person: the rider sits 0.7 further out.
        along = (up + out) * r + .7;
        across = (up - out) * r;
        // BetterModel turns the model half around, so the pitch axis points the other way.
        model.onMade(() -> {
            model.model().turn("circus_cannon_yaw", () -> new Quaternionf().rotateY((float) Math.toRadians(Flight.NORTH - yaw)));
            model.model().turn("circus_cannon_pitch", () -> new Quaternionf().rotateX((float) Math.toRadians(Flight.REST - elevation)));
        });
    }

    @Override
    public Player player() {
        return seat == null ? null : seat.rider;
    }

    /** Somebody clicked on the cannon. */
    void board(Player p) {
        if (seat != null) {
            if (seat.rider != p) Text.bar(p, "<gold>Tunul e ocupat. Ia-ti popcorn si uita-te!</gold>");
            return;
        }
        Location at = place();
        at.setYaw((float) Flight.NORTH);
        at.setPitch(-10);
        seat = Seat.sit(stage, p, at);
        if (seat == null) return;
        held = false;
        go(Step.AIM);
        Text.title(p, "", "<#ffd166>Uita-te spre cercuri ca sa tintesti</#ffd166>", 2500);
        say("Doamnelor si domnilor, " + p.getName() + " a intrat in tun!", "Un voluntar! Adica o victima. Adica un voluntar!",
                "Casca avem, curaj aduci tu!");
        stage.sound(at, 40, "entity.item_frame.add_item", 1, .6f);
    }

    /** The barrel's seat for the current aim. */
    private Location place() {
        var d = Flight.direction(yaw, elevation);
        var n = Flight.direction(yaw, elevation + 90);
        var p = field.pivot().plus(d, along).plus(n, across);
        return stage.at(p.x(), p.y() + HIPS, p.z());
    }

    private void go(Step next) {
        step = next;
        since = stage.now();
        drums = count = seen = 0;
    }

    @Override
    public boolean locked() {
        return step == Step.FLY || step == Step.DOWN;
    }

    @Override
    public void click() {
        double t = stage.now() - since;
        if (step == Step.AIM && t > .6) go(Step.CHARGE);
        else if (step == Step.CHARGE && t > .25 && !held) fire(t);
    }

    @Override
    public void space(boolean down) {
        double t = stage.now() - since;
        if (down && step == Step.AIM && t > .3) {
            held = true;
            go(Step.CHARGE);
        } else if (!down && step == Step.CHARGE && held) {
            held = false;
            fire(t);
        }
    }

    private void fire(double t) {
        power = Flight.charge(t);
        go(Step.DRUM);
        say("Liniste, va rog! Tobele!", "Nu incercati asta acasa. Nici aici.", "Trei, doi, unu... unde e chibritul?");
    }

    @Override
    public void tick(double now) {
        if (seat == null) {
            yaw += (Flight.NORTH - yaw) * .1;
            elevation += (Flight.REST - elevation) * .1;
            return;
        }
        if (!seat.holds()) {
            end(entry);
            return;
        }
        ticks++;
        double t = now - since;
        Player p = seat.rider;
        switch (step) {
            case AIM -> {
                aim(p);
                if (ticks % 10 == 0) Text.bar(p, "<white>Tine apasat <b><#ffd166>SPACE</#ffd166></b> si da-i drumul, sau click stanga de doua ori</white> <gray>· SHIFT iesi</gray>");
                if (t > PATIENCE) {
                    end(entry);
                    say("Urmatorul curajos, va rog!");
                }
            }
            case CHARGE -> {
                aim(p);
                power = Flight.charge(t);
                Text.bar(p, meter(power));
                if (ticks % 3 == 0) p.playSound(p, "minecraft:block.note_block.bit", .4f, (float) (.6 + power * 1.2));
                if (t > 12) fire(t);
            }
            case DRUM -> drum(p, t);
            case FLY -> fly(p, t);
            case DOWN -> down(t);
        }
    }

    private void aim(Player p) {
        yaw += (Flight.aimYaw(p.getYaw()) - yaw) * .35;
        elevation += (Flight.aimElevation(p.getPitch()) - elevation) * .35;
        Location at = place();
        seat.move(at.getX(), at.getY(), at.getZ());
        if (ticks % 4 != 0) return;
        // The first half of a perfect shot, only for the one who aims.
        var dots = new Flight(field, yaw, elevation, Flight.PERFECT);
        for (double s = .1; s < Flight.SECONDS * .55; s += .07) {
            var d = dots.at(s);
            p.spawnParticle(Particle.DUST, d.x(), d.y(), d.z(), 1, 0, 0, 0, 0, new Particle.DustOptions(Color.fromRGB(0xffd166), .8f));
        }
    }

    private static String meter(double power) {
        int cells = 30, at = (int) Math.min(cells - 1, power * cells);
        StringBuilder s = new StringBuilder("<white><b>PUTERE</b></white> ");
        for (int i = 0; i < cells; i++) {
            double off = Math.abs((i + .5) / cells - Flight.PERFECT);
            s.append(i == at ? "<white>█" : off < .06 ? "<#7dff7a>▌" : off < .13 ? "<#ffd166>▌" : "<#8a3b6b>▌");
        }
        return s.toString();
    }

    private void drum(Player p, double t) {
        // A roll that gets faster and louder.
        double share = Math.min(1, t / DRUM);
        int beats = (int) (share * (12 + 24 * share));
        if (beats > drums) {
            drums = beats;
            stage.sound(p.getLocation(), 40, "block.note_block.snare", (float) (.3 + .6 * share), 1 + beats % 2 * .12f);
        }
        int n = 3 - (int) (t / (DRUM / 3));
        if (n != count && n > 0) {
            count = n;
            Text.title(p, "<b><#ff4fd8>" + n + "</#ff4fd8></b>", "", 700);
        }
        if (t < DRUM) return;
        flight = new Flight(field, yaw, elevation, power);
        Location mouth = location(flight.at(0));
        if (model.model() != null) model.model().play("fire");
        stage.sound(mouth, 48, "entity.generic.explode", .9f, 1.3f);
        stage.sound(mouth, 48, "entity.firework_rocket.launch", 1, .7f);
        stage.particle(mouth, Particle.POOF, 30, .5, .12);
        stage.particle(mouth, Particle.FIREWORK, 25, .3, .18);
        Text.title(p, "<b><#ffd166>BUM!</#ffd166></b>", "", 500);
        go(Step.FLY);
    }

    private Location location(Flight.Point p) {
        return stage.at(p.x(), p.y(), p.z());
    }

    private void fly(Player p, double t) {
        var at = flight.at(t);
        seat.move(at.x(), at.y() + HIPS, at.z());
        Location here = location(at);
        // The trail stays behind the rider, and out of the rider's own camera.
        var back = flight.at(Math.max(0, t - .12));
        Location trail = location(back);
        var others = stage.near(here, 40).stream().filter(v -> v != p).toList();
        stage.api.audiences().particle(others, Particle.CLOUD, trail, 2, .12, .12, .12, .01, null);
        stage.api.audiences().particle(others, Particle.END_ROD, trail, 1, .15, .15, .15, .01, null);
        if (ticks % 8 == 0) p.playSound(p, "minecraft:entity.phantom.flap", .5f, 1.5f);
        for (int i = 0; i < 3; i++) {
            if ((seen & 1 << i) != 0 || flight.hoop(i) < 0 || t < flight.hoop(i)) continue;
            seen |= 1 << i;
            stage.sound(here, 40, "block.note_block.bell", 1, 1 + i * .26f);
            stage.sound(here, 40, "block.note_block.chime", .8f, 1.2f + i * .26f);
            stage.particle(here, Particle.FIREWORK, 30, .8, .1);
            Text.title(p, "", "<b><#7dff7a>Cercul " + (i + 1) + "  +" + (i + 1) + "</#7dff7a></b>", 600);
        }
        for (int i = 0; i < flight.bumps().size(); i++) {
            if ((seen & 8 << i) != 0 || t < flight.bumps().get(i)) continue;
            seen |= 8 << i;
            stage.sound(here, 40, "block.wool.hit", 1, .6f);
            stage.sound(here, 40, "entity.slime.squish", 1, .7f);
            stage.particle(here, Particle.POOF, 15, .4, .05);
            Text.title(p, "", "<b><#ff8a5c>POC!</#ff8a5c></b>", 500);
        }
        if (t >= flight.seconds()) land(p);
    }

    private void land(Player p) {
        Location here = location(flight.landing());
        int ring = flight.landingPoints(), total = flight.total();
        boolean net = flight.end() == Flight.End.NET;
        go(Step.DOWN);
        stage.sound(here, 40, net ? "block.slime_block.fall" : "entity.slime.squish", 1, net ? .8f : .6f);
        if (net) {
            stage.sound(here, 40, "block.note_block.banjo", 1, .6f);
            stage.particle(here, Particle.POOF, 12, .7, .04);
        } else {
            // The cartoon landing: a splat, stars around the head, nothing hurts.
            stage.sound(here, 40, "entity.panda.sneeze", .9f, .8f);
            stage.particle(here, Particle.POOF, 25, .5, .1);
            stage.particle(here, Particle.ITEM_SLIME, 20, .5, .1);
        }
        if (ring == 3) stage.particle(here, Particle.TOTEM_OF_UNDYING, 50, .6, .35);
        String where = !net ? "<#ff8a5c>PLEOSC!</#ff8a5c>" : switch (ring) {
            case 3 -> "<#ffd166>DREPT IN MIJLOC!</#ffd166>";
            case 2 -> "<#ff4fd8>In plasa!</#ff4fd8>";
            case 1 -> "<#4fd8ff>Pe margine!</#4fd8ff>";
            default -> "<#ff8a5c>Agatat de plasa!</#ff8a5c>";
        };
        Text.title(p, "<b>" + where + "</b>", "<white>" + total + " din 9</white> <gray>· cercuri " + flight.hoopPoints() + ", aterizare " + ring + "</gray>", 2200);
        boolean best = record.offer(p, total);
        cast.cheer(total >= 4);
        if (total >= 4) stage.sound(here, 40, "entity.player.levelup", .7f, 1.2f);
        if (best) say("Recordul zilei! " + p.getName() + ", " + total + " din 9! Podiumul e al tau!");
        else if (total == 9) say("Perfect! Zici ca te-ai nascut in tun!");
        else if (!net) say("Aterizare de manual! De manual de desene animate.", "Nu-i nimic, podeaua e obisnuita.", "Plasa era mai incolo, campionule!");
        else if (total >= 5) say("Ce zbor! Pescarusii sunt invidiosi!", "Asta da artist! Aplauze!");
        else say("In plasa, deci se pune!", "Mai putin popcorn inainte si iese perfect!");
        purse.pay(p, "cannon", total, DAILY, "Tunul cu oameni");
    }

    /** The net throws the rider up twice, the floor only once and a little. */
    private void down(double t) {
        var at = flight.landing();
        boolean net = flight.end() == Flight.End.NET;
        double y = net ? Math.abs(Math.sin(t * 4.2)) * 1.5 * Math.exp(-1.6 * t) - .3 * Math.exp(-6 * t) : Math.max(0, Math.sin(t * 7)) * .5 * Math.exp(-3 * t) - .45;
        seat.move(at.x(), at.y() + HIPS + y, at.z());
        if (!net && ticks % 5 == 0) stage.particle(stage.at(at.x(), at.y() + 1.1, at.z()), Particle.WAX_OFF, 4, .35, .5);
        if (t >= DOWN) end(net ? stage.at(field.target().x(), field.deck(), field.target().z() + 4.7) : stage.at(at.x(), field.deck(), at.z()));
    }

    private void say(String... lines) {
        cast.say("ringmaster", lines[ThreadLocalRandom.current().nextInt(lines.length)]);
    }

    private void end(Location exit) {
        Seat was = seat;
        seat = null;
        flight = null;
        step = null;
        if (was != null) was.free(exit);
    }

    @Override
    public void stop() {
        boolean flown = locked();
        end(flown ? stage.at(field.target().x(), field.deck(), field.target().z() + 4.7) : entry);
    }

    /** Where the audience looks while somebody is in the cannon. */
    Location act() {
        return seat == null ? null : seat.rider.getLocation();
    }

    static List<String> idle() {
        return List.of("Cine intra in tun? Are si aer conditionat!", "Trei cercuri, o plasa si zero griji!",
                "Maestrul de tun a fost ieri in vacanta. Adica a zburat acolo.", "Nu impingeti, e loc de toata lumea in tun. Pe rand!",
                "Ciocanul, trapezul, popcornul! Totul gratis, mai putin curajul!");
    }
}
