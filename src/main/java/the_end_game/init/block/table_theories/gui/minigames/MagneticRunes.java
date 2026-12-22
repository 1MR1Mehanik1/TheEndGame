package the_end_game.init.block.table_theories.gui.minigames;

import the_end_game.init.block.table_theories.gui.TheoryPuzzle;
import java.util.*;

public final class MagneticRunes extends TheoryPuzzle {
    public MagneticRunes(int level, int seed) {
        super(Game.MAGNETS, level, seed, 4 + (level * 2 + 2) / 5);
    }

    @Override protected void generate(Random random, boolean legacy) {
        magnets(random);
        if (!legacy && random.nextBoolean()) Arrays.setAll(target, i -> -target[i]);
    }

    @Override protected void applyMove(int i, boolean right) {
        place(i, right);
    }

    @Override protected boolean solved() {
        for (int i = 0; i < cells.length; i++) if (conflict(i)) return false;
        for (int i = 0; i < n; i++) {
            if (!sum(target, i, false).equals(sum(cells, i, false))) return false;
            if (!sum(target, i, true).equals(sum(cells, i, true))) return false;
        }
        return true;
    }

    private void magnets(Random random) {
        for (int k = 0; k < count; k++) {
            int a, b;
            do {
                a = random.nextInt(cells.length);
                b = a + (k % 2 == 0 ? 1 : n);
            } while (b >= cells.length || !adjacent(a, b) || target[a] != 0 || target[b] != 0);
            target[a] = (a / n + a % n) % 2 == 0 ? b + 1 : -b - 1;
            target[b] = -Integer.signum(target[a]) * (a + 1);
        }
    }

    public int horizontal(int[] board) {
        int total = 0;
        for (int i = 0; i < board.length; i++) if (Math.abs(board[i]) == i + 2) total++;
        return total;
    }

    public int used() {
        int total = 0;
        for (int cell : cells) if (cell > 0) total++;
        return total;
    }

    private void place(int i, boolean remove) {
        int state = 0;
        if (cells[i] != 0) {
            int other = Math.abs(cells[i]) - 1;
            int origin = Math.min(i, other);
            state = (Math.abs(i - other) == n ? 2 : 0) + (cells[origin] < 0 ? 2 : 1);
            cells[i] = cells[other] = 0;
            i = origin;
        }
        if (remove || used() >= count) return;
        for (; state < 4; state++) {
            int b = i + (state < 2 ? 1 : n);
            if (b >= cells.length || !adjacent(i, b) || cells[b] != 0) continue;
            if (hard() && (state < 2 ? horizontal(cells) >= horizontal(target)
                    : used() - horizontal(cells) >= count - horizontal(target))) continue;
            int sign = state % 2 == 0 ? 1 : -1;
            cells[i] = sign * (b + 1);
            cells[b] = -sign * (i + 1);
            break;
        }
    }

    public String sum(int[] board, int line, boolean column) {
        int plus = 0, minus = 0;
        for (int k = 0; k < n; k++) {
            int value = board[column ? k * n + line : line * n + k];
            if (value > 0) plus++;
            if (value < 0) minus++;
        }
        return hard() ? Integer.toString(plus + minus) : plus + "/" + minus;
    }

    public boolean conflict(int i) {
        for (int j = 0; j < cells.length; j++)
            if (adjacent(i, j) && cells[i] * cells[j] > 0) return true;
        return false;
    }
}
