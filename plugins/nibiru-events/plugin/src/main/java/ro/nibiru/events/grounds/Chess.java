package ro.nibiru.events.grounds;

import io.papermc.paper.event.player.PlayerArmSwingEvent;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.fixture.model.FixtureModels;
import ro.nibiru.events.grounds.chess.BoardMap;
import ro.nibiru.events.grounds.chess.ChessBot;
import ro.nibiru.events.grounds.chess.ChessGame;
import ro.nibiru.events.grounds.chess.Move;
import ro.nibiru.events.grounds.chess.PieceShapes;
import ro.nibiru.events.grounds.chess.Position;
import ro.nibiru.events.life.MatchNpc;
import ro.nibiru.events.util.EventClock;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/**
 * SAH GIGANT: real chess on ey's 16 x 16 board, with big block-display pieces that glide between tiles. Two players
 * take the white (north) and black (south) podiums, or one player meets the NPC after a short wait. See
 * docs/CHESS-MAZE.md.
 */
public final class Chess extends Venue {
    static final long LOBBY_MS = 10_000, MOVE_MS = 60_000, NPC_DELAY_MS = 1_600, RESET_MS = 8_000, RESIGN_MS = 4_000;
    static final double AUDIENCE = 40, PLAY_RADIUS = 30, REACH_BONUS = 20;
    static final int WIN_HUMAN = 40, WIN_NPC = 30, DRAW = 15, LOSS = 8, PAID_PER_DAY = 3, PAY_COOLDOWN_S = 600;
    private static final Color GREEN = Color.fromRGB(0x5cff7a), RED = Color.fromRGB(0xff4f5e), GOLD = Color.fromRGB(0xffd34d),
            GREY = Color.fromRGB(0xd8d8e8);

    private enum Phase { IDLE, LOBBY, PLAY, OVER }

    /** One piece on the board: its block displays and an animation generation (newer glides cancel older steps). */
    private static final class Stack {
        final int piece;
        final List<BlockDisplay> parts = new ArrayList<>();
        int generation;

        Stack(int piece) {
            this.piece = piece;
        }
    }

    private record Step(long at, Runnable action) { }

    private final NamespacedKey reachKey;
    private final Map<Integer, Stack> pieces = new HashMap<>();
    /** Captured pieces still flying off the board. */
    private final Set<Stack> fallen = new LinkedHashSet<>();
    private final List<Step> steps = new ArrayList<>();
    private final Set<Player> audience = new LinkedHashSet<>();
    private final Map<UUID, Long> lastInput = new HashMap<>();
    private final Map<UUID, Long> resignArmed = new HashMap<>();
    private final Player[] seats = new Player[2];        // 0 white, 1 black; null = empty or NPC
    private final boolean[] bot = new boolean[2];
    private final List<TextDisplay> boards = new ArrayList<>();
    private Location corner;
    private Phase phase = Phase.IDLE;
    private ChessGame game;
    private MatchNpc npc;
    private boolean thinking;
    private int selected = -1, lastFrom = -1, lastTo = -1;
    private long lobbyEnd, turnStart, npcAt, resetAt, lastMoveAt, audienceAt, effectsAt, hudAt;
    private String lastMove = "";

