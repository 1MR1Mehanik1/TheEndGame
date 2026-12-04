package the_end_game.init.player_variable;

import net.minecraft.server.level.ServerPlayer;
import the_end_game.init.InitPlayerVariables;

import java.util.function.Consumer;

public final class PlayerVariablesApi {
    public static PlayerVariables get(ServerPlayer player) {
        return player.getData(InitPlayerVariables.PLAYER_VARIABLES);
    }

    public static void mutate(ServerPlayer player, Consumer<PlayerVariables> change) {
        PlayerVariables variables = get(player);
        change.accept(variables);
        player.setData(InitPlayerVariables.PLAYER_VARIABLES, variables);
    }

    public static void addResearch(ServerPlayer player, int amount) { mutate(player, variables -> variables.setResearchPoint(variables.researchPoint() + amount)); }

    public static void addReputation(ServerPlayer player, int amount) { mutate(player, variables -> variables.addWitchyReputation(amount)); }
}
