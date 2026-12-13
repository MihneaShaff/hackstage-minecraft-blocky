package ro.nibiru.shop;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import ro.nibiru.core.api.menu.MenuButton;
import ro.nibiru.core.api.menu.MenuCard;
import ro.nibiru.core.api.menu.MenuPage;
import ro.nibiru.core.api.menu.Menus;
import ro.nibiru.core.api.reward.Reward;
import ro.nibiru.shop.Book.Order;
import ro.nibiru.shop.Earnings.Game;
import ro.nibiru.shop.Shelf.Item;

import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;

/** Every page of the shop and {@code /inventar}, drawn by the core's {@link Menus}. */
final class Pages {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    /** The tutorial: pictures shop_step1 to shop_step4. */
    private static final List<String[]> STEPS = List.of(
            new String[]{"1. Intra pe site", "Deschide bilete.nebuniru.demo si apasa <white>Ia bilet</white>."},
            new String[]{"2. Alege biletul", "Alege zilele si numarul de bilete, apoi mergi la cos."},
            new String[]{"3. Scrie codul", "Lipeste codul in casuta <white>Cod de reducere</white> si apasa <white>Aplica</white>."},
            new String[]{"4. Gata!", "Pretul scade pe loc. Biletul vine pe email, cu codul QR pentru poarta."});

    private final ShopModule shop;

    Pages(ShopModule shop) {
        this.shop = shop;
    }

    private static Component text(String mini) {
        return Say.parse(mini);
    }

    private static MenuCard card(String art, String title, String text, String badge, boolean enabled, Consumer<Player> click) {
        return new MenuCard(art, text(Say.safe(title)), text(text), badge.isEmpty() ? Component.empty() : text(badge), enabled, click);
    }

    private static MenuButton button(String label, Consumer<Player> click) {
        return new MenuButton(text(label), click);
    }

    private void open(Player p, String id, String title, String text, List<MenuCard> cards, List<MenuButton> buttons, Consumer<Player> back) {
        Menus.find().ifPresentOrElse(m -> m.open(p, new MenuPage(id, text(title), text(text), cards, buttons, back)),
                () -> Say.chat(p, "<gray>Meniurile sunt oprite acum. Incearca din nou in cateva minute."));
    }

    static void close(Player p) {
        Menus.find().ifPresent(m -> m.close(p));
        p.closeDialog();
    }

    private String points(int n) {
        return n + " " + shop.unit();
    }

    private String purse(Player p) {
        return "Ai <#ffd05a>" + points(shop.balance(p)) + "</#ffd05a>";
    }

    // ------------------------------------------------------------------ the shop

    void hub(Player p) {
        List<MenuCard> cards = new ArrayList<>();
        for (Shelf.Collection c : shop.shelf().collections().values()) {
            boolean drop = c.id().equals(Shelf.DROP);
            Item today = shop.shelf().drop(shop.today());
            cards.add(card(c.art(), c.name(), drop ? "<white>" + Say.safe(today.name()) + "</white>. " + c.text() : c.text(),
                    drop ? stock(today) : shop.shelf().of(c.id(), shop.today()).size() + " modele", true, x -> collection(x, c.id())));
        }
        cards.add(card("shop_wheel", "IRL Rewards", "Roata cu reduceri la bilete, de la -10% la -99%.", points(shop.shelf().wheel().price()), true, this::rewards));
        cards.add(card("shop_inventory", "Inventarul meu", "Codurile, merch-ul si tot ce ai strans.", "", true, x -> inventory(x, Reward.Kind.VOUCHER)));
        open(p, "shop", "NEBUNIRU Shop", purse(p) + ". Dai puncte, pleci imbracat.", cards,
                List.of(button("Cum castig?", this::earn), button("Inchide", Pages::close)), null);
    }

    private String stock(Item limited) {
        int left = shop.till().left(limited);
        return left == 0 ? "<red>epuizat" : left == 1 ? "<#ffd05a>ultima bucata" : "<#ffd05a>" + left + " bucati";
    }

