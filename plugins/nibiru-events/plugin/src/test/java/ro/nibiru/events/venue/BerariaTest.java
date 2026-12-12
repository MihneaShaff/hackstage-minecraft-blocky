package ro.nibiru.events.venue;

import static org.junit.jupiter.api.Assertions.*;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import ro.nibiru.events.life.Animations;
import ro.nibiru.events.life.LifeSpec;
import ro.nibiru.events.venue.VenuePlan.Pos;

/** The Beraria overlay: plan bounds and restore safety, seats and bars, every NPC on a standable block, menu, music. */
class BerariaTest {
    private static final VenuePlan PLAN = new VenuePlan("beraria");
    /** Full blocks the plan uses as floors (ey's deck is "deck"). */
    private static final Set<String> FLOORS = Set.of("deck", "spruce_planks", "stripped_spruce_wood", "ochre_froglight",
            "cherry_planks", "stripped_dark_oak_wood", "packed_mud", "hay_block", "moss_block", "dark_oak_planks",
            "stripped_dark_oak_log", "stripped_spruce_log");
    /** Blocks with an inventory or data: VenueOverlay refuses to overwrite them, so a restore would stop on them. */
    private static final List<String> TILES = List.of("barrel", "chest", "campfire", "smoker", "furnace", "sign", "banner",
            "bell", "lectern", "jukebox", "beehive", "bee_nest", "decorated_pot", "brewing_stand", "hopper", "shulker",
            "spawner", "skull", "head", "bed", "dispenser", "dropper", "crafter", "vault", "trial");

