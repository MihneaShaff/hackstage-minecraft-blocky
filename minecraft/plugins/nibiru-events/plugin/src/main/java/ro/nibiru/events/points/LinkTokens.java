package ro.nibiru.events.points;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * One-time website links, one per Minecraft account. A link carries a random 256-bit token. The server keeps only its
 * SHA-256 hash, so a copy of the data folder can't be used to sign in. A token:
 * <ul>
 *   <li>belongs to exactly one account (the player who asked for it in-game, so only they see it in their chat);</li>
 *   <li>works once: the website redeems it and it is gone;</li>
 *   <li>expires after {@code ttl} (10 minutes by default);</li>
 *   <li>is replaced when the player asks for a new one (only the newest link works).</li>
 * </ul>
 * Pure logic, no Bukkit: tested in LinkTokensTest. Flow: docs/POINTS.md.
 */
public final class LinkTokens {

    /** An issued link, stored under the hash of its token. */
    public record Entry(UUID player, String name, Instant issued, Instant expires) {
    }

    private final SecureRandom random = new SecureRandom();
    private final Map<String, Entry> byHash = new HashMap<>();
    private Duration ttl = Duration.ofMinutes(10);
    private Duration cooldown = Duration.ofSeconds(30);

    public void setTtl(Duration ttl) {
        this.ttl = ttl;
    }

    public void setCooldown(Duration cooldown) {
        this.cooldown = cooldown;
    }

    public Duration ttl() {
        return ttl;
    }

    /** How long the player still has to wait before a new link, or zero. */
    public Duration waitFor(UUID player, Instant now) {
        for (Entry entry : byHash.values()) {
            if (entry.player().equals(player)) {
                Duration left = Duration.between(now, entry.issued().plus(cooldown));
                return left.isNegative() ? Duration.ZERO : left;
            }
        }
        return Duration.ZERO;
    }

    /** A new token for the player. Any older link of theirs stops working. Returns the raw token (never stored). */
    public String issue(UUID player, String name, Instant now) {
        purge(now);
        byHash.values().removeIf(e -> e.player().equals(player));
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        byHash.put(hash(token), new Entry(player, name, now, now.plus(ttl)));
        return token;
    }

    /** Redeems a token: the account it belongs to, if it is valid. A valid token is used up. */
    public Optional<Entry> redeem(String token, Instant now) {
        if (token == null || token.length() < 40 || token.length() > 64) {
            return Optional.empty();
        }
        purge(now);
        Entry entry = byHash.remove(hash(token));
        return Optional.ofNullable(entry);
    }

    /** Drops expired links. */
    public void purge(Instant now) {
        byHash.values().removeIf(e -> !e.expires().isAfter(now));
    }

    /** Stored state (hash → entry), for saving. */
    public Map<String, Entry> entries() {
        return Map.copyOf(byHash);
    }

    public void restore(String hash, Entry entry) {
        byHash.put(hash, entry);
    }

    public void clear() {
        byHash.clear();
    }

    static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