    void collection(Player p, String id) {
        Shelf.Collection c = shop.shelf().collections().get(id);
        if (c == null) {
            hub(p);
            return;
        }
        List<MenuCard> cards = new ArrayList<>();
        for (Item i : shop.shelf().of(id, shop.today())) {
            boolean mine = shop.book().owns(p.getUniqueId(), i.id()), gone = i.limited() && shop.till().left(i) == 0 && !mine;
            cards.add(card(i.reward(), i.name(), i.text(), mine ? "<green>AL TAU" : gone ? "<red>epuizat" : points(i.price()), !gone, x -> item(x, i, c.id())));
        }
        List<MenuButton> others = new ArrayList<>();
        shop.shelf().collections().values().stream().filter(o -> !o.id().equals(id)).limit(4).forEach(o -> others.add(button(o.name(), x -> collection(x, o.id()))));
        if (others.size() < 5) others.add(button("Inventar", x -> inventory(x, Reward.Kind.MERCH)));
        open(p, "shop-" + id.replace('_', '-'), c.name(), c.text(), cards, others, this::hub);
    }

    void item(Player p, Item i, String from) {
        item(p, i, from, null);
    }

    /** {@code note}: what just went wrong, instead of the usual text. */
    private void item(Player p, Item i, String from, String note) {
        UUID id = p.getUniqueId();
        boolean mine = shop.book().owns(id, i.id());
        List<MenuButton> buttons = new ArrayList<>();
        if (mine) {
            buttons.add(button(shop.wardrobe().wears(id, i) ? "Da jos" : "<#ffd05a>Poarta", x -> {
                wear(x, i);
                item(x, i, from);
            }));
        } else {
            buttons.add(button("<#ffd05a>Cumpara: " + i.price(), x -> buy(x, i, from)));
            buttons.add(button("Probeaza", x -> tryOn(x, i)));
        }
        buttons.add(button("Inapoi", x -> collection(x, from)));
        int missing = i.price() - shop.balance(p);
        String line = mine ? "<green>E al tau.</green> Il pui si din /inventar."
                : missing > 0 ? "Iti mai trebuie <#ffd05a>" + points(missing) + "</#ffd05a>." : "Probeaza gratis, se vede si in oglinda.";
        String left = i.limited() && !mine ? " Azi: " + stock(i) + "." : "";
        open(p, "shop-item", i.name(), note != null ? note : Say.safe(i.text()) + "\n" + line + left,
                List.of(card(i.reward(), i.name(), i.text(), mine ? "<green>AL TAU" : points(i.price()), true, null)), buttons, x -> collection(x, from));
    }

    private void buy(Player p, Item i, String from) {
        Till.Sale sale = shop.till().buy(p, i);
        switch (sale.answer()) {
            case DONE -> {
                shop.wardrobe().wear(p, i);
                Say.sound(p, "entity.player.levelup", 0.7f, 1.3f);
                Say.chat(p, "<white>Ai cumparat <#ffd05a>" + Say.safe(i.name()) + "</#ffd05a> cu " + points(i.price()) + " si il porti deja. Il dai jos din <click:run_command:'/inventar'><u>/inventar</u></click>.");
                shop.track("shop.buy", p, java.util.Map.of("item", i.id(), "price", i.price()));
            }
            case OWNED -> { }
            default -> {
                item(p, i, from, refusal(p, sale.answer(), i.price()));
                return;
            }
        }
        item(p, i, from);
    }

    private String refusal(Player p, Till.Answer answer, int price) {
        Say.sound(p, "block.note_block.bass", 0.7f, 0.7f);
        return switch (answer) {
            case POOR -> "<#ff9db5>Iti mai trebuie <white>" + points(price - shop.balance(p)) + "</white>: costa " + price + ", ai " + shop.balance(p) + ".\nNu ti-am luat nimic. Jocurile din statiune aduc puncte.";
            case SOLD_OUT -> "<#ff9db5>S-a epuizat chiar acum. Maine vine alt drop.";
            case LIMIT -> "<#ff9db5>Ai folosit toate rotirile de azi. Maine ai altele.";
            case DISK -> "<#ff9db5>Casa are o problema tehnica. Nu ti-am luat niciun punct, incearca mai tarziu.";
            case BUSY -> "<#ff9db5>E coada la roata. Incearca peste cateva momente.";
            default -> "<#ff9db5>Casa e inchisa acum. Nu ti-am luat niciun punct.";
        };
    }

