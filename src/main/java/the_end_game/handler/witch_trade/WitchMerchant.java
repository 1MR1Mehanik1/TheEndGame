package the_end_game.handler.witch_trade;

import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import the_end_game.init.item.WitchAmulet;
import the_end_game.init.player_variable.PlayerVariablesApi;

public final class WitchMerchant implements Merchant {
    private final ServerPlayer player;
    private final Witch witch;
    private final Map<MerchantOffer, String> offerKeys;
    private final List<ItemCost> thirdCosts;
    private MerchantOffers offers;
    private Player tradingPlayer;
    private int xp;

    public WitchMerchant(ServerPlayer player, Witch witch, int reputation) {
        this.player = player;
        this.witch = witch;
        WitchTrades.OfferBundle bundle = WitchTrades.offerEntries(reputation, witch);
        this.offers = bundle.offers();
        this.offerKeys = bundle.keys();
        this.thirdCosts = bundle.thirdCosts().stream().map(cost -> cost.orElse(null)).toList();
    }

    @Override public void setTradingPlayer(Player tradingPlayer) {
        this.tradingPlayer = tradingPlayer;
    }
    @Override public Player getTradingPlayer() {
        return this.tradingPlayer;
    }

    @Override public MerchantOffers getOffers() {
        return this.offers;
    }
    @Override public void overrideOffers(MerchantOffers offers) {
        this.offers = offers;
    }

    @Override public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
        String key = this.offerKeys.get(offer);
        if (key != null) {
            WitchTrades.saveUses(this.witch, key, offer.getUses());
        }
        this.witch.setPersistenceRequired();
        PlayerVariablesApi.addReputation(this.player, 1);
        WitchAmulet.damage(this.player);
        if (this.player.containerMenu instanceof WitchMerchantMenu menu) {
            int reputation = PlayerVariablesApi.get(this.player).witchyReputation();
            this.player.sendMerchantOffers(menu.containerId, this.offers,
                    WitchTrades.displayLevel(reputation),
                    this.xp, false, false);
            WitchTradeNetwork.send(this.player, menu.containerId, this.thirdStacks(), reputation);
            menu.broadcastChanges();
        }
    }

    @Override public void notifyTradeUpdated(ItemStack stack) {}

    @Override public int getVillagerXp() {
        return this.xp;
    }

    @Override public void overrideXp(int xp) {
        this.xp = xp;
    }

    @Override public boolean showProgressBar() {
        return false;
    }

    @Override public SoundEvent getNotifyTradeSound() {
        return SoundEvents.WITCH_CELEBRATE;
    }

    @Override public boolean isClientSide() {
        return this.witch.level().isClientSide;
    }

    @Override public void openTradingScreen(Player player, Component displayName, int level) {
        OptionalInt containerId = player.openMenu(new SimpleMenuProvider(
            (id, inventory, p) -> new WitchMerchantMenu(id, inventory, this), displayName
        ));
        if (containerId.isPresent()) {
            MerchantOffers merchantOffers = this.getOffers();
            if (!merchantOffers.isEmpty()) {
                player.sendMerchantOffers(containerId.getAsInt(), merchantOffers, level, this.getVillagerXp(), this.showProgressBar(), this.canRestock());
                List<ItemStack> stacks = thirdStacks();
                if (player instanceof ServerPlayer serverPlayer) {
                    WitchTradeNetwork.send(serverPlayer, containerId.getAsInt(), stacks, PlayerVariablesApi.get(serverPlayer).witchyReputation());
                }
            }
        }
    }

    public ItemCost thirdCost(int index) {
        return index >= 0 && index < this.thirdCosts.size() ? this.thirdCosts.get(index) : null;
    }

    private List<ItemStack> thirdStacks() {
        List<ItemStack> stacks = new java.util.ArrayList<>();
        for (ItemCost cost : this.thirdCosts) {
            stacks.add(cost == null ? ItemStack.EMPTY : cost.itemStack());
        }
        return stacks;
    }

    public Witch witch() {
        return this.witch;
    }

    public Component title() {
        return Component.translatable("entity.the_end_game.witch_trader");
    }
}
