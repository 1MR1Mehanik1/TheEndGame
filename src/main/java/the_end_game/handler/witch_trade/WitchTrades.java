package the_end_game.handler.witch_trade;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class WitchTrades extends SimpleJsonResourceReloadListener {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static volatile Data data = Data.defaults();

    public WitchTrades() {
        super(new Gson(), "witch_trades");
    }

    public static void register() { NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent event) -> event.addListener(new WitchTrades())); }

    public static float refuseChance(int reputation) { return reputation < 0 ? Math.min(0.5F, -reputation / 100.0F) : 0.0F; }

    public static int displayLevel(int reputation) {
        if (reputation < 0) {
            return 0;
        }
        int level = 0;
        for (Level entry : data.levels()) {
            if (reputation >= entry.minReputation()) {
                level = entry.tradeLevel();
            }
        }
        return level;
    }

    public static float markup(int reputation) { return reputation < 0 ? 1.0F + (-reputation * 0.03F) : 1.0F; }

    public static MerchantOffers offers(int reputation, Witch witch) {
        return offerEntries(reputation, witch).offers();
    }

    public static OfferBundle offerEntries(int reputation, Witch witch) {
        MerchantOffers offers = new MerchantOffers();
        Map<MerchantOffer, String> keys = new IdentityHashMap<>();
        List<Optional<ItemCost>> thirdCosts = new ArrayList<>();
        float markup = markup(reputation);
        for (Level level : data.levels()) {
            boolean active = reputation < 0 ? level.minReputation() == 0 : reputation >= level.minReputation();
            if (!active || level.patterns().isEmpty()) {
                continue;
            }
            int patternIndex = patternIndex(witch, level);
            Pattern pattern = level.patterns().get(patternIndex);
            List<Trade> trades = pattern.trades();
            for (int tradeIndex = 0; tradeIndex < trades.size(); tradeIndex++) {
                Trade trade = trades.get(tradeIndex);
                Item costItem = BuiltInRegistries.ITEM.get(trade.cost());
                Item resultItem = BuiltInRegistries.ITEM.get(trade.result());
                if (costItem == Items.AIR || resultItem == Items.AIR) {
                    continue;
                }
                int costCount = markedCount(trade.costCount(), costItem, markup);
                Optional<ItemCost> cost2 = Optional.empty();
                if (trade.cost2() != null) {
                    Item cost2Item = BuiltInRegistries.ITEM.get(trade.cost2());
                    if (cost2Item == Items.AIR) {
                        continue;
                    }
                    cost2 = Optional.of(new ItemCost(cost2Item, markedCount(trade.cost2Count(), cost2Item, markup)));
                }
                ItemStack result = new ItemStack(resultItem, trade.resultCount());
                MerchantOffer offer = new MerchantOffer(new ItemCost(costItem, costCount), cost2, result, trade.maxUses(), 0, 0.0F);
                Optional<ItemCost> cost3 = Optional.empty();
                if (trade.cost3() != null) {
                    Item cost3Item = BuiltInRegistries.ITEM.get(trade.cost3());
                    if (cost3Item == Items.AIR) {
                        continue;
                    }
                    cost3 = Optional.of(new ItemCost(cost3Item, markedCount(trade.cost3Count(), cost3Item, markup)));
                }
                String key = usesKey(level, patternIndex, tradeIndex);
                int used = Math.min(witch.getPersistentData().getInt(key), trade.maxUses());
                for (int i = 0; i < used; i++) {
                    offer.increaseUses();
                }
                offers.add(offer);
                thirdCosts.add(cost3);
                keys.put(offer, key);
            }
        }
        return new OfferBundle(offers, keys, thirdCosts);
    }

    public static void saveUses(Witch witch, String key, int uses) {
        witch.getPersistentData().putInt(key, uses);
    }

    private static String usesKey(Level level, int patternIndex, int tradeIndex) {
        return "the_end_game.trade_uses_" + level.minReputation() + "_" + patternIndex + "_" + tradeIndex;
    }

    private static int markedCount(int count, Item item, float markup) {
        int marked = Math.max(1, Math.round(count * markup));
        return Math.min(marked, item.getDefaultInstance().getMaxStackSize());
    }

    private static int patternIndex(Witch witch, Level level) {
        CompoundTag data = witch.getPersistentData();
        String key = "the_end_game.trade_pattern_" + level.minReputation();
        int size = level.patterns().size();
        if (data.contains(key)) {
            int index = data.getInt(key);
            if (index >= 0 && index < size) {
                return index;
            }
        }
        int index = witch.getRandom().nextInt(size);
        data.putInt(key, index);
        return index;
    }

    @Override protected void apply(Map<ResourceLocation, JsonElement> objects, ResourceManager resourceManager, ProfilerFiller profiler) {
        if (objects.isEmpty()) { return; }
        try {
            JsonElement element = objects.values().iterator().next();
            JsonObject root = element.getAsJsonObject();
            List<Level> levels = new ArrayList<>();
            for (JsonElement levelElement : GsonHelper.getAsJsonArray(root, "levels")) {
                JsonObject levelObject = levelElement.getAsJsonObject();
                List<Pattern> patterns = new ArrayList<>();
                if (levelObject.has("patterns")) {
                    for (JsonElement patternElement : levelObject.getAsJsonArray("patterns")) {
                        List<Trade> trades = parseTrades(patternElement.getAsJsonObject());
                        if (!trades.isEmpty()) { patterns.add(new Pattern(List.copyOf(trades))); }
                    }
                } else if (levelObject.has("trades")) {
                    List<Trade> trades = parseTrades(levelObject);
                    if (!trades.isEmpty()) { patterns.add(new Pattern(List.copyOf(trades))); }
                }
                if (!patterns.isEmpty()) {
                    levels.add(new Level(GsonHelper.getAsInt(levelObject, "min_reputation"), GsonHelper.getAsInt(levelObject, "trade_level"), List.copyOf(patterns)));
                }
            }
            levels.sort(Comparator.comparingInt(Level::minReputation));
            if (!levels.isEmpty()) { data = new Data(List.copyOf(levels)); }
        } catch (RuntimeException exception) { LOGGER.error("Failed to load witch trades", exception); }
    }

    private static List<Trade> parseTrades(JsonObject object) {
        List<Trade> trades = new ArrayList<>();
        for (JsonElement tradeElement : GsonHelper.getAsJsonArray(object, "trades")) {
            Trade trade = parseTrade(tradeElement.getAsJsonObject());
            if (trade != null) { trades.add(trade); }
        }
        return trades;
    }

    private static Trade parseTrade(JsonObject object) {
        ResourceLocation cost = ResourceLocation.tryParse(GsonHelper.getAsString(object, "cost"));
        ResourceLocation result = ResourceLocation.tryParse(GsonHelper.getAsString(object, "result"));
        if (cost == null || result == null) { return null; }
        ResourceLocation cost2 = object.has("cost2") ? ResourceLocation.tryParse(GsonHelper.getAsString(object, "cost2")) : null;
        ResourceLocation cost3 = object.has("cost3") ? ResourceLocation.tryParse(GsonHelper.getAsString(object, "cost3")) : null;
        return new Trade(cost, GsonHelper.getAsInt(object, "cost_count", 1), result, GsonHelper.getAsInt(object, "result_count", 1), GsonHelper.getAsInt(object, "max_uses", 12), cost2, GsonHelper.getAsInt(object, "cost2_count", 1), cost3, GsonHelper.getAsInt(object, "cost3_count", 1));
    }

    public record Trade(ResourceLocation cost, int costCount, ResourceLocation result, int resultCount, int maxUses, ResourceLocation cost2, int cost2Count, ResourceLocation cost3, int cost3Count) {
        public Trade(ResourceLocation cost, int costCount, ResourceLocation result, int resultCount, int maxUses) {
            this(cost, costCount, result, resultCount, maxUses, null, 0, null, 0);
        }

        public Trade(ResourceLocation cost, int costCount, ResourceLocation result, int resultCount, int maxUses, ResourceLocation cost2, int cost2Count) {
            this(cost, costCount, result, resultCount, maxUses, cost2, cost2Count, null, 0);
        }
    }
    public record Pattern(List<Trade> trades) {}
    public record Level(int minReputation, int tradeLevel, List<Pattern> patterns) {}
    public record OfferBundle(MerchantOffers offers, Map<MerchantOffer, String> keys, List<Optional<ItemCost>> thirdCosts) {}

    private record Data(List<Level> levels) {
        private static Data defaults() {
            List<Level> levels = List.of(
                    new Level(0, 0, List.of(
                            new Pattern(List.of(
                                    trade("minecraft:emerald", 1, "minecraft:glowstone_dust", 2, 12),
                                    trade("minecraft:redstone", 4, "minecraft:emerald", 1, 12))),
                            new Pattern(List.of(
                                    trade("minecraft:emerald", 1, "minecraft:gunpowder", 2, 12),
                                    trade("minecraft:coal", 4, "minecraft:emerald", 1, 12))),
                            new Pattern(List.of(
                                    trade2("minecraft:emerald", 1, "minecraft:redstone", 2, "minecraft:glowstone_dust", 2, 12),
                                    trade2("minecraft:coal", 2, "minecraft:gunpowder", 1, "minecraft:emerald", 1, 12))))),
                    new Level(25, 1, List.of(
                            new Pattern(List.of(
                                    trade("minecraft:emerald", 1, "minecraft:spider_eye", 2, 12),
                                    trade("minecraft:sugar", 3, "minecraft:emerald", 1, 12))),
                            new Pattern(List.of(
                                    trade("minecraft:emerald", 1, "minecraft:slime_ball", 2, 12),
                                    trade("minecraft:glass_bottle", 3, "minecraft:emerald", 1, 12))),
                            new Pattern(List.of(
                                    trade2("minecraft:emerald", 1, "minecraft:sugar", 2, "minecraft:spider_eye", 2, 12),
                                    trade2("minecraft:glass_bottle", 1, "minecraft:glowstone_dust", 2, "minecraft:emerald", 1, 12))))),
                    new Level(50, 2, List.of(
                            new Pattern(List.of(
                                    trade("minecraft:emerald", 2, "minecraft:blaze_powder", 1, 12),
                                    trade("minecraft:glass_bottle", 3, "minecraft:emerald", 1, 12))),
                            new Pattern(List.of(
                                    trade("minecraft:emerald", 2, "minecraft:glistering_melon_slice", 1, 12),
                                    trade("minecraft:glowstone_dust", 3, "minecraft:emerald", 1, 12))))),
                    new Level(75, 3, List.of(
                            new Pattern(List.of(
                                    trade("minecraft:emerald", 5, "minecraft:ghast_tear", 1, 12),
                                    trade("minecraft:glowstone", 4, "minecraft:emerald", 2, 12))),
                            new Pattern(List.of(
                                    trade("minecraft:emerald", 5, "minecraft:ender_pearl", 1, 12),
                                    trade("minecraft:redstone_block", 2, "minecraft:emerald", 2, 12))))),
                    new Level(100, 4, List.of(
                            new Pattern(List.of(
                                    trade("minecraft:emerald", 8, "minecraft:golden_apple", 1, 12))),
                            new Pattern(List.of(
                                    trade("minecraft:emerald", 10, "minecraft:experience_bottle", 3, 12)))))
            );
            return new Data(levels);
        }

        private static Trade trade(String cost, int costCount, String result, int resultCount, int maxUses) {
            return new Trade(ResourceLocation.parse(cost), costCount, ResourceLocation.parse(result), resultCount, maxUses);
        }

        private static Trade trade2(String cost, int costCount, String cost2, int cost2Count, String result, int resultCount, int maxUses) {
            return new Trade(ResourceLocation.parse(cost), costCount, ResourceLocation.parse(result), resultCount, maxUses, ResourceLocation.parse(cost2), cost2Count);
        }
    }
}
