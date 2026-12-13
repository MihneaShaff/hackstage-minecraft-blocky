package ro.nibiru.skate;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.entity.Player;
import ro.nibiru.core.api.menu.MenuButton;
import ro.nibiru.core.api.menu.MenuCard;
import ro.nibiru.core.api.menu.MenuPage;
import ro.nibiru.core.api.menu.Menus;
import ro.nibiru.core.api.points.PointsBank;
import ro.nibiru.core.api.reward.Reward;
import ro.nibiru.core.api.reward.Rewards;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The counter: full-screen pages through the core's {@link Menus}, paid with {@link PointsBank} points. */
final class Shop {

    private static final String REWARD = "skate.";
    private final SkateModule module;

    Shop(SkateModule module) {
        this.module = module;
    }

    void open(Player p) {
        UUID id = p.getUniqueId();
        var gear = module.gear();
        var bank = PointsBank.find();
        List<MenuCard> cards = new ArrayList<>();
        for (Gear.Item item : Gear.Item.values()) {
            boolean owned = gear.owns(id, item), on = gear.wears(id, item);
            int price = module.price(item);
            boolean rich = bank.map(b -> b.balance(id) >= price).orElse(false);
            String badge = on ? "<#91e84e>" + (item.board() ? "ALEASA" : "PE TINE")
                    : owned ? "<#43e0ff>" + (item == Gear.Item.ORBIT ? "GRATIS" : "IN DULAP")
                    : "<#f5b014>" + price + " " + bank.map(PointsBank::unit).orElse("puncte");
            cards.add(new MenuCard(item.art, Texts.mm(item.label), Texts.mm(item.text), Texts.mm(badge), owned || rich, who -> pick(who, item)));
        }
        show(p, new MenuPage("skate-shop", Texts.mm("ROTI"), Texts.mm(bank.map(b -> "Placi si protectii. Ai " + b.balance(id) + " " + b.unit()
                        + ". Placa Orbita e gratis.").orElse("Placa Orbita e gratis. Restul se cumpara cu puncte.")), cards,
                List.of(new MenuButton(Texts.mm("Urca pe placa"), who -> {
                    close(who);
                    module.mountHere(who);
                }), new MenuButton(Texts.mm("Cursa"), who -> {
                    close(who);
                    module.startRun(who);
                }), new MenuButton(Texts.mm("Trucuri"), this::tricks), new MenuButton(Texts.mm("Recorduri"), this::records)), null));
    }

    private void pick(Player p, Gear.Item item) {
        UUID id = p.getUniqueId();
        var gear = module.gear();
        if (gear.owns(id, item)) {
            boolean on = item.board() || !gear.wears(id, item);
            gear.equip(id, item, on);
            if (item.board() && module.inPark(p)) gear.give(p);
            open(p);
            return;
        }
        var bank = PointsBank.find().orElse(null);
        int price = module.price(item);
        if (bank == null) {
            p.sendMessage(Texts.chat("Casa e inchisa acum. Ia placa Orbita, e gratis."));
            return;
        }
        if (bank.balance(id) < price) {
            p.sendMessage(Texts.chat(item.label + " costa " + price + " " + bank.unit() + ", iar tu ai " + bank.balance(id)
                    + ". Castigi din trucuri si din jocurile din statiune."));
            return;
        }
        String order = UUID.randomUUID().toString(); // one per confirmation page: a double click pays once
        show(p, new MenuPage("skate-buy", Texts.mm("Cumperi " + item.label + "?"), Texts.mm("Costa " + price + " " + bank.unit() + ". Iti raman "
                + (bank.balance(id) - price) + "."), List.of(new MenuCard(item.art, Texts.mm(item.label), Texts.mm(item.text),
                Texts.mm("<#f5b014>" + price), true, who -> buy(who, item, price, order))),
                List.of(new MenuButton(Texts.mm("Da, cumpar"), who -> buy(who, item, price, order)), new MenuButton(Texts.mm("Inapoi"), this::open)), this::open));
    }

    private void buy(Player p, Gear.Item item, int price, String order) {
        UUID id = p.getUniqueId();
        var gear = module.gear();
        var bank = PointsBank.find().orElse(null);
        if (!gear.owns(id, item)) {
            if (bank == null || !bank.spend(p, price, "skate-" + order, "Skatepark: " + item.label)) {
                p.sendMessage(Texts.chat("Nu ai destule puncte pentru " + item.label + "."));
                open(p);
                return;
            }
            gear.add(id, item);
            gear.equip(id, item, true);
            if (item.board() && module.inPark(p)) gear.give(p);
            p.sendMessage(Texts.chat("<#91e84e>" + item.label + (item == Gear.Item.PADS ? " sunt ale tale!" : " e a ta!")));
            module.api().telemetry().track("skate.buy", id, Map.of("item", item.key(), "price", price));
            Rewards.find().ifPresent(r -> {
                r.grant(p, new Reward(REWARD + item.key(), Reward.Kind.GEAR, item.board() ? "Skateboard " + item.label : item.label, item.text, null,
                        item.art, "Skatepark", module.api().clock().now()));
                hooks(r);
            });
        }
        open(p);
    }

