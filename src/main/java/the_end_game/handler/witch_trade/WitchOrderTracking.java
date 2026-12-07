package the_end_game.handler.witch_trade;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.AnimalTameEvent;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEnchantItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.TradeWithVillagerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber
public final class WitchOrderTracking {
    private static final Map<UUID, double[]> LAST_POSITION = new HashMap<>();

    private WitchOrderTracking() {
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide()) {
            return;
        }
        if (event.getSource().getEntity() instanceof ServerPlayer player) {
            ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(event.getEntity().getType());
            WitchOrderManager.advance(player, "kill", id, 1);
        }
    }

    @SubscribeEvent
    public static void onTame(AnimalTameEvent event) {
        if (event.getTamer() instanceof ServerPlayer player && !event.getAnimal().level().isClientSide()) {
            ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(event.getAnimal().getType());
            WitchOrderManager.advance(player, "tame", id, 1);
        }
    }

    @SubscribeEvent
    public static void onBreed(BabyEntitySpawnEvent event) {
        Player caused = event.getCausedByPlayer();
        if (!(caused instanceof ServerPlayer player) || event.getChild() == null || player.level().isClientSide()) {
            return;
        }
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(event.getChild().getType());
        WitchOrderManager.advance(player, "breed", id, 1);
    }

    @SubscribeEvent
    public static void onCure(LivingConversionEvent.Post event) {
        if (!(event.getEntity() instanceof ZombieVillager) || !(event.getOutcome() instanceof Villager)) {
            return;
        }
        CompoundTag tag = event.getEntity().saveWithoutId(new CompoundTag());
        if (!tag.hasUUID("ConversionPlayer")) {
            return;
        }
        if (event.getEntity().getServer() != null) {
            ServerPlayer player = event.getEntity().getServer().getPlayerList().getPlayer(tag.getUUID("ConversionPlayer"));
            if (player != null) {
                WitchOrderManager.advanceAny(player, "cure", 1);
            }
        }
    }

    @SubscribeEvent
    public static void onFish(ItemFishedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            for (ItemStack stack : event.getDrops()) {
                if (!stack.isEmpty()) {
                    ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
                    WitchOrderManager.advance(player, "fish", id, stack.getCount());
                }
            }
        }
    }

    @SubscribeEvent
    public static void onUseItem(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.level().isClientSide()) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(event.getItem().getItem());
            WitchOrderManager.advance(player, "consume", id, 1);
        }
    }

    @SubscribeEvent
    public static void onTrade(TradeWithVillagerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            WitchOrderManager.advanceAny(player, "villager_trade", 1);
        }
    }

    @SubscribeEvent
    public static void onEnchant(PlayerEnchantItemEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            WitchOrderManager.advanceAny(player, "enchant", 1);
        }
    }

    @SubscribeEvent
    public static void onSleep(CanPlayerSleepEvent event) {
        ServerPlayer player = event.getEntity();
        if (event.getProblem() == null && !player.level().isClientSide()) {
            WitchOrderManager.advanceAny(player, "sleep", 1);
        }
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.level().isClientSide()) {
            return;
        }
        if (player.tickCount % 20 != 0) {
            return;
        }
        WitchOrderManager.tick(player);
        double[] current = {player.getX(), player.getZ()};
        double[] previous = LAST_POSITION.put(player.getUUID(), current);
        if (previous == null) {
            return;
        }
        double distance = Math.hypot(current[0] - previous[0], current[1] - previous[1]);
        if (distance > 0.5D && distance < 64.0D) {
            WitchOrderManager.advanceAny(player, "travel", (int) distance);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        remove(event.getEntity());
    }

    public static void remove(Player player) {
        LAST_POSITION.remove(player.getUUID());
    }
}
