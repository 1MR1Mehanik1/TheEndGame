package the_end_game.handler.witch_trade;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import the_end_game.init.item.WitchAmulet;
import the_end_game.init.player_variable.PlayerVariablesApi;

@EventBusSubscriber
public final class WitchEvents {
    private static final Map<UUID, Long> ITEM_USE_LOCK = new HashMap<>();

    @SubscribeEvent public static void onEntityInteract(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getTarget() instanceof Witch witch) || !(e.getEntity() instanceof ServerPlayer player)) { return; }
        if (!WitchAmulet.has(player)) { return; }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        player.stopUsingItem();
        ITEM_USE_LOCK.put(player.getUUID(), player.level().getGameTime() + 2L);
        if (WitchAmulet.isTradeBlocked(witch, player)) {
            player.displayClientMessage(Component.translatable("message.the_end_game.witch.hostile"), true);
            return;
        }
        int reputation = PlayerVariablesApi.get(player).witchyReputation();
        if (reputation < 0 && !WitchAmulet.isTradeAllowed(witch, player)) {
            if (player.getRandom().nextFloat() < WitchTrades.refuseChance(reputation)) {
                WitchAmulet.blockTrade(witch, player);
                player.displayClientMessage(Component.translatable("message.the_end_game.witch.refused"), true);
                return;
            }
            WitchAmulet.allowTrade(witch, player);
        }
        WitchMerchant merchant = new WitchMerchant(player, witch, reputation);
        merchant.setTradingPlayer(player);
        merchant.openTradingScreen(player, merchant.title(), WitchTrades.displayLevel(reputation));
        if (player.containerMenu instanceof WitchMerchantMenu menu) {
            WitchOrderManager.send(player, witch, menu.containerId);
        }
    }

    @SubscribeEvent public static void onUseItem(PlayerInteractEvent.RightClickItem e) {
        Player player = e.getEntity();
        if (player.containerMenu instanceof WitchMerchantMenu || isUseLocked(player) || isLookingAtWitch(player)) {
            e.setCanceled(true);
            player.stopUsingItem();
        }
    }

    @SubscribeEvent public static void onUseItemStart(LivingEntityUseItemEvent.Start e) {
        if (e.getEntity() instanceof Player player
                && (player.containerMenu instanceof WitchMerchantMenu || isUseLocked(player) || isLookingAtWitch(player))) {
            e.setCanceled(true);
            player.stopUsingItem();
        }
    }

    @SubscribeEvent public static void onUseItemTick(LivingEntityUseItemEvent.Tick e) {
        if (e.getEntity() instanceof Player player
                && (player.containerMenu instanceof WitchMerchantMenu || isUseLocked(player) || isLookingAtWitch(player))) {
            player.stopUsingItem();
        }
    }

    private static boolean isLookingAtWitch(Player player) {
        if (!WitchAmulet.has(player)) { return false; }
        return player.pick(3.0, 1.0F, false) instanceof EntityHitResult hit
                && hit.getEntity() instanceof Witch;
    }

    @SubscribeEvent public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        ITEM_USE_LOCK.remove(e.getEntity().getUUID());
    }

    private static boolean isUseLocked(Player player) {
        Long until = ITEM_USE_LOCK.get(player.getUUID());
        return until != null && player.level().getGameTime() <= until;
    }

    @SubscribeEvent public static void onWitchFreeze(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof Witch witch) || witch.level().isClientSide) { return; }
        boolean trading = witch.level().players().stream()
                .anyMatch(player -> player.containerMenu instanceof WitchMerchantMenu menu && menu.witchEntity() == witch);
        if (trading) {
            witch.getNavigation().stop();
            witch.setDeltaMovement(0.0, 0.0, 0.0);
            witch.setYRot(witch.yRotO);
            witch.setXRot(witch.xRotO);
            witch.yHeadRot = witch.yHeadRotO;
            witch.yBodyRot = witch.yBodyRotO;
        }
    }

    @SubscribeEvent public static void onChangeTarget(LivingChangeTargetEvent e) {
        if (!(e.getEntity() instanceof Witch witch) || !(e.getNewAboutToBeSetTarget() instanceof Player player)) { return; }
        if (!WitchAmulet.has(player) || WitchAmulet.isProvoked(witch, player)) { return; }
        e.setNewAboutToBeSetTarget(null);
    }

    @SubscribeEvent public static void onIncomingDamage(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof Witch witch)) { return; }
        Player player = playerSource(e.getSource());
        if (player != null) {
            WitchAmulet.blockTrade(witch, player);
            if (WitchAmulet.has(player)) {
                WitchAmulet.provoke(witch, player);
                witch.setTarget(player);
            }
        }
    }

    @SubscribeEvent public static void onTick(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof Witch witch) || !(witch.getTarget() instanceof Player player)) { return; }
        if (WitchAmulet.has(player) && !WitchAmulet.isProvoked(witch, player)) { witch.setTarget(null); }
    }

    @SubscribeEvent public static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof Witch)) { return; }
        Player player = playerSource(e.getSource());
        if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
            PlayerVariablesApi.addReputation(serverPlayer, -10);
        }
    }

    private static Player playerSource(DamageSource source) {
        if (source.getEntity() instanceof Player player) { return player; }
        if (source.getDirectEntity() instanceof Player player) { return player; }
        return null;
    }
}
