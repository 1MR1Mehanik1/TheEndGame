package the_end_game.init.multiblock;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import the_end_game.init.item.etericon.multiblock.IMultiblock;
import the_end_game.init.item.etericon.multiblock.Multiblock;
import the_end_game.init.item.etericon.multiblock.MultiblockRegistry;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

public final class MultiblockCommand {
    private static final List<String> ROTATIONS = List.of("none", "clockwise_90", "clockwise_180", "counterclockwise_90");

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("multiblock")
                .then(Commands.literal("place")
                        .then(Commands.argument("id", ResourceLocationArgument.id())
                                .suggests(MultiblockCommand::suggestIds)
                                .executes(context -> place(context, null))
                                .then(Commands.argument("rotation", StringArgumentType.word())
                                        .suggests(MultiblockCommand::suggestRotations)
                                        .executes(context -> place(context, StringArgumentType.getString(context, "rotation"))))));
    }

    private static CompletableFuture<Suggestions> suggestIds(CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) {
        MultiblockRegistry.all().keySet().forEach(id -> builder.suggest(id.toString()));
        return builder.buildFuture();
    }

    private static CompletableFuture<Suggestions> suggestRotations(CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) {
        ROTATIONS.forEach(builder::suggest);
        return builder.buildFuture();
    }

    private static int place(CommandContext<CommandSourceStack> context, String rotationName) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        HitResult hit = player.pick(10.0D, 1.0F, false);
        if (!(hit instanceof BlockHitResult blockHit)) {
            context.getSource().sendFailure(Component.translatable("commands.the_end_game.multiblock.no_target"));
            return 0;
        }
        ResourceLocation id = ResourceLocationArgument.getId(context, "id");
        IMultiblock multiblock = MultiblockRegistry.get(id);
        if (!(multiblock instanceof Multiblock structure)) {
            context.getSource().sendFailure(Component.translatable("commands.the_end_game.multiblock.unknown", id.toString()));
            return 0;
        }
        Rotation rotation = rotationName == null ? rotationFor(player) : parseRotation(rotationName);
        if (rotation == null) {
            context.getSource().sendFailure(Component.translatable("commands.the_end_game.multiblock.invalid_rotation", rotationName));
            return 0;
        }
        Level level = player.level();
        BlockPos anchor = blockHit.getBlockPos();
        int[] placed = {0};
        structure.forEachBlock(anchor, rotation, Mirror.NONE, (pos, state, nbt) -> {
            level.setBlock(pos, state, Block.UPDATE_ALL);
            if (nbt != null && !nbt.isEmpty()) {
                BlockEntity blockEntity = level.getBlockEntity(pos);
                if (blockEntity != null) {
                    blockEntity.loadWithComponents(nbt.copy(), level.registryAccess());
                }
            }
            placed[0]++;
            return true;
        });
        context.getSource().sendSuccess(() -> Component.translatable("commands.the_end_game.multiblock.placed", id.toString(), placed[0]), true);
        return placed[0];
    }

    private static Rotation rotationFor(ServerPlayer player) {
        Direction direction = player.getDirection();
        return switch (direction) {
            case SOUTH -> Rotation.NONE;
            case WEST -> Rotation.CLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    private static Rotation parseRotation(String name) {
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "none" -> Rotation.NONE;
            case "clockwise_90" -> Rotation.CLOCKWISE_90;
            case "clockwise_180", "180" -> Rotation.CLOCKWISE_180;
            case "counterclockwise_90" -> Rotation.COUNTERCLOCKWISE_90;
            default -> null;
        };
    }
}
