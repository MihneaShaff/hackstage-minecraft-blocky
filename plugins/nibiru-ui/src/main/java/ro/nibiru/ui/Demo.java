package ro.nibiru.ui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import ro.nibiru.core.api.menu.MenuButton;
import ro.nibiru.core.api.menu.MenuCard;
import ro.nibiru.core.api.menu.MenuPage;
import ro.nibiru.core.api.menu.Menus;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** {@code /nebuniru ui demo}: everything {@link Menus} can do, written with the public API only. Nothing is really sold. */
final class Demo {

    private static final String[][] GOODS = {
            {"burger", "Burger dublu", "Doua chiftele, branza topita si o chifla care nu rezista."}, {"pizza", "Pizza felie", "Cat fata ta de mare. Se mananca pe jos."},
            {"shaorma", "Saorma", "Cu de toate, inclusiv cu regrete."}, {"fries", "Cartofi", "Prajiti in larg, sarati la mal."},
            {"icecream", "Inghetata", "Trei cupe. Se topeste mai repede decat vacanta."}, {"drink", "Limonada", "Cu gheata, menta si un pai prea lung."},
            {"cap", "Sapca NEBUNIRU", "Tine soarele departe de ochi."}, {"tshirt", "Tricou", "Mov, ca marea la ora cinci."},
            {"sunglasses", "Ochelari", "Cu ei esti incognito. Aproape."}, {"skate", "Skateboard", "Pentru bolul de beton."},
            {"parcel", "Colet", "Nu scutura."}, {"gift", "Cadou", "Nici noi nu stim ce e inauntru."},
            {"ticket", "Bilet Lunapark", "O tura, orice atractie."}, {"key", "Cheie", "Deschide ceva. Candva."}, {"nimic", "Fara poza", "Un nume de poza gresit arata o stea."}};

    private final Set<Integer> owned = new HashSet<>();

    void open(Player player) {
        List<MenuCard> cards = new ArrayList<>();
        for (int i = 0; i < GOODS.length; i++) {
            int id = i, price = 20 + i * 15;
            boolean mine = owned.contains(i), locked = i % 7 == 4;
            Component badge = mine ? Component.text("AL TAU", NamedTextColor.GREEN) : Component.text(locked ? "BLOCAT" : price + " puncte");
            cards.add(new MenuCard(GOODS[i][0], Component.text(GOODS[i][1]), Component.text(GOODS[i][2]), badge, !locked, p -> {
                if (locked) p.sendActionBar(Component.text("Se deblocheaza mai tarziu.", NamedTextColor.RED));
                else if (!owned.add(id)) owned.remove(id);
                open(p);                                            // same id: the page is refreshed in place
            }));
        }
        show(player, new MenuPage("demo", Component.text("Magazin demo"), Component.text("Pune mouse-ul pe un card. Click: il iei sau il dai inapoi."), cards, List.of(
                new MenuButton(Component.text("O pagina mica"), this::small),
                new MenuButton(Component.text("Goleste"), p -> {
                    owned.clear();
                    open(p);
                }),
                new MenuButton(Component.text("Inchide"), p -> Menus.find().ifPresent(m -> m.close(p)))), null));
    }

    private void small(Player player) {
        show(player, new MenuPage("demo-small", Component.text("Trei carduri"), Component.text("Shift sau sageata te duce inapoi."), List.of(
                new MenuCard("gift", Component.text("Doar informatie"), Component.text("Cardul asta nu face nimic la click."), Component.empty(), true, null),
                new MenuCard("star", Component.text("Cu iconita"), Component.text("Orice iconita din tools/icons.txt merge."), Component.text("NOU"), true, null),
                new MenuCard("lock", Component.text("Blocat"), Component.text("Gri, dar click-ul ajunge la tine."), Component.text("NIVEL 5"), false,
                        p -> p.sendActionBar(Component.text("Inca nu.", NamedTextColor.RED)))), List.of(), this::open));
    }

    private static void show(Player player, MenuPage page) {
        Menus.find().ifPresent(menus -> menus.open(player, page));
    }
}
