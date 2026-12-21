package the_end_game.handler.witch_secret.order;

import java.util.List;

public record WitchOrderView(int index, String action, List<String> targetIds, List<Integer> counts,
                             List<Integer> progresses, int rewardReputation, int rewardExp,
                             boolean accepted, boolean locked, boolean complete,
                             long orderRemaining, long holdRemaining, long lockRemaining) {
}
