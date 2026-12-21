package the_end_game.handler.witch_secret.trade;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.player.Player;
import the_end_game.Main;
import the_end_game.handler.witch_secret.WitchMerchantMenu;
import the_end_game.init.NetworkInit;
import the_end_game.init.item.WitchAmulet;
import the_end_game.init.player_variable.PlayerVariablesApi;

public final class WitchMerchant {
    private final ServerPlayer player;
    private final Witch witch;
    private final WitchTradeOffers offers;
    private final boolean amulet;
    private Player tradingPlayer;

    public WitchMerchant(ServerPlayer player, Witch witch, int reputation) {
        this.player = player;
        this.witch = witch;
        this.amulet = WitchAmulet.has(player);
        WitchTrades.OfferBundle bundle = WitchTrades.offerEntries(reputation, this.amulet, witch);
        this.offers = bundle.offers();
    }

    public void setTradingPlayer(Player tradingPlayer) { this.tradingPlayer = tradingPlayer; }
    public Player getTradingPlayer() { return this.tradingPlayer; }

    public WitchTradeOffers getOffers() { return this.offers; }

    public void notifyTrade(WitchTradeOffer offer) {
        offer.increaseUses();
        offer.usesKey().ifPresent(key -> WitchTrades.saveUses(this.witch, key, offer.uses()));
        this.witch.setPersistenceRequired();
        this.witch.level().playSound(null, this.witch.getX(), this.witch.getY(), this.witch.getZ(), this.getNotifyTradeSound(), SoundSource.NEUTRAL, 1.0F, 1.0F);
        if (this.amulet) { PlayerVariablesApi.addReputation(this.player, 1); }
        else { offer.reputationCost().ifPresent(cost -> PlayerVariablesApi.addReputation(this.player, -cost.roll(this.player.getRandom()))); }
        WitchAmulet.damage(this.player);
        if (this.player.containerMenu instanceof WitchMerchantMenu menu) {
            int reputation = PlayerVariablesApi.get(this.player).witchyReputation();
            NetworkInit.sendTrade(this.player, menu.containerId, this.thirdCosts(), reputation, this.offers);
            menu.broadcastChanges();
        }
    }

    public SoundEvent getNotifyTradeSound() { return SoundEvents.WITCH_CELEBRATE; }

    public void openTradingScreen(Player player, Component displayName, int level) {
        OptionalInt containerId = player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new WitchMerchantMenu(id, inventory, this), displayName));
        if (containerId.isPresent() && player instanceof ServerPlayer serverPlayer) {
            NetworkInit.sendTrade(serverPlayer, containerId.getAsInt(), this.thirdCosts(), PlayerVariablesApi.get(serverPlayer).witchyReputation(), this.getOffers());
        }
    }

    public WitchTradeCost thirdCost(int index) { return index >= 0 && index < this.offers.size() ? this.offers.get(index).cost(2) : null; }

    private List<Optional<WitchTradeCost>> thirdCosts() {
        List<Optional<WitchTradeCost>> costs = new ArrayList<>(this.offers.size());
        for (WitchTradeOffer offer : this.offers) { costs.add(Optional.ofNullable(offer.cost(2))); }
        return costs;
    }

    public Witch witch() {
        return this.witch;
    }
    public Component title() {
        return Component.translatable("entity." + Main.MOD_ID + ".witch_trader");
    }
}
