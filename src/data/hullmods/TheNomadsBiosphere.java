package data.hullmods;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.BaseHullMod;
import data.scripts.NomadAchievements;
import data.scripts.plugins.GeckoGuard;


public class TheNomadsBiosphere extends BaseHullMod
{
    @Override
    public void applyEffectsAfterShipCreation(ShipAPI ship, String id) {
        if ("nom_oasis".equals(ship.getHullSpec().getHullId()) && NomadAchievements.enabled()) {
            GeckoGuard.install(ship);
        }
    }

	@Override
	public void applyEffectsBeforeShipCreation( HullSize hullSize, MutableShipStatsAPI stats, String id )
  {
		stats.getSuppliesPerMonth().modifyFlat( id, 0.25f );
	}

	@Override
	public boolean isApplicableToShip( ShipAPI ship )
	{
		// Oasis only in reality
		return ship.getHullSpec().getHullId().equals( "nom_oasis" );
	}
}
