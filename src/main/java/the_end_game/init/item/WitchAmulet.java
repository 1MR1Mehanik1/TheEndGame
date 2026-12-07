package the_end_game.init.item;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.item.ItemStack;
import the_end_game.init.InitItem;

import java.util.UUID;

public final class WitchAmulet {
    private static final String PROVOKED_BY = "the_end_game.amulet_provoked_by";
    private static final String PROVOKED_UNTIL = "the_end_game.amulet_provoked_until";
    private static final String TRADE_BLOCKED_BY = "the_end_game.trade_blocked_by";
    private static final long PROVOKED_TICKS = 600L;

    public static ItemStack find(Player player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(InitItem.PRIMAL_WITCH_AMULET.get())) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    public static boolean has(Player player) {
        return !find(player).isEmpty();
    }

    public static void damage(ServerPlayer player) {
        ItemStack stack = find(player);
        if (stack.isEmpty() || !stack.isDamageableItem()) {
            return;
        }
        stack.setDamageValue(stack.getDamageValue() + 1);
        if (stack.getDamageValue() >= stack.getMaxDamage()) {
            stack.shrink(1);
        }
    }

    public static void provoke(Witch witch, Player player) {
        CompoundTag data = witch.getPersistentData();
        data.putUUID(PROVOKED_BY, player.getUUID());
        data.putLong(PROVOKED_UNTIL, witch.level().getGameTime() + PROVOKED_TICKS);
        blockTrade(witch, player);
    }

    public static void blockTrade(Witch witch, Player player) {
        witch.getPersistentData().putUUID(TRADE_BLOCKED_BY, player.getUUID());
    }

    public static boolean isTradeBlocked(Witch witch, Player player) {
        CompoundTag data = witch.getPersistentData();
        return data.hasUUID(TRADE_BLOCKED_BY) && player.getUUID().equals(data.getUUID(TRADE_BLOCKED_BY));
    }

    public static boolean isProvoked(Witch witch, Player player) {
        CompoundTag data = witch.getPersistentData();
        if (!data.hasUUID(PROVOKED_BY)) {
            return false;
        }
        UUID uuid = data.getUUID(PROVOKED_BY);
        return player.getUUID().equals(uuid) && witch.level().getGameTime() <= data.getLong(PROVOKED_UNTIL);
    }
}
