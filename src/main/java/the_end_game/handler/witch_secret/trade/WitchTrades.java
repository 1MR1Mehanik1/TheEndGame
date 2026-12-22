package the_end_game.handler.witch_secret.trade;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.component.DataComponentPredicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import org.slf4j.Logger;
import the_end_game.init.player_variable.PlayerVariables;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.TreeMap;

public final class WitchTrades extends SimpleJsonResourceReloadListener {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int MAX_ITEMS = 3;
    private static final float NO_AMULET_MARKUP = 1.5F;
    private static final float MARKUP_BASE = 1.0F;
    private static final float MARKUP_AT_HALF = 4.2F;
    private static final float MARKUP_AT_MAX = 6.5F;
    private static volatile Data data = new Data(List.of(), List.of());

    public WitchTrades() {
        super(new Gson(), "witch_trades");
    }

    public static void register() { NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent event) -> event.addListener(new WitchTrades())); }

    public static float refuseChance(int reputation) { return reputation < 0 ? Math.min(0.5F, -reputation / 100.0F) : 0.0F; }

    public static float markup(int reputation) {
        if (reputation >= 0) { return MARKUP_BASE; }
        double maximum = -PlayerVariables.MIN_WITCHY_REPUTATION;
        double half = maximum / 2.0D;
        double points = Math.min(-reputation, maximum);
        if (points <= half) { return (float) (MARKUP_BASE + points * (MARKUP_AT_HALF - MARKUP_BASE) / half); }
        return (float) (MARKUP_AT_HALF + (points - half) * (MARKUP_AT_MAX - MARKUP_AT_HALF) / (maximum - half));
    }

    public static boolean canTradeWithoutAmulet(int reputation) { return reputation > PlayerVariables.MAX_WITCHY_REPUTATION / 2; }

    public static WitchTradeOffers offers(int reputation, boolean amulet, Witch witch) { return offerEntries(reputation, amulet, witch).offers(); }

    public static OfferBundle offerEntries(int reputation, boolean amulet, Witch witch) {
        WitchTradeOffers offers = new WitchTradeOffers();
        float markup = markup(reputation) * (amulet ? 1.0F : NO_AMULET_MARKUP);
        for (Level level : data.levels()) {
            if (!level.range().contains(reputation) || level.patterns().isEmpty()) { continue; }
            int patternIndex = patternIndex(witch, level);
            Pattern pattern = level.patterns().get(patternIndex);
            List<Trade> trades = pattern.trades();
            for (int tradeIndex = 0; tradeIndex < trades.size(); tradeIndex++) {
                Trade trade = trades.get(tradeIndex);
                if (!trade.isAvailable(reputation, amulet)) { continue; }
                String key = usesKey(level, patternIndex, tradeIndex);
                var uuid = witch.getUUID();
                var random = RandomSource.create(uuid.getMostSignificantBits() ^ uuid.getLeastSignificantBits() ^ key.hashCode());
                var output = trade.result().roll(random);
                if (!amulet && data.amuletRequired().contains(BuiltInRegistries.ITEM.getKey(output.item().value()))) continue;
                var result = new WitchTradeResult(output.item(), output.count(), output.components().asPatch());
                List<WitchTradeCost> costs = new ArrayList<>();
                for (TradeSlot slot : trade.items()) costs.add(marked(slot.roll(random), markup));
                int used = Math.min(witch.getPersistentData().getInt(key), trade.maxUses());
                ReputationCost reputationCost = trade.reputationCost().orElseGet(() -> fallbackCost(result.itemStack()));
                WitchTradeOffer offer = new WitchTradeOffer(costs, List.of(result), used, trade.maxUses(), Optional.of(key), Optional.of(reputationCost));
                offers.add(offer);
            }
        }
        return new OfferBundle(offers);
    }

    public static void saveUses(Witch witch, String key, int uses) {
        witch.getPersistentData().putInt(key, uses);
    }

    private static String usesKey(Level level, int patternIndex, int tradeIndex) { return "the_end_game.trade_uses_" + level.range().key() + "_" + patternIndex + "_" + tradeIndex; }

    private static WitchTradeCost marked(WitchTradeCost cost, float markup) {
        int marked = Math.max(1, Math.round(cost.count() * markup));
        int count = Math.min(marked, cost.itemStack().getMaxStackSize());
        return count == cost.count() ? cost : cost.withCount(count);
    }

    private static int patternIndex(Witch witch, Level level) {
        CompoundTag data = witch.getPersistentData();
        String key = "the_end_game.trade_pattern_" + level.range().key();
        int size = level.patterns().size();
        if (data.contains(key)) {
            int index = data.getInt(key);
            if (index >= 0 && index < size) { return index; }
        }
        int index = witch.getRandom().nextInt(size);
        data.putInt(key, index);
        return index;
    }

    @Override protected void apply(Map<ResourceLocation, JsonElement> objects, ResourceManager resourceManager, ProfilerFiller profiler) {
        if (objects.isEmpty()) { return; }
        Map<ReputationRange, List<Pattern>> patternsByLevel = new TreeMap<>();
        List<ResourceLocation> amuletRequired = new ArrayList<>();
        List<ResourceLocation> sources = new ArrayList<>(objects.keySet());
        sources.sort(Comparator.comparing(ResourceLocation::toString));
        for (ResourceLocation source : sources) {
            try {
                readFile(source, objects.get(source), patternsByLevel, amuletRequired);
            } catch (RuntimeException exception) {
                LOGGER.error("Failed to load witch trades {}", source, exception);
            }
        }
        var base = new ReputationRange(PlayerVariables.MIN_WITCHY_REPUTATION, PlayerVariables.MAX_WITCHY_REPUTATION);
        patternsByLevel.computeIfAbsent(base, key -> new ArrayList<>()).add(codePattern());
        List<Level> levels = new ArrayList<>();
        patternsByLevel.forEach((range, patterns) -> levels.add(new Level(range, List.copyOf(patterns))));
        if (!levels.isEmpty()) {
            data = new Data(List.copyOf(levels), List.copyOf(amuletRequired));
            LOGGER.info("Loaded {} witch trade levels from {} files", levels.size(), sources.size());
        }
    }

    private void readFile(ResourceLocation source, JsonElement element, Map<ReputationRange, List<Pattern>> patternsByLevel, List<ResourceLocation> amuletRequired) {
        if (!element.isJsonObject()) {
            LOGGER.error("Witch trade file {} must be a JSON object", source);
            return;
        }
        JsonObject root = element.getAsJsonObject();
        if (root.has("amulet_required")) {
            for (JsonElement entry : GsonHelper.getAsJsonArray(root, "amulet_required")) {
                ResourceLocation id = ResourceLocation.tryParse(entry.getAsString());
                if (id == null) {
                    LOGGER.error("Witch trades in {} declare an invalid amulet_required item", source);
                    continue;
                }
                if (!amuletRequired.contains(id)) { amuletRequired.add(id); }
            }
        }
        if (!root.has("levels")) {
            LOGGER.error("Witch trade file {} has no levels", source);
            return;
        }
        for (JsonElement levelElement : GsonHelper.getAsJsonArray(root, "levels")) {
            JsonObject levelObject = levelElement.getAsJsonObject();
            var range = ReputationRange.fromJson(levelObject);
            if (range.min() > range.max()) {
                LOGGER.warn("Invalid witch reputation range {} in {}", range, source);
                continue;
            }
            List<Pattern> patterns = new ArrayList<>();
            if (levelObject.has("patterns")) {
                for (JsonElement patternElement : levelObject.getAsJsonArray("patterns")) {
                    List<Trade> trades = parseTrades(source, patternElement.getAsJsonObject());
                    if (!trades.isEmpty()) { patterns.add(new Pattern(List.copyOf(trades))); }
                }
            } else if (levelObject.has("trades")) {
                List<Trade> trades = parseTrades(source, levelObject);
                if (!trades.isEmpty()) { patterns.add(new Pattern(List.copyOf(trades))); }
            }
            if (patterns.isEmpty()) { continue; }
            patternsByLevel.computeIfAbsent(range, key -> new ArrayList<>()).addAll(patterns);
        }
    }

    private List<Trade> parseTrades(ResourceLocation source, JsonObject object) {
        List<Trade> trades = new ArrayList<>();
        if (!object.has("trades")) { return trades; }
        for (JsonElement tradeElement : GsonHelper.getAsJsonArray(object, "trades")) {
            Trade trade = parseTrade(source, tradeElement.getAsJsonObject());
            if (trade != null) { trades.add(trade); }
        }
        return trades;
    }

    private Trade parseTrade(ResourceLocation source, JsonObject object) {
        if (!object.has("items")) {
            LOGGER.error("Witch trade in {} has no items", source);
            return null;
        }
        List<TradeSlot> items = new ArrayList<>();
        for (JsonElement itemElement : GsonHelper.getAsJsonArray(object, "items")) {
            TradeSlot cost = parseSlot(source, itemElement.getAsJsonObject());
            if (cost == null) { return null; }
            items.add(cost);
        }
        if (items.isEmpty() || items.size() > MAX_ITEMS) {
            LOGGER.error("Witch trade in {} must declare 1 to {} items, got {}", source, MAX_ITEMS, items.size());
            return null;
        }
        if (!object.has("result")) {
            LOGGER.error("Witch trade in {} has no result", source);
            return null;
        }
        TradeSlot result = parseSlot(source, GsonHelper.getAsJsonObject(object, "result"));
        if (result == null) { return null; }
        TradeType type = parseType(source, object);
        if (type == null) { return null; }
        OptionalInt minReputation = object.has("min_reputation") ? OptionalInt.of(GsonHelper.getAsInt(object, "min_reputation")) : OptionalInt.empty();
        OptionalInt maxReputation = object.has("max_reputation") ? OptionalInt.of(GsonHelper.getAsInt(object, "max_reputation")) : OptionalInt.empty();
        return new Trade(type, minReputation, maxReputation, parseReputationCost(object), List.copyOf(items), result, GsonHelper.getAsInt(object, "max_uses", 12));
    }

    private static Optional<ReputationCost> parseReputationCost(JsonObject object) {
        if (!object.has("reputation_cost")) { return Optional.empty(); }
        JsonElement element = object.get("reputation_cost");
        if (element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            if (array.isEmpty()) { return Optional.empty(); }
            int first = array.get(0).getAsInt();
            int second = array.size() > 1 ? array.get(1).getAsInt() : first;
            return Optional.of(new ReputationCost(Math.min(first, second), Math.max(first, second)));
        }
        int value = element.getAsInt();
        return Optional.of(new ReputationCost(value, value));
    }

    TradeSlot parseSlot(ResourceLocation source, JsonObject object) {
        try {
            List<Choice> choices = new ArrayList<>();
            if (object.has("options")) {
                for (var option : GsonHelper.getAsJsonArray(object, "options")) {
                    choices.add(parseChoice(source, option.getAsJsonObject()));
                }
            } else {
                choices.add(parseChoice(source, object));
            }
            if (choices.isEmpty()) throw new IllegalArgumentException("Empty item options");
            return new TradeSlot(List.copyOf(choices));
        } catch (RuntimeException invalid) {
            LOGGER.error("Invalid witch trade slot in {}: {}", source, invalid.getMessage());
            return null;
        }
    }

    private Choice parseChoice(ResourceLocation source, JsonObject object) {
        Item item = parseItem(source, object);
        if (item == null) throw new IllegalArgumentException("Unknown item");
        DataComponentPredicate predicate = parsePredicate(source, object);
        if (predicate == null) throw new IllegalArgumentException("Invalid item components");
        int min, max;
        if (object.has("count") && object.get("count").isJsonArray()) {
            var counts = object.getAsJsonArray("count");
            if (counts.size() != 2) throw new IllegalArgumentException("Expected two count bounds");
            min = counts.get(0).getAsBigDecimal().intValueExact();
            max = counts.get(1).getAsBigDecimal().intValueExact();
        } else {
            min = max = object.has("count") ? object.get("count").getAsBigDecimal().intValueExact() : 1;
        }
        if (min < 1 || min > max || max > 99) throw new IllegalArgumentException("Invalid item count range");
        var cost = new WitchTradeCost(BuiltInRegistries.ITEM.wrapAsHolder(item), min, predicate);
        int limit = cost.itemStack().getMaxStackSize();
        return new Choice(cost.withCount(Math.min(min, limit)), Math.min(max, limit));
    }

    private Item parseItem(ResourceLocation source, JsonObject object) {
        ResourceLocation id = ResourceLocation.tryParse(GsonHelper.getAsString(object, "id"));
        if (id == null) {
            LOGGER.error("Witch trade in {} has an invalid item id", source);
            return null;
        }
        Item item = BuiltInRegistries.ITEM.get(id);
        if (item == Items.AIR) {
            LOGGER.error("Witch trade in {} references unknown item {}", source, id);
            return null;
        }
        return item;
    }

    private DataComponentPredicate parsePredicate(ResourceLocation source, JsonObject object) {
        if (!object.has("data")) { return DataComponentPredicate.EMPTY; }
        DataResult<DataComponentPredicate> decoded = DataComponentPredicate.CODEC.parse(getRegistryLookup().createSerializationContext(JsonOps.INSTANCE), object.get("data"));
        if (decoded.error().isPresent()) {
            LOGGER.error("Invalid item data in witch trade {}: {}", source, decoded.error().get().message());
            return null;
        }
        return decoded.result().orElse(DataComponentPredicate.EMPTY);
    }

    private TradeType parseType(ResourceLocation source, JsonObject object) {
        if (!object.has("type")) { return TradeType.COMMON; }
        String value = GsonHelper.getAsString(object, "type").toUpperCase(Locale.ROOT);
        return switch (value) {
            case "COMMON" -> TradeType.COMMON;
            case "REPUTATION" -> TradeType.REPUTATION;
            case "PRECIOUS" -> TradeType.PRECIOUS;
            default -> {
                LOGGER.error("Witch trade in {} has unknown type {}", source, value);
                yield null;
            }
        };
    }

