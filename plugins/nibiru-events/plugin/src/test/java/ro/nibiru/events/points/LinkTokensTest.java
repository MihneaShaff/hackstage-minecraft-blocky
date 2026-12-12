package ro.nibiru.events.points;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LinkTokensTest {

    private static final Instant T0 = Instant.parse("2027-07-17T18:00:00Z");

    @Test
    void tokenWorksOnceForItsOwnerOnly() {
        LinkTokens links = new LinkTokens();
        UUID alice = UUID.randomUUID();
        String token = links.issue(alice, "Alice", T0);
        assertTrue(token.length() >= 43, "256-bit token");
        assertFalse(links.entries().containsKey(token), "the raw token is never stored");
        assertEquals(alice, links.redeem(token, T0.plusSeconds(5)).orElseThrow().player());
        assertTrue(links.redeem(token, T0.plusSeconds(6)).isEmpty(), "second use fails");
    }

    @Test
    void tokenExpires() {
        LinkTokens links = new LinkTokens();
        links.setTtl(Duration.ofMinutes(10));
        String token = links.issue(UUID.randomUUID(), "Bob", T0);
        assertTrue(links.redeem(token, T0.plus(Duration.ofMinutes(10))).isEmpty());
    }

    @Test
    void newLinkCancelsTheOldOneAndHasACooldown() {
        LinkTokens links = new LinkTokens();
        links.setCooldown(Duration.ofSeconds(30));
        UUID p = UUID.randomUUID();
        String first = links.issue(p, "P", T0);
        assertEquals(Duration.ofSeconds(20), links.waitFor(p, T0.plusSeconds(10)));
        assertEquals(Duration.ZERO, links.waitFor(p, T0.plusSeconds(31)));
        String second = links.issue(p, "P", T0.plusSeconds(31));
        assertNotEquals(first, second);
        assertTrue(links.redeem(first, T0.plusSeconds(32)).isEmpty());
        assertTrue(links.redeem(second, T0.plusSeconds(32)).isPresent());
    }

    @Test
    void garbageTokensAreRejected() {
        LinkTokens links = new LinkTokens();
        links.issue(UUID.randomUUID(), "X", T0);
        assertTrue(links.redeem(null, T0).isEmpty());
        assertTrue(links.redeem("short", T0).isEmpty());
        assertTrue(links.redeem("A".repeat(43), T0).isEmpty());
    }

    @Test
    void hudSpacesAddUp() {
        String s = PointsHud.spaces(321);
        int total = 0;
        for (char c : s.toCharArray()) {
            total += 1 << (c - 0xE000);
        }
        assertEquals(321, total);
        assertEquals(3, s.length()); // 256 + 64 + 1
    }

    @Test
    void hudDigitsUseTheDefaultFont() {
        var amount = net.kyori.adventure.text.Component.text("1.250");
        var hud = PointsHud.hud(PointsHud.spaces(40), amount);
        // The coin part carries nibiru:hud; the amount must not inherit it (nibiru:hud has no digits).
        assertEquals(net.kyori.adventure.key.Key.key("nibiru", "hud"), hud.children().get(0).font());
        assertEquals(net.kyori.adventure.key.Key.key("minecraft", "default"), hud.children().get(1).font());
        assertEquals(null, hud.font());
    }}
