package the_end_game.handler.witch_trade;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class WitchOrderNetwork {
    public static void register(IEventBus bus) {
        bus.addListener(WitchOrderNetwork::onRegisterPayloads);
    }

    private static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(WitchOrderViewsPayload.TYPE, WitchOrderViewsPayload.STREAM_CODEC, WitchOrderNetwork::handleViews);
        registrar.playToServer(WitchOrderActionPayload.TYPE, WitchOrderActionPayload.STREAM_CODEC, WitchOrderNetwork::handleAction);
    }

    public static void sendOrders(ServerPlayer player, int containerId, List<WitchOrderView> orders) {
        PacketDistributor.sendToPlayer(player, new WitchOrderViewsPayload(containerId, List.copyOf(orders)));
    }

    public static void sendAction(int containerId, int index, int action) {
        PacketDistributor.sendToServer(new WitchOrderActionPayload(containerId, index, action));
    }

    private static void handleViews(WitchOrderViewsPayload payload, IPayloadContext context) {
        if (FMLEnvironment.dist != Dist.CLIENT) {
            return;
        }
        context.enqueueWork(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.screen instanceof WitchMerchantScreen screen && minecraft.player != null
                    && minecraft.player.containerMenu.containerId == payload.containerId()) {
                screen.setOrders(payload.orders());
            }
        });
    }

    private static void handleAction(WitchOrderActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        context.enqueueWork(() -> WitchOrderManager.handle(player, payload.containerId(), payload.index(), payload.action()));
    }
}
