package the_end_game.handler.witch_trade;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

public final class WitchOrderState {
    public static final int LOCK_TICKS = 12000;

    private String action;
    private final List<TargetState> targets;
    private int rewardReputation;
    private int rewardExp;
    private int orderTime;
    private int holdTime;
    private boolean accepted;
    private boolean locked;
    private long orderDeadline;
    private long holdRemaining;
    private long lockUntil;

    private WitchOrderState(String action, List<TargetState> targets, int rewardReputation, int rewardExp,
                            int orderTime, int holdTime) {
        this.action = action;
        this.targets = targets;
        this.rewardReputation = rewardReputation;
        this.rewardExp = rewardExp;
        this.orderTime = orderTime;
        this.holdTime = holdTime;
        this.holdRemaining = holdTime <= 0 ? -1L : holdTime * 20L;
    }

    public static WitchOrderState create(WitchOrderDefinition definition, WitchOrderDefinition.Requirement requirement, RandomSource random) {
        int reputation = definition.rewardReputationMin() + random.nextInt(definition.rewardReputationMax() - definition.rewardReputationMin() + 1);
        int experience = definition.rewardExpMin() + random.nextInt(definition.rewardExpMax() - definition.rewardExpMin() + 1);
        List<TargetState> targets = new ArrayList<>();
        for (WitchOrderDefinition.Target target : requirement.targets()) {
            targets.add(new TargetState(target.id(), target.count()));
        }
        return new WitchOrderState(requirement.action(), targets, reputation, experience, definition.orderTime(), definition.holdTime());
    }

    public static WitchOrderState load(CompoundTag tag) {
        WitchOrderState state = new WitchOrderState(tag.getString("action"), new ArrayList<>(),
                tag.getInt("reward_reputation"), tag.getInt("reward_exp"), tag.getInt("order_time"), tag.getInt("hold_time"));
        ListTag list = tag.getList("targets", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag target = list.getCompound(i);
            ResourceLocation id = ResourceLocation.tryParse(target.getString("id"));
            if (id != null) {
                state.targets.add(new TargetState(id, target.getInt("count"), target.getInt("progress")));
            }
        }
        state.accepted = tag.getBoolean("accepted");
        state.locked = tag.getBoolean("locked");
        state.orderDeadline = tag.getLong("order_deadline");
        state.holdRemaining = state.holdTime <= 0 ? -1L
                : tag.contains("hold_remaining") ? tag.getLong("hold_remaining") : state.holdTime * 20L;
        state.lockUntil = tag.getLong("lock_until");
        return state;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("action", this.action);
        ListTag list = new ListTag();
        for (TargetState target : this.targets) {
            CompoundTag targetTag = new CompoundTag();
            targetTag.putString("id", target.id.toString());
            targetTag.putInt("count", target.count);
            targetTag.putInt("progress", target.progress);
            list.add(targetTag);
        }
        tag.put("targets", list);
        tag.putInt("reward_reputation", this.rewardReputation);
        tag.putInt("reward_exp", this.rewardExp);
        tag.putInt("order_time", this.orderTime);
        tag.putInt("hold_time", this.holdTime);
        tag.putBoolean("accepted", this.accepted);
        tag.putBoolean("locked", this.locked);
        tag.putLong("order_deadline", this.orderDeadline);
        tag.putLong("hold_remaining", this.holdRemaining);
        tag.putLong("lock_until", this.lockUntil);
        return tag;
    }

    public boolean isComplete(ServerPlayer player) {
        if (this.targets.isEmpty()) {
            return false;
        }
        if (this.action.equals("item")) {
            for (TargetState target : this.targets) {
                if (countItem(player, target.id) < target.count) {
                    return false;
                }
            }
            return true;
        }
        for (TargetState target : this.targets) {
            if (target.progress < target.count) {
                return false;
            }
        }
        return true;
    }

    public void consume(ServerPlayer player) {
        if (!this.action.equals("item")) {
            return;
        }
        for (TargetState target : this.targets) {
            int remaining = target.count;
            for (int i = 0; i < player.getInventory().getContainerSize() && remaining > 0; i++) {
                ItemStack stack = player.getInventory().getItem(i);
                if (!stack.isEmpty() && stack.is(BuiltInRegistries.ITEM.get(target.id))) {
                    int taken = Math.min(remaining, stack.getCount());
                    stack.shrink(taken);
                    remaining -= taken;
                }
            }
        }
    }

    public void advance(String action, ResourceLocation id, int amount) {
        if (!this.action.equals(action) || !this.accepted || this.locked) {
            return;
        }
        for (TargetState target : this.targets) {
            if (matches(target.id, id)) {
                target.progress = Math.min(target.count, target.progress + amount);
            }
        }
    }

    public void advanceAny(String action, int amount) {
        if (!this.action.equals(action) || !this.accepted || this.locked) {
            return;
        }
        for (TargetState target : this.targets) {
            target.progress = Math.min(target.count, target.progress + amount);
        }
    }

    public boolean matches(String action, ResourceLocation id) {
        return this.action.equals(action) && this.targets.stream().anyMatch(target -> matches(target.id, id));
    }

    private static boolean matches(ResourceLocation own, ResourceLocation incoming) {
        return own.equals(incoming) || own.getPath().equals("any");
    }

    private static int countItem(ServerPlayer player, ResourceLocation id) {
        if (id.getPath().equals("any")) {
            return 0;
        }
        int count = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && stack.is(BuiltInRegistries.ITEM.get(id))) {
                count += stack.getCount();
            }
        }
        return count;
    }

    public void reset() {
        for (TargetState target : this.targets) {
            target.progress = 0;
        }
        this.accepted = false;
        this.orderDeadline = 0;
        this.holdRemaining = this.holdTime <= 0 ? -1L : this.holdTime * 20L;
    }

    public void accept(long now) {
        this.accepted = true;
        this.orderDeadline = this.orderTime > 0 ? now + this.orderTime * 20L : 0;
    }

    public void cancel(long now) {
        this.accepted = false;
        this.locked = true;
        this.orderDeadline = 0;
        this.holdRemaining = 0;
        this.lockUntil = now + LOCK_TICKS;
        for (TargetState target : this.targets) {
            target.progress = 0;
        }
    }

    public void expire(long now) {
        this.accepted = false;
        this.locked = true;
        this.orderDeadline = 0;
        this.lockUntil = now + LOCK_TICKS;
        for (TargetState target : this.targets) {
            target.progress = 0;
        }
    }

    public String action() { return this.action; }
    public List<TargetState> targets() { return this.targets; }
    public int rewardReputation() { return this.rewardReputation; }
    public int rewardExp() { return this.rewardExp; }
    public int orderTime() { return this.orderTime; }
    public int holdTime() { return this.holdTime; }
    public boolean accepted() { return this.accepted; }
    public boolean locked() { return this.locked; }
    public long orderDeadline() { return this.orderDeadline; }
    public long holdRemaining() { return this.holdRemaining; }
    public long lockUntil() { return this.lockUntil; }
    public void setHoldRemaining(long ticks) { this.holdRemaining = ticks; }
    public void setLocked(boolean locked) { this.locked = locked; }

    public static final class TargetState {
        private final ResourceLocation id;
        private final int count;
        private int progress;

        public TargetState(ResourceLocation id, int count) {
            this(id, count, 0);
        }

        public TargetState(ResourceLocation id, int count, int progress) {
            this.id = id;
            this.count = count;
            this.progress = progress;
        }

        public ResourceLocation id() { return this.id; }
        public int count() { return this.count; }
        public int progress() { return this.progress; }
    }
}
