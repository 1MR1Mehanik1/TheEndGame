package the_end_game.handler.witch_secret.villager;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import the_end_game.Main;

public final class VillagerTradeBlock {
    private static final String BLOCKED_BY = Main.MOD_ID + ".villager_blocked_by";
    private static final String BLOCKED_UNTIL = Main.MOD_ID + ".villager_blocked_until";
    private static final int MIN_BLOCK_MINUTES = 15;
    private static final int MAX_BLOCK_MINUTES = 30;

    public static void block(Villager villager, Player player) {
        CompoundTag data = villager.getPersistentData();
        data.putUUID(BLOCKED_BY, player.getUUID());
        int minutes = MIN_BLOCK_MINUTES + villager.getRandom().nextInt(MAX_BLOCK_MINUTES - MIN_BLOCK_MINUTES + 1);
        data.putLong(BLOCKED_UNTIL, villager.level().getGameTime() + minutes * 1200L);
    }

    public static boolean isBlocked(Villager villager, Player player) {
        CompoundTag data = villager.getPersistentData();
        if (!data.hasUUID(BLOCKED_BY) || !player.getUUID().equals(data.getUUID(BLOCKED_BY))) { return false; }
        if (villager.level().getGameTime() < data.getLong(BLOCKED_UNTIL)) { return true; }
        data.remove(BLOCKED_BY);
        data.remove(BLOCKED_UNTIL);
        return false;
    }
}
