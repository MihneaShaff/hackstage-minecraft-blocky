package ro.nibiru.food;

import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Something that stands around: the BetterModel model if the server has it, else a plain item. */
final class Prop {

    interface Model {
        void loop(String animation);

        void move(Location to);

        void view(Player p, boolean show);

        boolean closed();

        void close();
    }

    /** Size of the model, and how the item looks while there is no model: size, height above the spot, and if it always faces the viewer. */
    record Shape(double model, double width, double height, double lift, boolean faces) {}

    private final FoodModule m;
    private final Model model;
    private final ItemDisplay item;
    private final double lift;
    private Location at;

    private Prop(FoodModule m, Model model, ItemDisplay item, double lift, Location at) {
        this.m = m;
        this.model = model;
        this.item = item;
        this.lift = lift;
        this.at = at.clone();
    }

    /** Null only when there is no model and no item to show instead. */
    static Prop at(FoodModule m, String id, ItemStack instead, Shape shape, Location at) {
        Model model = m.model(id, at, shape == null ? 1 : shape.model);
        if (model != null) {
            var prop = new Prop(m, model, null, 0, at);
            prop.refresh();
            return prop;
        }
        if (instead == null) return null;
        var item = at.getWorld().spawn(at.clone().add(0, shape.lift, 0), ItemDisplay.class, d -> {
            m.tag(d);
            d.setItemStack(instead);
            d.setBillboard(shape.faces ? Display.Billboard.VERTICAL : Display.Billboard.FIXED);
            var t = d.getTransformation();
            t.getScale().set((float) shape.width, (float) shape.height, (float) shape.width);
            d.setTransformation(t);
            d.setTeleportDuration(2);
            d.setViewRange(.5f);
        });
        return new Prop(m, null, item, shape.lift, at);
    }

    boolean modelled() {
        return model != null;
    }

    void move(Location to) {
        at = to.clone();
        if (model != null) model.move(to);
        else item.teleport(to.clone().add(0, lift, 0));
    }

    void blink(boolean on) {
        if (model != null) model.loop(on ? "blink" : "idle");
        else {
            item.setGlowColorOverride(org.bukkit.Color.fromRGB(0x25d6c8));
            item.setGlowing(on);
        }
    }

    boolean gone() {
        return model != null ? model.closed() : !item.isValid();
    }

    /** Models are packets: show them to whoever came near. Items do that by themselves. */
    void refresh() {
        if (model == null) return;
        for (Player p : at.getWorld().getPlayers()) model.view(p, p.getLocation().distanceSquared(at) < 48 * 48);
    }

    void leave(Player p) {
        if (model != null) model.view(p, false);
    }

    void remove() {
        if (model != null) model.close();
        else item.remove();
    }
}