    private void tryOn(Player p, Item i) {
        if (!shop.inShop(p)) {
            Say.chat(p, "<gray>Cabinele sunt in magazin. Vino la <white>NEBUNIRU Shop</white>.");
            return;
        }
        close(p);
        shop.fitting().start(p, i);
        shop.track("shop.try", p, java.util.Map.of("item", i.id()));
    }

    void wear(Player p, Item i) {
        if (!shop.book().owns(p.getUniqueId(), i.id())) return;
        boolean on = shop.wardrobe().toggle(p, i);
        Say.sound(p, "item.armor.equip_leather", 1, on ? 1.2f : 0.8f);
    }

    /** What to try in a fitting room: what is sold today. */
    void mirror(Player p) {
        List<MenuCard> cards = new ArrayList<>();
        for (Shelf.Collection c : shop.shelf().collections().values()) {
            for (Item i : shop.shelf().of(c.id(), shop.today())) cards.add(card(i.reward(), i.name(), i.text(), points(i.price()), true, x -> tryOn(x, i)));
        }
        open(p, "shop-mirror", "Cabina de proba", "Alege ceva. Il porti 30 de secunde, gratis, iar oglinda te arata.", cards, List.of(button("Inchide", Pages::close)), null);
    }

    // ------------------------------------------------------------------ IRL Rewards

    void rewards(Player p) {
        rewards(p, null);
    }

    private void rewards(Player p, String note) {
        Shelf s = shop.shelf();
        List<MenuCard> cards = new ArrayList<>();
        for (int i = 0; i < s.wheel().segments().size(); i++) {
            Wheel.Segment seg = s.wheel().segments().get(i);
            boolean gone = shop.till().soldOut(seg);
            String what = seg.discount() > 0 ? "Cod de reducere la biletul NEBUNIRU." : seg.merch() ? "Ceva de purtat pe care nu il ai inca (daca le ai pe toate: " + shop.shelf().merchPoints() + " de puncte)." : seg.points() > 0 ? seg.points() + " de puncte inapoi in joc." : "De data asta nimic.";
            if (seg.dailyStock() > 0) what += gone ? " Azi s-au dat toate." : " Cel mult " + seg.dailyStock() + " pe zi, pentru toti.";
            cards.add(card(seg.art(), seg.label(), what, (gone ? "<red>" : "") + percent(s.wheel().weight(i, shop.till()::soldOut), s.wheel().total()), !gone, null));
        }
        int left = shop.till().spinsLeft(p.getUniqueId()), line = shop.show().waiting();
        boolean mine = shop.show().has(p.getUniqueId());
        boolean near = shop.nearWheel(p);
        String go = mine ? "Esti la rand" : left == 0 ? "<gray>Gata pe azi" : near ? "<#ffd05a><b>INVARTE</b>: " + s.wheel().price() : "<#ffd05a>Du-ma la roata";
        open(p, "shop-rewards", "IRL Rewards", note != null ? note
                        : "O rotire costa " + points(s.wheel().price()) + ". Sub fiecare premiu e sansa lui reala.\nAzi mai ai <#ffd05a>" + left + "</#ffd05a> rotiri."
                        + (line > 0 ? " La rand: " + line + "." : " Codurile ajung in /inventar."),
                cards, List.of(button(go, near ? this::spin : x -> shop.teleport(x, shop.wheelSide())), button("Codurile mele", x -> inventory(x, Reward.Kind.VOUCHER)),
                        button("Cum castig?", this::earn)), null);
    }

    static String percent(int weight, int total) {
        return String.format(Locale.ROOT, "%.2f", weight * 100.0 / total).replaceFirst("\\.?0+$", "") + "%";
    }

