package the_end_game.init;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import the_end_game.Main;
import the_end_game.handler.vanilla_3x3.ClientCraftBlocked;
import the_end_game.handler.vanilla_3x3.CraftBlockedPayload;
import the_end_game.handler.witch_secret.WitchMerchantMenu;
import the_end_game.handler.witch_secret.WitchMerchantScreen;
import the_end_game.handler.witch_secret.network.WitchOrderActionPayload;
import the_end_game.handler.witch_secret.network.WitchOrderViewsPayload;
import the_end_game.handler.witch_secret.network.WitchTradeCostsPayload;
import the_end_game.handler.witch_secret.network.WitchTradeOffersPayload;
import the_end_game.handler.witch_secret.network.WitchTradeSelectPayload;
import the_end_game.handler.witch_secret.order.WitchOrderManager;
import the_end_game.handler.witch_secret.order.WitchOrderView;
import the_end_game.handler.witch_secret.trade.WitchTradeCost;
import the_end_game.handler.witch_secret.trade.WitchTradeOffers;
import the_end_game.init.block.table_theories.gui.TheoryMove;
import the_end_game.init.item.etericon.EtericonApi;
import the_end_game.init.item.etericon.book.BookCatalog;
import the_end_game.init.item.etericon.book.BookEntry;
import the_end_game.init.item.etericon.book.BookManager;
import the_end_game.init.item.etericon.book.BookProgress;
import the_end_game.init.item.etericon.book.EntryState;
import the_end_game.init.item.etericon.book.UnlockCondition;
import the_end_game.init.item.etericon.book.condition.EntryAccess;
import the_end_game.init.item.etericon.book.condition.PlayerRequirements;
import the_end_game.init.item.etericon.book.data.BookJson;
import the_end_game.init.item.etericon.client.ClientPayloadHandler;
import the_end_game.init.item.etericon.editor.ConditionEditor;
import the_end_game.init.item.etericon.editor.EtericonEditor;
import the_end_game.init.multiblock.StructurePayload;
import the_end_game.init.item.etericon.network.book.CatalogPayload;
import the_end_game.init.item.etericon.network.book.ClickEntryPayload;
import the_end_game.init.item.etericon.network.book.ConfirmEntryPayload;
import the_end_game.init.item.etericon.network.book.OpenBookPayload;
import the_end_game.init.item.etericon.network.book.OpenEntryPayload;
import the_end_game.init.item.etericon.network.book.ProgressNoticePayload;
import the_end_game.init.item.etericon.network.book.ProgressPayload;
import the_end_game.init.item.etericon.network.dev.DevModePayload;
import the_end_game.init.item.etericon.network.dev.SaveStructurePayload;
import the_end_game.init.item.etericon.network.dev.SetDevModePayload;
import the_end_game.init.item.etericon.network.editor.ConditionCatalogPayload;
import the_end_game.init.item.etericon.network.editor.EditConditionPayload;
import the_end_game.init.item.etericon.network.editor.EditPagesPayload;
import the_end_game.init.item.etericon.network.editor.EditorCreateEntryPayload;
import the_end_game.init.item.etericon.network.editor.MoveEntriesPayload;
import the_end_game.init.item.etericon.network.editor.MapEditPayload;
import the_end_game.init.item.etericon.network.editor.EditorEntryActionPayload;
import the_end_game.init.item.etericon.network.editor.EditorModePayload;
import the_end_game.init.item.etericon.network.editor.SetEditorModePayload;
import the_end_game.init.item.theory.research.TheoryCatalogPayload;
import the_end_game.init.multiblock.MultiblockSaver;
import the_end_game.init.player_variable.PlayerVariablesApi;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@EventBusSubscriber(modid = Main.MOD_ID)
public final class NetworkInit {
    private static final Map<UUID, String> SENT_VERSIONS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_ACTION = new ConcurrentHashMap<>();
    private record Hold(ResourceLocation id, long time) {}
    private static final Map<UUID, Hold> HOLDS = new ConcurrentHashMap<>();
    private static final long ACTION_COOLDOWN_MS = 150L;

