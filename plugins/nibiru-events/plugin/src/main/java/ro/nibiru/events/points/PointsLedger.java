package ro.nibiru.events.points;

import java.time.LocalDate;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Balances and the daily cap, without Bukkit or files (so it can be unit tested). {@link PointsService} wraps it
 * with saving, the ledger file and analytics.
 */
public final class PointsLedger {

    /** One player's account. {@code day}/{@code today}: points earned on that calendar day (for the daily cap). */
    public static final class Account {
        private int balance;
        private int lifetime;
        private LocalDate day;
        private int today;
        private String name = "";

        public int balance() {
            return balance;
        }

        public int lifetime() {
            return lifetime;
        }

        public LocalDate day() {
            return day;
        }

        public int today() {
            return today;
        }

        public String name() {
            return name;
        }
    }

    private final Map<UUID, Account> accounts = new HashMap<>();
    private int dailyCap;

    public PointsLedger(int dailyCap) {
        this.dailyCap = Math.max(0, dailyCap);
    }

    public void setDailyCap(int dailyCap) {
        this.dailyCap = Math.max(0, dailyCap);
    }

    public int dailyCap() {
        return dailyCap;
    }

    /**
     * Adds earned points, limited by the daily cap (0 = no cap). Returns the points actually added.
     */
    public int earn(UUID player, String name, int amount, LocalDate today) {
        if (amount <= 0) {
            return 0;
        }
        Account account = account(player, name, today);
        int allowed = dailyCap == 0 ? amount : Math.max(0, Math.min(amount, dailyCap - account.today));
        account.balance += allowed;
        account.lifetime += allowed;
        account.today += allowed;
        return allowed;
    }

    /** Admin correction or spending: may go up or down, ignores the cap, never below zero. Returns the change. */
    public int adjust(UUID player, String name, int delta, LocalDate today) {
        Account account = account(player, name, today);
        int before = account.balance;
        account.balance = Math.max(0, account.balance + delta);
        if (delta > 0) {
            account.lifetime += delta;
        }
        return account.balance - before;
    }

    public int balance(UUID player) {
        Account account = accounts.get(player);
        return account == null ? 0 : account.balance;
    }

    public int earnedToday(UUID player, LocalDate today) {
        Account account = accounts.get(player);
        return account == null || !today.equals(account.day) ? 0 : account.today;
    }

    public Map<UUID, Account> accounts() {
        return Collections.unmodifiableMap(accounts);
    }

    /** Restores a saved account (used when loading). */
    public void restore(UUID player, String name, int balance, int lifetime, LocalDate day, int today) {
        Account account = new Account();
        account.balance = Math.max(0, balance);
        account.lifetime = Math.max(account.balance, lifetime);
        account.day = day;
        account.today = Math.max(0, today);
        account.name = name == null ? "" : name;
        accounts.put(player, account);
    }

    public void clear() {
        accounts.clear();
    }

    private Account account(UUID player, String name, LocalDate today) {
        Account account = accounts.computeIfAbsent(player, id -> new Account());
        if (name != null && !name.isBlank()) {
            account.name = name;
        }
        if (!today.equals(account.day)) {
            account.day = today;
            account.today = 0;
        }
        return account;
    }
}
