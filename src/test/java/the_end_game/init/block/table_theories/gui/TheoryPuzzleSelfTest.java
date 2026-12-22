package the_end_game.init.block.table_theories.gui;

import the_end_game.init.block.table_theories.gui.minigames.*;
import java.util.Arrays;

public final class TheoryPuzzleSelfTest {
    public static void main(String[] args) {
        checkFailures();
        for (var game : TheoryPuzzle.Game.values()) {
            for (int level = 0; level <= 10; level++) {
                for (int seed = -1000; seed < 1000; seed++) {
                    var p = TheoryPuzzle.create(game, level, seed);
                    if (seed % 10 == 0) {
                        var next = p.retry(seed);
                        if (next.paid || next.failed || next.game != game || next.level != level ||
                                Arrays.equals(p.target, next.target)) throw new AssertionError("Retry " + game);
                    }
                    if (p.won()) throw new AssertionError("Already solved " + game);
                    for (int i = 0; i < p.cells.length; i++) {
                        switch (game) {
                            case LOOP, RUNE -> {
                                if (p.target[i] == 1) p.move(i, false);
                            }
                            case INK -> {
                                if (p.target[i] == 0) p.move(i, false);
                            }
                            case PAIRS -> {
                                for (int j = 0; j < p.target.length; j++)
                                    if (p.target[j] == i + 1) p.move(j, false);
                            }
                            case MAGNETS -> {
                                if (Math.abs(p.target[i]) > i + 1)
                                    for (int k = 0; k < 4 && p.cells[i] != p.target[i]; k++) p.move(i, false);
                            }
                        }
                    }
                    if (!p.won()) throw new AssertionError(game + " " + level + " " + seed + Arrays.toString(p.cells));
                }
            }
        }
        System.out.println("110000 puzzles solved");
    }

    private static void checkFailures() {
        var rune = TheoryPuzzle.create(TheoryPuzzle.Game.RUNE, 10, 1);
        int errors = 0;
        for (int i = 0; errors < 3; i++) {
            if (rune.target[i] == 0) continue;
            rune.move(i, true);
            if (rune.failed != (++errors == 3)) throw new AssertionError("Wrong cross limit");
        }
        var loop = TheoryPuzzle.create(TheoryPuzzle.Game.LOOP, 10, 1);
        for (int i = 0; i < 32; i++) {
            loop.move(0, false);
            if (loop.failed != (i == 31)) throw new AssertionError("Wrong edit limit");
        }
        Arrays.fill(loop.marks, -1);
        loop.failed = false;
        for (int i : ((PowerLoop) loop).edges(0)) loop.move(i, false);
        for (int i : ((PowerLoop) loop).edges(5)) loop.move(i, false);
        if (loop.won()) throw new AssertionError("Two loops accepted");
        var ink = TheoryPuzzle.create(TheoryPuzzle.Game.INK, 10, 1);
        int mine = 0;
        while (ink.target[mine] == 0) mine++;
        ink.move(mine, true);
        ink.move(mine, false);
        if (ink.failed) throw new AssertionError("Flag ignored");
        ink.move(mine, true);
        ink.move(mine, false);
        if (!ink.failed) throw new AssertionError("Seal ignored");
        var pairs = TheoryPuzzle.create(TheoryPuzzle.Game.PAIRS, 10, 1);
        int a = 0, b = 0;
        while (pairs.target[a] != 1) a++;
        while (pairs.target[b] != 2) b++;
        pairs.move(a, false);
        pairs.move(b, false);
        pairs.move(a, false);
        if (pairs.active != b) throw new AssertionError("Hard path reversed");
        var magnets = TheoryPuzzle.create(TheoryPuzzle.Game.MAGNETS, 0, 1);
        magnets.move(0, false);
        magnets.move(4, false);
        if (!((MagneticRunes) magnets).conflict(0)) throw new AssertionError("Like poles accepted");
    }
}