    /** What a click in /inventar does with our things. */
    void hooks(Rewards rewards) {
        for (Gear.Item item : Gear.Item.values()) rewards.onUse(REWARD + item.key(), p -> {
            if (!module.gear().owns(p.getUniqueId(), item)) return;
            boolean on = item.board() || !module.gear().wears(p.getUniqueId(), item);
            module.gear().equip(p.getUniqueId(), item, on);
            if (item.board() && module.inPark(p)) module.gear().give(p);
            p.sendMessage(Texts.chat(item.label + (on ? ": gata pentru skatepark." : ": pusa deoparte.")));
        });
    }

    private void tricks(Player p) {
        record Help(String art, String title, String key, String text) {
        }
        List<MenuCard> cards = new ArrayList<>();
        for (Help h : List.of(
                new Help("play", "Mers", "W / S", "W impinge si pompeaza in rampe, S franeaza. Privirea si A / D iau virajele."),
                new Help("spring", "Ollie", "SPACE", "Tine apasat ca sa te lasi pe vine, da drumul ca sa sari."),
                new Help("skate", "Flip", "SPACE IN AER", "Singur: Kickflip. Cu A: Heelflip. Cu D: 360 Flip. Cu S: Shove-it. Cu W: Impossible."),
                new Help("star", "Prindere", "W / S IN AER", "Tine W pentru Melon sau S pentru Indy. Cu CTRL: Nosegrab si Tailgrab. Da drumul inainte sa aterizezi."),
                new Help("wheel", "Rotire", "A / D IN AER", "180, 360, 540... Aterizeaza cu placa pe directia de mers."),
                new Help("wave", "Grind", "SARI PE BARA", "Se prinde singur. A si D tin echilibrul, SPACE sare de pe bara."),
                new Help("gear", "Manual", "CTRL", "Mergi pe doua roti intre trucuri, ca sa tii combo-ul viu. Merge si cu W + S."),
                new Help("stage", "Platforma", "TINE W PE RAMPA", "Fara W te intorci in rampa. Cu W ajungi sus, pe platforma."))) {
            cards.add(new MenuCard(h.art, Texts.mm(h.title), Texts.mm(h.text), Texts.mm("<#f5b014>" + h.key), true, null));
        }
        show(p, new MenuPage("skate-tricks", Texts.mm("Trucuri"), Texts.mm("Trucurile diferite maresc multiplicatorul. O cazatura pierde tot combo-ul. Cu F5 te vezi pe placa."),
                cards, List.of(new MenuButton(Texts.mm("Inapoi"), this::open)), this::open));
    }

    private void records(Player p) {
        List<MenuCard> cards = new ArrayList<>();
        for (Records.Kind kind : Records.Kind.values()) {
            int place = 1;
            for (Records.Entry e : module.top(kind, 5)) {
                cards.add(new MenuCard(place == 1 ? "star" : "skate", Component.text(e.name()), Texts.mm(kind == Records.Kind.COMBO ? "Cel mai bun combo de azi" : "Cea mai buna cursa de azi"),
                        Texts.mm("<#f5b014>" + Texts.number(e.score())), true, null));
                place++;
            }
        }
        show(p, new MenuPage("skate-records", Texts.mm("Recordurile zilei"), Texts.mm(cards.isEmpty() ? "Inca niciun record azi. Al tau poate fi primul."
                : "Combo si cursa de " + module.runSeconds() + " de secunde. Se reiau in fiecare zi."), cards, List.of(new MenuButton(Texts.mm("Inapoi"), this::open)), this::open));
    }

    private static void close(Player p) {
        Menus.find().ifPresent(m -> m.close(p));
    }

    /** Without NibiruUI the same page goes to the chat, with clickable lines, so the shop never closes. */
    private static void show(Player p, MenuPage page) {
        var menus = Menus.find();
        if (menus.isPresent()) {
            menus.get().open(p, page);
            return;
        }
        p.sendMessage(Texts.mm(Texts.PREFIX).append(page.title()).append(Component.text(" ")).append(page.text()));
        for (MenuCard c : page.cards()) {
            Component line = Component.text(" - ").append(c.title()).append(Component.text(" ")).append(c.badge()).hoverEvent(c.text());
            p.sendMessage(c.click() == null ? line.append(Component.text(": ")).append(c.text()) : line.clickEvent(ClickEvent.callback(a -> c.click().accept(p))));
        }
        Component row = Component.empty();
        for (MenuButton b : page.buttons())
            row = row.append(Component.text("[").append(b.label()).append(Component.text("] ")).clickEvent(ClickEvent.callback(a -> b.click().accept(p))));
        p.sendMessage(row);
    }
}
