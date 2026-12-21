package the_end_game.handler.witch_secret.villager;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import the_end_game.Main;
import the_end_game.init.item.WitchAmulet;
import the_end_game.init.player_variable.PlayerVariablesApi;

@EventBusSubscriber
public final class VillagerEvents {
    @SubscribeEvent public static void onInteract(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getTarget() instanceof Villager villager) || !(e.getEntity() instanceof ServerPlayer player)) { return; }
        if (VillagerTradeBlock.isBlocked(villager, player)) {
            e.setCanceled(true);
            player.displayClientMessage(Component.translatable("message." + Main.MOD_ID + ".villager.refused"), true);
            return;
        }
        int reputation = PlayerVariablesApi.get(player).witchyReputation();
        if (reputation < VillagerReputation.MARKUP_START) { return; }
        if (player.getRandom().nextFloat() < VillagerReputation.refusalChance(reputation)) {
            VillagerTradeBlock.block(villager, player);
            e.setCanceled(true);
            player.displayClientMessage(Component.translatable("message." + Main.MOD_ID + ".villager.refused"), true);
            return;
        }
        if (villager.isTrading() || villager.isSleeping() || player.isSecondaryUseActive()) { return; }
        for (MerchantOffer offer : villager.getOffers()) { offer.addToSpecialPriceDiff(VillagerReputation.priceDiff(offer, reputation)); }
    }

    @SubscribeEvent public static void onVillagerTick(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof Villager villager) || villager.level().isClientSide) { return; }
        if (villager.tickCount % 20 != 0 || villager.isTrading()) { return; }
        Player nearest = null;
        double nearestDistance = VillagerReputation.AVOID_RADIUS;
        for (Player player : villager.level().players()) {
            double distance = player.distanceTo(villager);
            if (distance <= nearestDistance) {
                nearest = player;
                nearestDistance = distance;
            }
        }
        if (!(nearest instanceof ServerPlayer serverPlayer)) { return; }
        int reputation = PlayerVariablesApi.get(serverPlayer).witchyReputation();
        if (reputation < VillagerReputation.AVOID_START) { return; }
        flee(villager, nearest, reputation);
    }

    private static void flee(Villager villager, Player player, int reputation) {
        boolean panic = villager.getRandom().nextFloat() < VillagerReputation.panicChance(reputation);
        double speed = panic ? VillagerReputation.PANIC_SPEED : VillagerReputation.AVOID_SPEED;
        double distance = panic ? 6.0D : 3.0D;
        Vec3 away = villager.position().subtract(player.position());
        if (away.lengthSqr() < 1.0E-4D) { away = new Vec3(1.0D, 0.0D, 0.0D); }
        Vec3 target = villager.position().add(away.normalize().scale(distance));
        villager.getNavigation().moveTo(target.x, target.y, target.z, speed);
        villager.getLookControl().setLookAt(target.x, target.y + villager.getEyeHeight(), target.z);
    }

    @SubscribeEvent public static void onGolemTick(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof IronGolem golem) || golem.level().isClientSide) { return; }
        if (golem.tickCount % 20 != 0) { return; }
        LivingEntity current = golem.getTarget();
        if (current instanceof Player && current.distanceTo(golem) > VillagerReputation.GOLEM_RADIUS * 2.0D) {
            golem.setTarget(null);
            return;
        }
        for (Player player : golem.level().players()) {
            if (!(player instanceof ServerPlayer serverPlayer) || player.isCreative() || player.isSpectator()) { continue; }
            if (player.distanceTo(golem) > VillagerReputation.GOLEM_RADIUS) { continue; }
            int reputation = PlayerVariablesApi.get(serverPlayer).witchyReputation();
            if (reputation >= VillagerReputation.GOLEM_START) {
                golem.setTarget(player);
                return;
            }
            if (WitchAmulet.has(player) && golem.getRandom().nextFloat() < VillagerReputation.GOLEM_AMULET_CHANCE) {
                golem.setTarget(player);
                return;
            }
        }
    }
}
