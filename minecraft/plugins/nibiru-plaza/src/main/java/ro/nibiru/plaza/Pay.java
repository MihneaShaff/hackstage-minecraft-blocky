package ro.nibiru.plaza;

/** What a round earns: by the player's own score, and a bonus for everybody when the team reached the big ending. */
record Pay(int points, int bonus, int daily) {

    int most() {
        return points + bonus;
    }

    int worth(int score, int par, double progress) {
        if (score <= 0) return 0;
        return (int) Math.clamp(Math.round((double) points * score / Math.max(1, par)), 1, points) + (progress >= 1 ? bonus : 0);
    }
}