    private void spin(Player p) {
        if (shop.show().has(p.getUniqueId())) return;
        if (!shop.nearWheel(p)) {
            rewards(p);
            return;
        }
        if (shop.show().waiting() >= shop.shelf().queue()) {
            rewards(p, refusal(p, Till.Answer.BUSY, 0));
            return;
        }
        Till.Sale sale = shop.till().spin(p);
        if (sale.answer() != Till.Answer.DONE) {
            rewards(p, refusal(p, sale.answer(), shop.shelf().wheel().price()));
            return;
        }
        close(p);
        int before = -1;
        for (Order o : sale.chain()) {
            int place = shop.show().add(o, shop.shelf().wheel().index(o.prize));
            if (before < 0) before = place;
        }
        if (before > 0) Say.chat(p, "<white>Esti la rand, mai sunt <#ffd05a>" + before + "</#ffd05a> inaintea ta. Premiul e deja al tau, chiar daca pleci.");
    }

    /** After the wheel stopped. */
    void won(Player p, Order o) {
        List<MenuButton> buttons = new ArrayList<>();
        String text;
        if (o.code != null) {
            text = "<white>Codul tau e <#ffd05a>" + o.code + "</#ffd05a>. Il gasesti oricand in /inventar.";
            shop.owned().reward(o).ifPresent(r -> buttons.add(button("<#ffd05a>Cum folosesc", x -> voucher(x, r))));
        } else if (o.item != null) {
            text = "<white>E in garderoba ta. Il pui si il dai jos din /inventar.";
            Item i = shop.shelf().items().get(o.item);
            if (i != null) buttons.add(button("<#ffd05a>Poarta acum", x -> {
                shop.wardrobe().wear(x, i);
                close(x);
            }));
        } else if (o.back > 0) {
            text = "<white>Punctele sunt inapoi la tine. " + purse(p) + ".";
        } else {
            text = "<white>Roata a zis nu. Nu-i bai, plaja e tot acolo.";
        }
        buttons.add(button("La roata", this::rewards));
        buttons.add(button("Inchide", Pages::close));
        boolean luck = o.code != null || o.item != null || o.back > 0;
        open(p, "shop-won", luck ? "Ai castigat!" : Say.safe(o.title), text, List.of(card(o.item != null ? Shelf.PREFIX + o.item : "shop_" + o.prize, o.title, text, "", true, null)), buttons, null);
    }

    // ------------------------------------------------------------------ /inventar

    void inventory(Player p, Reward.Kind tab) {
        List<Reward> mine = shop.owned().of(p.getUniqueId()).stream().filter(r -> r.kind() == tab).toList();
        List<MenuCard> cards = new ArrayList<>();
        for (Reward r : mine) {
            cards.add(switch (tab) {
                case VOUCHER -> {
                    boolean over = used(r) || expired(r);
                    yield card(r.art(), r.title(), "<white>" + r.code() + "</white>. " + (used(r) ? "A fost folosit." : expired(r) ? "A expirat." : "Apasa ca sa vezi cum il folosesti."),
                            used(r) ? "<gray>FOLOSIT" : expired(r) ? "<gray>EXPIRAT" : "<green>VALABIL", !over, x -> voucher(x, r));
                }
                case MERCH -> {
                    Item i = shop.shelf().reward(r.id()).orElse(null);
                    yield card(r.art(), r.title(), i == null ? Say.safe(r.text()) : shop.wardrobe().wears(p.getUniqueId(), i) ? "Apasa ca sa il dai jos." : "Apasa ca sa il porti.",
                            i != null && shop.wardrobe().wears(p.getUniqueId(), i) ? "<green>PORTI" : "", true, i == null ? null : x -> {
                        wear(x, i);
                        inventory(x, tab);
                    });
                }
                case GEAR -> card(r.art(), r.title(), Say.safe(r.text()), "", shop.owned().use(r.id()).isPresent(), x -> shop.owned().use(r.id())
                        .ifPresentOrElse(use -> use.accept(x), () -> Say.chat(x, "<gray>Il folosesti la locul lui, nu de aici.")));
                case SOUVENIR -> card(r.art(), r.title(), Say.safe(r.text()) + " <gray>" + Say.safe(r.source()) + ", " + DAY.format(r.at().atZone(shop.zone())), "", true, null);
            });
        }
        String empty = switch (tab) {
            case VOUCHER -> "Niciun cod inca. Invarte roata de la IRL Rewards, in NEBUNIRU Shop.";
            case MERCH -> "Garderoba e goala. Hainele sunt in NEBUNIRU Shop.";
            case GEAR -> "Nimic aici inca. Echipamentul vine din jocuri.";
            case SOUVENIR -> "Niciun suvenir inca. Plimba-te prin statiune.";
        };
        if (mine.isEmpty()) {        // an empty tab shows the way
            if (tab == Reward.Kind.VOUCHER) cards.add(card("shop_wheel", "IRL Rewards", "Roata cu reduceri la bilete. Apasa ca sa vezi premiile.", points(shop.shelf().wheel().price()), true, this::rewards));
            else if (tab == Reward.Kind.MERCH) cards.add(card("merch_bucket_hat", "NEBUNIRU Shop", "Palarii, haine si dropul zilei.", "", true, this::hub));
            else cards.add(card("shop_g_arcade", "Jocuri", "Toate jocurile din statiune, cu ce platesc.", "", true, this::earn));
        }
        List<MenuButton> tabs = new ArrayList<>();
        for (Reward.Kind k : Reward.Kind.values()) tabs.add(button((k == tab ? "<#ffd05a>" : "") + name(k), x -> inventory(x, k)));
        tabs.add(button("Castiga puncte", this::earn));
        open(p, "inventar-" + tab.name().toLowerCase(Locale.ROOT), "Inventar: " + name(tab), mine.isEmpty() ? empty : purse(p) + ". " + (tab == Reward.Kind.VOUCHER ? "Coduri: " : "Ai aici: ") + mine.size() + ".",
                cards, tabs, null);
    }

