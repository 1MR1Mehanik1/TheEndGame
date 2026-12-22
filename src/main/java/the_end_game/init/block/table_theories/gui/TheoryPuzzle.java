package the_end_game.init.block.table_theories.gui;

import the_end_game.init.block.table_theories.gui.minigames.*;
import java.util.Arrays;
import java.util.Random;

public abstract class TheoryPuzzle {
    public enum Game { RUNE, LOOP, INK, PAIRS, MAGNETS }

    protected final Game game;
    protected final int level, n, seed, count;
    protected final int[] target, cells, marks;
    protected int mistakes, active = -1;
    protected boolean failed;
    boolean paid;

    protected TheoryPuzzle(Game game, int level, int seed, int n) {
        this.game = game;
        if (level < 0 || level > 10) throw new IllegalArgumentException("Invalid difficulty: " + level);
        this.level = level;
        this.seed = seed;
        this.n = n;
        count = 3 + (level * 2 + 2) / 5;
        cells = new int[game == Game.LOOP ? 2 * n * (n + 1) : n * n];
        target = new int[cells.length];
        marks = new int[n * n];
    }

    static TheoryPuzzle create(Game game, int level, int seed) {
        TheoryPuzzle puzzle = empty(game, level, seed);
        puzzle.generate(new Random(seed), false);
        return puzzle;
    }

    static TheoryPuzzle restore(Game game, int level, int seed, boolean legacy) {
        TheoryPuzzle puzzle = empty(game, level, seed);
        if (legacy) puzzle.generate(new Random(seed), true);
        return puzzle;
    }

    private static TheoryPuzzle empty(Game game, int level, int seed) {
        return switch (game) {
            case RUNE -> new NumberRune(level, seed);
            case LOOP -> new PowerLoop(level, seed);
            case INK -> new InkBlots(level, seed);
            case PAIRS -> new RunePairs(level, seed);
            case MAGNETS -> new MagneticRunes(level, seed);
        };
    }

    protected abstract void generate(Random random, boolean legacy);
    protected abstract void applyMove(int i, boolean right);
    protected abstract boolean solved();

    protected final boolean won() { return !failed && active == -1 && solved(); }

    final void move(int i, boolean right) {
        if (!failed && i >= 0 && i < cells.length) applyMove(i, right);
    }

    protected final boolean hard() { return level >= 8; }

    TheoryPuzzle retry(int nextSeed) {
        TheoryPuzzle next;
        do {
            next = create(game, level, nextSeed++);
        } while (next.seed == seed || Arrays.equals(next.target, target) ||
                game == Game.LOOP && Arrays.equals(next.marks, marks));
        return next;
    }

    protected final void pattern(Random random, String rows) {
        String bits = rows.replace("/", "");
        int transform = random.nextInt(8);
        for (int i = 0; i < bits.length(); i++) {
            int x = i % n, y = i / n;
            if ((transform & 1) != 0) x = n - x - 1;
            if ((transform & 2) != 0) y = n - y - 1;
            marks[transform < 4 ? x + n * y : y + n * x] = bits.charAt(i) - '0';
        }
        System.arraycopy(marks, 0, target, 0, marks.length);
    }

    protected final boolean adjacent(int a, int b) {
        return Math.abs(a % n - b % n) + Math.abs(a / n - b / n) == 1;
    }
}
