package the_end_game.handler.witch_secret;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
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
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import the_end_game.Main;
import the_end_game.handler.witch_secret.trade.WitchMerchant;
import the_end_game.handler.witch_secret.order.WitchOrderManager;
import the_end_game.handler.witch_secret.trade.WitchTrades;
import the_end_game.init.item.WitchAmulet;
import the_end_game.init.player_variable.PlayerVariablesApi;

@EventBusSubscriber
public final class WitchEvents {
    private static final Map<UUID, Long> ITEM_USE_LOCK = new HashMap<>();
    private static final Map<UUID, List<WrappedGoal>> SUSPENDED_GOALS = new HashMap<>();
    private static final String LAST_HIT_TICK = Main.MOD_ID + ".last_hit_tick";
    private static final String LAST_HIT_PLAYER = Main.MOD_ID + ".last_hit_player";
    private static final Set<Item> DANGEROUS_ITEMS = Set.of(Items.BOW, Items.CROSSBOW, Items.TRIDENT);
    private static final double AGGRESSION_MIN_DISTANCE = 3.0D;
    private static final float AGGRESSION_MAX_CHANCE = 0.35F;
    private static final int AGGRESSION_CHECK_INTERVAL = 20;
    private static final double TRADE_DISTANCE = 2.0D;

