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
    List<Kind> bag = new ArrayList<>();
    int[] free = new int[9];
    for (int t = 0; t < ROUND - 500; t += 1000 - 680 * t / ROUND) {
      int h = rng.nextInt(9);
      // A front target hides the ones behind it, so keep to open columns while there is one.
      int tries = 0;
      while (free[h] > t || tries < 9 && column(free, h) > t) {
        h = (h + 1) % 9;
        tries++;
      }
      // Dealt from a bag: every round holds the same mix, so the leaderboard ranks skill.
      if (bag.isEmpty()) {
        bag.addAll(Collections.nCopies(7, Kind.MOLE));
        bag.addAll(List.of(Kind.GOLD, Kind.BOMB, Kind.BOMB));
        Collections.shuffle(bag, rng);
      }
      int end = Math.min(ROUND, t + 1600 - 800 * t / ROUND);
      pops.add(new Pop(h, bag.removeLast(), t, end));
      free[h] = end + 550; // hide, then a late hit's animation
    }
    return pops;
  }

  private static int column(int[] free, int h) {
    return Math.max(free[h % 3], Math.max(free[h % 3 + 3], free[h % 3 + 6])) - 350;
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
