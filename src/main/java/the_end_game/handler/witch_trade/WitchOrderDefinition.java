package the_end_game.handler.witch_trade;

import java.util.List;
import net.minecraft.resources.ResourceLocation;

public record WitchOrderDefinition(int minReputation, int maxReputation, int rewardReputationMin, int rewardReputationMax,
                                   int rewardExpMin, int rewardExpMax, int orderTime, int holdTime,
                                   List<Requirement> pool) {
    public record Requirement(String action, List<Target> targets) {
        public int count() {
            return this.targets.stream().mapToInt(Target::count).sum();
        }
    }

    public record Target(ResourceLocation id, int count) {}
}