    @SubscribeEvent public static void onEntityInteract(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getTarget() instanceof Witch witch) || !(e.getEntity() instanceof ServerPlayer player)) { return; }
        int reputation = PlayerVariablesApi.get(player).witchyReputation();
        if (!WitchAmulet.has(player) && !WitchTrades.canTradeWithoutAmulet(reputation)) { return; }
        if (holdsDangerousItem(player)) {
            player.displayClientMessage(Component.translatable("message." + Main.MOD_ID + ".witch.armed"), true);
            return;
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        player.stopUsingItem();
        ITEM_USE_LOCK.put(player.getUUID(), player.level().getGameTime() + 2L);
        if (WitchAmulet.isTradeBlocked(witch, player)) {
            player.displayClientMessage(Component.translatable("message." + Main.MOD_ID + ".witch.hostile"), true);
            return;
        }
        if (reputation < 0 && !WitchAmulet.isTradeAllowed(witch, player)) {
            if (player.getRandom().nextFloat() < WitchTrades.refuseChance(reputation)) {
                WitchAmulet.blockTrade(witch, player);
                player.displayClientMessage(Component.translatable("message." + Main.MOD_ID + ".witch.refused"), true);
                return;
            }
            WitchAmulet.allowTrade(witch, player);
        }
        WitchMerchant merchant = new WitchMerchant(player, witch, reputation);
        if (merchant.getOffers().isEmpty()) {
            player.displayClientMessage(Component.translatable("message." + Main.MOD_ID + ".witch.empty"), true);
            return;
        }
        merchant.setTradingPlayer(player);
        merchant.openTradingScreen(player, merchant.title(), WitchTrades.displayLevel(reputation));
        if (player.containerMenu instanceof WitchMerchantMenu menu) { WitchOrderManager.send(player, witch, menu.containerId); }
    }

    @SubscribeEvent public static void onUseItem(PlayerInteractEvent.RightClickItem e) {
        Player player = e.getEntity();
        if (player.containerMenu instanceof WitchMerchantMenu || isUseLocked(player) || isLookingAtWitch(player)) {
            e.setCanceled(true);
            player.stopUsingItem();
        }
    }

    @SubscribeEvent public static void onUseItemStart(LivingEntityUseItemEvent.Start e) {
        if (e.getEntity() instanceof Player player && (player.containerMenu instanceof WitchMerchantMenu || isUseLocked(player) || isLookingAtWitch(player))) {
            e.setCanceled(true);
            player.stopUsingItem();
        }
    }

    @SubscribeEvent public static void onUseItemTick(LivingEntityUseItemEvent.Tick e) {
        if (e.getEntity() instanceof Player player && (player.containerMenu instanceof WitchMerchantMenu || isUseLocked(player) || isLookingAtWitch(player))) {
            player.stopUsingItem();
        }
    }

    private static boolean isLookingAtWitch(Player player) {
        if (!WitchAmulet.has(player)) { return false; }
        return player.pick(3.0, 1.0F, false) instanceof EntityHitResult hit && hit.getEntity() instanceof Witch;
    }

    @SubscribeEvent public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { ITEM_USE_LOCK.remove(e.getEntity().getUUID()); }

    private static boolean isUseLocked(Player player) {
        Long until = ITEM_USE_LOCK.get(player.getUUID());
        return until != null && player.level().getGameTime() <= until;
    }

    @SubscribeEvent public static void onWitchTrade(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof Witch witch) || witch.level().isClientSide) { return; }
        Player trader = tradingPlayer(witch);
        if (trader == null) {
            restoreMovement(witch);
            return;
        }
        if (trader.distanceTo(witch) > TRADE_DISTANCE) {
            restoreMovement(witch);
            if (witch.getNavigation().isDone()) { witch.getNavigation().moveTo(trader, 1.0D); }
            witch.getLookControl().setLookAt(trader);
            return;
        }
        suspendMovement(witch);
        witch.getNavigation().stop();
        witch.setDeltaMovement(0.0, 0.0, 0.0);
        witch.setYRot(witch.yRotO);
        witch.setXRot(witch.xRotO);
        witch.yHeadRot = witch.yHeadRotO;
        witch.yBodyRot = witch.yBodyRotO;
    }

    private static void suspendMovement(Witch witch) {
        UUID id = witch.getUUID();
        if (SUSPENDED_GOALS.containsKey(id)) { return; }
        List<WrappedGoal> removed = new ArrayList<>();
        for (WrappedGoal wrapped : new ArrayList<>(witch.goalSelector.getAvailableGoals())) { if (isMovementGoal(wrapped.getGoal())) { removed.add(wrapped); } }
        if (removed.isEmpty()) { return; }
        for (WrappedGoal wrapped : removed) { witch.goalSelector.removeGoal(wrapped.getGoal()); }
        SUSPENDED_GOALS.put(id, removed);
    }

    private static void restoreMovement(Witch witch) {
        List<WrappedGoal> removed = SUSPENDED_GOALS.remove(witch.getUUID());
        if (removed == null) { return; }
        for (WrappedGoal wrapped : removed) { if (!hasGoal(witch, wrapped.getGoal())) { witch.goalSelector.addGoal(wrapped.getPriority(), wrapped.getGoal()); } }
    }

    private static boolean hasGoal(Witch witch, Goal goal) {
        for (WrappedGoal wrapped : witch.goalSelector.getAvailableGoals()) { if (wrapped.getGoal() == goal) { return true; } }
        return false;
    }

    private static boolean isMovementGoal(Goal goal) { return goal instanceof WaterAvoidingRandomStrollGoal || goal instanceof RangedAttackGoal; }

    @SubscribeEvent public static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer player)) { return; }
        if (!(player.containerMenu instanceof WitchMerchantMenu menu)) { return; }
        Witch witch = menu.witchEntity();
        if (witch != null && witch.isAlive() && !witch.isRemoved() && witch.level() == player.level()) { return; }
        menu.setDropPos(witch == null ? player.position() : witch.position());
        player.closeContainer();
    }

    private static Player tradingPlayer(Witch witch) {
        for (Player player : witch.level().players()) { if (player.containerMenu instanceof WitchMerchantMenu menu && menu.witchEntity() == witch) { return player; } }
        return null;
    }

    @SubscribeEvent public static void onChangeTarget(LivingChangeTargetEvent e) {
        if (!(e.getEntity() instanceof Witch witch) || !(e.getNewAboutToBeSetTarget() instanceof Player player)) { return; }
        if (!isProtected(player) || WitchAmulet.isProvoked(witch, player)) { return; }
        e.setNewAboutToBeSetTarget(null);
    }

    private static boolean isProtected(Player player) {
        if (WitchAmulet.has(player)) { return true; }
        return player instanceof ServerPlayer serverPlayer && WitchTrades.canTradeWithoutAmulet(PlayerVariablesApi.get(serverPlayer).witchyReputation());
    }

    @SubscribeEvent public static void onIncomingDamage(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof Witch witch)) { return; }
        Player player = playerSource(e.getSource());
        if (player != null) {
            WitchAmulet.blockTrade(witch, player);
            if (player instanceof ServerPlayer serverPlayer) {
                witch.getPersistentData().putLong(LAST_HIT_TICK, witch.level().getGameTime());
                witch.getPersistentData().putUUID(LAST_HIT_PLAYER, serverPlayer.getUUID());
                PlayerVariablesApi.addReputation(serverPlayer, -5);
            }
            if (WitchAmulet.has(player)) {
                WitchAmulet.provoke(witch, player);
                witch.setTarget(player);
            }
        }
    }

    @SubscribeEvent public static void onTick(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof Witch witch) || witch.level().isClientSide) { return; }
        if (witch.getTarget() instanceof Player player && isProtected(player) && !WitchAmulet.isProvoked(witch, player)) { witch.setTarget(null); }
        if (witch.tickCount % AGGRESSION_CHECK_INTERVAL == 0) { tryAggression(witch); }
    }

    private static void tryAggression(Witch witch) {
        double range = witch.getAttributeValue(Attributes.FOLLOW_RANGE);
        if (range <= AGGRESSION_MIN_DISTANCE) { return; }
        for (Player player : witch.level().players()) {
            if (!(player instanceof ServerPlayer)) { continue; }
            if (WitchAmulet.isProvoked(witch, player)) { continue; }
            if (player.containerMenu instanceof WitchMerchantMenu menu && menu.witchEntity() == witch) { continue; }
            if (!holdsDangerousItem(player)) { continue; }
            double distance = player.distanceTo(witch);
            if (distance >= range) { continue; }
            if (witch.getRandom().nextFloat() < aggressionChance(distance, range)) {
                WitchAmulet.markProvoked(witch, player);
                witch.setTarget(player);
                return;
            }
        }
    }

    private static float aggressionChance(double distance, double range) {
        if (distance <= AGGRESSION_MIN_DISTANCE) { return AGGRESSION_MAX_CHANCE; }
        if (distance >= range) { return 0.0F; }
        return (float) (AGGRESSION_MAX_CHANCE * (range - distance) / (range - AGGRESSION_MIN_DISTANCE));
    }

    private static boolean holdsDangerousItem(Player player) {
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty()) { return false; }
        if (stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES) || stack.is(Items.TORCH)) { return true; }
        if (DANGEROUS_ITEMS.contains(stack.getItem())) { return true; }
        for (ItemAttributeModifiers.Entry entry : stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers()) {
            if (entry.attribute().equals(Attributes.ATTACK_DAMAGE) && entry.modifier().amount() > 0.0D) { return true; }
        }
        return false;
    }

    @SubscribeEvent public static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof Witch witch)) { return; }
        SUSPENDED_GOALS.remove(witch.getUUID());
        Player player = playerSource(e.getSource());
        if (player instanceof ServerPlayer serverPlayer) {
            boolean fatalHitThisTick = witch.getPersistentData().getLong(LAST_HIT_TICK) == witch.level().getGameTime()
                    && witch.getPersistentData().hasUUID(LAST_HIT_PLAYER)
                    && serverPlayer.getUUID().equals(witch.getPersistentData().getUUID(LAST_HIT_PLAYER));
            PlayerVariablesApi.addReputation(serverPlayer, fatalHitThisTick ? -5 : -10);
        }
    }

    private static Player playerSource(DamageSource source) {
        if (source.getEntity() instanceof Player player) { return player; }
        if (source.getDirectEntity() instanceof Player player) { return player; }
        return null;
    }
}
