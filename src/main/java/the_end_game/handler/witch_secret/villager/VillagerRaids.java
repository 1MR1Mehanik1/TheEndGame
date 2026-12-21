package the_end_game.handler.witch_secret.villager;

import com.mojang.logging.LogUtils;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.PoiTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.raid.Raid;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.slf4j.Logger;
import the_end_game.init.player_variable.PlayerVariablesApi;

@EventBusSubscriber
public final class VillagerRaids {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<UUID, String> LAST_VILLAGE = new HashMap<>();
    private static final Map<String, Long> COOLDOWNS = new HashMap<>();

    @SubscribeEvent public static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || player.level().isClientSide()) { return; }
        if (player.tickCount % VillagerReputation.HERO_PENALTY_INTERVAL == 0 && player.hasEffect(MobEffects.HERO_OF_THE_VILLAGE)) {
            MobEffectInstance effect = player.getEffect(MobEffects.HERO_OF_THE_VILLAGE);
            int amplifier = effect == null ? 0 : effect.getAmplifier();
            PlayerVariablesApi.addReputation(player, VillagerReputation.HERO_PENALTY * (amplifier + 1));
        }
        if (player.tickCount % 20 != 0 || player.isSpectator()) { return; }
        int reputation = PlayerVariablesApi.get(player).witchyReputation();
        if (reputation < VillagerReputation.RAID_START) {
            LAST_VILLAGE.remove(player.getUUID());
            return;
        }
        ServerLevel level = player.serverLevel();
        BlockPos center = villageCenter(level, player.blockPosition());
        if (center == null) {
            LAST_VILLAGE.remove(player.getUUID());
            return;
        }
        long now = level.getGameTime();
        COOLDOWNS.values().removeIf(until -> until < now);
        String key = villageKey(level, center);
        String previous = LAST_VILLAGE.put(player.getUUID(), key);
        if (key.equals(previous)) { return; }
        Long cooldown = COOLDOWNS.get(key);
        if (cooldown != null && now < cooldown) { return; }
        if (player.getRandom().nextFloat() >= VillagerReputation.raidChance(reputation)) {
            COOLDOWNS.put(key, now + VillagerReputation.RAID_COOLDOWN_TICKS);
            return;
        }
        Raid existing = level.getRaidAt(center);
        if (existing != null && existing.isStarted()) {
            COOLDOWNS.put(key, now + VillagerReputation.RAID_COOLDOWN_TICKS);
            return;
        }
        Raid raid = level.getRaids().createOrExtendRaid(player, center);
        COOLDOWNS.put(key, now + VillagerReputation.RAID_COOLDOWN_TICKS);
        if (raid != null) {
            raid.setRaidOmenLevel(VillagerReputation.raidStrength(reputation));
            LOGGER.info("Started witch raid at {} for {} with strength {}", center, player.getName().getString(), raid.getRaidOmenLevel());
        }
    }

    @SubscribeEvent public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { LAST_VILLAGE.remove(e.getEntity().getUUID()); }

    private static BlockPos villageCenter(ServerLevel level, BlockPos pos) {
        List<PoiRecord> records = level.getPoiManager()
                .getInRange(poi -> poi.is(PoiTypeTags.VILLAGE), pos, (int) VillagerReputation.RAID_VILLAGE_RADIUS, PoiManager.Occupancy.IS_OCCUPIED)
                .toList();
        if (records.isEmpty()) { return null; }
        long x = 0;
        long y = 0;
        long z = 0;
        for (PoiRecord record : records) {
            BlockPos recordPos = record.getPos();
            x += recordPos.getX();
            y += recordPos.getY();
            z += recordPos.getZ();
        }
        int count = records.size();
        return new BlockPos((int) (x / count), (int) (y / count), (int) (z / count));
    }

    private static String villageKey(ServerLevel level, BlockPos center) { return level.dimension().location() + ":" + (center.getX() >> 7) + ":" + (center.getZ() >> 7); }
}
