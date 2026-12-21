package the_end_game.handler.witch_secret.trade;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

public final class WitchTradeOffer {
    public static final StreamCodec<RegistryFriendlyByteBuf, WitchTradeOffer> STREAM_CODEC = StreamCodec.of(WitchTradeOffer::writeToStream, WitchTradeOffer::createFromStream);

    private final List<WitchTradeCost> costs;
    private final List<WitchTradeResult> results;
    private final int maxUses;
    private final Optional<String> usesKey;
    private final Optional<WitchTrades.ReputationCost> reputationCost;
    private int uses;

    public WitchTradeOffer(List<WitchTradeCost> costs, List<WitchTradeResult> results, int maxUses, Optional<String> usesKey, Optional<WitchTrades.ReputationCost> reputationCost) {
        this(costs, results, 0, maxUses, usesKey, reputationCost);
    }

    public WitchTradeOffer(List<WitchTradeCost> costs, List<WitchTradeResult> results, int uses, int maxUses, Optional<String> usesKey, Optional<WitchTrades.ReputationCost> reputationCost) {
        this.costs = List.copyOf(costs);
        this.results = List.copyOf(results);
        this.uses = uses;
        this.maxUses = maxUses;
        this.usesKey = usesKey;
        this.reputationCost = reputationCost;
    }

    public List<WitchTradeCost> costs() { return this.costs; }
    public WitchTradeCost cost(int index) { return index >= 0 && index < this.costs().size() ? this.costs().get(index) : null; }
    public ItemStack costStack(int index) { WitchTradeCost cost = this.cost(index); return cost == null ? ItemStack.EMPTY : cost.itemStack(); }
    public List<WitchTradeResult> results() { return this.results; }
    public ItemStack resultStack() { return this.results().isEmpty() ? ItemStack.EMPTY : this.results().get(0).itemStack(); }
    public ItemStack assemble() { return this.resultStack(); }
    public int uses() { return this.uses; }
    public int maxUses() { return this.maxUses; }
    public void increaseUses() { this.uses++; }
    public boolean isOutOfStock() { return this.uses() >= this.maxUses(); }
    public Optional<String> usesKey() { return this.usesKey; }
    public Optional<WitchTrades.ReputationCost> reputationCost() { return this.reputationCost; }

    public int[] matchSlots(ItemStack[] paymentSlots) {
        List<WitchTradeCost> costs = this.costs();
        if (costs.isEmpty()) { return null; }
        int[] assignment = new int[costs.size()];
        boolean[] used = new boolean[paymentSlots.length];
        if (!this.assign(costs, paymentSlots, 0, assignment, used)) { return null; }
        for (int i = 0; i < paymentSlots.length; i++) { if (!used[i] && !paymentSlots[i].isEmpty()) { return null; } }
        return assignment;
    }

    public boolean matches(ItemStack[] paymentSlots) { return this.matchSlots(paymentSlots) != null; }

    private boolean assign(List<WitchTradeCost> costs, ItemStack[] stacks, int costIndex, int[] assignment, boolean[] used) {
        if (costIndex == costs.size()) { return true; }
        WitchTradeCost cost = costs.get(costIndex);
        for (int slot = 0; slot < stacks.length; slot++) {
            if (used[slot]) { continue; }
            ItemStack stack = stacks[slot];
            if (stack.isEmpty() || !cost.test(stack) || stack.getCount() < cost.count()) { continue; }
            used[slot] = true;
            assignment[costIndex] = slot;
            if (this.assign(costs, stacks, costIndex + 1, assignment, used)) { return true; }
            used[slot] = false;
        }
        return false;
    }

    public WitchTradeOffer copy() { return new WitchTradeOffer(this.costs, this.results, this.uses, this.maxUses, this.usesKey, this.reputationCost); }
    public WitchTradeOffer copyForNetwork() { return new WitchTradeOffer(this.costs, this.results, this.uses, this.maxUses, Optional.empty(), Optional.empty()); }

    private static void writeToStream(RegistryFriendlyByteBuf buffer, WitchTradeOffer offer) {
        buffer.writeVarInt(offer.costs.size());
        for (WitchTradeCost cost : offer.costs) { WitchTradeCost.STREAM_CODEC.encode(buffer, cost); }
        buffer.writeVarInt(offer.results.size());
        for (WitchTradeResult result : offer.results) { WitchTradeResult.STREAM_CODEC.encode(buffer, result); }
        buffer.writeInt(offer.uses);
        buffer.writeInt(offer.maxUses);
    }

    private static WitchTradeOffer createFromStream(RegistryFriendlyByteBuf buffer) {
        int costCount = buffer.readVarInt();
        List<WitchTradeCost> costs = new ArrayList<>(costCount);
        for (int i = 0; i < costCount; i++) { costs.add(WitchTradeCost.STREAM_CODEC.decode(buffer)); }
        int resultCount = buffer.readVarInt();
        List<WitchTradeResult> results = new ArrayList<>(resultCount);
        for (int i = 0; i < resultCount; i++) { results.add(WitchTradeResult.STREAM_CODEC.decode(buffer)); }
        int uses = buffer.readInt();
        int maxUses = buffer.readInt();
        return new WitchTradeOffer(costs, results, uses, maxUses, Optional.empty(), Optional.empty());
    }
}