    private static String name(Reward.Kind k) {
        return switch (k) {
            case VOUCHER -> "Coduri";
            case MERCH -> "Merch";
            case GEAR -> "Echipament";
            case SOUVENIR -> "Suveniruri";
        };
    }

    private boolean used(Reward r) {
        return r.code() != null && shop.book().used(r.code()).isPresent();
    }

    private boolean expired(Reward r) {
        return shop.validUntil(r.at()).isBefore(shop.now());
    }

    void voucher(Player p, Reward r) {
        List<MenuCard> steps = new ArrayList<>();
        for (int i = 0; i < STEPS.size(); i++) steps.add(card("shop_step" + (i + 1), STEPS.get(i)[0], STEPS.get(i)[1], "", true, null));
        String state = used(r) ? "<red>Folosit deja.</red>" : expired(r) ? "<red>A expirat.</red>" : "Valabil pana la <white>" + DAY.format(shop.validUntil(r.at()).atZone(shop.zone())) + "</white>.";
        open(p, "inventar-cod", r.code(), "<white>" + Say.safe(r.title()) + "</white>. " + state + "\n<gray>Demo: site-ul e inventat, codul nu merge inca.",
                steps, List.of(button("<#ffd05a>Copiaza codul", x -> copy(x, r)), button("Inapoi", x -> inventory(x, Reward.Kind.VOUCHER))), x -> inventory(x, Reward.Kind.VOUCHER));
        shop.track("shop.voucher_open", p, java.util.Map.of());
    }

    /** Only the game's own windows and the chat may put something on the clipboard. */
    private void copy(Player p, Reward r) {
        close(p);
        Component code = text("<#ffd05a><b>" + r.code() + "</b>");
        p.sendMessage(text("<white>Codul tau: ").append(code.clickEvent(ClickEvent.copyToClipboard(r.code())).hoverEvent(text("Apasa ca sa il copiezi"))));
        Bukkit.getScheduler().runTaskLater(shop.plugin(), () -> {
            if (!p.isOnline()) return;
            p.showDialog(Dialog.create(f -> f.empty().base(DialogBase.builder(text(Say.safe(r.title()))).canCloseWithEscape(true).pause(false)
                            .afterAction(DialogBase.DialogAfterAction.CLOSE).body(List.of(DialogBody.plainMessage(code, 200))).build())
                    .type(DialogType.multiAction(List.of(ActionButton.create(text("<#ffd05a>Copiaza codul"), null, 150, DialogAction.staticAction(ClickEvent.copyToClipboard(r.code())))),
                            ActionButton.create(text("Inchide"), null, 150, null), 1))));
        }, 5);
    }

