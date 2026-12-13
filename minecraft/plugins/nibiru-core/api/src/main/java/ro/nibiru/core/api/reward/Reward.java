package ro.nibiru.core.api.reward;

import java.time.Instant;

/**
 * Something a player owns and can look up in {@code /inventar}.
 *
 * @param id     unique per player, for example a UUID
 * @param kind   what it is, decides the tab and what a click does
 * @param title  one line, for example {@code -20% la biletul NEBUNIRU}
 * @param text   a sentence about it
 * @param code   the voucher code, or null
 * @param art    card picture, see {@link ro.nibiru.core.api.menu.MenuCard}
 * @param source where it came from, for example {@code IRL Rewards}
 * @param at     when the player got it
 */
public record Reward(String id, Kind kind, String title, String text, String code, String art, String source, Instant at) {

    public enum Kind {
        /** A discount or ticket for the real resort; a click shows how to redeem it. */
        VOUCHER,
        /** Something to wear; a click puts it on or takes it off. */
        MERCH,
        /** Something to use in the game, for example a skateboard. */
        GEAR,
        /** Won or collected, nothing to do with it. */
        SOUVENIR
    }
}
