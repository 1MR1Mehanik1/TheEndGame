package the_end_game.init.item.theory.research;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.critereon.BlockPredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.LocationPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;

import java.util.Optional;

public record TheoryResearch(Optional<BlockPredicate> block, Optional<EntityPredicate> entity,
                             Optional<LocationPredicate> location, Optional<EntityPredicate> player,
                             float chance, int minDifficulty, int maxDifficulty, int priority) {
    static final Codec<TheoryResearch> CODEC = RecordCodecBuilder.<TheoryResearch>create(instance -> instance.group(
            BlockPredicate.CODEC.optionalFieldOf("block").forGetter(TheoryResearch::block),
            EntityPredicate.CODEC.optionalFieldOf("entity").forGetter(TheoryResearch::entity),
            LocationPredicate.CODEC.optionalFieldOf("location").forGetter(TheoryResearch::location),
            EntityPredicate.CODEC.optionalFieldOf("player").forGetter(TheoryResearch::player),
            Codec.floatRange(0, 1).optionalFieldOf("chance", 1.0F).forGetter(TheoryResearch::chance),
            Codec.intRange(0, 10).optionalFieldOf("min_difficulty", 0).forGetter(TheoryResearch::minDifficulty),
            Codec.intRange(0, 10).optionalFieldOf("max_difficulty", 10).forGetter(TheoryResearch::maxDifficulty),
            Codec.INT.optionalFieldOf("priority", 0).forGetter(TheoryResearch::priority)
    ).apply(instance, TheoryResearch::new)).validate(rule -> {
        if (rule.block.isPresent() == rule.entity.isPresent()) return DataResult.error(() -> "Expected either block or entity");
        if (rule.block.isPresent() && rule.block.get().blocks().isEmpty()) return DataResult.error(() -> "Missing block.blocks");
        if (rule.entity.isPresent() && rule.entity.get().entityType().isEmpty()) return DataResult.error(() -> "Missing entity.type");
        if (rule.minDifficulty > rule.maxDifficulty) return DataResult.error(() -> "min_difficulty exceeds max_difficulty");
        if (!Float.isFinite(rule.chance)) return DataResult.error(() -> "Invalid chance");
        return DataResult.success(rule);
    });

    public boolean matches(ServerPlayer observer, BlockPos pos) {
        return block.isPresent() && block.get().matches(observer.serverLevel(), pos)
                && conditions(observer, pos.getX(), pos.getY(), pos.getZ());
    }

    public boolean matches(ServerPlayer observer, Entity target) {
        return entity.isPresent() && entity.get().matches(observer, target)
                && conditions(observer, target.getX(), target.getY(), target.getZ());
    }

    private boolean conditions(ServerPlayer observer, double x, double y, double z) {
        return (location.isEmpty() || location.get().matches(observer.serverLevel(), x, y, z))
                && (player.isEmpty() || player.get().matches(observer, observer));
    }

    public int rollDifficulty(RandomSource random) {
        return minDifficulty + random.nextInt(maxDifficulty - minDifficulty + 1);
    }
}
