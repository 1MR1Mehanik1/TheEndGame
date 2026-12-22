package the_end_game.init.block.table_theories.gui.minigames;

import the_end_game.init.block.table_theories.gui.TheoryPuzzle;
import java.util.*;

public final class InkBlots extends TheoryPuzzle {
    public InkBlots(int level, int seed) {
        super(Game.INK, level, seed, level <= 2 ? 5 : level <= 6 ? 7 : 9);
    }

    @Override protected void generate(Random random, boolean legacy) {
        ink(random);
        if (!legacy) openForcedHints(random);
    }

    @Override protected void applyMove(int i, boolean right) {
        if (!right) reveal(i);
        else if (cells[i] != 1) cells[i] = 2 - cells[i];
    }

    @Override protected boolean solved() {
        for (int i = 0; i < cells.length; i++)
            if (target[i] == 0 && cells[i] != 1) return false;
        return true;
    }

    public int mineCount() { return level <= 5 ? 3 + level * 3 / 5 : 6 + (level - 5) * 6 / 5; }

    private boolean near(int a, int b) {
        return Math.abs(a % n - b % n) <= 1 && Math.abs(a / n - b / n) <= 1;
    }

    private void ink(Random random) {
        int center = cells.length / 2;
        int mines = mineCount();
        while (mines > 0) {
            int i = random.nextInt(cells.length);
            if (target[i] == 0 && !near(i, center)) {
                target[i] = 1;
                mines--;
            }
        }
        for (int i = 0; i < cells.length; i++) {
            for (int j = 0; j < cells.length; j++) if (near(i, j)) marks[i] += target[j];
            if (level <= 3 && target[i] == 0 && marks[i] > 0 && (level == 0 ? random.nextBoolean() : random.nextInt(10) < 5 - level)) cells[i] = 1;
        }
        reveal(center);
        int hidden = 0;
        for (int i = 0; i < cells.length; i++) if (target[i] == 0 && cells[i] == 0) hidden++;
        for (int i = 0; hidden < n && i < cells.length; i++) {
            if (cells[i] == 1 && !near(i, center)) {
                cells[i] = 0;
                hidden++;
            }
        }
    }

    private void openForcedHints(Random random) {
        int[] known = cells.clone();
        while (true) {
            boolean changed = false;
            for (int i = 0; i < known.length; i++) {
                if (known[i] != 1 || hard() && near(i, known.length / 2)) continue;
                int left = marks[i], hidden = 0;
                for (int j = 0; j < known.length; j++) {
                    if (!near(i, j)) continue;
                    if (known[j] == 2) left--;
                    if (known[j] == 0) hidden++;
                }
                if (hidden == 0 || left != 0 && left != hidden) continue;
                for (int j = 0; j < known.length; j++)
                    if (near(i, j) && known[j] == 0) known[j] = left == 0 ? 1 : 2;
                changed = true;
            }
            if (changed) continue;
            List<Integer> safe = new ArrayList<>();
            for (int i = 0; i < known.length; i++)
                if (known[i] == 0 && target[i] == 0) safe.add(i);
            if (safe.isEmpty()) break;
            int hint = safe.get(random.nextInt(safe.size()));
            known[hint] = cells[hint] = 1;
        }
        if (won()) cells[cells.length / 2 - 1] = 0;
    }

    public int shown(int i) {
        if (!hard() || !near(i, cells.length / 2) || i == cells.length / 2) return marks[i];
        return marks[i] + (seed % 2 == 0 || marks[i] == 0 ? 1 : -1);
    }

    private void reveal(int i) {
        if (cells[i] != 0) return;
        cells[i] = 1;
        if (target[i] == 1) failed = true;
        else if (marks[i] == 0)
            for (int j = 0; j < cells.length; j++) if (near(i, j)) reveal(j);
    }
}
