package the_end_game.init.item.theory.research;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class TheoryResearchRegistry {
    private static final Map<Block, Research> BLOCKS = new HashMap<>();
    private static final Map<EntityType<?>, Research> ENTITIES = new HashMap<>();
    private static final List<Research> ALL = new ArrayList<>();

    public static Research registerBlock(ResourceLocation id, Block block, float chance, TheoryResearch.TRDifficulty difficulty) {
        validate(id, chance, difficulty);
        Research research = new Research(id, chance, difficulty);
        if (BLOCKS.putIfAbsent(Objects.requireNonNull(block), research) != null) { throw new IllegalArgumentException("Block already registered: " + block); }
        ALL.add(research);
        return research;
    }

    public static Research registerEntity(ResourceLocation id, EntityType<?> type, float chance, TheoryResearch.TRDifficulty difficulty) {
        validate(id, chance, difficulty);
        Research research = new Research(id, chance, difficulty);
        if (ENTITIES.putIfAbsent(Objects.requireNonNull(type), research) != null) { throw new IllegalArgumentException("Entity already registered: " + type); }
        ALL.add(research);
        return research;
    }

    public static Research block(Block block) { return BLOCKS.get(block); }
    public static Research entity(EntityType<?> type) { return ENTITIES.get(type); }

    public static List<Research> all() { return List.copyOf(ALL); }

    public static EntityType<?> entityTypeOf(ResourceLocation id) {
        for (Map.Entry<EntityType<?>, Research> entry : ENTITIES.entrySet()) {
            if (entry.getValue().id.equals(id)) { return entry.getKey(); }
        }
        return null;
    }

    public static Block blockOf(ResourceLocation id) {
        for (Map.Entry<Block, Research> entry : BLOCKS.entrySet()) {
            if (entry.getValue().id.equals(id)) { return entry.getKey(); }
        }
        return null;
    }

    private static void validate(ResourceLocation id, float chance, TheoryResearch.TRDifficulty difficulty) {
        Objects.requireNonNull(id);
        Objects.requireNonNull(difficulty);
        if (!Float.isFinite(chance) || chance < 0.0F || chance > 1.0F) { throw new IllegalArgumentException("Chance must be in [0; 1]: " + chance); }
    }

    public static final class Research {
        public final ResourceLocation id;
        public final float chance;
        public final TheoryResearch.TRDifficulty difficulty;

        private Research(ResourceLocation id, float chance, TheoryResearch.TRDifficulty difficulty) {
            this.id = id;
            this.chance = chance;
            this.difficulty = difficulty;
        }

        public ResourceLocation id() { return this.id; }
        public float chance() { return this.chance; }
        public TheoryResearch.TRDifficulty difficulty() { return this.difficulty; }
    }
}
