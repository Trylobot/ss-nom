package data.scripts.world.systems;

import com.fs.starfarer.api.campaign.PlayerMarketTransaction;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.listeners.ColonyInteractionListener;
import com.fs.starfarer.api.impl.campaign.ids.Submarkets;
import data.scripts.NomadAchievements;

public class NurMarketListener implements ColonyInteractionListener {
    private TheNomadsNurStationRestocker restocker(MarketAPI market) {
        if (!TheNomadsNur.MARKET_ID.equals(market.getId()) || !"nomads".equals(market.getFactionId())
                || market.getContainingLocation() == null) return null;
        for (var script : market.getContainingLocation().getScripts()) {
            if (script instanceof TheNomadsNurStationRestocker stock) return stock;
        }
        return null;
    }

    @Override
    public void reportPlayerOpenedMarketAndCargoUpdated(MarketAPI market) {
        // Vanilla rebuilds the ship inventory when the trade screen opens.
        TheNomadsNur.syncOasis(market);
        var stock = restocker(market);
        if (stock != null && market.hasSubmarket(Submarkets.GENERIC_MILITARY)) {
            stock.restoreAfterRefresh(market.getSubmarket(Submarkets.GENERIC_MILITARY).getCargo());
        }
    }

    @Override
    public void reportPlayerMarketTransaction(PlayerMarketTransaction transaction) {
        MarketAPI market = transaction.getMarket();
        if (market == null || !TheNomadsNur.MARKET_ID.equals(market.getId())
                || transaction.getSubmarket() == null) return;
        String type = transaction.getSubmarket().getSpecId();
        if (Submarkets.GENERIC_MILITARY.equals(type)) {
            var stock = restocker(market);
            if (stock != null) {
                for (var sale : transaction.getShipsBought()) stock.recordPurchase(sale.getMember());
            }
            return;
        }
        if (!Submarkets.SUBMARKET_OPEN.equals(type) || !market.hasTag(TheNomadsNur.OASIS_FOR_SALE)) return;
        for (PlayerMarketTransaction.ShipSaleInfo sale : transaction.getShipsBought()) {
            if ("nom_oasis".equals(sale.getMember().getHullId())) {
                market.removeTag(TheNomadsNur.OASIS_FOR_SALE);
                NomadAchievements.unlock("nom_oasis_purchase");
            }
        }
    }

    @Override public void reportPlayerOpenedMarket(MarketAPI market) {
        if (TheNomadsNur.MARKET_ID.equals(market.getId())) NomadAchievements.unlock("nom_nur_visit");
    }
    @Override public void reportPlayerClosedMarket(MarketAPI market) {}
}
