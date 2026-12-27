package data.scripts.world.systems;

import com.fs.starfarer.api.impl.campaign.econ.impl.BaseIndustry;
import com.fs.starfarer.api.impl.campaign.ids.Commodities;

/** Station-specific industries and structures at Naeran. */
public class NurFacility extends BaseIndustry {
    static final String BIOSPHERE = "nom_nur_biosphere";
    static final String SHIPBREAKING = "nom_nur_shipbreaking";
    static final String FRONTIER = "nom_nur_frontier";
    static final String VICE = "nom_nur_vice";

    @Override
    public boolean isAvailableToBuild() {
        return false;
    }

    @Override
    public boolean showWhenUnavailable() {
        return false;
    }

    @Override
    public void apply() {
        super.apply(true);
        applyFacility();
    }

    void applyFacility() {
        int size = market.getSize();
        switch (getId()) {
            case BIOSPHERE -> {
                if (!isFunctional()) {
                    supply.clear();
                    break;
                }
                // Match Population and Infrastructure without relying on imports.
                supply(Commodities.FOOD, size);
                supply(Commodities.ORGANICS, size - 1);
                supply(Commodities.DOMESTIC_GOODS, size - 1);
            }
            case SHIPBREAKING -> {
                demand(Commodities.HEAVY_MACHINERY, size - 2);
                supply(Commodities.METALS, size);
                supply(Commodities.RARE_METALS, size - 2);
                applyDeficitToProduction(1, getMaxDeficit(Commodities.HEAVY_MACHINERY),
                        Commodities.METALS, Commodities.RARE_METALS);
                if (!isFunctional()) supply.clear();
            }
            case FRONTIER -> {
                demand(Commodities.SUPPLIES, size);
                demand(Commodities.HAND_WEAPONS, size - 1);
                market.getStability().unmodifyFlat(getModId());
                if (isFunctional() && getMaxDeficit(Commodities.SUPPLIES, Commodities.HAND_WEAPONS).two <= 0) {
                    market.getStability().modifyFlat(getModId(), 1, getNameForModifier());
                }
            }
            case VICE -> {
                demand(Commodities.DRUGS, size - 1);
                demand(Commodities.LUXURY_GOODS, size - 2);
                market.getIncomeMult().unmodifyPercent(getModId());
                if (isFunctional() && getMaxDeficit(Commodities.DRUGS, Commodities.LUXURY_GOODS).two <= 0) {
                    market.getIncomeMult().modifyPercent(getModId(), 10f, getNameForModifier());
                }
            }
        }
    }

    @Override
    public void unapply() {
        super.unapply();
        market.getStability().unmodifyFlat(getModId());
        market.getIncomeMult().unmodifyPercent(getModId());
    }
}
