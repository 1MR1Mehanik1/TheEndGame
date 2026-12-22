package the_end_game.init.block.table_theories.gui.minigames;

import the_end_game.init.block.table_theories.gui.TheoryPuzzle;
import java.util.*;

public final class PowerLoop extends TheoryPuzzle {
    public PowerLoop(int level, int seed) {
        super(Game.LOOP, level, seed, 5 + (level * 2 + 2) / 5);
    }

    @Override protected void generate(Random random, boolean legacy) {
        if (legacy) loop(random);
        else randomLoop(random);
    }

    @Override protected void applyMove(int i, boolean right) {
        cells[i] ^= 1;
        if (hard() && cells[i] == 0) failed = ++mistakes > editLimit();
    }

    @Override protected boolean solved() {
        return closed();
    }

    public int editLimit() { return 15 + (10 - level) * 5; }

    private void randomLoop(Random random) {
        int start = random.nextInt(marks.length);
        marks[start] = 1;
        for (int edge : edges(start)) target[edge] = 1;
        int area = n * n * (45 + random.nextInt(20)) / 100;
        for (int step = 1; step < area; step++) {
            List<Integer> candidates = new ArrayList<>();
            for (int i = 0; i < marks.length; i++) {
                if (marks[i] == 0 && sides(target, i) > 0 && sides(target, i) < 4) candidates.add(i);
            }
            Collections.shuffle(candidates, random);
            boolean grew = false;
            for (int i : candidates) {
                for (int edge : edges(i)) target[edge] ^= 1;
                if (singleLoop(target)) {
                    marks[i] = 1;
                    grew = true;
                    break;
                }
                for (int edge : edges(i)) target[edge] ^= 1;
            }
            if (!grew) break;
        }
        loopClues();
    }

    public int vertical(int x, int y) { return n * (n + 1) + y * (n + 1) + x; }

    public int[] edges(int i) {
        int left = vertical(i % n, i / n);
        return new int[]{i, i + n, left, left + 1};
    }

    private void loop(Random random) {
        pattern(random, switch (level / 5) {
            case 0 -> "00100/01110/11111/01110/00100";
            case 1 -> "0110110/0100010/1101110/1001000/1111111/0010001/0110001";
            default -> "111001110/101001010/101111011/100000001/110011111/000010000/111011110/100000010/111111110";
        });
        Arrays.fill(target, 0);
        for (int i = 0; i < marks.length; i++) {
            if (marks[i] == 1) for (int edge : edges(i)) target[edge] ^= 1;
        }
        loopClues();
    }

    private void loopClues() {
        for (int i = 0; i < marks.length; i++) {
            int sides = sides(target, i);
            boolean extreme = sides == 0 || sides == 3;
            marks[i] = hard() || extreme == (level <= 3) ? sides : -1;
        }
    }

    private int sides(int[] board, int i) {
        int sum = 0;
        for (int edge : edges(i)) sum += board[edge];
        return sum;
    }

    private boolean closed() {
        for (int i = 0; i < marks.length; i++)
            if (marks[i] >= 0 && sides(cells, i) != marks[i]) return false;
        return singleLoop(cells);
    }

    private boolean singleLoop(int[] cells) {
        int w = n + 1;
        int[] degree = new int[w * w], parent = new int[w * w];
        Arrays.setAll(parent, i -> i);
        int cycles = 0;
        for (int i = 0; i < cells.length; i++) {
            if (cells[i] == 0) continue;
            boolean horizontal = i < n * w;
            int a = horizontal ? i + i / n : i - n * w;
            int b = a + (horizontal ? 1 : w);
            degree[a]++;
            degree[b]++;
            while (parent[a] != a) a = parent[a];
            while (parent[b] != b) b = parent[b];
            if (a == b) cycles++;
            else parent[a] = b;
        }
        for (int d : degree) if (d != 0 && d != 2) return false;
        return cycles == 1;
    }
}
