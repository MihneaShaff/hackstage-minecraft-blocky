package ro.nibiru.whack;

import static org.junit.jupiter.api.Assertions.*;
import static ro.nibiru.whack.Rules.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class RulesTest {
  @Test
  void acceleratesAndLeavesRoomForHide() {
    var pops = schedule(new Random(5));
    int[] free = new int[9];
    int last = -1, interval = 1200;
    for (var p : pops) {
      assertTrue(p.start() >= free[p.hole()]);
      assertTrue(p.end() > p.start() && p.end() <= 45000);
      free[p.hole()] = p.end() + 350;
      if (last >= 0) {
        assertTrue(p.start() - last < interval);
        interval = p.start() - last;
      }
      last = p.start();
    }
    assertEquals(0, pops.getFirst().start());
    assertEquals(45000, pops.getLast().end());
    assertEquals(3, pops.stream().map(Pop::kind).distinct().count());
  }

  @Test
  void roundsHoldTheSameMix() {
    for (int seed = 0; seed < 50; seed++) {
      var pops = schedule(new Random(seed));
      for (int i = 0; i + 10 <= pops.size(); i += 10) {
        var kinds = pops.subList(i, i + 10).stream().map(Pop::kind).toList();
        assertEquals(1, Collections.frequency(kinds, Kind.GOLD));
        assertEquals(2, Collections.frequency(kinds, Kind.BOMB));
      }
    }
  }

  @Test
  void targetsRarelyHideEachOther() {
    int hidden = 0, total = 0;
    for (int seed = 0; seed < 50; seed++) {
      int[] end = new int[3];
      for (var p : schedule(new Random(seed))) {
        total++;
        if (end[p.hole() % 3] > p.start()) hidden++;
        end[p.hole() % 3] = Math.max(end[p.hole() % 3], p.end());
      }
    }
    assertTrue(hidden * 20 < total, hidden + " of " + total);
  }

  @Test
  void combos() {
    Rules r = new Rules();
    for (int i = 0; i < 4; i++) r.hit(Kind.MOLE);
    r.miss(Kind.BOMB);
    r.hit(Kind.GOLD);
    assertEquals(11, r.score);
    r.hit(Kind.BOMB);
    assertEquals(8, r.score);
    assertEquals(0, r.combo);
    r.hit(Kind.GOLD);
    r.miss(Kind.MOLE);
    assertEquals(0, r.combo);
  }

  @Test
  void bestPerPlayer() {
    var board = new ArrayList<Result>();
    for (int i = 0; i < 15; i++) rank(board, new Result(new UUID(0, i), "p", i));
    assertEquals(10, board.size());
    assertEquals(5, board.getLast().score());
    rank(board, new Result(new UUID(0, 5), "q", 22));
    rank(board, new Result(new UUID(0, 5), "q", 10));
    assertEquals(22, board.getFirst().score());
    assertEquals(6, board.getLast().score());
  }
}
