package the_end_game.handler.witch_trade;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.item.ItemStack;
import the_end_game.init.player_variable.PlayerVariablesApi;

public final class WitchOrderManager {
    public static final int ORDER_COUNT = 6;
    public static final int MAX_ACTIVE = 2;

    private WitchOrderManager() {
    }

    public static void send(ServerPlayer player, Witch witch, int containerId) {
        CompoundTag root = ensureBoard(player, witch.getUUID());
        WitchOrderNetwork.sendOrders(player, containerId, views(root, witch.getUUID(), player));
    }

    public static void syncIfOpen(ServerPlayer player, Witch witch) {
        if (player.containerMenu instanceof WitchMerchantMenu menu && menu.witchEntity() == witch) {
            send(player, witch, menu.containerId);
        }
    }

    public static void handle(ServerPlayer player, int containerId, int index, int action) {
        if (!(player.containerMenu instanceof WitchMerchantMenu menu) || menu.containerId != containerId) {
            return;
        }
        Witch witch = menu.witchEntity();
        if (witch == null) {
            return;
        }
        long now = player.level().getGameTime();
        CompoundTag root = ensureBoard(player, witch.getUUID());
        ListTag list = root.getList(boardKey(witch.getUUID()), Tag.TAG_COMPOUND);
        if (index < 0 || index >= list.size()) {
            return;
        }
        WitchOrderState state = WitchOrderState.load(list.getCompound(index));
        boolean changed = switch (action) {
            case 0 -> accept(player, state, list, index, now);
            case 1 -> cancel(state, list, index, now);
            case 2 -> turnIn(player, state, list, index, now);
            default -> false;
        };
        if (changed) {
            save(player, root);
            send(player, witch, containerId);
        }
    }

    private static boolean accept(ServerPlayer player, WitchOrderState state, ListTag list, int index, long now) {
        if (state.accepted() || state.locked()) {
            return false;
        }
        if (state.holdRemaining() == 0) {
            state.expire(now);
            list.set(index, state.save());
            return true;
        }
        int active = 0;
        for (int i = 0; i < list.size(); i++) {
            WitchOrderState other = WitchOrderState.load(list.getCompound(i));
            if (other.accepted() && !other.locked()) {
                active++;
            }
        }
        if (active >= MAX_ACTIVE) {
            return false;
        }
        state.accept(now);
        list.set(index, state.save());
        return true;
    }

    private static boolean cancel(WitchOrderState state, ListTag list, int index, long now) {
        if (!state.accepted() || state.locked()) {
            return false;
        }
        state.cancel(now);
        list.set(index, state.save());
        return true;
    }

    private static boolean turnIn(ServerPlayer player, WitchOrderState state, ListTag list, int index, long now) {
        if (!state.accepted() || state.locked() || !state.isComplete(player)) {
            return false;
        }
        state.consume(player);
        PlayerVariablesApi.addReputation(player, state.rewardReputation());
        player.giveExperiencePoints(state.rewardExp());
        replace(player, list, index);
        return true;
    }

    private static CompoundTag ensureBoard(ServerPlayer player, UUID witch) {
        CompoundTag root = PlayerVariablesApi.get(player).witchOrders();
        String key = boardKey(witch);
        if (!root.contains(key)) {
            root.put(key, new ListTag());
        }
        ListTag list = root.getList(key, Tag.TAG_COMPOUND);
        RandomSource random = player.getRandom();
        while (list.size() < ORDER_COUNT) {
            WitchOrderState state = create(player, random);
            if (state == null) {
                break;
            }
            list.add(state.save());
        }
        root.put(key, list);
        save(player, root);
        return root;
    }

    private static WitchOrderState create(ServerPlayer player, RandomSource random) {
        int reputation = PlayerVariablesApi.get(player).witchyReputation();
        WitchOrderDefinition definition = WitchOrders.random(reputation, random);
        WitchOrderDefinition.Requirement requirement = WitchOrders.pick(definition, random);
        return definition == null || requirement == null ? null : WitchOrderState.create(definition, requirement, random);
    }

    private static void replace(ServerPlayer player, ListTag list, int index) {
        WitchOrderState state = create(player, player.getRandom());
        if (state == null) {
            list.remove(index);
        } else {
            list.set(index, state.save());
        }
    }

