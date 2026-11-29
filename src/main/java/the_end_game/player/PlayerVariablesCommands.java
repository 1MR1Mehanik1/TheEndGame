package the_end_game.player;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import the_end_game.init.item.etericon.api.EtericonApi;

public final class PlayerVariablesCommands {
    private static final int OP_LEVEL = 2;

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("gc")
                .requires(source -> source.hasPermission(OP_LEVEL))
                .then(Commands.literal("playervariables")
                        .then(variable("research", Variable.RESEARCH))
                        .then(variable("mind", Variable.MIND))
                        .then(variable("frenzy", Variable.FRENZY))
                        .then(variable("reputation", Variable.REPUTATION))));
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
        context.getSource().sendSuccess(() -> Component.translatable("commands.the_end_game.playervariables.show", variable.id, value), false);
        return value;
    }

    private static int change(CommandContext<CommandSourceStack> context, Variable variable, Operation operation, ServerPlayer player) {
        int amount = IntegerArgumentType.getInteger(context, "amount");
        int before = variable.get(PlayerVariablesApi.get(player));
        PlayerVariablesApi.mutate(player, variables -> variable.set(variables, operation.apply(variable.get(variables), amount)));
        if (variable == Variable.RESEARCH) { EtericonApi.sync(player); }
        int after = variable.get(PlayerVariablesApi.get(player));
        context.getSource().sendSuccess(() -> Component.translatable("commands.the_end_game.playervariables.change", variable.id, before, after, player.getDisplayName()), true);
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
        RESEARCH("research", PlayerVariables::research, PlayerVariables::setResearch),
        MIND("mind", PlayerVariables::mind, PlayerVariables::setMind),
        FRENZY("frenzy", PlayerVariables::frenzy, PlayerVariables::setFrenzy),
        REPUTATION("reputation", PlayerVariables::reputation, PlayerVariables::setReputation);

        private final String id;
        private final java.util.function.ToIntFunction<PlayerVariables> getter;
        private final java.util.function.ObjIntConsumer<PlayerVariables> setter;

        Variable(String id, java.util.function.ToIntFunction<PlayerVariables> getter, java.util.function.ObjIntConsumer<PlayerVariables> setter) {
            this.id = id;
            this.getter = getter;
            this.setter = setter;
        }

        private int get(PlayerVariables variables) {
            return this.getter.applyAsInt(variables);
        }

        private void set(PlayerVariables variables, int value) {
            this.setter.accept(variables, value);
        }
    }
}
