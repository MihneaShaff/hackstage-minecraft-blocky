package ro.nibiru.circus;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

/** The models of the layouts. Each one exists only for the players near it, its animation too. */
final class Scene {

    /** A click box is only there for somebody this close. */
    private static final double CLICK = 14;

    final class Prop {
        final String id;
        final Location at;
        private final double radius;
        private final Set<Player> viewers = new HashSet<>();
        private final List<Runnable> whenMade = new ArrayList<>();
        private Visual model;
        private Interaction box;
        private float width, height;
        private BiConsumer<Player, Prop> click;
        private double hop;

        private Prop(String id, Location at, double radius) {
            this.id = id;
            this.at = at;
            this.radius = radius;
        }

        /** Null while nobody is near, or without BetterModel. */
        Visual model() {
            return model;
        }

        Prop clickable(float width, float height, BiConsumer<Player, Prop> click) {
            this.width = width;
            this.height = height;
            this.click = click;
            return this;
        }

        /** Runs every time the model is made again. */
        void onMade(Runnable task) {
            whenMade.add(task);
        }

        /** A little jump. */
        void hop() {
            if (hop == 0) hop = stage.now();
        }

        private void scan() {
            double out = radius + 8;
            viewers.removeIf(p -> {
                boolean gone = !p.isOnline() || p.getWorld() != stage.world || p.getLocation().distanceSquared(at) > out * out;
                if (gone && model != null && p.isOnline()) model.hide(p);
                return gone;
            });
            List<Player> fresh = new ArrayList<>();
            for (Player p : stage.near(at, radius)) if (viewers.add(p)) fresh.add(p);
            if (viewers.isEmpty()) {
                close();
                return;
            }
            if (model == null) {
                model = make(id, at);
                if (model != null) {
                    viewers.forEach(model::show);
                    whenMade.forEach(Runnable::run);
                }
            } else fresh.forEach(model::show);
            if (click == null) return;
            boolean close = viewers.stream().anyMatch(p -> p.getLocation().distanceSquared(at) < CLICK * CLICK);
            if (close && (box == null || !box.isValid())) {
                stage.remove(box);
                box = stage.box(at, width, height, p -> click.accept(p, this));
            } else if (!close && box != null) {
                stage.remove(box);
                box = null;
            }
        }

        private void tick(double now) {
            if (hop == 0) return;
            double t = (now - hop) / .45;
            if (t >= 1) hop = 0;
            if (model != null) model.move(t >= 1 ? at : at.clone().add(0, .55 * 4 * t * (1 - t), 0));
        }

        private void forget(Player p) {
            if (viewers.remove(p) && model != null) model.hide(p);
        }

        private void close() {
            if (model != null) model.close();
            stage.remove(box);
            model = null;
            box = null;
            hop = 0;
            viewers.clear();
        }
    }

    private final Stage stage;
    final List<Prop> props = new ArrayList<>();
    private final Set<String> unknown = new HashSet<>();
    private boolean models = Bukkit.getPluginManager().isPluginEnabled("BetterModel");

    Scene(Stage stage) {
        this.stage = stage;
    }

    Prop add(Layout.Model m, double radius) {
        Location at = stage.at(m.at()[0], m.at()[1], m.at()[2]);
        at.setYaw((float) m.yaw());
        Prop p = new Prop(m.id(), at, radius);
        props.add(p);
        return p;
    }

    private Visual make(String id, Location at) {
        if (!models || unknown.contains(id)) return null;
        try {
            Visual v = Models.create(id, at);
            // While BetterModel is still loading it knows no models at all. That is not a missing file.
            if (v == null && !Models.ids().isEmpty() && unknown.add(id))
                stage.plugin.getLogger().warning("BetterModel has no model " + id + ": copy models/circus and models/decor");
            return v;
        } catch (LinkageError | RuntimeException e) {
            models = false;
            stage.plugin.getLogger().warning("BetterModel: " + e);
            return null;
        }
    }

    void scan() {
        for (Prop p : props) p.scan();
    }

    void tick(double now) {
        for (Prop p : props) p.tick(now);
    }

    /** A client drops every model when it changes world or respawns, so the next scan shows them again. */
    void forget(Player player) {
        for (Prop p : props) p.forget(player);
    }

    /** After BetterModel loaded its models again. */
    void refresh() {
        unknown.clear();
        for (Prop p : props) p.close();
    }

    void close() {
        for (Prop p : props) p.close();
        props.clear();
    }
}