    public Chess(NibiruEventsPlugin plugin, FixtureModels models, ZoneId zone) {
        super(plugin, models, zone, "chess");
        reachKey = new NamespacedKey(plugin, "chess_reach");
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 20, 1);
        // The host by the board (life.yml, operators: op-chess) seats players; the podiums still work for whoever stands on one.
        plugin.life().duty("op-chess", "*", ro.nibiru.events.life.Duty.of(p -> {
            int mine = sideOf(p);
            return seat(p, mine >= 0 ? (mine == 0 ? "white" : "black") : seats[0] == null ? "white" : "black");
        }).when(() -> active && !entities.isEmpty()).label(() -> phase == Phase.PLAY || phase == Phase.OVER
                ? "<white><b>SAH GIGANT</b></white>\n<gray>Partida in curs" : "<white><b>SAH GIGANT</b></white>\n<white>Click dreapta: joaca"));
    }

    private static long now() {
        return EventClock.now().toEpochMilli();
    }

    // ------------------------------------------------------------------ venue

    @Override
    void layout() {
        corner = anchor("chess");
        origin = corner.clone().add(BoardMap.SIZE / 2.0, 0, BoardMap.SIZE / 2.0);
        // ey's block pieces (Fun.chess): one column per piece at the tile's north-west block, up to four blocks high.
        for (int file = 0; file < 8; file++) {
            for (int z : new int[]{0, 2, 12, 14}) {
                for (int y = 0; y < 4; y++) block(corner, file * 2, y, z, "air");
            }
        }
    }

    private Location local(double x, double y, double z) {
        return corner.clone().add(x, y, z);
    }

    private Location tile(int square, double lift) {
        return local(BoardMap.centreX(square), lift, BoardMap.centreZ(square));
    }

    private Location seat(int side) {
        Location at = local(BoardMap.SIZE / 2.0, 0, side == 0 ? -2.5 : BoardMap.SIZE + 2.5);
        at.setYaw(side == 0 ? 0 : 180);
        return at;
    }

    @Override
    void spawn() {
        for (int side = 0; side < 2; side++) {
            Location at = seat(side);
            plinth(at, side == 0);
            TextDisplay label = text(at.clone().add(0, 2.3, 0), side == 0
                    ? "<white><b>ALB</b></white>\n<gray>Gazda te aseaza la masa"
                    : "<dark_gray><b>NEGRU</b></dark_gray>\n<gray>Gazda te aseaza la masa", 0.8f);
            label.setBackgroundColor(Color.fromARGB(150, 20, 20, 30));
            Interaction hit = world.spawn(at, Interaction.class, i -> {
                i.setVisibleByDefault(false);
                i.setInteractionWidth(1.4f);
                i.setInteractionHeight(2.0f);
                i.setResponsive(true);
            });
            target(hit, side == 0 ? "white" : "black");
            show(hit);
        }
        boards.clear();
        for (double x : new double[]{-1.6, BoardMap.SIZE + 1.6}) {
            boards.add(text(local(x, 3.4, BoardMap.SIZE / 2.0), "", 1.0f));
        }
        resetPieces(Position.start());
        phase = Phase.IDLE;
        scoreboard();
    }

    private TextDisplay text(Location at, String message, float scale) {
        TextDisplay d = world.spawn(at, TextDisplay.class, t -> {
            t.setVisibleByDefault(false);
            t.text(Text.mm(message));
            t.setBillboard(Display.Billboard.VERTICAL);
            t.setBrightness(new Display.Brightness(15, 15));
            t.setLineWidth(260);
            var tr = t.getTransformation();
            tr.getScale().set(scale);
            t.setTransformation(tr);
        });
        entities.add(Props.tag(d, id));
        show(d);
        return d;
    }

    private void plinth(Location at, boolean white) {
        BlockData stone = plugin.getServer().createBlockData(white ? "minecraft:smooth_quartz" : "minecraft:polished_blackstone");
        BlockDisplay d = world.spawn(at, BlockDisplay.class, b -> {
            b.setVisibleByDefault(false);
            b.setBlock(stone);
            b.setTransformation(new Transformation(new Vector3f(-0.6f, 0, -0.6f), new Quaternionf(), new Vector3f(1.2f, 0.3f, 1.2f), new Quaternionf()));
        });
        entities.add(Props.tag(d, id));
        show(d);
    }

    // ------------------------------------------------------------------ pieces

    private Stack spawnStack(int square, int piece) {
        Stack stack = new Stack(piece);
        int color = Integer.signum(piece);
        BlockData body = plugin.getServer().createBlockData(color > 0 ? "minecraft:smooth_quartz" : "minecraft:polished_blackstone");
        BlockData accent = plugin.getServer().createBlockData("minecraft:gold_block");
        Location at = tile(square, 0);
        for (PieceShapes.Part part : PieceShapes.parts(Math.abs(piece), color)) {
            Quaternionf turn = new Quaternionf().rotateY((float) Math.toRadians(part.yaw()));
            Vector3f half = turn.transform(new Vector3f((float) part.sx() / 2, 0, (float) part.sz() / 2));
            Vector3f translation = new Vector3f((float) part.cx(), (float) part.y(), (float) part.cz()).sub(half);
            BlockDisplay d = world.spawn(at, BlockDisplay.class, b -> {
                b.setVisibleByDefault(false);
                b.setBlock(part.accent() ? accent : body);
                b.setBrightness(new Display.Brightness(12, 15));
                b.setShadowRadius(0);
                b.setTransformation(new Transformation(translation, turn,
                        new Vector3f((float) part.sx(), (float) part.sy(), (float) part.sz()), new Quaternionf()));
            });
            Props.tag(d, id);
            show(d);
            stack.parts.add(d);
        }
        return stack;
    }

    private void removeStack(Stack stack) {
        if (stack == null) return;
        stack.generation++;
        stack.parts.forEach(Entity::remove);
        stack.parts.clear();
    }

    private void clearPieces() {
        pieces.values().forEach(this::removeStack);
        pieces.clear();
        fallen.forEach(this::removeStack);
        fallen.clear();
        steps.clear();
    }

    private void resetPieces(Position position) {
        clearPieces();
        for (int sq = 0; sq < 64; sq++) {
            int piece = position.at(sq);
            if (piece != 0) pieces.put(sq, spawnStack(sq, piece));
        }
    }

    private static void go(Stack stack, Location at, int ticks) {
        for (BlockDisplay d : stack.parts) {
            d.setTeleportDuration(ticks);
            d.teleport(at);
        }
    }

    private void later(long at, Stack stack, Runnable action) {
        int generation = stack.generation;
        steps.add(new Step(at, () -> {
            if (stack.generation == generation) action.run();
        }));
    }

    /** Lift, slide, set down. The knight hops higher. */
    private void glide(Stack stack, int from, int to, boolean hop) {
        stack.generation++;
        long time = now();
        double lift = hop ? 1.6 : 0.7;
        double distance = Math.hypot(BoardMap.centreX(from) - BoardMap.centreX(to), BoardMap.centreZ(from) - BoardMap.centreZ(to));
        int slide = (int) Math.max(6, Math.min(20, Math.round(distance * 1.6)));
        go(stack, tile(from, lift), 4);
        later(time + 200, stack, () -> go(stack, tile(to, lift), slide));
        later(time + 200 + slide * 50L, stack, () -> {
            go(stack, tile(to, 0), 4);
            effects(p -> p.playSound(tile(to, 0), "minecraft:block.stone.place", 1.2f, 0.7f));
        });
    }

    private void knockOut(Stack stack, int square) {
        if (stack == null) return;
        stack.generation++;
        fallen.add(stack);
        long time = now();
        Location at = tile(square, 0);
        double side = BoardMap.centreX(square) < BoardMap.SIZE / 2.0 ? -1 : 1;
        later(time + 350, stack, () -> {
            go(stack, at.clone().add(side * 2.5, 3.5, 0), 10);
            effects(p -> {
                p.spawnParticle(Particle.EXPLOSION, at.clone().add(0, 1, 0), 2, 0.3, 0.5, 0.3, 0);
                p.playSound(at, "minecraft:entity.armor_stand.break", 1, 0.8f);
            });
        });
        later(time + 900, stack, () -> {
            effects(p -> p.spawnParticle(Particle.CLOUD, at.clone().add(side * 2.5, 4, 0), 14, 0.4, 0.4, 0.4, 0.02));
            removeStack(stack);
            fallen.remove(stack);
        });
    }

    private void glow(int square, boolean on) {
        Stack stack = pieces.get(square);
        if (stack == null) return;
        for (BlockDisplay d : stack.parts) {
            d.setGlowColorOverride(GOLD);
            d.setGlowing(on);
        }
    }

    // ------------------------------------------------------------------ audience

    private List<Entity> everything() {
        List<Entity> all = new ArrayList<>(entities);
        pieces.values().forEach(s -> all.addAll(s.parts));
        fallen.forEach(s -> all.addAll(s.parts));
        return all;
    }

    private void show(Entity e) {
        for (Player p : audience) if (p.isOnline()) p.showEntity(plugin, e);
    }

    private void refreshAudience() {
        List<Player> near = Props.playersNear(origin, AUDIENCE);
        for (Player p : List.copyOf(audience)) {
            if (near.contains(p) && p.isOnline()) continue;
            audience.remove(p);
            if (p.isOnline()) for (Entity e : everything()) p.hideEntity(plugin, e);
        }
        for (Player p : near) if (audience.add(p)) for (Entity e : everything()) p.showEntity(plugin, e);
    }

    private void effects(java.util.function.Consumer<Player> each) {
        for (Player p : audience) if (p.isOnline()) each.accept(p);
    }

    // ------------------------------------------------------------------ seats and input

    private int sideOf(Player p) {
        return p.equals(seats[0]) ? 0 : p.equals(seats[1]) ? 1 : -1;
    }

    private static int color(int side) {
        return side == 0 ? Position.WHITE : Position.BLACK;
    }

    @EventHandler(ignoreCancelled = true)
    public void seatClick(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        String name = hits.get(e.getRightClicked().getUniqueId());
        if (name == null) return;
        e.setCancelled(true);
        seat(e.getPlayer(), name);
    }

    /** A podium or the host: takes the seat (true), or leaves / resigns for a seated player. */
    boolean seat(Player p, String name) {
        lastInput.put(p.getUniqueId(), now());
        int side = name.equals("white") ? 0 : 1, mine = sideOf(p);
        if (mine >= 0) {
            if (mine != side) {
                p.sendActionBar(Text.mm("<gray>Acesta e podiumul adversarului"));
            } else if (phase == Phase.LOBBY) {
                leave(p, "<gray>Ai iesit de la masa.");
            } else if (phase == Phase.PLAY) {
                long armed = resignArmed.getOrDefault(p.getUniqueId(), 0L);
                if (now() - armed <= RESIGN_MS) resign(p);
                else {
                    resignArmed.put(p.getUniqueId(), now());
                    p.sendActionBar(Text.mm("<yellow>Click din nou in 4s ca sa abandonezi"));
                }
            }
            return false;
        }
        if (phase == Phase.PLAY || phase == Phase.OVER) {
            p.sendActionBar(Text.mm("<yellow>Partida in curs • urmareste mutarile aici"));
            return false;
        }
        if (seats[side] != null) {
            p.sendActionBar(Text.mm("<red>Locul e ocupat"));
            return false;
        }
        seats[side] = p;
        p.playSound(p.getLocation(), "minecraft:block.note_block.pling", 1, 1.4f);
        if (phase == Phase.IDLE) {
            phase = Phase.LOBBY;
            lobbyEnd = now() + LOBBY_MS;
            p.sendMessage(Text.prefixed("Joci cu " + (side == 0 ? "<white>Albul</white>" : "<dark_gray>Negrul</dark_gray>")
                    + ". Daca nu vine nimeni in 10s, joci contra unui NPC."));
        } else {
            start();
        }
        scoreboard();
        return true;
    }

    @EventHandler
    public void quit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        audience.remove(p);
        lastInput.remove(p.getUniqueId());
        resignArmed.remove(p.getUniqueId());
        if (sideOf(p) < 0) return;
        if (phase == Phase.PLAY) resign(p);
        else leave(p, "");
    }

    /** Right click on the board (a block or the air). */
    @EventHandler
    public void use(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (input(e.getPlayer())) e.setCancelled(true);
    }

    /** Left click works the same way (it reaches across the whole board even without a block in range). */
    @EventHandler
    public void swing(PlayerArmSwingEvent e) {
        if (e.getHand() == EquipmentSlot.HAND) input(e.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void breakBoard(BlockBreakEvent e) {
        if (!active || corner == null || e.getPlayer().getGameMode() == GameMode.CREATIVE) return;
        var b = e.getBlock();
        if (b.getWorld() == world && b.getX() >= corner.getBlockX() - 1 && b.getX() <= corner.getBlockX() + BoardMap.SIZE
                && b.getZ() >= corner.getBlockZ() - 1 && b.getZ() <= corner.getBlockZ() + BoardMap.SIZE
                && b.getY() >= corner.getBlockY() - 1 && b.getY() <= corner.getBlockY() + 4) e.setCancelled(true);
    }

    private double[] heights(Position position) {
        double[] h = new double[64];
        for (int sq = 0; sq < 64; sq++) {
            int piece = position.at(sq);
            h[sq] = piece == 0 ? 0 : PieceShapes.height(Math.abs(piece));
        }
        return h;
    }

    /** Handles a click by a seated player. True when it was aimed at the board. */
    private boolean input(Player p) {
        int side = sideOf(p);
        if (side < 0 || corner == null) return false;
        long time = now();
        Long previous = lastInput.put(p.getUniqueId(), time);
        if (previous != null && time - previous < 180) return true;
        if (phase != Phase.PLAY) {
            p.sendActionBar(Text.mm("<yellow>Asteptam startul partidei"));
            return false;
        }
        Location eye = p.getEyeLocation();
        var dir = eye.getDirection();
        int square = BoardMap.pick(eye.getX() - corner.getX(), eye.getY() - corner.getY(), eye.getZ() - corner.getZ(),
                dir.getX(), dir.getY(), dir.getZ(), heights(game.position()), 48);
        if (square < 0) return false;
        Position position = game.position();
        if (position.side() != color(side)) {
            p.sendActionBar(Text.mm("<gray>Nu e randul tau"));
            return true;
        }
        int piece = position.at(square);
        if (piece != 0 && Integer.signum(piece) == color(side)) {
            if (selected >= 0) glow(selected, false);
            selected = square;
            List<Move> moves = position.movesFrom(square);
            glow(square, true);
            p.playSound(p.getLocation(), "minecraft:ui.button.click", 0.6f, 1.6f);
            p.sendActionBar(Text.mm(moves.isEmpty() ? "<red>" + ChessGame.NAMES[Math.abs(piece)] + " blocat"
                    : "<green>" + ChessGame.NAMES[Math.abs(piece)] + " " + Position.name(square) + "<white> • alege patratul verde"));
            return true;
        }
        if (selected < 0) {
            p.sendActionBar(Text.mm("<yellow>Alege mai intai o piesa " + (side == 0 ? "alba" : "neagra")));
            return true;
        }
        Move move = game.find(selected, square);
        if (move == null) {
            p.playSound(p.getLocation(), "minecraft:block.note_block.bass", 0.8f, 0.7f);
            p.sendActionBar(Text.mm(position.inCheck() ? "<red>Mutare ilegala • esti in sah!" : "<red>Mutare ilegala"));
            glow(selected, false);
            selected = -1;
            return true;
        }
        perform(move);
        return true;
    }

    // ------------------------------------------------------------------ game flow

    private void start() {
        long time = now();
        game = new ChessGame();
        for (int side = 0; side < 2; side++) {
            bot[side] = seats[side] == null;
            Player p = seats[side];
            if (p == null) continue;
            var reach = p.getAttribute(Attribute.BLOCK_INTERACTION_RANGE);
            if (reach != null && reach.getModifier(reachKey) == null) {
                reach.addTransientModifier(new AttributeModifier(reachKey, REACH_BONUS, AttributeModifier.Operation.ADD_NUMBER));
            }
            p.sendMessage(Text.prefixed("<gold>SAH GIGANT</gold> • joci cu " + (side == 0 ? "Albul (nord)" : "Negrul (sud)")
                    + ". Click pe o piesa, apoi pe un patrat verde. " + MOVE_MS / 1000 + "s pe mutare."
                    + " Click de doua ori pe podium ca sa abandonezi."));
        }
        if (bot[0] || bot[1]) {
            int side = bot[0] ? 0 : 1;
            npc = new MatchNpc(plugin, seat(side));
            Player human = seats[1 - side];
            if (human != null) human.sendMessage(Text.prefixed("Joci contra unui NPC."));
        }
        phase = Phase.PLAY;
        selected = lastFrom = lastTo = -1;
        lastMove = "";
        turnStart = time;
        npcAt = time + NPC_DELAY_MS;
        effects(p -> p.playSound(origin, "minecraft:block.note_block.chime", 1, 1));
        scoreboard();
    }

    private void perform(Move move) {
        Position before = game.position();
        int mover = before.side();
        String description = ChessGame.describe(before, move);
        int captured = before.capturedSquare(move);
        boolean castle = before.isCastle(move);
        if (!game.play(move)) return;
        if (selected >= 0) glow(selected, false);
        selected = -1;
        Stack stack = pieces.remove(move.from());
        if (captured >= 0) knockOut(pieces.remove(captured), captured);
        if (stack != null) {
            pieces.put(move.to(), stack);
            glide(stack, move.from(), move.to(), Math.abs(stack.piece) == Position.KNIGHT);
            if (move.promo() != 0) promote(stack, move.to(), mover * move.promo());
        }
        if (castle) {
            boolean kingSide = move.to() > move.from();
            int rookFrom = kingSide ? move.from() + 3 : move.from() - 4, rookTo = kingSide ? move.from() + 1 : move.from() - 1;
            Stack rook = pieces.remove(rookFrom);
            if (rook != null) {
                pieces.put(rookTo, rook);
                glide(rook, rookFrom, rookTo, true);
            }
        }
        lastFrom = move.from();
        lastTo = move.to();
        long time = now();
        lastMoveAt = time;
        turnStart = time;
        npcAt = time + NPC_DELAY_MS;
        boolean check = game.position().inCheck() && !game.over();
        lastMove = "<white>" + ChessGame.color(mover) + "</white>: " + description + (check ? " <red><b>• SAH!</b>" : "");
        for (Player p : audience) {
            if (p.isOnline() && sideOf(p) < 0) p.sendActionBar(Text.mm(lastMove));
        }
        if (check) effects(p -> p.playSound(origin, "minecraft:block.note_block.bell", 1, 1.2f));
        hudAt = 0;
        if (game.over()) {
            int winner = game.winner();
            finish(winner == 0 ? 0 : winner == Position.WHITE ? 1 : -1, ChessGame.reason(game.end()), true);
        }
        scoreboard();
    }

    private void promote(Stack pawn, int square, int queen) {
        long time = now();
        later(time + 1_700, pawn, () -> {
            if (pieces.get(square) != pawn) return;
            removeStack(pawn);
            pieces.put(square, spawnStack(square, queen));
            effects(p -> {
                p.spawnParticle(Particle.TOTEM_OF_UNDYING, tile(square, 1.5), 40, 0.4, 0.8, 0.4, 0.2);
                p.playSound(tile(square, 0), "minecraft:entity.player.levelup", 1, 1.2f);
            });
        });
    }

    private void resign(Player p) {
        int side = sideOf(p);
        if (side < 0 || phase != Phase.PLAY) return;
        finish(side == 0 ? -1 : 1, (side == 0 ? "Albul" : "Negrul") + " a abandonat", false);
    }

    /** {@code winner}: 1 white, -1 black, 0 draw. {@code played} false for resignation and timeout. */
    private void finish(int winner, String reason, boolean played) {
        if (phase != Phase.PLAY) return;
        phase = Phase.OVER;
        resetAt = now() + RESET_MS;
        if (selected >= 0) glow(selected, false);
        selected = -1;
        String result = winner == 0 ? "Remiza" : "Castiga " + (winner > 0 ? "Albul" : "Negrul");
        String names = name(0) + " <gray>vs</gray> " + name(1);
        for (Player p : Props.playersNear(origin, AUDIENCE)) {
            p.sendMessage(Text.prefixed("<gold>SAH GIGANT</gold> • " + names + " • <yellow>" + result + "</yellow> <gray>(" + reason + ")"));
        }
        if (winner != 0) {
            int king = game.position().king(winner > 0 ? Position.WHITE : Position.BLACK);
            if (king >= 0) effects(p -> {
                p.spawnParticle(Particle.FIREWORK, tile(king, 3.5), 60, 0.5, 0.6, 0.5, 0.15);
                p.playSound(tile(king, 0), "minecraft:entity.firework_rocket.twinkle", 1.4f, 1);
            });
        }
        int plies = game.moves().size();
        boolean vsNpc = bot[0] || bot[1];
        for (int side = 0; side < 2; side++) {
            Player p = seats[side];
            if (p == null || !p.isOnline()) continue;
            int mine = side == 0 ? 1 : -1;
            // Points only for a real game: ten half-moves, or a mate/stalemate. Resigning or timing out pays nothing.
            boolean counts = plies >= 10 || played;
            if (!counts) continue;
            int amount = winner == mine ? (vsNpc ? WIN_NPC : WIN_HUMAN) : winner == 0 ? DRAW : played ? LOSS : 0;
            if (amount > 0) pay(p, amount, winner == mine ? "Victorie la Sah Gigant" : "Partida la Sah Gigant");
            plugin.analytics().track("sah.final", p.getUniqueId(), Map.<String, Object>of("rezultat", winner == mine ? "victorie"
                    : winner == 0 ? "remiza" : "infrangere", "npc", vsNpc, "mutari", plies, "motiv", reason));
        }
        releaseReach();
        scoreboard();
    }

    private void pay(Player p, int amount, String reason) {
        if (!limits.available("chess", p.getUniqueId(), EventClock.now(), PAID_PER_DAY, PAY_COOLDOWN_S)) {
            p.sendMessage(Text.prefixed("<gray>Pauza de puncte sau limita zilnica la sah."));
        } else if (plugin.points().award(p, amount, "games:chess", reason) > 0) {
            mark(p, "chess");
        }
    }

    private String name(int side) {
        if (seats[side] != null) return "<white>" + Text.escape(seats[side].getName()) + "</white>";
        return bot[side] && phase != Phase.IDLE && phase != Phase.LOBBY ? "<gold>NPC</gold>" : "<gray>liber</gray>";
    }

    private void releaseReach() {
        for (Player p : seats) {
            if (p == null) continue;
            var reach = p.getAttribute(Attribute.BLOCK_INTERACTION_RANGE);
            if (reach != null) reach.removeModifier(reachKey);
        }
    }

    private void leave(Player p, String message) {
        int side = sideOf(p);
        if (side < 0) return;
        var reach = p.getAttribute(Attribute.BLOCK_INTERACTION_RANGE);
        if (reach != null) reach.removeModifier(reachKey);
        seats[side] = null;
        if (!message.isEmpty() && p.isOnline()) p.sendActionBar(Text.mm(message));
        if (phase == Phase.LOBBY && seats[0] == null && seats[1] == null) phase = Phase.IDLE;
        scoreboard();
    }

    private void reset() {
        releaseReach();
        seats[0] = seats[1] = null;
        bot[0] = bot[1] = false;
        if (npc != null) npc.remove();
        npc = null;
        game = null;
        thinking = false;
        phase = Phase.IDLE;
        selected = lastFrom = lastTo = -1;
        lastMove = "";
        resetPieces(Position.start());
        effects(p -> p.spawnParticle(Particle.END_ROD, origin.clone().add(0, 1, 0), 80, 6, 0.6, 6, 0.01));
        scoreboard();
    }

    @Override
    void stop() {
        releaseReach();
        seats[0] = seats[1] = null;
        bot[0] = bot[1] = false;
        if (npc != null) npc.remove();
        npc = null;
        game = null;
        thinking = false;
        phase = Phase.IDLE;
        clearPieces();
        boards.clear();
        audience.clear();
    }

    /** {@code /ne chess resign} */
    public String resignCommand(Player p) {
        if (sideOf(p) < 0) return "<gray>Nu joci acum la Sah Gigant.";
        if (phase == Phase.PLAY) resign(p);
        else leave(p, "");
        return "<gray>Ai parasit partida.";
    }

    // ------------------------------------------------------------------ clock

    private void tick() {
        if (!active || entities.isEmpty() || corner == null) return;
        long time = now();
        if (time >= audienceAt) {
            refreshAudience();
            audienceAt = time + 250;
        }
        if (!steps.isEmpty()) {
            List<Step> due = new ArrayList<>();
            steps.removeIf(s -> {
                if (s.at() > time) return false;
                due.add(s);
                return true;
            });
            due.sort(java.util.Comparator.comparingLong(Step::at));
            due.forEach(s -> s.action().run());
        }
        if (npc != null) npc.update(time, null);
        for (int side = 0; side < 2; side++) {
            Player p = seats[side];
            if (p == null) continue;
            if (!p.isOnline() || p.getWorld() != world || p.getLocation().distanceSquared(origin) > PLAY_RADIUS * PLAY_RADIUS) {
                if (phase != Phase.OVER && p.isOnline()) p.sendMessage(Text.prefixed("<gray>Te-ai indepartat de tabla de sah."));
                if (phase == Phase.PLAY) resign(p);
                else leave(p, "");
            }
        }
        switch (phase) {
            case LOBBY -> {
                if (time >= lobbyEnd) start();
                else if (time >= hudAt) {
                    for (Player p : seats) {
                        if (p != null) p.sendActionBar(Text.mm("<yellow>Asteptam un adversar • " + (lobbyEnd - time + 999) / 1000 + "s"));
                    }
                    hudAt = time + 500;
                    scoreboard();
                }
            }
            case PLAY -> play(time);
            case OVER -> {
                if (time >= resetAt) reset();
            }
            default -> { }
        }
        if (time >= effectsAt) {
            highlights(time);
            effectsAt = time + 200;
        }
    }

    private void play(long time) {
        Position position = game.position();
        int side = position.side() == Position.WHITE ? 0 : 1;
        if (bot[side]) {
            if (!thinking && time >= npcAt) think();
        } else if (time - turnStart >= MOVE_MS) {
            Player late = seats[side];
            if (late != null) late.sendMessage(Text.prefixed("<red>Timpul a expirat."));
            finish(side == 0 ? -1 : 1, "timp expirat", false);
            return;
        }
        if (time >= hudAt) {
            long left = Math.max(0, (turnStart + MOVE_MS - time + 999) / 1000);
            for (int s = 0; s < 2; s++) {
                Player p = seats[s];
                if (p == null) continue;
                String hud;
                if (!lastMove.isEmpty() && time - lastMoveAt < 2_500) hud = lastMove;
                else if (s == side) hud = (left <= 10 ? "<red>" : "<green>") + "Randul tau • " + left + "s"
                        + (position.inCheck() ? " <red><b>• SAH!</b>" : "");
                else hud = "<gray>" + (bot[side] ? "NPC-ul se gandeste..." : "Adversarul muta • " + left + "s");
                p.sendActionBar(Text.mm(hud));
            }
            hudAt = time + 500;
            scoreboard();
        }
    }

    /** The NPC searches off the main thread; the move is applied back on it, only if the game is still the same. */
    private void think() {
        thinking = true;
        ChessGame current = game;
        Position position = current.position();
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            Move move = ChessBot.choose(position, new Random());
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                thinking = false;
                if (game != current || phase != Phase.PLAY || game.position() != position || move == null) return;
                if (npc != null) npc.swing();
                perform(move);
            });
        });
    }

    private void highlights(long time) {
        if (game == null) return;
        Position position = game.position();
        for (Player p : audience) {
            if (!p.isOnline()) continue;
            if (time - lastMoveAt < 4_000 && lastFrom >= 0) {
                dots(p, lastFrom, GREY, 0.35);
                dots(p, lastTo, GREY, 0.35);
            }
            if (phase == Phase.PLAY && position.inCheck()) {
                int king = position.king(position.side());
                if (king >= 0) outline(p, king, RED);
            }
        }
        if (phase != Phase.PLAY || selected < 0) return;
        Player mover = seats[position.side() == Position.WHITE ? 0 : 1];
        if (mover == null || !mover.isOnline()) return;
        outline(mover, selected, GOLD);
        for (Move m : position.movesFrom(selected)) dots(mover, m.to(), position.capturedSquare(m) >= 0 ? RED : GREEN, 0.5);
    }

    private void dots(Player p, int square, Color color, double spread) {
        Location centre = tile(square, 0.12);
        var dust = new Particle.DustOptions(color, 1.3f);
        for (int dx : new int[]{-1, 1}) {
            for (int dz : new int[]{-1, 1}) p.spawnParticle(Particle.DUST, centre.clone().add(dx * spread, 0, dz * spread), 1, 0, 0, 0, 0, dust);
        }
    }

    private void outline(Player p, int square, Color color) {
        Location centre = tile(square, 0.12);
        var dust = new Particle.DustOptions(color, 1.1f);
        for (int k = 0; k < 16; k++) {
            double t = -0.95 + (k % 4) * 0.633;
            double x = k < 4 ? t : k < 8 ? 0.95 : k < 12 ? -t : -0.95;
            double z = k < 4 ? -0.95 : k < 8 ? t : k < 12 ? 0.95 : -t;
            p.spawnParticle(Particle.DUST, centre.clone().add(x, 0, z), 1, 0, 0, 0, 0, dust);
        }
    }

    private void scoreboard() {
        String state = switch (phase) {
            case IDLE -> "<gray>Click pe un podium ca sa joci\nAlb la nord • Negru la sud";
            case LOBBY -> "<yellow>Asteptam adversar • " + Math.max(0, (lobbyEnd - now() + 999) / 1000) + "s";
            case PLAY -> {
                int side = game.position().side() == Position.WHITE ? 0 : 1;
                long left = bot[side] ? -1 : Math.max(0, (turnStart + MOVE_MS - now() + 999) / 1000);
                yield "<yellow>La mutare: " + (side == 0 ? "Alb" : "Negru") + (left >= 0 ? " • " + left + "s" : "")
                        + "\n<gray>Mutarea " + game.position().fullmove();
            }
            case OVER -> "<gold>Partida s-a terminat\n<gray>Tabla se reface...";
        };
        String text = "<gold><b>SAH GIGANT</b></gold>\n<white>Alb:</white> " + name(0) + "  <dark_gray>|</dark_gray>  <white>Negru:</white> "
                + name(1) + "\n" + state;
        for (TextDisplay board : boards) if (board.isValid()) board.text(Text.mm(text));
    }

    @Override
    public String command(String action) {
        String reply = super.command(action);
        if (action.equals("status") && active) {
            reply += " • faza " + phase.name().toLowerCase() + " • piese " + pieces.size() + " • spectatori " + audience.size();
        }
        return reply;
    }
}
