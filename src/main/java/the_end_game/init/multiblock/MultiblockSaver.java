package the_end_game.init.multiblock;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.storage.LevelResource;
import the_end_game.Main;
import the_end_game.init.item.etericon.multiblock.Multiblock;
import the_end_game.init.item.etericon.multiblock.MultiblockRegistry;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MultiblockSaver {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Pattern FILE_PATTERN = Pattern.compile("selection_(\\d+)\\.json");
    private static final int MAX_VOLUME = 32768;
    private static final int PACK_FORMAT = 48;

    private MultiblockSaver() {}

    public record Result(String name, int volume, Path source, Path world) {}

    public static Result save(ServerPlayer player, BlockPos first, BlockPos second) throws IOException {
        int minX = Math.min(first.getX(), second.getX());
        int minY = Math.min(first.getY(), second.getY());
        int minZ = Math.min(first.getZ(), second.getZ());
        int maxX = Math.max(first.getX(), second.getX());
        int maxY = Math.max(first.getY(), second.getY());
        int maxZ = Math.max(first.getZ(), second.getZ());
        long volume = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
        if (volume <= 0 || volume > MAX_VOLUME) {
            throw new IllegalArgumentException("Invalid volume: " + volume);
        }

        ServerLevel level = player.serverLevel();
        JsonObject root = new JsonObject();
        JsonArray size = new JsonArray();
        size.add(maxX - minX + 1);
        size.add(maxY - minY + 1);
        size.add(maxZ - minZ + 1);
        root.add("size", size);
        JsonArray blocks = new JsonArray();
        for (int y = minY; y <= maxY; y++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int x = minX; x <= maxX; x++) {
                    BlockPos position = new BlockPos(x, y, z);
                    BlockState state = level.getBlockState(position);
                    JsonObject block = new JsonObject();
                    JsonArray pos = new JsonArray();
                    pos.add(x - minX);
                    pos.add(y - minY);
                    pos.add(z - minZ);
                    block.add("pos", pos);
                    block.addProperty("state", stateString(state));
                    BlockEntity blockEntity = level.getBlockEntity(position);
                    if (blockEntity != null) {
                        CompoundTag nbt = blockEntity.saveWithFullMetadata(level.registryAccess());
                        nbt.remove("x");
                        nbt.remove("y");
                        nbt.remove("z");
                        if (!nbt.isEmpty()) {
                            JsonElement converted = NbtOps.INSTANCE.convertTo(JsonOps.INSTANCE, nbt);
                            block.add("nbt", converted);
                        }
                    }
                    blocks.add(block);
                }
            }
        }
        root.add("blocks", blocks);

        MinecraftServer server = player.server;
        Path workingDirectory = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        Path projectDirectory = "run".equals(workingDirectory.getFileName().toString()) && workingDirectory.getParent() != null ? workingDirectory.getParent() : workingDirectory;
        Path sourceDirectory = projectDirectory.resolve("src").resolve("main").resolve("resources").resolve("data").resolve(Main.MOD_ID).resolve("multiblock");
        Path worldPack = server.getWorldPath(LevelResource.DATAPACK_DIR).resolve(Main.MOD_ID);
        Path worldDirectory = worldPack.resolve("data").resolve(Main.MOD_ID).resolve("multiblock");
        Files.createDirectories(sourceDirectory);
        Files.createDirectories(worldDirectory);
        writePackMeta(worldPack);

        String name = nextName(sourceDirectory, worldDirectory);
        String json = GSON.toJson(root);
        Path source = sourceDirectory.resolve(name + ".json");
        Path world = worldDirectory.resolve(name + ".json");
        Files.writeString(source, json, StandardCharsets.UTF_8);
        Files.writeString(world, json, StandardCharsets.UTF_8);

        Multiblock structure = MultiblockReloadListener.parse(ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, name), JsonParser.parseString(json));
        MultiblockRegistry.register(structure);
        return new Result(name, (int) volume, source, world);
    }

    private static void writePackMeta(Path worldPack) throws IOException {
        Path meta = worldPack.resolve("pack.mcmeta");
        if (Files.exists(meta)) {
            return;
        }
        JsonObject root = new JsonObject();
        JsonObject pack = new JsonObject();
        pack.addProperty("pack_format", PACK_FORMAT);
        pack.addProperty("description", "The End Game dev structures");
        root.add("pack", pack);
        Files.writeString(meta, GSON.toJson(root), StandardCharsets.UTF_8);
    }

    private static String stateString(BlockState state) {
        StringBuilder result = new StringBuilder(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
        if (state.getProperties().isEmpty()) {
            return result.toString();
        }
        result.append('[');
        boolean first = true;
        for (Property<?> property : state.getProperties()) {
            if (!first) {
                result.append(',');
            }
            first = false;
            result.append(property.getName()).append('=').append(propertyValue(state, property));
        }
        return result.append(']').toString();
    }

    private static <T extends Comparable<T>> String propertyValue(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }

    private static String nextName(Path source, Path world) throws IOException {
        Set<Integer> used = new HashSet<>();
        collectUsed(source, used);
        collectUsed(world, used);
        int next = 1;
        while (used.contains(next)) {
            next++;
        }
        return "selection_" + next;
    }

    private static void collectUsed(Path directory, Set<Integer> used) throws IOException {
        if (!Files.isDirectory(directory)) {
            return;
        }
        try (var stream = Files.list(directory)) {
            stream.forEach(path -> {
                Matcher matcher = FILE_PATTERN.matcher(path.getFileName().toString());
                if (matcher.matches()) {
                    try {
                        used.add(Integer.parseInt(matcher.group(1)));
                    } catch (NumberFormatException ignored) {
                    }
                }
            });
        }
    }
}
