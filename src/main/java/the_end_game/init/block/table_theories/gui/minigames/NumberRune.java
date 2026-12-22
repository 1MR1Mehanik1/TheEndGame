package the_end_game.init.block.table_theories.gui.minigames;

import the_end_game.init.block.table_theories.gui.TheoryPuzzle;
import java.util.*;

public final class NumberRune extends TheoryPuzzle {
    public NumberRune(int level, int seed) {
        super(Game.RUNE, level, seed, 5 + level / 2);
    }

    @Override protected void generate(Random random, boolean legacy) {
        if (legacy) {
            pattern(random, switch (level / 5) {
                case 0 -> "00100/01110/10101/00100/01110";
                case 1 -> "0100010/0110110/0011100/0101010/1101011/0001000/0011100";
                default -> "0011100010/0110110111/1100011100/0110110010/0011111110/1100100101/0111100111/0010111100/0110010110/1100111001";
            });
        } else rune(random);
    }

    @Override protected void applyMove(int i, boolean right) {
        cells[i] = right ? (cells[i] == 2 ? 0 : 2) : (cells[i] + 1) % 3;
        if (hard() && cells[i] == 2 && target[i] == 1) failed = ++mistakes >= 3;
    }

    @Override protected boolean solved() {
        for (int i = 0; i < n; i++) {
            if (!clue(target, i, false).equals(clue(cells, i, false))) return false;
            if (!clue(target, i, true).equals(clue(cells, i, true))) return false;
        }
        return true;
    }

    private void rune(Random random) {
        for (int attempt = 0; attempt < 64; attempt++) {
            for (int i = 0; i < target.length; i++) {
                int mirror = i / n * n + n - 1 - i % n;
                target[i] = level <= 3 && mirror < i ? target[mirror] : random.nextInt(100) < 52 + level ? 1 : 0;
            }
            if (deducible()) return;
        }
        int anchor = random.nextInt(n);
        for (int y = 0; y < n; y++) {
            int radius = y == anchor ? n / 2 : random.nextInt(n / 2);
            for (int x = 0; x < n; x++) target[y * n + x] = Math.abs(x - n / 2) <= radius ? 1 : 0;
        }
    }

    private int signature(int bits) {
        int result = 0, run = 0;
        for (int i = 0; i <= n; i++) {
            if ((bits & (1 << i)) != 0) run++;
            else if (run > 0) {
                result = result * 16 + run;
                run = 0;
            }
        }
        return result;
    }

    private boolean deducible() {
        int[] clues = new int[n * 2], known = new int[n * 2];
        int full = (1 << n) - 1;
        for (int i = 0; i < target.length; i++) {
            clues[i / n] |= target[i] << (i % n);
            clues[n + i % n] |= target[i] << (i / n);
        }
        int[] signatures = new int[full + 1];
        Arrays.setAll(signatures, this::signature);
        for (int bits : clues) if (bits == 0) return false;
        int remaining = n * n;
        boolean progress;
        do {
            progress = false;
            for (int line = 0; line < clues.length; line++) {
                int answer = clues[line], fixed = known[line];
                if (fixed == full) continue;
                int common = full;
                for (int mask = 0; mask <= full; mask++)
                    if (signatures[mask] == signatures[answer] && ((mask ^ answer) & fixed) == 0)
                        common &= ~(mask ^ answer);
                int added = common & ~fixed;
                if (added == 0) continue;
                known[line] |= added;
                remaining -= Integer.bitCount(added);
                progress = true;
                for (int j = 0; j < n; j++)
                    if ((added & (1 << j)) != 0) known[(line < n ? n : 0) + j] |= 1 << (line % n);
            }
        } while (progress);
        return remaining == 0;
    }

    public String clue(int[] board, int line, boolean column) {
        StringJoiner runs = new StringJoiner(" ", "", "").setEmptyValue("0");
        int length = 0;
        for (int i = 0; i <= n; i++) {
            if (i < n && board[column ? i * n + line : line * n + i] == 1) length++;
            else if (length > 0) {
                runs.add(Integer.toString(length));
                length = 0;
            }
        }
        return runs.toString();
    }
}