//    ====================================================================[PATTERN]====================================================================
    private static Pattern codePattern() {
        List<Trade> trades = new ArrayList<>();
        trades.add(codeTrade(TradeType.PRECIOUS, 0, 90, "minecraft:emerald", 1, "minecraft:diamond", 1, 4));
        trades.add(codeTrade(TradeType.REPUTATION, 10, 100, "minecraft:emerald", 2, "minecraft:lapis_lazuli", 4, 8));
        return new Pattern(List.copyOf(trades));
    }
//    ====================================================================[PATTERN]====================================================================

    private static Trade codeTrade(TradeType type, int minReputation, int maxReputation, String costId, int costCount, String resultId, int resultCount, int maxUses) {
        Item costItem = BuiltInRegistries.ITEM.get(ResourceLocation.parse(costId));
        Item resultItem = BuiltInRegistries.ITEM.get(ResourceLocation.parse(resultId));
        WitchTradeCost cost = new WitchTradeCost(BuiltInRegistries.ITEM.wrapAsHolder(costItem), costCount, DataComponentPredicate.EMPTY);
        WitchTradeCost result = new WitchTradeCost(BuiltInRegistries.ITEM.wrapAsHolder(resultItem), resultCount, DataComponentPredicate.EMPTY);
        return new Trade(type, OptionalInt.of(minReputation), OptionalInt.of(maxReputation), Optional.empty(), List.of(TradeSlot.fixed(cost)), TradeSlot.fixed(result), maxUses);
    }

    public enum TradeType { COMMON, REPUTATION, PRECIOUS }

    private static ReputationCost fallbackCost(ItemStack result) {
        int base = switch (result.getRarity()) {
            case COMMON -> 1;
            case UNCOMMON -> 2;
            case RARE -> 3;
            case EPIC -> 5;
        };
        return new ReputationCost(base, base + 1);
    }

    public record Choice(WitchTradeCost base, int max) {}

    public record TradeSlot(List<Choice> options) {
        static TradeSlot fixed(WitchTradeCost stack) {
            return new TradeSlot(List.of(new Choice(stack, stack.count())));
        }

        WitchTradeCost roll(RandomSource random) {
            var choice = options.size() == 1 ? options.getFirst() : options.get(random.nextInt(options.size()));
            var base = choice.base();
            return base.count() == choice.max() ? base : base.withCount(random.nextIntBetweenInclusive(base.count(), choice.max()));
        }
    }

    public record Trade(TradeType type, OptionalInt minReputation, OptionalInt maxReputation, Optional<ReputationCost> reputationCost, List<TradeSlot> items, TradeSlot result, int maxUses) {
        public boolean isAvailable(int reputation, boolean amulet) {
            if (this.type == TradeType.PRECIOUS && !amulet) { return false; }
            if (this.minReputation.isPresent() && reputation < this.minReputation.getAsInt()) { return false; }
            return this.maxReputation.isEmpty() || reputation <= this.maxReputation.getAsInt();
        }
    }

    public record ReputationCost(int min, int max) {
        public int roll(RandomSource random) { return this.min == this.max ? this.min : this.min + random.nextInt(this.max - this.min + 1); }
    }
    public record Pattern(List<Trade> trades) {}
    public record ReputationRange(int min, int max) implements Comparable<ReputationRange> {
        static ReputationRange fromJson(JsonObject level) {
            int min = GsonHelper.getAsInt(level, "min_reputation");
            int max = GsonHelper.getAsInt(level, "max_reputation", PlayerVariables.MAX_WITCHY_REPUTATION);
            if (!level.has("max_reputation") && min == 0) min = PlayerVariables.MIN_WITCHY_REPUTATION;
            return new ReputationRange(min, max);
        }

        public boolean contains(int reputation) { return reputation >= min && reputation <= max; }

        String key() {
            if (max == PlayerVariables.MAX_WITCHY_REPUTATION) {
                if (min == PlayerVariables.MIN_WITCHY_REPUTATION) return "0";
                if (min > 0) return Integer.toString(min);
            }
            return min + "to" + max;
        }

        @Override public int compareTo(ReputationRange other) {
            return min == other.min ? Integer.compare(max, other.max) : Integer.compare(min, other.min);
        }
    }

    public record Level(ReputationRange range, List<Pattern> patterns) {}
    public record OfferBundle(WitchTradeOffers offers) {}

    private record Data(List<Level> levels, List<ResourceLocation> amuletRequired) {}
}
