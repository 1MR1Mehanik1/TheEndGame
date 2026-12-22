package the_end_game.handler.witch_secret.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import the_end_game.Main;
import the_end_game.handler.witch_secret.order.WitchOrderView;

import java.util.ArrayList;
import java.util.List;

public record WitchOrderViewsPayload(int containerId, List<WitchOrderView> orders) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<WitchOrderViewsPayload> TYPE = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "witch_order_views"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WitchOrderViewsPayload> STREAM_CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeVarInt(payload.containerId());
                buffer.writeVarInt(payload.orders().size());
                for (WitchOrderView order : payload.orders()) {
                    buffer.writeVarInt(order.index());
                    buffer.writeUtf(order.action());
                    buffer.writeVarInt(order.targetIds().size());
                    for (int i = 0; i < order.targetIds().size(); i++) {
                        buffer.writeUtf(order.targetIds().get(i));
                        buffer.writeVarInt(order.counts().get(i));
                        buffer.writeVarInt(order.progresses().get(i));
                    }
                    buffer.writeVarInt(order.rewardReputation());
                    buffer.writeVarInt(order.rewardExp());
                    buffer.writeBoolean(order.accepted());
                    buffer.writeBoolean(order.locked());
                    buffer.writeBoolean(order.complete());
                    buffer.writeLong(order.orderRemaining());
                    buffer.writeLong(order.holdRemaining());
                    buffer.writeLong(order.lockRemaining());
                }
            },
            buffer -> {
                int containerId = buffer.readVarInt();
                int size = buffer.readVarInt();
                List<WitchOrderView> orders = new ArrayList<>(size);
                for (int i = 0; i < size; i++) {
                    int index = buffer.readVarInt();
                    String action = buffer.readUtf();
                    int targets = buffer.readVarInt();
                    List<String> ids = new ArrayList<>(targets);
                    List<Integer> counts = new ArrayList<>(targets);
                    List<Integer> progresses = new ArrayList<>(targets);
                    for (int t = 0; t < targets; t++) {
                        ids.add(buffer.readUtf());
                        counts.add(buffer.readVarInt());
                        progresses.add(buffer.readVarInt());
                    }
                    int rewardReputation = buffer.readVarInt();
                    int rewardExp = buffer.readVarInt();
                    boolean accepted = buffer.readBoolean();
                    boolean locked = buffer.readBoolean();
                    boolean complete = buffer.readBoolean();
                    long orderRemaining = buffer.readLong();
                    long holdRemaining = buffer.readLong();
                    long lockRemaining = buffer.readLong();
                    orders.add(new WitchOrderView(index, action, List.copyOf(ids), List.copyOf(counts), List.copyOf(progresses),
                            rewardReputation, rewardExp, accepted, locked, complete, orderRemaining, holdRemaining, lockRemaining));
                }
                return new WitchOrderViewsPayload(containerId, List.copyOf(orders));
            }
    );

    @Override public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