    private static YamlConfiguration yaml(String name) throws Exception {
        var config = new YamlConfiguration();
        try (var in = BerariaTest.class.getResourceAsStream("/" + name + ".yml")) {
            config.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return config;
    }

    private static boolean inGarden(int x, int z) {
        return x >= BerariaPlan.X1 && x <= BerariaPlan.X2 && z >= BerariaPlan.Z1 && z <= BerariaPlan.Z2;
    }

    /** The block after the overlay: the plan, else ey's deck at y 79 inside the garden, else air above it. */
    private static String block(int x, int y, int z) {
        String planned = PLAN.blocks.get(new Pos(x, y, z));
        if (planned != null) return planned.replaceFirst("\\[.*", "");
        if (y == 79 && inGarden(x, z)) return "deck";
        return y >= 80 ? "air" : "unknown";
    }

    private static boolean open(String b) {
        return b.equals("air") || b.equals("light");
    }

    /** Walkable.valid on the planned blocks: every column a 0.6-wide mannequin touches. */
    static boolean standable(double x, double y, double z) {
        if (Math.abs(y - Math.floor(y)) > .001) return false;
        int by = (int) Math.floor(y);
        for (int bx = (int) Math.floor(x - .3); bx <= (int) Math.floor(x + .3); bx++)
            for (int bz = (int) Math.floor(z - .3); bz <= (int) Math.floor(z + .3); bz++)
                if (!FLOORS.contains(block(bx, by - 1, bz)) || !open(block(bx, by, bz)) || !open(block(bx, by + 1, bz)))
                    return false;
        return true;
    }

    private static double[] world(double[] anchor, double[] offset) {
        double r = Math.toRadians(anchor[3]);
        double fx = -Math.sin(r), fz = Math.cos(r), rx = -Math.cos(r), rz = -Math.sin(r);
        return new double[]{anchor[0] + rx * offset[0] + fx * offset[2], anchor[1] + offset[1], anchor[2] + rz * offset[0] + fz * offset[2]};
    }

    private static double[] anchor(String id) throws Exception {
        var a = yaml("zones").getConfigurationSection("anchors." + id);
        assertNotNull(a, id);
        return new double[]{a.getDouble("x"), a.getDouble("y"), a.getDouble("z"), a.getDouble("yaw")};
    }

    private static Map<String, LifeSpec.Area> areas() throws Exception {
        var staff = yaml("venue-staff");
        var out = new LinkedHashMap<String, LifeSpec.Area>();
        for (String id : staff.getKeys(false)) if (id.startsWith("beraria-")) out.put(id, LifeSpec.area(id, staff.getConfigurationSection(id)));
        return out;
    }

    @Test void planStaysInsideTheGardenAndRestores() {
        assertFalse(PLAN.blocks.isEmpty());
        for (var e : PLAN.blocks.entrySet()) {
            Pos p = e.getKey();
            assertTrue(inGarden(p.x(), p.z()), "outside ey's garden: " + p);
            assertTrue(p.y() >= 79 && p.y() <= 87, p.toString());
            // ey's hall (barrel counter at z -184, kegs at z -194) and its eaves stay untouched.
            assertTrue(p.z() >= BerariaPlan.Z1, p.toString());
            for (String tile : TILES) assertFalse(e.getValue().contains(tile), "protected block in plan: " + e);
        }
        // ey's string-light posts on the two border rows and his inlay border stay.
        for (int x = -286; x <= -226; x += 12)
            for (int z : new int[]{BerariaPlan.Z1, BerariaPlan.Z2})
                for (int y = 79; y <= 86; y++) assertFalse(PLAN.blocks.containsKey(new Pos(x, y, z)), "post " + x + " " + z);
        // ey's festoon beads (Kit.stringLights: posts 6 high, 1.6 sag, diagonals 12 wide) hang free of every new block.
        for (int x = BerariaPlan.X1; x < BerariaPlan.X2; x += 12)
            for (int[] line : new int[][]{{x, BerariaPlan.Z1, x + 12, BerariaPlan.Z2}, {x + 12, BerariaPlan.Z1, x, BerariaPlan.Z2}}) {
                double len = Math.hypot(line[2] - line[0], line[3] - line[1]);
                int beads = (int) (len / .8);
                for (int i = 1; i < beads; i++) {
                    double t = (double) i / beads, bx = line[0] + .5 + (line[2] - line[0]) * t, bz = line[1] + .5 + (line[3] - line[1]) * t;
                    double by = 80 + 6 - .2 - Math.min(1.6, len * .06) * 4 * t * (1 - t);
                    for (double dx : new double[]{-.15, .15})
                        for (double dz : new double[]{-.15, .15})
                            for (double dy : new double[]{-.15, .15}) {
                                String b = block((int) Math.floor(bx + dx), (int) Math.floor(by + dy), (int) Math.floor(bz + dz));
                                assertTrue(open(b) || b.equals("deck"), "bead at " + bx + " " + by + " " + bz + " inside " + b);
                            }
                }
            }
        for (String other : List.of("central", "vip", "ziplines", "backstage", "spacetheatre", "fool"))
            assertTrue(Collections.disjoint(PLAN.blocks.keySet(), new VenuePlan(other).blocks.keySet()), other);
        assertTrue(VenueService.NAMES.contains("beraria"));
    }

    @Test void threeBarsAndAChairForEveryBench() throws Exception {
        assertEquals(3, BerariaPlan.BARS.size());
        assertEquals(6, PLAN.stops.stream().filter(VenuePlan.Stop::bar).count());
        var seats = PLAN.stops.stream().filter(s -> !s.bar()).map(VenuePlan.Stop::pos).toList();
        assertEquals(BerariaPlan.PICNICS.size() * 6, new HashSet<>(seats).size());
        for (Pos p : seats) {
            String b = PLAN.blocks.get(p);
            assertTrue(b.startsWith("spruce_stairs[facing="), b);
            assertEquals("air", PLAN.blocks.get(new Pos(p.x(), p.y() + 1, p.z())));
            float yaw = Beraria.seatYaw(b);
            // The seated player looks at the table top.
            int dz = (int) Math.round(Math.cos(Math.toRadians(yaw)));
            assertEquals("spruce_slab[type=top]", PLAN.blocks.get(new Pos(p.x(), p.y(), p.z() + dz)));
        }
        for (var bar : BerariaPlan.BARS) {
            assertEquals(bar.id(), Beraria.barAt(bar.x() - 2));
            assertEquals(bar.id(), Beraria.barAt(bar.x() + 2));
            for (int dx = -3; dx <= 3; dx++)
                assertEquals("stripped_spruce_wood", PLAN.blocks.get(new Pos(bar.x() + dx, 80, BerariaPlan.COUNTER_Z)));
        }
        var models = new TreeSet<String>();
        PLAN.pieces.forEach(p -> models.add(p.model()));
        for (String model : models) {
            assertTrue(model.startsWith("beraria_"), model);
            assertTrue(Files.exists(Path.of("../../../models/beraria/" + model + ".bbmodel")), "missing model " + model);
        }
    }

    @Test void everyNpcStandsOnARealBlock() throws Exception {
        var areas = areas();
        assertEquals(Set.of("beraria-band", "beraria-bars", "beraria-guests"), areas.keySet());
        var all = new ArrayList<double[]>();
        for (var area : areas.values()) {
            double[] anchor = anchor(area.center());
            assertArrayEquals(area.fallback(), anchor, 1e-9, area.id() + ": at must match the anchor");
            for (var npc : area.npcs().values()) {
                String id = area.id() + "/" + npc.id();
                double[] home = world(anchor, npc.offset());
                assertTrue(standable(home[0], home[1], home[2]), id + " at " + Arrays.toString(home));
                if (npc.pose().equals("seated"))
                    assertEquals("hay_block", block((int) Math.floor(home[0]), (int) home[1] - 1, (int) Math.floor(home[2])), id);
                for (double[] other : all)
                    assertTrue(Math.hypot(other[0] - home[0], other[2] - home[2]) >= .9 || other[1] != home[1], id + " crowds another NPC");
                all.add(home);
                route(id, anchor, home, npc.path());
            }
        }
        // The base beergarden cast (life.yml) keeps valid homes and routes on top of the overlay; the bartender behind
        // ey's barrel counter in the hall stands outside it.
        var base = LifeSpec.area("beergarden", yaml("life").getConfigurationSection("areas.beergarden"));
        int checked = 0;
        for (var npc : base.npcs().values()) {
            double[] home = world(base.fallback(), npc.offset());
            if (!inGarden((int) Math.floor(home[0]), (int) Math.floor(home[2]))) continue;
            checked++;
            assertTrue(standable(home[0], home[1], home[2]), "beergarden/" + npc.id());
            route("beergarden/" + npc.id(), base.fallback(), home, npc.path());
        }
        assertTrue(checked >= 4, "beergarden cast inside the garden: " + checked);
    }

    /** Like LifeService.check: level legs of at most eight blocks, every tenth of a block standable, back home. */
    private static void route(String id, double[] anchor, double[] home, List<double[]> path) {
        var stops = new ArrayList<double[]>();
        stops.add(home);
        path.forEach(p -> stops.add(world(anchor, p)));
        for (int i = 1; i <= path.size() + 1 && stops.size() > 1; i++) check(id, stops.get(i - 1), stops.get(i % stops.size()));
    }

    private static void check(String id, double[] a, double[] b) {
        assertEquals(a[1], b[1], 1e-9, id + ": leg changes height");
        double d = Math.hypot(b[0] - a[0], b[2] - a[2]);
        assertTrue(d <= 8, id + ": leg longer than 8");
        int n = Math.max(1, (int) Math.ceil(d * 10));
        for (int k = 1; k <= n; k++) {
            double x = a[0] + (b[0] - a[0]) * k / n, z = a[2] + (b[2] - a[2]) * k / n;
            assertTrue(standable(x, a[1], z), id + ": blocked at " + x + " " + z);
        }
    }

    @Test void scenesUseKnownNpcsAndFollowTheSong() throws Exception {
        for (var area : areas().values()) {
            for (var beat : area.scene().beats()) {
                assertTrue(beat.npc().endsWith("*") || area.npcs().containsKey(beat.npc()), area.id() + ": " + beat.npc());
                assertTrue(beat.anim().isEmpty() || Animations.NAMES.contains(beat.anim()), area.id() + ": " + beat.anim());
                assertTrue(beat.at() < area.scene().every());
                // Grooving NPCs dance non-stop; scene gestures go to the others.
                if (!beat.anim().isEmpty()) assertFalse(area.groove().selects(beat.npc().replace("*", "")), area.id() + ": " + beat.npc());
            }
        }
        var band = areas().get("beraria-band");
        assertEquals(BandSet.BPM, band.groove().bpm(), 1e-9);
        assertEquals(BandSet.LOOP_STEPS * BandSet.STEP_MS / 1000.0, band.scene().every(), 1e-9);
        for (String musician : List.of("solista", "chitara", "toba"))
            assertArrayEquals(Beraria.MUSICIANS.get(musician), band.npcs().get(musician).offset(), 1e-9, musician);
    }

    @Test void defaultMenuIsAlcoholFree() throws Exception {
        var menu = BarDrink.menu(yaml("beraria").getStringList("menu"));
        assertEquals(10, menu.size());
        for (String bar : BarDrink.BARS) {
            var drinks = BarDrink.of(menu, bar);
            assertTrue(drinks.size() >= 1 && drinks.size() <= BarDrink.PER_BAR, bar);
            var slots = new HashSet<Integer>();
            for (int i = 0; i < drinks.size(); i++) {
                int slot = BarDrink.slot(i, drinks.size());
                assertTrue(slot >= 0 && slot < 9 && slots.add(slot));
            }
        }
        for (var d : menu) {
            assertTrue(BarDrink.alcoholFree(d.name()), d.name());
            assertTrue(Files.exists(Path.of("../../../resourcepack/assets/nibiru/items/drink/" + d.id() + ".json")), d.id());
        }
        assertEquals(4, BarDrink.slot(0, 1));
        assertEquals(List.of(1, 3, 5, 7), List.of(BarDrink.slot(0, 4), BarDrink.slot(1, 4), BarDrink.slot(2, 4), BarDrink.slot(3, 4)));
        for (String bad : new String[]{"halba | bere0 | Bere blonda | 15 lei", "fresh | cola | Cuba Libre cu rom | 10 lei",
                "halba | bere0 | Vin fiert | 15 lei", "bar | bere0 | Bere fara alcool | 15 lei", "halba | whisky | Apa | 5 lei",
                "halba | apa | Apa | 0 lei", "halba | apa | Apa | 5 euro", "halba | apa | Apă | 5 lei", "halba | apa | Apa"})
            assertThrows(IllegalArgumentException.class, () -> BarDrink.parse(bad), bad);
        assertThrows(IllegalArgumentException.class, () -> BarDrink.menu(List.of("halba | apa | Apa | 5 lei", "halba | apa | Apa plata | 5 lei")));
        assertThrows(IllegalArgumentException.class, () -> BarDrink.menu(List.of("halba | apa | Apa | 5 lei")));
        assertEquals(new BarDrink("halba", "bere0", "Bere fara alcool", 15), BarDrink.parse(" halba|bere0 |Bere fara alcool| 15 lei "));
    }

    @Test void bandLoopsOnTheClock() {
        assertEquals(250, BandSet.STEP_MS);
        assertEquals(144, BandSet.LOOP_STEPS);
        assertEquals(7, BandSet.step(7 * BandSet.STEP_MS + 249));
        assertEquals(BandSet.at(5), BandSet.at(5 + 7L * BandSet.LOOP_STEPS));
        assertEquals(BandSet.at(3), BandSet.at(3 - BandSet.LOOP_STEPS));
        for (int s = 0; s < BandSet.LOOP_STEPS; s++) {
            for (var note : BandSet.at(s)) {
                assertTrue(note.key() >= 0 && note.key() <= 24, s + " " + note);
                assertTrue(note.sound().startsWith("minecraft:block.note_block."), note.sound());
                assertTrue(List.of("voce", "chitara", "toba").contains(note.voice()));
                assertTrue(note.volume() > 0 && note.volume() <= 2);
            }
            if (s < BandSet.SONG_STEPS && s % BandSet.BAR == 0)
                assertTrue(BandSet.at(s).stream().anyMatch(n -> n.voice().equals("chitara")), "bar " + s / 8 + " starts with a chord");
            if (s > BandSet.SONG_STEPS) assertTrue(BandSet.at(s).isEmpty(), "applause break " + s);
        }
        assertEquals(1f, new BandSet.Note("x", 12, 1, "voce").pitch(), 1e-6);
        assertEquals(2f, new BandSet.Note("x", 24, 1, "voce").pitch(), 1e-6);
        assertEquals(66, BandSet.midi("F#4"));
        assertTrue(BandSet.playing(0) && !BandSet.playing(BandSet.SONG_STEPS) && BandSet.chorus(BandSet.SONG_STEPS / 2));
    }

    @Test void seatsFaceTheirTable() {
        assertEquals(0, Beraria.seatYaw("spruce_stairs[facing=north]"));
        assertEquals(180, Beraria.seatYaw("spruce_stairs[facing=south]"));
        assertEquals(90, Beraria.seatYaw("spruce_stairs[facing=east]"));
        assertEquals(-90, Beraria.seatYaw("spruce_stairs[facing=west]"));
    }
}
