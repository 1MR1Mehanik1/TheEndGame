package the_end_game.trade;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import the_end_game.item.WitchAmulet;
import the_end_game.player.PlayerVariablesApi;

public final class WitchMerchant implements Merchant {
    private final ServerPlayer player;
    private final Witch witch;
    private MerchantOffers offers;
    private Player tradingPlayer;
    private int xp;

    public WitchMerchant(ServerPlayer player, Witch witch, int reputation) {
        this.player = player;
        this.witch = witch;
        this.offers = WitchTrades.offers(reputation, witch.getUUID());
    }

    @Override
    public void setTradingPlayer(Player tradingPlayer) {
        this.tradingPlayer = tradingPlayer;
    }

    @Override
    public Player getTradingPlayer() {
        return this.tradingPlayer;
    }

    @Override
    public MerchantOffers getOffers() {
        return this.offers;
    }

    @Override
    public void overrideOffers(MerchantOffers offers) {
        this.offers = offers;
    }

    @Override
    public void notifyTrade(MerchantOffer offer) {
        PlayerVariablesApi.addReputation(this.player, 1);
        WitchAmulet.damage(this.player);
    }

    @Override
    public void notifyTradeUpdated(ItemStack stack) {
    }

    @Override
    public int getVillagerXp() {
        return this.xp;
    }

    @Override
    public void overrideXp(int xp) {
        this.xp = xp;
    }

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.WITCH_CELEBRATE;
    }

    @Override
    public boolean isClientSide() {
        return this.witch.level().isClientSide;
    }

    public Witch witch() {
        return this.witch;
    }

    public Component title() {
        return Component.translatable("entity.the_end_game.witch_trader");
    }
}
