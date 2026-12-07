package the_end_game.handler.witch_trade;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import org.slf4j.Logger;
import the_end_game.Main;

public final class WitchOrders extends SimpleJsonResourceReloadListener {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static volatile Data data = new Data(List.of(), Map.of());

    public WitchOrders() {
        super(new Gson(), "witch_orders");
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent event) -> event.addListener(new WitchOrders()));
    }

    public static WitchOrderDefinition random(int reputation, RandomSource random) {
        List<WitchOrderDefinition> matches = data.definitions().stream()
                .filter(definition -> reputation >= definition.minReputation() && reputation <= definition.maxReputation())
                .toList();
        if (matches.isEmpty()) {
            return null;
        }
        return matches.get(random.nextInt(matches.size()));
    }

    public static WitchOrderDefinition.Requirement pick(WitchOrderDefinition definition, RandomSource random) {
        if (definition == null || definition.pool().isEmpty()) {
            return null;
        }
        return definition.pool().get(random.nextInt(definition.pool().size()));
    }

    private static Map<ResourceLocation, List<WitchOrderDefinition.Requirement>> readLists(Map<ResourceLocation, JsonElement> objects) {
        Map<ResourceLocation, List<WitchOrderDefinition.Requirement>> lists = new HashMap<>();
        objects.forEach((id, element) -> {
            if (!id.getPath().startsWith("orderlists/")) {
                return;
            }
            try {
                List<WitchOrderDefinition.Requirement> requirements = parseList(element);
                if (!requirements.isEmpty()) {
                    lists.put(id, List.copyOf(requirements));
                    lists.put(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), id.getPath().replace(".json", "")), List.copyOf(requirements));
                }
            } catch (RuntimeException exception) {
                LOGGER.error("Failed to load witch order list {}", id, exception);
            }
        });
        return lists;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> objects, ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<ResourceLocation, List<WitchOrderDefinition.Requirement>> lists = readLists(objects);
        List<WitchOrderDefinition> definitions = new ArrayList<>();
        objects.forEach((id, element) -> {
            if (id.getPath().startsWith("orderlists/")) {
                return;
            }
            try {
                parseDefinitions(element, lists).forEach(definitions::add);
            } catch (RuntimeException exception) {
                LOGGER.error("Failed to load witch orders {}", id, exception);
            }
        });
        data = new Data(List.copyOf(definitions), Map.copyOf(lists));
        LOGGER.info("Loaded {} witch orders and {} order lists", definitions.size(), lists.size());
    }

    private static List<WitchOrderDefinition> parseDefinitions(JsonElement element, Map<ResourceLocation, List<WitchOrderDefinition.Requirement>> lists) {
        List<WitchOrderDefinition> definitions = new ArrayList<>();
        if (element.isJsonArray()) {
            for (JsonElement child : element.getAsJsonArray()) {
                addDefinition(child, lists, definitions);
            }
        } else if (element.isJsonObject()) {
            JsonObject root = element.getAsJsonObject();
            if (root.has("orders") && root.get("orders").isJsonArray()) {
                for (JsonElement child : root.getAsJsonArray("orders")) {
                    addDefinition(child, lists, definitions);
                }
            } else {
                addDefinition(root, lists, definitions);
            }
        }
        return definitions;
    }

    private static void addDefinition(JsonElement element, Map<ResourceLocation, List<WitchOrderDefinition.Requirement>> lists, List<WitchOrderDefinition> out) {
        if (!element.isJsonObject()) {
            return;
        }
        JsonObject root = element.getAsJsonObject();
        List<WitchOrderDefinition.Requirement> pool = parseOrderPool(root.get("order"), lists);
        if (pool.isEmpty()) {
            return;
        }
        int minReputation = GsonHelper.getAsInt(root, "min_reputation", -50);
        int maxReputation = GsonHelper.getAsInt(root, "max_reputation", 100);
        int[] reputation = range(root, "reward_reputation", 1, 1);
        int[] experience = range(root, "reward_exp", 1, 1);
        int orderTime = Math.max(0, GsonHelper.getAsInt(root, "order_time", 0));
        int holdTime = Math.max(0, GsonHelper.getAsInt(root, "order_timehold", 0));
        out.add(new WitchOrderDefinition(Math.min(minReputation, maxReputation), Math.max(minReputation, maxReputation),
                reputation[0], reputation[1], experience[0], experience[1], orderTime, holdTime, List.copyOf(pool)));
    }

    private static int[] range(JsonObject root, String key, int fallbackMin, int fallbackMax) {
        if (!root.has(key)) {
            return new int[]{fallbackMin, fallbackMax};
        }
        JsonElement element = root.get(key);
        if (element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            if (array.isEmpty()) {
                return new int[]{fallbackMin, fallbackMax};
            }
            int first = array.get(0).getAsInt();
            int second = array.size() > 1 ? array.get(1).getAsInt() : first;
            return new int[]{Math.min(first, second), Math.max(first, second)};
        }
        int value = element.getAsInt();
        return new int[]{value, value};
    }

    private static List<WitchOrderDefinition.Requirement> parseOrderPool(JsonElement order, Map<ResourceLocation, List<WitchOrderDefinition.Requirement>> lists) {
        List<WitchOrderDefinition.Requirement> pool = new ArrayList<>();
        if (order == null) {
            return pool;
        }
        if (order.isJsonArray()) {
            for (JsonElement element : order.getAsJsonArray()) {
                pool.addAll(parseOrderPool(element, lists));
            }
        } else if (order.isJsonPrimitive()) {
            pool.addAll(resolveList(order.getAsString(), lists));
        } else if (order.isJsonObject()) {
            pool.addAll(parseList(order));
        }
        return pool;
    }

    private static List<WitchOrderDefinition.Requirement> resolveList(String value, Map<ResourceLocation, List<WitchOrderDefinition.Requirement>> lists) {
        ResourceLocation id = ResourceLocation.tryParse(value);
        if (id == null) {
            return List.of();
        }
        List<WitchOrderDefinition.Requirement> direct = lists.get(id);
        if (direct != null) {
            return direct;
        }
        ResourceLocation normalized = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), id.getPath().replace(".json", ""));
        direct = lists.get(normalized);
        if (direct != null) {
            return direct;
        }
        ResourceLocation prefixed = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "orderlists/" + id.getPath().replace(".json", ""));
        direct = lists.get(prefixed);
        if (direct != null) {
            return direct;
        }
        return lists.get(ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "orderlists/" + id.getPath().replace(".json", "")));
    }

    private static List<WitchOrderDefinition.Requirement> parseList(JsonElement element) {
        List<WitchOrderDefinition.Requirement> requirements = new ArrayList<>();
        if (!element.isJsonObject()) {
            return requirements;
        }
        JsonObject root = element.getAsJsonObject();
        JsonElement list = root.has("list") ? root.get("list") : root;
        if (list.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : list.getAsJsonObject().entrySet()) {
                if (isAction(entry.getKey())) {
                    requirements.add(parseRequirement(entry.getKey(), entry.getValue()));
                } else if (entry.getValue().isJsonObject()) {
                    parseList(entry.getValue()).forEach(requirements::add);
                }
            }
        } else if (list.isJsonArray()) {
            for (JsonElement child : list.getAsJsonArray()) {
                requirements.addAll(parseList(child));
            }
        }
        return requirements;
    }

    private static boolean isAction(String key) {
        return switch (key) {
            case "kill", "killlist", "item", "itemlist", "breed", "tame", "fish", "enchant", "villager_trade", "cure", "consume", "travel", "sleep" -> true;
            default -> false;
        };
    }

    private static WitchOrderDefinition.Requirement parseRequirement(String rawAction, JsonElement value) {
        String action = switch (rawAction) {
            case "killlist" -> "kill";
            case "itemlist" -> "item";
            default -> rawAction;
        };
        List<WitchOrderDefinition.Target> targets = new ArrayList<>();
        if (value.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : value.getAsJsonObject().entrySet()) {
                ResourceLocation id = ResourceLocation.tryParse(entry.getKey());
                if (id == null) {
                    continue;
                }
                int count = entry.getValue().isJsonObject()
                        ? GsonHelper.getAsInt(entry.getValue().getAsJsonObject(), "count", 1)
                        : entry.getValue().getAsInt();
                targets.add(new WitchOrderDefinition.Target(id, clampCount(action, count)));
            }
        } else if (value.isJsonArray()) {
            for (JsonElement child : value.getAsJsonArray()) {
                if (child.isJsonObject()) {
                    for (Map.Entry<String, JsonElement> entry : child.getAsJsonObject().entrySet()) {
                        ResourceLocation id = ResourceLocation.tryParse(entry.getKey());
                        if (id == null) {
                            continue;
                        }
                        int count = entry.getValue().isJsonObject()
                                ? GsonHelper.getAsInt(entry.getValue().getAsJsonObject(), "count", 1)
                                : entry.getValue().getAsInt();
                        targets.add(new WitchOrderDefinition.Target(id, clampCount(action, count)));
                    }
                }
            }
        } else if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
            targets.add(new WitchOrderDefinition.Target(ResourceLocation.fromNamespaceAndPath("minecraft", "any"), clampCount(action, value.getAsInt())));
        }
        return new WitchOrderDefinition.Requirement(action, List.copyOf(targets));
    }

    private static int clampCount(String action, int count) {
        int max = "travel".equals(action) ? 10000 : 64;
        return Math.max(1, Math.min(max, count));
    }

    private record Data(List<WitchOrderDefinition> definitions, Map<ResourceLocation, List<WitchOrderDefinition.Requirement>> lists) {}
}
