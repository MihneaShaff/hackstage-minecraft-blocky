# Full-screen menus for any module

Your plugin describes a page, NibiruUI draws it: big title, cards with pictures, prices, the player's points, buttons.
Same look as the main menu, on 26.4 and 26.3. Try it in the game: `/nebuniru ui demo`.

![A shop page](img/menus/menu-demo.jpg)

## Use it
1. `build.gradle.kts`: `compileOnly("ro.nibiru:nibiru-core-api:0.4.4")`, as in [CORE-API.md](CORE-API.md).
2. `paper-plugin.yml`: `NibiruUI: {load: BEFORE, required: false, join-classpath: false}` next to NibiruCore.
3. Ask for `Menus.find()` at the moment you need it, on the main thread.

```java
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import ro.nibiru.core.api.menu.*;
import ro.nibiru.core.api.points.PointsBank;

import java.util.List;
import java.util.UUID;

final class HatShop {

    private static final int PRICE = 120;

    void open(Player player) {
        boolean owned = owns(player);
        MenuCard cap = new MenuCard(
                "cap",                                                            // plugins/nibiru-ui/art/cards/cap.png
                Component.text("Sapca"),                                          // up to about 13 letters fit
                Component.text("Tine soarele departe de ochi."),                  // while the mouse is on the card, 2 lines
                Component.text(owned ? "AL TAU" : PRICE + " puncte"),
                true,                                                             // false = grey, clicks still arrive
                this::buy);
        MenuPage page = new MenuPage("shop-hats", Component.text("Palarii"), Component.text("Alege una."),
                List.of(cap), List.of(new MenuButton(Component.text("Inventar"), p -> p.performCommand("inventar"))),
                this::openShop);                                                  // Shift; null = close
        Menus.find().ifPresentOrElse(menus -> menus.open(player, page),
                () -> player.sendMessage(Component.text("Meniurile nu sunt pornite.")));
    }

    private void buy(Player player) {
        if (owns(player)) return;
        boolean paid = PointsBank.find().map(bank -> bank.spend(player, PRICE, UUID.randomUUID().toString(), "Sapca")).orElse(false);
        if (paid) give(player);
        open(player);                                                             // same id: refreshed in place
    }
}
```

## What you get
| You do | The player sees |
|---|---|
| `open` with another id | A new page |
| `open` with the id that is on screen | The same page refreshed, same part, nothing blinks |
| More than 10 cards | Arrows and `1 / 2` in the corner. Up to 5 cards stand in one row in the middle |
| `badge` empty | No label on the card |
| `click` null | A card that only informs |
| Title or badge too long | Cut with `…`; the full title comes back in the text while the mouse is on the card |
| Nothing about points | The balance is in the corner anyway when NibiruEvents is there, and follows what the player earns |
| Nothing for players without the texture pack | They get the same page as a window of the game, with the same clicks |

Clicks run on the main thread, one at a time per player (120 ms apart). If your click throws, the error is in the server log and
the page stays. A teleport, damage or `Menus.close` ends the menu. Page ids are for you only; use your module name first
(`food-menu`) so two modules never share one.

Not possible: typing text, more than 5 buttons, animated cards. For players who read the window version `page(player)` can
still name a page they closed with Esc, because the game doesn't tell the server.

## Pictures
A card takes a picture name, or an icon name from [icons.txt](../plugins/nibiru-ui/tools/icons.txt) (drawn 4 times bigger). An
unknown name shows a star, never an empty box. Pictures are PNG, at most 48 x 48, hard pixels, clear background, names `a-z 0-9 - _`.

| Where the PNG lives | Who packs it |
|---|---|
| `plugins/nibiru-ui/art/cards/<name>.png` | `python3 plugins/nibiru-ui/tools/make_ui_pack.py`, then a new NibiruUI jar |
| **Your own plugin**: `assets/<module>/textures/cards/<name>.png` in the pack folder you pass to `resourcePack().contribute(id, folder)` | Nobody: NibiruUI finds it by itself |

With your own pictures there is nothing to change in NibiruUI, no list and no font file. After a new picture: restart,
`/nebuniru pack build`, put the new sha1 in the core config, `/nebuniru reload`. Until then the card shows a star, and
`/nebuniru ui check` names the pictures that wait for a pack build. Two pictures with the same name: NibiruUI's wins, then
the first module, so start yours with the module name (`food_kebab`).

Ready to use: `arcade arrows beach beer bigtop brands burger cabinet cap chess coaster disco dome drink flamingo fries gate gift
icecream key lounger maze nebun palm parcel photo pizza planet prizes shaorma skate speakers sports stage stall sunglasses ticket
trampoline tshirt wheel zipline`. `plugins/nibiru-ui/tools/make_cards.py` draws them, partly from our 3D models.

## How it works
`ModuleMenus` keeps what is open, `Pages.module` lays it out, `Cards` finds the pictures and writes one small font for each
into NibiruUI's own pack folder. A click carries the number of the page it was drawn for, so a late click on a page that is gone
does nothing. The full-screen part is described in [plugins/nibiru-ui/README.md](../plugins/nibiru-ui/README.md).

![One row](img/menus/menu-small.jpg)
![Without the pack](img/menus/menu-fallback.jpg)

## Get your building on `/warp`
Destinations are in `plugins/nibiru-ui/src/main/resources/festival.yml` (`places`, with `area` and `art`), explained in
[plugins/nibiru-ui/README.md](../plugins/nibiru-ui/README.md#destinations-warp). Send a player there from your own page with
`player.performCommand("warp shop")`.

## While a menu is open
NibiruUI 0.3.2 sets the player metadata `nebuniru.fullscreen` while a full-screen page is on that player's screen and removes it when the page closes (also on quit, death, teleport or a game mode change). HUD pieces of other plugins check it and hide meanwhile, like the top-left panel ([HUD.md](HUD.md)). A plugin that covers the whole screen in another way can set the same key.
