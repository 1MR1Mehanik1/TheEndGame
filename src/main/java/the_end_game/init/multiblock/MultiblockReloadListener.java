package the_end_game.init.multiblock;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import org.slf4j.Logger;
import the_end_game.init.item.etericon.multiblock.Matcher;
import the_end_game.init.item.etericon.multiblock.Multiblock;
import the_end_game.init.item.etericon.multiblock.MultiblockRegistry;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class MultiblockReloadListener extends SimpleJsonResourceReloadListener {
    private static final Logger LOGGER = LogUtils.getLogger();

    public MultiblockReloadListener() {
        super(new Gson(), "multiblock");
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent event) -> event.addListener(new MultiblockReloadListener()));
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> objects, ResourceManager resourceManager, ProfilerFiller profiler) {
        MultiblockRegistry.clear();
        objects.forEach((id, element) -> {
            try {
                MultiblockRegistry.register(parse(id, element));
            } catch (RuntimeException exception) {
                LOGGER.error("Failed to load multiblock {}", id, exception);
            }
        });
        LOGGER.info("Loaded {} multiblocks", MultiblockRegistry.all().size());
    }

    public static Multiblock parse(ResourceLocation id, JsonElement element) {
        JsonObject root = GsonHelper.convertToJsonObject(element, "multiblock");
        if (root.has("blocks")) {
            JsonArray blocks = GsonHelper.getAsJsonArray(root, "blocks");
            List<Multiblock.BlockEntry> entries = new ArrayList<>();
            for (JsonElement blockElement : blocks) {
                JsonObject blockObject = GsonHelper.convertToJsonObject(blockElement, "block");
                JsonArray position = GsonHelper.getAsJsonArray(blockObject, "pos");
                BlockPos offset = new BlockPos(
                        GsonHelper.convertToInt(position.get(0), "x"),
                        GsonHelper.convertToInt(position.get(1), "y"),
                        GsonHelper.convertToInt(position.get(2), "z")
                );
                BlockState state = parseState(GsonHelper.getAsString(blockObject, "state"));
                CompoundTag nbt = null;
                if (blockObject.has("nbt")) {
                    var converted = JsonOps.INSTANCE.convertTo(NbtOps.INSTANCE, blockObject.get("nbt"));
                    if (converted instanceof CompoundTag compound) {
                        nbt = compound;
                    }
                }
                entries.add(new Multiblock.BlockEntry(offset, state, nbt));
            }
            return new Multiblock(id, entries);
        }
        JsonArray pattern = GsonHelper.getAsJsonArray(root, "pattern");
        List<List<String>> layers = new ArrayList<>();
        for (JsonElement layerElement : pattern) {
            JsonArray rows = GsonHelper.convertToJsonArray(layerElement, "layer");
            List<String> layer = new ArrayList<>();
            for (JsonElement row : rows) {
                layer.add(GsonHelper.convertToString(row, "row"));
            }
            layers.add(layer);
        }
        Map<Character, Matcher> palette = new LinkedHashMap<>();
        palette.put('-', Matcher.wildcard());
        JsonObject paletteObject = GsonHelper.getAsJsonObject(root, "palette");
        paletteObject.entrySet().forEach(entry -> {
            String key = entry.getKey();
            if (key.length() != 1) {
                throw new IllegalArgumentException("Palette key must be one character: " + key);
            }
            if (key.charAt(0) != '-') {
                palette.put(key.charAt(0), Matcher.state(parseState(GsonHelper.convertToString(entry.getValue(), key))));
            }
        });
        return new Multiblock(id, layers, palette);
    }

    private static BlockState parseState(String raw) {
        String value = raw.trim();
        int bracket = value.indexOf('[');
        ResourceLocation id = ResourceLocation.parse(bracket < 0 ? value : value.substring(0, bracket));
        Block block = BuiltInRegistries.BLOCK.get(id);
        if (block == Blocks.AIR && !id.equals(ResourceLocation.withDefaultNamespace("air"))) {
            throw new IllegalArgumentException("Unknown block: " + id);
        }
        BlockState state = block.defaultBlockState();
        if (bracket < 0) {
            return state;
        }
        int end = value.endsWith("]") ? value.length() - 1 : value.length();
        String properties = value.substring(bracket + 1, end);
        for (String part : properties.split(",")) {
            String[] pair = part.split("=", 2);
            if (pair.length != 2) {
                throw new IllegalArgumentException("Invalid block state: " + raw);
            }
            Property<?> property = block.getStateDefinition().getProperty(pair[0].trim());
            if (property == null) {
                throw new IllegalArgumentException("Unknown property " + pair[0] + " for " + id);
            }
            state = setProperty(state, property, pair[1].trim());
        }
        return state;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static BlockState setProperty(BlockState state, Property<?> property, String value) {
        Property rawProperty = property;
        var parsed = rawProperty.getValue(value);
        if (parsed.isEmpty()) {
            throw new IllegalArgumentException("Invalid property value: " + value);
        }
        return state.setValue(rawProperty, (Comparable) parsed.get());
    }
}