    public static void tick(ServerPlayer player) {
        CompoundTag root = PlayerVariablesApi.get(player).witchOrders();
        if (root.isEmpty()) {
            return;
        }
        long now = player.level().getGameTime();
        boolean changed = false;
        List<String> keys = new ArrayList<>(root.getAllKeys());
        for (String key : keys) {
            UUID witchId = parseUuid(key);
            if (witchId == null) {
                continue;
            }
            ListTag list = root.getList(key, Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                WitchOrderState state = WitchOrderState.load(list.getCompound(i));
                if (state.locked()) {
                    if (now >= state.lockUntil()) {
                        replace(player, list, i);
                        changed = true;
                    }
                } else if (state.accepted()) {
                    if (state.orderDeadline() > 0 && now >= state.orderDeadline()) {
                        state.expire(now);
                        list.set(i, state.save());
                        changed = true;
                    }
                } else if (state.holdRemaining() > 0) {
                    state.setHoldRemaining(state.holdRemaining() - 20);
                    if (state.holdRemaining() <= 0) {
                        state.expire(now);
                    }
                    list.set(i, state.save());
                    changed = true;
                }
            }
            root.put(key, list);
        }
        if (changed) {
            save(player, root);
        }
        if (player.containerMenu instanceof WitchMerchantMenu menu && menu.witchEntity() != null) {
            send(player, menu.witchEntity(), menu.containerId);
        }
    }

    private static UUID parseUuid(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private static void save(ServerPlayer player, CompoundTag root) {
        PlayerVariablesApi.mutate(player, variables -> variables.setWitchOrders(root));
    }

    private static String boardKey(UUID witch) {
        return witch.toString();
    }

    private static List<WitchOrderView> views(CompoundTag root, UUID witch, ServerPlayer player) {
        ListTag list = root.getList(boardKey(witch), Tag.TAG_COMPOUND);
        List<WitchOrderView> views = new ArrayList<>();
        long now = player.level().getGameTime();
        for (int i = 0; i < list.size(); i++) {
            WitchOrderState state = WitchOrderState.load(list.getCompound(i));
            List<String> ids = new ArrayList<>();
            List<Integer> counts = new ArrayList<>();
            List<Integer> progresses = new ArrayList<>();
            for (WitchOrderState.TargetState target : state.targets()) {
                ids.add(target.id().toString());
                counts.add(target.count());
                progresses.add(state.action().equals("item") ? countItem(player, target.id()) : target.progress());
            }
            views.add(new WitchOrderView(i, state.action(), List.copyOf(ids), List.copyOf(counts), List.copyOf(progresses),
                    state.rewardReputation(), state.rewardExp(), state.accepted(), state.locked(), state.isComplete(player),
                    remaining(state.orderDeadline(), now), Math.max(0, state.holdRemaining()), remaining(state.lockUntil(), now)));
        }
        return List.copyOf(views);
    }

    private static long remaining(long deadline, long now) {
        return deadline <= 0 ? 0 : Math.max(0, deadline - now);
    }

    private static int countItem(ServerPlayer player, ResourceLocation id) {
        if (id.getPath().equals("any")) {
            return 0;
        }
        int count = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && stack.is(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id))) {
                count += stack.getCount();
            }
        }
        return count;
    }

    public static void advance(ServerPlayer player, String action, ResourceLocation id, int amount) {
        CompoundTag root = PlayerVariablesApi.get(player).witchOrders();
        if (root.isEmpty()) {
            return;
        }
        long now = player.level().getGameTime();
        boolean changed = false;
        List<String> keys = new ArrayList<>(root.getAllKeys());
        for (String key : keys) {
            ListTag list = root.getList(key, Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                WitchOrderState state = WitchOrderState.load(list.getCompound(i));
                if (state.accepted() && state.matches(action, id)) {
                    state.advance(action, id, amount);
                    list.set(i, state.save());
                    changed = true;
                }
            }
            root.put(key, list);
        }
        if (changed) {
            save(player, root);
            if (player.containerMenu instanceof WitchMerchantMenu menu && menu.witchEntity() != null) {
                send(player, menu.witchEntity(), menu.containerId);
            }
        }
    }

    public static void advanceAny(ServerPlayer player, String action, int amount) {
        CompoundTag root = PlayerVariablesApi.get(player).witchOrders();
        if (root.isEmpty()) {
            return;
        }
        boolean changed = false;
        List<String> keys = new ArrayList<>(root.getAllKeys());
        for (String key : keys) {
            ListTag list = root.getList(key, Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                WitchOrderState state = WitchOrderState.load(list.getCompound(i));
                if (state.accepted() && state.action().equals(action)) {
                    state.advanceAny(action, amount);
                    list.set(i, state.save());
                    changed = true;
                }
            }
            root.put(key, list);
        }
        if (changed) {
            save(player, root);
            if (player.containerMenu instanceof WitchMerchantMenu menu && menu.witchEntity() != null) {
                send(player, menu.witchEntity(), menu.containerId);
            }
        }
    }
}
