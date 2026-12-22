package the_end_game.init.player_variable;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import the_end_game.Main;
import the_end_game.init.item.etericon.EtericonApi;
import the_end_game.init.item.etericon.command.EtericonCommands;
import the_end_game.init.multiblock.MultiblockCommand;

import java.util.function.*;

public final class PlayerVariablesCommands {
    private static final int OP_LEVEL = 2;

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("gc")
                .requires(source -> source.hasPermission(OP_LEVEL))
                .then(Commands.literal("playerVariables")
                        .then(variable("researchPoint", Variable.RESEARCH_POINT))
                        .then(variable("stateMind", Variable.STATE_MIND))
                        .then(variable("stateMindMadness", Variable.STATE_MIND_MADNESS))
                        .then(variable("witchyReputation", Variable.WITCHY_REPUTATION)))
                .then(MultiblockCommand.node())
                .then(Commands.literal("etericon")
                        .then(EtericonCommands.study())
                        .then(EtericonCommands.validation())));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> variable(String name, Variable variable) {
        LiteralArgumentBuilder<CommandSourceStack> node = Commands.literal(name)
                .executes(context -> show(context, variable, context.getSource().getPlayerOrException()));
        change(node, variable, Operation.ADD);
        change(node, variable, Operation.REM);
        change(node, variable, Operation.SET);
        return node;
    }

    private static void change(LiteralArgumentBuilder<CommandSourceStack> node, Variable variable, Operation operation) {
        node.then(Commands.literal(operation.id)
                .then(Commands.argument("amount", IntegerArgumentType.integer())
                        .executes(context -> change(context, variable, operation, context.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> change(context, variable, operation, EntityArgument.getPlayer(context, "player"))))));
    }

    private static int show(CommandContext<CommandSourceStack> context, Variable variable, ServerPlayer player) {
        int value = variable.get(PlayerVariablesApi.get(player));
        context.getSource().sendSuccess(() -> Component.translatable("commands." + Main.MOD_ID + ".playervariables.show", variable.id, value), false);
        return value;
    }

    private static int change(CommandContext<CommandSourceStack> context, Variable variable, Operation operation, ServerPlayer player) {
        int amount = IntegerArgumentType.getInteger(context, "amount");
        int before = variable.get(PlayerVariablesApi.get(player));
        PlayerVariablesApi.mutate(player, variables -> variable.set(variables, operation.apply(variable.get(variables), amount)));
        if (variable == Variable.RESEARCH_POINT) { EtericonApi.sync(player); }
        int after = variable.get(PlayerVariablesApi.get(player));
        context.getSource().sendSuccess(() -> Component.translatable("commands." + Main.MOD_ID + ".playervariables.change", variable.id, before, after, player.getDisplayName()), true);
        return after;
    }

    private enum Operation {
        ADD("add"), REM("rem"), SET("set");

        private final String id;

        Operation(String id) {
            this.id = id;
        }

        private int apply(int value, int amount) {
            return switch (this) {
                case ADD -> value + amount;
                case REM -> value - amount;
                case SET -> amount;
            };
        }
    }

    private enum Variable {
        RESEARCH_POINT("research_point", PlayerVariables::researchPoint, PlayerVariables::setResearchPoint),
        STATE_MIND("state_mind", PlayerVariables::stateMind, PlayerVariables::setStateMind),
        STATE_MIND_MADNESS("state_mind_madness", PlayerVariables::stateMindMadness, PlayerVariables::setStateMindMadness),
        WITCHY_REPUTATION("witchy_reputation", PlayerVariables::witchyReputation, PlayerVariables::setWitchyReputation);

        private final String id;
        private final ToIntFunction<PlayerVariables> getter;
        private final ObjIntConsumer<PlayerVariables> setter;

        Variable(String id, ToIntFunction<PlayerVariables> getter, ObjIntConsumer<PlayerVariables> setter) {
            this.id = id;
            this.getter = getter;
            this.setter = setter;
        }

        private int get(PlayerVariables variables) { return this.getter.applyAsInt(variables); }
        private void set(PlayerVariables variables, int value) { this.setter.accept(variables, value); }
    }
}
