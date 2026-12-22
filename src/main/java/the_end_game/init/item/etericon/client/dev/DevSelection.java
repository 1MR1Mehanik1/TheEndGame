package the_end_game.init.item.etericon.client.dev;

import net.minecraft.core.BlockPos;

public final class DevSelection {
    private static BlockPos first;
    private static BlockPos second;
    private static int picking;

    private DevSelection() {}

    public static void start(int slot) {
        picking = slot;
    }

    public static boolean isPicking() {
        return picking != 0;
    }

    public static void pick(BlockPos pos) {
        if (picking == 1) {
            first = pos.immutable();
        } else if (picking == 2) {
            second = pos.immutable();
        }
        picking = 0;
    }

    public static void clear() {
        first = null;
        second = null;
        picking = 0;
    }

    public static BlockPos first() {
        return first;
    }

    public static BlockPos second() {
        return second;
    }
}