    @SubscribeEvent public static void onRegisterPayloads(RegisterPayloadHandlersEvent e) {
        PayloadRegistrar vanilla3x3 = e.registrar("1");
        vanilla3x3.playToServer(TheoryMove.TYPE, TheoryMove.CODEC, TheoryMove::handle);
        vanilla3x3.playToClient(TheoryCatalogPayload.TYPE, TheoryCatalogPayload.CODEC, TheoryCatalogPayload::handle);
        vanilla3x3.playToClient(ConditionCatalogPayload.TYPE, ConditionCatalogPayload.CODEC, ConditionCatalogPayload::handle);
        vanilla3x3.playToClient(CraftBlockedPayload.TYPE, CraftBlockedPayload.STREAM_CODEC, NetworkInit::handleCraftBlocked);

        PayloadRegistrar witch = e.registrar("2");
        witch.playToClient(WitchOrderViewsPayload.TYPE, WitchOrderViewsPayload.STREAM_CODEC, NetworkInit::handleOrderViews);
        witch.playToServer(WitchOrderActionPayload.TYPE, WitchOrderActionPayload.STREAM_CODEC, NetworkInit::handleOrderAction);
        witch.playToClient(WitchTradeCostsPayload.TYPE, WitchTradeCostsPayload.STREAM_CODEC, NetworkInit::handleTradeCosts);
        witch.playToClient(WitchTradeOffersPayload.TYPE, WitchTradeOffersPayload.STREAM_CODEC, NetworkInit::handleTradeOffers);
        witch.playToServer(WitchTradeSelectPayload.TYPE, WitchTradeSelectPayload.STREAM_CODEC, NetworkInit::handleTradeSelect);

        PayloadRegistrar etericon = e.registrar("6");
        etericon.playToClient(OpenBookPayload.TYPE, OpenBookPayload.STREAM_CODEC, NetworkInit::handleClientOpen);
        etericon.playToClient(StructurePayload.TYPE, StructurePayload.CODEC, StructurePayload::handle);
        etericon.playToClient(CatalogPayload.TYPE, CatalogPayload.STREAM_CODEC, NetworkInit::handleClientCatalog);
        etericon.playToClient(ProgressPayload.TYPE, ProgressPayload.STREAM_CODEC, NetworkInit::handleClientProgress);
        etericon.playToClient(ProgressNoticePayload.TYPE, ProgressNoticePayload.STREAM_CODEC, NetworkInit::handleClientNotice);
        etericon.playToClient(OpenEntryPayload.TYPE, OpenEntryPayload.STREAM_CODEC, NetworkInit::handleClientOpenEntry);
        etericon.playToClient(DevModePayload.TYPE, DevModePayload.STREAM_CODEC, NetworkInit::handleClientDevMode);
        etericon.playToClient(EditorModePayload.TYPE, EditorModePayload.STREAM_CODEC, NetworkInit::handleClientEditorMode);
        etericon.playToServer(ClickEntryPayload.TYPE, ClickEntryPayload.STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> handleClick(payload, context)));
        etericon.playToServer(ConfirmEntryPayload.TYPE, ConfirmEntryPayload.STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> handleConfirm(payload, context)));
        etericon.playToServer(SetDevModePayload.TYPE, SetDevModePayload.STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> handleSetDevMode(payload, context)));
        etericon.playToServer(SaveStructurePayload.TYPE, SaveStructurePayload.STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> handleSaveStructure(payload, context)));
        etericon.playToServer(SetEditorModePayload.TYPE, SetEditorModePayload.STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> handleSetEditorMode(payload, context)));
        etericon.playToServer(MapEditPayload.TYPE, MapEditPayload.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !allowEditor(player)) return;
            var result = EtericonEditor.batch(player, payload);
            if (!result.ok() || payload.action() == MapEditPayload.Action.UNDO || payload.action() == MapEditPayload.Action.REDO)
                player.displayClientMessage(result.message(), true);
        }));
        etericon.playToServer(MoveEntriesPayload.TYPE, MoveEntriesPayload.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !allowEditor(player)) return;
            var result = EtericonEditor.move(player, payload.version(), payload.ids(), payload.dx(), payload.dy());
            if (!result.ok()) player.displayClientMessage(result.message(), true);
        }));
        etericon.playToServer(EditorCreateEntryPayload.TYPE, EditorCreateEntryPayload.STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> handleEditorCreate(payload, context)));
        etericon.playToServer(EditorEntryActionPayload.TYPE, EditorEntryActionPayload.STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> handleEditorAction(payload, context)));
        etericon.playBidirectional(EditPagesPayload.TYPE, EditPagesPayload.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                String status = allowEditor(player) ? the_end_game.init.item.etericon.editor.PageEdits.save(player, payload) : "readonly";
                context.reply(new EditPagesPayload(payload.entry(), payload.version(), status));
            } else if (FMLEnvironment.dist == Dist.CLIENT) ClientPayloadHandler.handlePages(payload);
        }));
        etericon.playBidirectional(EditConditionPayload.TYPE, EditConditionPayload.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                context.reply(payload.reply(allowEditor(player) ? ConditionEditor.handle(player, payload) : "readonly"));
            } else if (FMLEnvironment.dist == Dist.CLIENT) ClientPayloadHandler.handleCondition(payload);
        }));
    }

    public static void sendOrders(ServerPlayer player, int containerId, List<WitchOrderView> orders) { PacketDistributor.sendToPlayer(player, new WitchOrderViewsPayload(containerId, List.copyOf(orders))); }
    public static void sendAction(int containerId, int index, int action) { PacketDistributor.sendToServer(new WitchOrderActionPayload(containerId, index, action)); }

    private static void handleOrderViews(WitchOrderViewsPayload payload, IPayloadContext context) {
        if (FMLEnvironment.dist != Dist.CLIENT) { return; }
        context.enqueueWork(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.screen instanceof WitchMerchantScreen screen && minecraft.player != null && minecraft.player.containerMenu.containerId == payload.containerId()) {
                screen.setOrders(payload.orders());
            }
        });
    }

    private static void handleOrderAction(WitchOrderActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) { return; }
        context.enqueueWork(() -> WitchOrderManager.handle(player, payload.containerId(), payload.index(), payload.action()));
    }

    public static void sendTrade(ServerPlayer player, int containerId, List<Optional<WitchTradeCost>> costs, int reputation, WitchTradeOffers offers) {
        PacketDistributor.sendToPlayer(player,
                new WitchTradeCostsPayload(containerId, List.copyOf(costs), reputation),
                new WitchTradeOffersPayload(containerId, offers.copyForNetwork()));
    }

    public static void sendSelect(int containerId, int index) { PacketDistributor.sendToServer(new WitchTradeSelectPayload(containerId, index)); }

    private static void handleTradeCosts(WitchTradeCostsPayload payload, IPayloadContext context) {
        if (FMLEnvironment.dist != Dist.CLIENT) { return; }
        context.enqueueWork(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null && minecraft.player.containerMenu instanceof WitchMerchantMenu menu && menu.containerId == payload.containerId()) {
                menu.setThirdCosts(payload.costs(), payload.reputation());
            }
        });
    }

    private static void handleTradeOffers(WitchTradeOffersPayload payload, IPayloadContext context) {
        if (FMLEnvironment.dist != Dist.CLIENT) { return; }
        context.enqueueWork(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null && minecraft.player.containerMenu instanceof WitchMerchantMenu menu && menu.containerId == payload.containerId()) {
                menu.setOffers(payload.offers());
            }
        });
    }

    private static void handleTradeSelect(WitchTradeSelectPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player.containerMenu instanceof WitchMerchantMenu menu && menu.containerId == payload.containerId() && menu.stillValid(player)) {
                menu.setSelectionHint(payload.index());
                menu.tryMoveItems(payload.index());
            }
        });
    }

    private static void handleCraftBlocked(CraftBlockedPayload payload, IPayloadContext context) {
        if (FMLEnvironment.dist == Dist.CLIENT) { context.enqueueWork(() -> ClientCraftBlocked.handle(payload)); }
    }

    private static void handleClientOpen(OpenBookPayload payload, IPayloadContext context) {
        if (FMLEnvironment.dist == Dist.CLIENT) { context.enqueueWork(() -> ClientPayloadHandler.handleOpen(payload)); }
    }

    private static void handleClientCatalog(CatalogPayload payload, IPayloadContext context) {
        if (FMLEnvironment.dist == Dist.CLIENT) { context.enqueueWork(() -> ClientPayloadHandler.handleCatalog(payload)); }
    }

    private static void handleClientProgress(ProgressPayload payload, IPayloadContext context) {
        if (FMLEnvironment.dist == Dist.CLIENT) { context.enqueueWork(() -> ClientPayloadHandler.handleProgress(payload)); }
    }

    private static void handleClientNotice(ProgressNoticePayload payload, IPayloadContext context) {
        if (FMLEnvironment.dist == Dist.CLIENT) { context.enqueueWork(() -> ClientPayloadHandler.handleNotice(payload)); }
    }

    private static void handleClientOpenEntry(OpenEntryPayload payload, IPayloadContext context) {
        if (FMLEnvironment.dist == Dist.CLIENT) { context.enqueueWork(() -> ClientPayloadHandler.handleOpenEntry(payload)); }
    }

    private static void handleClientDevMode(DevModePayload payload, IPayloadContext context) {
        if (FMLEnvironment.dist == Dist.CLIENT) { context.enqueueWork(() -> ClientPayloadHandler.handleDevMode(payload.enabled())); }
    }

    private static void handleSetDevMode(SetDevModePayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || !player.hasPermissions(2)) { return; }
        PlayerVariablesApi.mutate(player, variables -> variables.setDevMode(payload.enabled()));
        if (!payload.enabled()) { PlayerVariablesApi.mutate(player, variables -> variables.setEditorMode(false)); }
        PacketDistributor.sendToPlayer(player, new DevModePayload(payload.enabled()));
        PacketDistributor.sendToPlayer(player, new EditorModePayload(PlayerVariablesApi.get(player).editorMode()));
    }

    private static void handleClientEditorMode(EditorModePayload payload, IPayloadContext context) {
        if (FMLEnvironment.dist == Dist.CLIENT) { context.enqueueWork(() -> ClientPayloadHandler.handleEditorMode(payload.enabled())); }
    }

    private static void handleSetEditorMode(SetEditorModePayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || !player.hasPermissions(2)) { return; }
        boolean enabled = payload.enabled() && PlayerVariablesApi.get(player).devMode();
        PlayerVariablesApi.mutate(player, variables -> variables.setEditorMode(enabled));
        PacketDistributor.sendToPlayer(player, new EditorModePayload(enabled));
    }

    private static void handleEditorCreate(EditorCreateEntryPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || !allowEditor(player)) { return; }
        EtericonEditor.Result result = EtericonEditor.create(player, payload.id(), payload.title(), payload.chapter(), payload.x(), payload.y(), payload.shape());
        player.displayClientMessage(result.message(), false);
    }

    private static void handleEditorAction(EditorEntryActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || !allowEditor(player)) { return; }
        EtericonEditor.Result result = switch (payload.action()) {
            case EditorEntryActionPayload.TEXT -> EtericonEditor.text(player, payload.entryId(), payload.parentId());
            case EditorEntryActionPayload.MAP -> EtericonEditor.mapAction(player, payload.entryId(), payload.parentId());
            case EditorEntryActionPayload.CONFIGURE -> EtericonEditor.configure(player, payload.entryId(), payload.parentId());
            case EditorEntryActionPayload.ADD_PARENT -> EtericonEditor.addParent(player, payload.entryId(), payload.parentId());
            case EditorEntryActionPayload.REMOVE_PARENT -> EtericonEditor.removeParent(player, payload.entryId(), payload.parentId());
            case EditorEntryActionPayload.CLEAR_PARENTS -> EtericonEditor.clearParents(player, payload.entryId());
            case EditorEntryActionPayload.SET_THEORY -> EtericonEditor.setTheory(player, payload.entryId(), payload.parentId());
            case EditorEntryActionPayload.DELETE -> EtericonEditor.delete(player, payload.entryId());
            default -> EtericonEditor.Result.error("gui.the_end_game.etericon.editor.error.action");
        };
        player.displayClientMessage(result.message(), false);
    }

    private static boolean allowEditor(ServerPlayer player) {
        if (!player.hasPermissions(2) || !holdsBook(player)) { return false; }
        return PlayerVariablesApi.get(player).devMode() && PlayerVariablesApi.get(player).editorMode();
    }

    private static void handleSaveStructure(SaveStructurePayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || !player.hasPermissions(2) || !PlayerVariablesApi.get(player).devMode()) { return; }
        if (payload.first().distSqr(payload.second()) > 128.0D * 128.0D) {
            player.displayClientMessage(Component.translatable("gui.the_end_game.etericon.dev.save_failed", "too far"), false);
            return;
        }
        try {
            MultiblockSaver.Result result = MultiblockSaver.save(player, payload.first(), payload.second());
            player.displayClientMessage(Component.translatable("gui.the_end_game.etericon.dev.saved", result.name(), result.volume()), false);
        } catch (Exception exception) {
            player.displayClientMessage(Component.translatable("gui.the_end_game.etericon.dev.save_failed", exception.getMessage()), false);
        }
    }

    public static void open(ServerPlayer player) {
        BookCatalog catalog = BookManager.getOrJavaOnly();
        BookProgress progress = EtericonApi.getProgress(player);
        refreshEntry(player, catalog, progress);
        player.setData(InitPlayerVariables.ETERICON_PROGRESS, progress);
        String version = BookManager.version();
        String cached = SENT_VERSIONS.get(player.getUUID());
        String catalogJson = version.equals(cached) ? "" : BookJson.catalogToJson(catalog);
        if (!catalogJson.isEmpty()) { SENT_VERSIONS.put(player.getUUID(), version); }
        PacketDistributor.sendToPlayer(player, new OpenBookPayload(version, catalogJson, progress.toJson().toString(), PlayerVariablesApi.get(player).devMode(), PlayerVariablesApi.get(player).editorMode()));
    }

    public static void broadcastCatalog() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) { return; }
        String version = BookManager.version();
        String catalog = BookJson.catalogToJson(BookManager.getOrJavaOnly());
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!holdsBook(player)) { continue; }
            PacketDistributor.sendToPlayer(player, new CatalogPayload(version, catalog));
            SENT_VERSIONS.put(player.getUUID(), version);
            sync(player);
        }
    }

    @SubscribeEvent public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() != null) {
            SENT_VERSIONS.remove(e.getEntity().getUUID());
            HOLDS.remove(e.getEntity().getUUID());
            LAST_ACTION.remove(e.getEntity().getUUID());
        }
    }

    @SubscribeEvent public static void onServerStopped(ServerStoppedEvent e) {
        SENT_VERSIONS.clear();
        HOLDS.clear();
        LAST_ACTION.clear();
    }

    public static void notifyAvailable(ServerPlayer player, List<ResourceLocation> entries) {
        if (entries.isEmpty()) { return; }
        PacketDistributor.sendToPlayer(player, new ProgressNoticePayload(List.copyOf(entries)));
    }

    private static boolean allowAction(ServerPlayer player) {
        long now = System.currentTimeMillis();
        long last = LAST_ACTION.getOrDefault(player.getUUID(), 0L);
        if (now - last < ACTION_COOLDOWN_MS) { return false; }
        LAST_ACTION.put(player.getUUID(), now);
        return true;
    }

    public static void sync(ServerPlayer player) {
        BookProgress progress = EtericonApi.getProgress(player);
        refreshEntry(player, BookManager.getOrJavaOnly(), progress);
        player.setData(InitPlayerVariables.ETERICON_PROGRESS, progress);
        PacketDistributor.sendToPlayer(player, new ProgressPayload(progress.toJson().toString()));
    }

    private static void handleClick(ClickEntryPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || !holdsBook(player) || !allowAction(player)) { return; }
        BookCatalog catalog = BookManager.getOrJavaOnly();
        BookEntry entry = catalog.entry(payload.entry());
        if (entry == null) { return; }
        BookProgress progress = EtericonApi.getProgress(player);
        refreshEntry(player, catalog, progress);
        HOLDS.remove(player.getUUID());
        if (!entry.isVisible(progress, catalog) || progress.stateOf(entry) == EntryState.LOCKED) { sync(player); return; }
        if (EntryAccess.needsHold(entry, progress)) {
            HOLDS.put(player.getUUID(), new Hold(entry.id(), net.minecraft.Util.getMillis()));
            return;
        }
        progress.begin(entry);
        sendOpenEntry(player, entry, progress.stateOf(entry));
    }

    private static void refreshEntry(ServerPlayer player, BookCatalog catalog, BookProgress progress) {
        progress.setResearchPoints(PlayerVariablesApi.get(player).researchPoint());
        PlayerRequirements.refresh(player, catalog, progress);
        progress.recalculate(catalog);
    }

    private static void handleConfirm(ConfirmEntryPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || !holdsBook(player) || !allowAction(player)) { return; }
        BookCatalog catalog = BookManager.getOrJavaOnly();
        BookEntry entry = catalog.entry(payload.entry());
        if (entry == null) { return; }
        BookProgress progress = EtericonApi.getProgress(player);
        refreshEntry(player, catalog, progress);
        if (!entry.isVisible(progress, catalog) || progress.stateOf(entry) != EntryState.AVAILABLE) { sync(player); return; }
        boolean opening = payload.stage() == -1;
        List<UnlockCondition> conditions;
        if (opening) {
            Hold hold = HOLDS.remove(player.getUUID());
            if (hold == null || !hold.id().equals(entry.id()) || !EntryAccess.needsHold(entry, progress)) { return; }
            long elapsed = net.minecraft.Util.getMillis() - hold.time();
            if (elapsed < ConfirmEntryPayload.HOLD_MS - 100 || elapsed > 5000) { return; }
            conditions = entry.unlocks();
            progress.begin(entry);
        } else if (entry.hasStages()) {
            conditions = EntryAccess.currentStage(entry, progress);
            if (!progress.finishStage(entry, payload.stage())) {
                player.playNotifySound(SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.8F, 1.0F);
                sync(player);
                return;
            }
        } else {
            if (!entry.hasPreview() || !progress.started(entry) || payload.stage() != 0) { return; }
            progress.open(entry);
            conditions = List.of();
        }
        int cost = EntryAccess.researchCost(conditions);
        if (cost > 0) { PlayerVariablesApi.addResearch(player, -cost); }
        PlayerRequirements.consumeItems(player, conditions);
        if (opening) { sendOpenEntry(player, entry, progress.stateOf(entry)); }
        else { sync(player); }
    }

    private static void sendOpenEntry(ServerPlayer player, BookEntry entry, EntryState state) {
        PacketDistributor.sendToPlayer(player, new OpenEntryPayload(entry.id(), state.getSerializedName()));
        sync(player);
    }

    private static boolean holdsBook(ServerPlayer player) {
        Item item = InitItem.ETERICON.get();
        return player.getMainHandItem().is(item) || player.getOffhandItem().is(item);
    }
}
