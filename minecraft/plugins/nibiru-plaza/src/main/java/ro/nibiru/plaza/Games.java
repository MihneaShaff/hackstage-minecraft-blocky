package ro.nibiru.plaza;

import ro.nibiru.plaza.games.Bubbles;
import ro.nibiru.plaza.games.Laces;
import ro.nibiru.plaza.games.Market;
import ro.nibiru.plaza.games.Photo;
import ro.nibiru.plaza.games.Reel;
import ro.nibiru.plaza.games.Shade;
import ro.nibiru.plaza.games.Signal;
import ro.nibiru.plaza.games.Sorting;
import ro.nibiru.plaza.games.Taxi;
import ro.nibiru.plaza.games.Vault;

import java.util.Map;
import java.util.function.Supplier;

/** Which game belongs to which pavilion (the ids of layouts/brands.json). */
final class Games {

    static final Map<String, Supplier<Game>> ALL = Map.of("bulbuc", Bubbles::new, "transilvampira", Vault::new, "emagie", Sorting::new,
            "ladita", Market::new, "opa", Photo::new, "alolo", Signal::new, "talpici", Laces::new, "vinacu", Taxi::new, "puf", Shade::new,
            "incaunu", Reel::new);

    private Games() {
    }
}
