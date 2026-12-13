package ro.nibiru.shop;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ro.nibiru.core.api.points.PointsBank;
import ro.nibiru.core.api.reward.Reward;
import ro.nibiru.shop.Book.Order;
import ro.nibiru.shop.Book.State;
import ro.nibiru.shop.Till.Answer;

import java.io.InputStreamReader;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class ShopTest {

    private static final Logger LOG = Logger.getLogger("test");
    private static final Instant NOW = Instant.parse("2026-12-13T10:00:00Z");

    @TempDir
    Path dir;
    private final Shelf shelf = Shelf.read(yaml("shop.yml"));
    private final FakeBank bank = new FakeBank();
    private LocalDate day = LocalDate.parse("2026-12-13");
    private Path file;
    private Book book;
    private Till till;

    private static YamlConfiguration yaml(String name) {
        return YamlConfiguration.loadConfiguration(new InputStreamReader(ShopTest.class.getResourceAsStream("/" + name), StandardCharsets.UTF_8));
    }

    /** Like NibiruEvents: an order is charged once and stays known. */
    private static final class FakeBank implements PointsBank {
        final Map<UUID, Integer> balances = new HashMap<>();
        final Set<String> orders = new HashSet<>();
        RuntimeException crash;

        public int balance(UUID player) {
            return balances.getOrDefault(player, 0);
        }

        public int award(Player player, int amount, String source, String reason) {
            return 0;
        }

        public boolean spend(Player player, int amount, String order, String reason) {
            if (orders.contains(order)) return true;
            if (balance(player.getUniqueId()) < amount) return false;
            orders.add(order);
            balances.merge(player.getUniqueId(), -amount, Integer::sum);
            if (crash != null) throw crash;
            return true;
        }

        public void refund(Player player, int amount, String reason) {
            balances.merge(player.getUniqueId(), amount, Integer::sum);
        }

        public String unit() {
            return "puncte";
        }
    }

    private static Player player(String name) {
        UUID id = UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
        return (Player) Proxy.newProxyInstance(ShopTest.class.getClassLoader(), new Class[]{Player.class}, (p, m, a) -> switch (m.getName()) {
            case "getUniqueId" -> id;
            case "getName" -> name;
            default -> throw new UnsupportedOperationException(m.getName());
        });
    }

    @BeforeEach
    void start() throws Exception {
        file = dir.resolve("journal.jsonl");
        restart();
    }

    private void restart() throws Exception {
        book = new Book(new Journal(file, LOG));
        book.load();
        till = new Till(book, () -> shelf, () -> bank, () -> NOW, () -> day, new Random(7), LOG);
    }

    private Player rich(String name, int points) {
        Player p = player(name);
        bank.balances.put(p.getUniqueId(), points);
        return p;
    }

    @Test
    void secondClickNeitherPaysNorGives() throws Exception {
        Player ana = rich("Ana", 500);
        assertEquals(Answer.DONE, till.buy(ana, shelf.items().get("cap")).answer());
        assertEquals(Answer.OWNED, till.buy(ana, shelf.items().get("cap")).answer());
        assertEquals(410, bank.balance(ana.getUniqueId()));
        restart();
        assertTrue(book.owns(ana.getUniqueId(), "cap"));
        assertEquals(Answer.OWNED, till.buy(ana, shelf.items().get("cap")).answer());
    }

    @Test
    void tooPoorLeavesNoTrace() throws Exception {
        Player ion = rich("Ion", 89);
        assertEquals(Answer.POOR, till.spin(ion).answer());
        assertEquals(Answer.POOR, till.buy(ion, shelf.items().get("cap")).answer());
        bank.balances.put(ion.getUniqueId(), 1499);
        assertEquals(Answer.POOR, till.spin(ion).answer());
        assertEquals("", Files.readString(file));
        assertEquals(1499, bank.balance(ion.getUniqueId()));
        assertEquals(3, till.spinsLeft(ion.getUniqueId()));
    }

    @Test
    void crashAfterPayingStillGivesThePrizeAndChargesOnce() throws Exception {
        Player ana = rich("Ana", 1600);
        bank.crash = new IllegalStateException("power cut");
        assertThrows(IllegalStateException.class, () -> till.spin(ana));
        bank.crash = null;
        restart();
        Order o = book.of(ana.getUniqueId()).getFirst();
        assertEquals(State.OPEN, o.state);
        till.settle(ana, x -> false);
        assertTrue(book.of(ana.getUniqueId()).stream().allMatch(x -> x.state == State.PAID));
        int back = book.of(ana.getUniqueId()).stream().mapToInt(x -> x.back).sum();
        assertEquals(100 + back, bank.balance(ana.getUniqueId()));
        till.settle(ana, x -> false);
        assertEquals(100 + back, bank.balance(ana.getUniqueId()));
    }

    /** A free spin is written with its spin and shares its fate: paid together, or cancelled together. */
    @Test
    void aFreeSpinFollowsItsSpinAfterACrash() throws Exception {
        Player ana = rich("Ana", 1500), ion = rich("Ion", 10);
        for (Player p : List.of(ana, ion)) {
            book.open(new Order("spin-" + p.getName(), p.getUniqueId(), p.getName(), "again", "Inca o data: rotire gratuita", null, null, 1500, 0, NOW, day));
            Order free = new Order("free-" + p.getName(), p.getUniqueId(), p.getName(), "points", "Puncte: +500", null, null, 0, 500, NOW, day);
            free.parent = "spin-" + p.getName();
            book.open(free);
        }
        restart();
        till.settle(ana, x -> false);
        till.settle(ion, x -> false);
        assertEquals(State.PAID, book.order("free-Ana").state);
        assertEquals(500, bank.balance(ana.getUniqueId()));
        assertEquals(State.CANCELLED, book.order("spin-Ion").state);
        assertEquals(State.CANCELLED, book.order("free-Ion").state);
        assertEquals(10, bank.balance(ion.getUniqueId()));
        assertEquals(2, till.spinsLeft(ana.getUniqueId()), "a free spin is not one of the three of the day");
    }

    @Test
    void crashBeforePayingChargesOnceOrCancels() throws Exception {
        Player ana = rich("Ana", 90), ion = rich("Ion", 0);
        for (Player p : List.of(ana, ion)) book.open(new Order("shop-" + p.getName(), p.getUniqueId(), p.getName(), null, "Sapca", null, "cap", 90, 0, NOW, day));
        restart();
        till.settle(ana, x -> false);
        till.settle(ion, x -> false);
        assertTrue(book.owns(ana.getUniqueId(), "cap"));
        assertEquals(0, bank.balance(ana.getUniqueId()));
        assertFalse(book.owns(ion.getUniqueId(), "cap"));
    }

    @Test
    void threeSpinsADayAndFreshOnesTomorrow() {
        Player ana = rich("Ana", 50000);
        for (int i = 0; i < 3; i++) assertEquals(Answer.DONE, till.spin(ana).answer());
        assertEquals(Answer.LIMIT, till.spin(ana).answer());
        day = day.plusDays(1);
        assertEquals(Answer.DONE, till.spin(ana).answer());
    }

    @Test
    void limitedDropSellsItsStockAndNothingElse() {
        Shelf.Item drop = shelf.drop(day);
        for (int i = 0; i < shelf.dropStock(); i++) assertEquals(Answer.DONE, till.buy(rich("p" + i, 900), drop).answer());
        assertEquals(Answer.SOLD_OUT, till.buy(rich("late", 900), drop).answer());
        assertEquals(900, bank.balance(player("late").getUniqueId()));
        Shelf.Item other = shelf.items().values().stream().filter(i -> i.limited() && i != drop).findFirst().orElseThrow();
        assertEquals(Answer.SOLD_OUT, till.buy(rich("early", 900), other).answer());
        assertNotSame(drop, shelf.drop(day.plusDays(1)));
    }

    @Test
    void manySpinsKeepStockUniqueCodesAndTheShownOdds() {
        Map<String, Integer> won = new HashMap<>();
        Set<String> codes = new HashSet<>();
        int spins = 0;
        for (int d = 0; d < 20; d++, day = day.plusDays(1)) {
            for (int i = 0; i < 250; i++, spins++) {
                Player p = rich("p" + i, 1500);
                Order o = till.spin(p).order();
                won.merge(o.prize, 1, Integer::sum);
                if (o.code != null) {
                    assertTrue(o.code.matches("NBN-[" + Codes.LETTERS + "]{4}-[" + Codes.LETTERS + "]{4}"), o.code);
                    assertTrue(codes.add(o.code));
                }
                till.back(p, o);
                till.back(p, o);
                assertEquals(o.back, bank.balance(p.getUniqueId()));
            }
            assertTrue(book.given("d99", day) <= 1 && book.given("d80", day) <= 2 && book.given("d50", day) <= 5);
        }
        assertEquals(0.10, won.get("again") / (double) spins, 0.02);
        assertEquals(0.30, won.get("d10") / (double) spins, 0.03);
        assertEquals(0.10, won.get("merch") / (double) spins, 0.02);
    }

    @Test
    void soldOutPrizesGiveTheirChanceToTheFallback() {
        Wheel w = shelf.wheel();
        assertEquals(10000, w.total());
        for (Set<String> gone : List.of(Set.<String>of(), Set.of("d99"), Set.of("d50", "d80", "d99"))) {
            int sum = 0;
            for (int i = 0; i < 10; i++) sum += w.weight(i, s -> gone.contains(s.id()));
            assertEquals(w.total(), sum);
            for (int roll = 0; roll < w.total(); roll++) assertFalse(gone.contains(w.segments().get(w.draw(roll, s -> gone.contains(s.id()))).id()));
        }
        assertEquals("0.05%", Pages.percent(5, 10000));
        assertEquals("20%", Pages.percent(2000, 10000));
    }

    @Test
    void theDiscRestsOnTheDrawnSegment() {
        Random r = new Random(1);
        for (int i = 0; i < 2000; i++) {
            double from = r.nextDouble(0, 360);
            int index = r.nextInt(10);
            double way = Wheel.turn(from, index, 5, r.nextDouble(-12, 12));
            assertEquals(index, Wheel.under(from + way));
            assertTrue(way >= 1800 && way < 2160);
        }
        assertEquals(9, Wheel.under(36), "clockwise, the segment before number 0 comes under the pointer");
    }

    /**
     * The live bug of 0.1.0: the wheel stopped on one prize and the player got another. Every spin goes the whole way
     * here: the draw, the order in the journal, the line at the wheel, the pose from the clock, the bone rotation sent to
     * BetterModel, and the segment a viewer then sees under the pointer. With small stocks, so sold-out prizes happen.
     */
    @Test
    void theWheelShowsWhatThePlayerGets() {
        Instant[] clock = {NOW};
        List<int[]> ended = new ArrayList<>();
        WheelShow show = new WheelShow(new WheelShow.Stage() {
            public void starts(Order order, int index) {
            }

            public void tick(int under, double speed) {
            }

            public void ends(Order order, int index, Player player) {
                ended.add(new int[]{index});
            }
        }, () -> clock[0], id -> null);
        Wheel wheel = shelf.wheel();
        Map<String, Integer> seen = new HashMap<>();
        for (int d = 0; d < 12; d++, day = day.plusDays(1)) {
            Map<String, Integer> today = new HashMap<>();
            for (int i = 0; i < 400; i++) {
                Player p = rich("w" + d + "_" + i, 1500);
                Till.Sale sale = till.spin(p);
                assertEquals(Answer.DONE, sale.answer());
                assertEquals(0, bank.balance(p.getUniqueId()), "one spin costs 1500, free spins nothing");
                for (int k = 0; k < sale.chain().size(); k++) {
                Order o = sale.chain().get(k);
                assertEquals(k < sale.chain().size() - 1, wheel.segments().get(wheel.index(o.prize)).again(), "only the last of a chain is not a free spin");
                assertEquals(k == 0 ? 1500 : 0, o.cost);
                assertEquals(State.PAID, o.state);
                int index = wheel.index(o.prize);
                show.add(o, index);
                clock[0] = clock[0].plusMillis(8000);
                double viewer = Wheel.seenClockwise(Wheel.boneRadians(show.angle()));
                Wheel.Segment shown = wheel.segments().get(Wheel.under(viewer));
                assertEquals(o.prize, shown.id(), "the wheel stopped on another segment than the prize");
                assertTrue(o.title.startsWith(shown.label()), o.title + " is not named like the segment " + shown.label());
                int n = today.merge(shown.id(), 1, Integer::sum);
                if (shown.dailyStock() > 0) assertTrue(n <= shown.dailyStock(), shown.id() + " shown after it was sold out");
                show.update();
                clock[0] = clock[0].plusMillis(2600);
                show.update();
                seen.merge(shown.id(), 1, Integer::sum);
                }
            }
        }
        assertTrue(ended.size() > 12 * 400, "some spins won a free spin");
        for (Wheel.Segment s : wheel.segments()) assertTrue(seen.containsKey(s.id()), "never landed on " + s.id());
        // Mirror check: 0.1.0 turned the bone the other way, which shows segment 10 - n.
        assertEquals(1, Wheel.under(Wheel.seenClockwise(Wheel.boneRadians(Wheel.turn(0, 1, 5, 0)))));
        assertEquals(9, Wheel.under(Wheel.seenClockwise((float) Math.toRadians(Wheel.turn(0, 1, 5, 0)))));
    }

    @Test
    void halfALineAndAFullDisk() throws Exception {
        Player ana = rich("Ana", 5000);
        till.buy(ana, shelf.items().get("cap"));
        Files.writeString(file, "{\"t\":\"order\",\"id\":\"cut", StandardOpenOption.APPEND);
        restart();
        assertTrue(book.owns(ana.getUniqueId(), "cap"));
        till.buy(ana, shelf.items().get("flag"));
        restart();
        assertTrue(book.owns(ana.getUniqueId(), "flag"));

        org.junit.jupiter.api.Assumptions.assumeTrue(Files.exists(Path.of("/dev/full")));
        try (var out = java.nio.channels.FileChannel.open(Path.of("/dev/full"), StandardOpenOption.WRITE)) {
            var field = Journal.class.getDeclaredField("out");
            var used = Book.class.getDeclaredField("journal");
            field.setAccessible(true);
            used.setAccessible(true);
            var journal = (Journal) used.get(book);
            var good = field.get(journal);
            field.set(journal, out);
            int before = bank.balance(ana.getUniqueId());
            assertEquals(Answer.DISK, till.spin(ana).answer());
            assertEquals(Answer.DISK, till.buy(ana, shelf.items().get("sunglasses")).answer());
            assertEquals(before, bank.balance(ana.getUniqueId()));
            assertTrue(book.grant(ana.getUniqueId(), "Ana", new Reward("board", Reward.Kind.GEAR, "Placa", "", null, "star", "Skate", NOW)));
            assertEquals(1, book.waiting());
            field.set(journal, good);
            journal.retry();
            assertEquals(0, book.waiting());
        }
        restart();
        assertEquals("board", book.grants(ana.getUniqueId()).getFirst().reward().id());
    }

    @Test
    void codesAreUsedOnce() throws Exception {
        assertTrue(book.use("NBN-AAAA-BBBB", "Organizator", NOW));
        assertFalse(book.use("NBN-AAAA-BBBB", "Organizator", NOW));
        restart();
        assertFalse(book.use("NBN-AAAA-BBBB", "Organizator", NOW));
        assertEquals("\"'-20% la bilet\"", ShopModule.cell("-20% la bilet"));
    }

    @Test
    void earningsCountOnlyWhatWasEarnedToday() throws Exception {
        Path ledger = dir.resolve("ledger.jsonl");
        UUID ana = player("Ana").getUniqueId();
        String line = "{\"ts\":\"%s\",\"player\":\"" + ana + "\",\"name\":\"Ana\",\"delta\":%d,\"balance\":1,\"source\":\"%s\",\"reason\":\"%s\"}\n";
        Files.writeString(ledger, line.formatted("2026-12-12T10:00:00Z", 30, "games:maze", "Labirint") + line.formatted(NOW, 20, "games:maze", "Labirint")
                + line.formatted(NOW, 30, "games:maze", "Labirint") + line.formatted(NOW, 25, "refund:IRL Rewards", "ajustare") + line.formatted(NOW, -40, "site:x", "IRL Rewards") + "{\"half");
        Earnings earnings = new Earnings(ledger, ZoneId.of(ZoneOffset.UTC.getId()), LOG);
        earnings.update(day);
        earnings.update(day);
        Earnings.Game maze = Earnings.read(yaml("games.yml")).stream().filter(g -> g.id().equals("maze")).findFirst().orElseThrow();
        assertEquals(50, earnings.total(ana));
        assertEquals(2, earnings.of(ana, maze).rounds());
    }

    /** The organisers' file only holds what they change; it starts empty. */
    @Test
    void ownSettingsGoOnTopOfTheDefaults() throws Exception {
        String bundled = new String(ShopTest.class.getResourceAsStream("/shop.yml").readAllBytes(), StandardCharsets.UTF_8);
        assertEquals(shelf.items(), Shelf.read(ShopModule.overlay(bundled, "# nothing yet\n")).items());
        Shelf changed = Shelf.read(ShopModule.overlay(bundled, "items:\n  flag: {price: 75}\nwheel: {price: 1600}\n"));
        assertEquals(75, changed.items().get("flag").price());
        assertEquals(shelf.items().get("flag").name(), changed.items().get("flag").name());
        assertEquals(1600, changed.wheel().price());
        assertEquals(shelf.items().size(), changed.items().size());
    }

    @Test
    void layoutHasWhatTheShopNeeds() throws Exception {
        Store.Layout layout = Store.Layout.read(new String(ShopTest.class.getResourceAsStream("/shop.json").readAllBytes(), StandardCharsets.UTF_8));
        assertTrue(layout.numbered("shop.rack.").size() >= 8);
        assertTrue(layout.numbered("shop.mirror.").size() >= 3);
    }

    /** docs/RESORT-PLAN.md: no diacritics, never the old words. */
    @Test
    void wordsPlayersSee() throws Exception {
        try (Stream<Path> all = Files.walk(Path.of("src/main"))) {
            for (Path p : all.filter(f -> f.toString().matches(".*\\.(java|yml)")).toList()) {
                int n = 0;
                for (String line : Files.readAllLines(p)) {
                    n++;
                    String where = p + ":" + n + " " + line;
                    assertTrue(line.chars().allMatch(c -> c < 128 || c == 0xBB), where);
                    String text = line.replaceAll("\"NIBIRU\", \"NEBUNIRU\"|Key\\.key\\(\"nibiru\"|[nN]ibiru[A-Z:.\\-/]\\S*|ro\\.nibiru\\S*|nibiru:", "");
                    assertFalse(text.matches("(?i).*\\b(festival|nibiru|beach, please).*") && text.contains("\""), where);
                }
            }
        }
    }
}
