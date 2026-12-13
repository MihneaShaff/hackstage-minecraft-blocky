package ro.nibiru.whack;

import java.util.*;
import java.util.random.RandomGenerator;

final class Rules {
  static final int ROUND = 45000;

  enum Kind {
    MOLE,
    GOLD,
    BOMB
  }

  record Pop(int hole, Kind kind, int start, int end) {}

  static List<Pop> schedule(RandomGenerator rng) {
    List<Pop> pops = new ArrayList<>();
    int[] free = new int[9];
    for (int t = 0; t < ROUND - 500; t += 1100 - 700 * t / ROUND) {
      int h = rng.nextInt(9);
      while (free[h] > t) h = (h + 1) % 9;
      int n = rng.nextInt(100);
      int end = Math.min(ROUND, t + 1700 - 850 * t / ROUND);
      pops.add(new Pop(h, n < 15 ? Kind.BOMB : n < 27 ? Kind.GOLD : Kind.MOLE, t, end));
      free[h] = end + 350;
    }
    return pops;
  }

  int score, combo;

  void hit(Kind k) {
    if (k == Kind.BOMB) {
      score -= 3;
      combo = 0;
      return;
    }
    score += (k == Kind.GOLD ? 5 : 1) + (++combo % 5 == 0 ? 2 : 0);
  }

  void miss(Kind k) {
    if (k != Kind.BOMB) combo = 0;
  }

  record Result(UUID id, String name, int score) {}

  static void rank(List<Result> board, Result entry) {
    if (board.stream().anyMatch(r -> r.id.equals(entry.id) && r.score >= entry.score)) return;
    board.removeIf(r -> r.id.equals(entry.id));
    board.add(entry);
    board.sort(Comparator.comparingInt(Result::score).reversed());
    if (board.size() > 10) board.removeLast();
  }
}
