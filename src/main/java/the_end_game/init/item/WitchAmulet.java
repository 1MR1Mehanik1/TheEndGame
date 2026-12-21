package the_end_game.init.item;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import the_end_game.Main;
import the_end_game.handler.witch_secret.WitchMerchantMenu;
import the_end_game.init.InitItem;

import java.util.UUID;

public final class WitchAmulet {
    private static final String PROVOKED_BY = Main.MOD_ID + ".amulet_provoked_by";
    private static final String PROVOKED_UNTIL = Main.MOD_ID + ".amulet_provoked_until";
    private static final String TRADE_BLOCKED_BY = Main.MOD_ID + ".trade_blocked_by";
    private static final String TRADE_BLOCKED_UNTIL = Main.MOD_ID + ".trade_blocked_until";
    private static final String TRADE_ALLOWED_BY = Main.MOD_ID + ".trade_allowed_by";
    private static final long PROVOKED_TICKS = 600L;
    private static final int MIN_BLOCK_MINUTES = 15;
    private static final int MAX_BLOCK_MINUTES = 30;

    public static ItemStack find(Player player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(InitItem.PRIMAL_WITCH_AMULET.get())) { return stack; }
        }
        return ItemStack.EMPTY;
    }

    public static boolean has(Player player) { return !find(player).isEmpty(); }

    public static void damage(ServerPlayer player) {
        ItemStack stack = find(player);
        if (stack.isEmpty() || !stack.isDamageableItem()) { return; }
        stack.setDamageValue(stack.getDamageValue() + 1);
        if (stack.getDamageValue() >= stack.getMaxDamage()) {
            stack.shrink(1);
            player.server.execute(() -> { if (player.containerMenu instanceof MerchantMenu || player.containerMenu instanceof WitchMerchantMenu) { player.closeContainer(); } });
        }
    }

    public static void provoke(Witch witch, Player player) {
        markProvoked(witch, player);
        blockTrade(witch, player);
    }

    public static void markProvoked(Witch witch, Player player) {
        CompoundTag data = witch.getPersistentData();
        data.putUUID(PROVOKED_BY, player.getUUID());
        data.putLong(PROVOKED_UNTIL, witch.level().getGameTime() + PROVOKED_TICKS);
    }

    public static void allowTrade(Witch witch, Player player) { witch.getPersistentData().putUUID(TRADE_ALLOWED_BY, player.getUUID()); }

    public static boolean isTradeAllowed(Witch witch, Player player) {
        CompoundTag data = witch.getPersistentData();
        return data.hasUUID(TRADE_ALLOWED_BY) && player.getUUID().equals(data.getUUID(TRADE_ALLOWED_BY));
    }

    public static void blockTrade(Witch witch, Player player) {
        CompoundTag data = witch.getPersistentData();
        data.remove(TRADE_ALLOWED_BY);
        data.putUUID(TRADE_BLOCKED_BY, player.getUUID());
        int minutes = MIN_BLOCK_MINUTES + witch.getRandom().nextInt(MAX_BLOCK_MINUTES - MIN_BLOCK_MINUTES + 1);
        data.putLong(TRADE_BLOCKED_UNTIL, witch.level().getGameTime() + minutes * 1200L);
    }

    public static boolean isTradeBlocked(Witch witch, Player player) {
        CompoundTag data = witch.getPersistentData();
        if (!data.hasUUID(TRADE_BLOCKED_BY) || !player.getUUID().equals(data.getUUID(TRADE_BLOCKED_BY))) { return false; }
        if (witch.level().getGameTime() < data.getLong(TRADE_BLOCKED_UNTIL)) { return true; }
        data.remove(TRADE_BLOCKED_BY);
        data.remove(TRADE_BLOCKED_UNTIL);
        return false;
    }

    public static boolean isProvoked(Witch witch, Player player) {
        CompoundTag data = witch.getPersistentData();
        if (!data.hasUUID(PROVOKED_BY)) { return false; }
        UUID uuid = data.getUUID(PROVOKED_BY);
        return player.getUUID().equals(uuid) && witch.level().getGameTime() <= data.getLong(PROVOKED_UNTIL);
    }
}
