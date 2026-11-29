package the_end_game.trade;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.monster.Witch;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import the_end_game.item.WitchAmulet;
import the_end_game.player.PlayerVariablesApi;

public final class WitchTradeHandler {
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Witch witch) || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!WitchAmulet.has(player)) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (WitchAmulet.isTradeBlocked(witch, player)) {
            player.displayClientMessage(Component.translatable("message.the_end_game.witch.hostile"), true);
            return;
        }
        int reputation = PlayerVariablesApi.get(player).reputation();
        if (player.getRandom().nextFloat() < WitchTrades.refuseChance(reputation)) {
            WitchAmulet.blockTrade(witch, player);
            player.displayClientMessage(Component.translatable("message.the_end_game.witch.refused"), true);
            return;
        }
        WitchMerchant merchant = new WitchMerchant(player, witch, reputation);
        merchant.setTradingPlayer(player);
        merchant.openTradingScreen(player, merchant.title(), WitchTrades.displayLevel(reputation));
    }
}