    // ------------------------------------------------------------------ points

    void earn(Player p) {
        shop.earnings().update(shop.today());
        List<MenuCard> cards = new ArrayList<>();
        for (Game g : shop.games()) {
            if (g.needs() != null && !Bukkit.getPluginManager().isPluginEnabled(g.needs())) continue;
            Earnings.Today t = shop.earnings().of(p.getUniqueId(), g);
            StringBuilder text = new StringBuilder(Say.safe(g.text())).append(" <gray>Plateste <white>").append(g.pays()).append("</white>.");
            Duration wait = Duration.between(shop.now(), t.last().plus(g.pause()));
            boolean over = g.rounds() > 0 && t.rounds() >= g.rounds(), pause = !over && t.rounds() > 0 && wait.isPositive();
            if (over) text.append(" Ai luat tot ce se putea azi.");
            else if (pause) text.append(" Platit din nou peste ").append(Math.max(1, wait.toMinutes() + 1)).append(" min.");
            else if (g.rounds() > 0) text.append(" Runde platite ramase: <white>").append(g.rounds() - t.rounds()).append("</white>.");
            long now = playing(g);
            if (now > 0) text.append(" <green>").append(now == 1 ? "Un om e acolo acum." : now + " oameni sunt acolo acum.").append("</green>");
            if (t.points() > 0) text.append(" Azi ai luat ").append(t.points()).append('.');
            cards.add(card(g.art(), g.name(), text.toString(), over ? "<green>GATA" : pause ? "<#ffd05a>" + Math.max(1, wait.toMinutes() + 1) + " min" : t.points() > 0 ? "azi +" + t.points() : g.pays(), !over,
                    g.at() == null ? null : x -> go(x, g.at())));
        }
        int total = shop.earnings().total(p.getUniqueId()), cap = shop.dailyCap();
        open(p, "castiga", "Cum castigi puncte", "Azi ai strans <#ffd05a>" + total + "</#ffd05a> din cel mult " + cap + ".\nApasa pe un joc ca sa ajungi la el.", cards,
                List.of(button("<#ffd05a>Ce fac cu ele?", this::spend), button("Inventar", x -> inventory(x, Reward.Kind.VOUCHER)), button("Inchide", Pages::close)), null);
    }

    private long playing(Game g) {
        if (g.at() == null) return 0;
        World world = shop.world();
        Location at = new Location(world, g.at()[0], g.at()[1], g.at()[2]);
        return world.getPlayers().stream().filter(p -> p.getLocation().distanceSquared(at) < g.radius() * g.radius()).count();
    }

    void spend(Player p) {
        String show = shop.settings().getString("links.show", "scena");
        boolean stage = Bukkit.getCommandMap().getCommand(show) != null;
        List<Double> food = shop.settings().getDoubleList("links.food");
        double[] table = food.size() == 4 ? food.stream().mapToDouble(d -> d).toArray() : null;
        open(p, "castiga-cheltuie", "Ce faci cu punctele", purse(p) + ".", List.of(
                card("shop_show", "Show-ul tau", stage ? "Urci pe scena si publicul e al tau." : "Scena se pregateste. Revino curand.", stage ? "" : "<gray>curand", stage, x -> {
                    if (!stage) return;
                    close(x);
                    x.performCommand(show);
                }),
                card("shop_food", "Mancare", "Restaurantele de pe bulevard, cu ospatar la masa.", "", table != null, table == null ? null : x -> go(x, table)),
                card("merch_planet_hoodie", "NEBUNIRU Shop", "Haine, palarii si dropul zilei.", "", true, x -> {
                    if (shop.inShop(x)) hub(x);
                    else shop.travel(x);
                }),
                card("shop_wheel", "IRL Rewards", "Roata cu reduceri la bilete.", points(shop.shelf().wheel().price()), true, x -> {
                    if (shop.inShop(x)) rewards(x);
                    else shop.travel(x);
                })), List.of(button("Cum castig?", this::earn), button("Inchide", Pages::close)), this::earn);
    }

    private void go(Player p, double[] at) {
        shop.teleport(p, new Location(shop.world(), at[0], at[1], at[2], (float) at[3], 0));
    }
}
