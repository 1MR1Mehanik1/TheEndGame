package the_end_game.init.item.theory.research;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import the_end_game.handler.util.Handler;

public final class TheoryResearch {
    public static final TheoryResearchRegistry.Research RESZOMBIE = TheoryResearchRegistry.registerEntity(Handler.nameID("zombie"), EntityType.ZOMBIE, 1.0F, TRDifficulty.EASY);
    public static final TheoryResearchRegistry.Research RESTEST_BLOCK = TheoryResearchRegistry.registerBlock(Handler.nameID("test_block"), Blocks.STONE, 1.0F, TRDifficulty.EASY);

    public static void register() {}

    public enum TRDifficulty {
        EASY,
        MEDIUM,
        HARD
    }
}
