package the_end_game.init.block.table_theories.gui.minigames;

import the_end_game.init.block.table_theories.gui.TheoryPuzzle;
import java.util.*;

public final class RunePairs extends TheoryPuzzle {
    public RunePairs(int level, int seed) {
        super(Game.PAIRS, level, seed, 4 + (level * 2 + 2) / 5);
    }

    @Override protected void generate(Random random, boolean legacy) {
        pairs(random, !legacy);
    }

    @Override protected void applyMove(int i, boolean right) {
        draw(i, right);
    }

    @Override protected boolean solved() {
        for (int cell : cells) if (cell == 0) return false;
        return true;
    }

    private void pairs(Random random, boolean vary) {
        List<Integer> path = new ArrayList<>();
        for (int i = 0; i < cells.length; i++)
            path.add(i / n % 2 == 0 ? i : i / n * n + n - 1 - i % n);
        for (int t = 0; t < n * n * (vary ? 1 + level : 4); t++) {
            Collections.reverse(path);
            int k = random.nextInt(path.size() - 2) + 2;
            if (adjacent(path.getFirst(), path.get(k))) Collections.reverse(path.subList(0, k));
        }
        int[] lengths = switch (level / 5) {
            case 0 -> new int[]{5, 6, 5};
            case 1 -> new int[]{5, 6, 14, 6, 5};
            default -> new int[]{6, 11, 7, 16, 8, 10, 6};
        };
        if (vary) {
            lengths = new int[count];
            Arrays.fill(lengths, 3);
            int extra = cells.length - count * 3;
            lengths[random.nextInt(count)] += extra / 3;
            for (int k = extra / 3; k < extra; k++) lengths[random.nextInt(count)]++;
            for (int k = 0; k < count * 2; k++) {
                int from = random.nextInt(count), to = random.nextInt(count);
                if (lengths[from] > 3) {
                    lengths[from]--;
                    lengths[to]++;
                }
            }
        }
        int start = 0;
        for (int color = 0; color < lengths.length; color++) {
            int end = start + lengths[color];
            marks[path.get(start)] = marks[path.get(end - 1)] = color + 1;
            for (int k = start; k < end; k++) target[path.get(k)] = k + 1;
            start = end;
        }
    }

    public int color(int i) { return cells[i] / 100; }

    private void draw(int i, boolean erase) {
        int color = color(i);
        if (erase || active == -1) {
            if (erase && active != -1 && color != color(active)) return;
            if (!erase && marks[i] == 0) return;
            if (color != 0) {
                for (int j = 0; j < cells.length; j++) if (color(j) == color) cells[j] = 0;
            }
            active = -1;
            if (!erase) {
                active = i;
                cells[i] = marks[i] * 100 + 1;
            }
            return;
        }
        if (!adjacent(active, i)) return;
        if (!hard() && cells[i] == cells[active] - 1) {
            cells[active] = 0;
            active = i;
        } else if (color == 0 && (marks[i] == 0 || marks[i] == color(active))) {
            cells[i] = cells[active] + 1;
            active = marks[i] == 0 ? i : -1;
        }
    }
}
