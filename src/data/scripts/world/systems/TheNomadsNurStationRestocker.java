package data.scripts.world.systems;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.impl.campaign.ids.Submarkets;
import com.fs.starfarer.api.campaign.CampaignClockAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.econ.SubmarketAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.FleetMemberType;
import com.fs.starfarer.api.loading.HullModSpecAPI;


public class TheNomadsNurStationRestocker implements EveryFrameScript
{
	private float tick = 0f;
	private final float SCRIPT_UPDATE_WAIT_MIN_SEC = 1.0f;
	
	private CampaignClockAPI clock;
	//private float seconds_per_day;
	
	private StockDescriptor[] restock;
	private SectorEntityToken orbital_station;
  private String            submarket_id;
	
	private int               count;
	private long[]            restock_timestamps;
    // Vanilla clears mothballed ships on inventory refresh and sometimes on save.
    // Track only ships added by this script, never player cargo or fleet objects.
    private int[] deliveredShips;
  
  public TheNomadsNurStationRestocker(
    StockDescriptor[] restock,
    SectorEntityToken orbital_station,
    String submarket )
  {
    this.restock = restock;
    this.submarket_id = submarket;
    this.orbital_station = orbital_station;

    count = restock.length;
		restock_timestamps = new long[count];
		clock = Global.getSector().getClock();
		for( int i = 0; i < count; ++i )
			restock_timestamps[i] = clock.getTimestamp();
  }

	public void advance( float amount )
	{
		tick += amount;
		if( tick < SCRIPT_UPDATE_WAIT_MIN_SEC )
			return;
		tick -= SCRIPT_UPDATE_WAIT_MIN_SEC;
		
    MarketAPI colony = orbital_station.getMarket();
    if (colony == null || !colony.isInEconomy() || !"nomads".equals(colony.getFactionId())) return;
    if (submarket_id == null) submarket_id = Submarkets.GENERIC_MILITARY; // legacy saves
    SubmarketAPI market = colony.getSubmarket(submarket_id);
    if (market == null)
      return;
    CargoAPI cargo = market.getCargo();
    //
    for( int i = 0; i < count; ++i )
		{
			if( clock.getElapsedDaysSince( restock_timestamps[i] ) >= restock[i].wait_days )
			{
				restock_timestamps[i] = clock.getTimestamp();
				int stock = count_stock( cargo, restock[i] );
				if( stock < restock[i].count_cap )
				{
					if (StockDescriptor.SHIP.equals(restock[i].type))
          {
            cargo.addMothballedShip(FleetMemberType.SHIP, restock[i].id, null);
            if (deliveredShips == null) deliveredShips = new int[count];
            deliveredShips[i] = Math.min(restock[i].count_cap, deliveredShips[i] + 1);
          }
          else if (StockDescriptor.FIGHTER_LPC.equals(restock[i].type)) {
            cargo.addFighters(restock[i].id, 1);
          }
          else if (StockDescriptor.HULLMOD_SPEC.equals(restock[i].type)) {
            cargo.addHullmods(restock[i].id, 1);
          }
				}
			}
		}
	}
	
    void restoreAfterRefresh(CargoAPI cargo) {
        if (deliveredShips == null) return;
        for (int i = 0; i < count; i++) {
            if (deliveredShips[i] == 0) continue;
            int missing = deliveredShips[i] - count_stock(cargo, restock[i]);
            for (int j = 0; j < missing; j++) {
                cargo.addMothballedShip(FleetMemberType.SHIP, restock[i].id, null);
            }
        }
    }

    void recordPurchase(FleetMemberAPI ship) {
        if (deliveredShips == null) return;
        for (int i = 0; i < count; i++) {
            if (deliveredShips[i] > 0 && matches(ship, restock[i].id)) {
                deliveredShips[i]--;
                return;
            }
        }
    }

    private static boolean matches(FleetMemberAPI ship, String variant) {
        return variant.equals(ship.getVariant().getHullVariantId())
                || variant.equals(ship.getVariant().getOriginalVariant());
    }

	private int count_stock(CargoAPI cargo, StockDescriptor restock) {
    int stock = 0;
    //
    if (StockDescriptor.SHIP.equals(restock.type)) {
      
      for (FleetMemberAPI ship : cargo.getMothballedShips().getMembersInPriorityOrder()) {
        if (matches(ship, restock.id))
          ++stock;
      }
    } else if (StockDescriptor.FIGHTER_LPC.equals(restock.type)) {
      stock += cargo.getNumFighters( restock.id );
    } else if (StockDescriptor.HULLMOD_SPEC.equals(restock.type)) {
      for (CargoStackAPI cargo_stack : cargo.getStacksCopy()) {
        HullModSpecAPI hullmod_spec = cargo_stack.getHullModSpecIfHullMod();
        if (hullmod_spec != null && restock.id.equals(hullmod_spec.getId())) {
          stock += cargo_stack.getSize();
        }
      }
    }
    //
		return stock;
	}
	
	// API methods must be defined
	public boolean isDone()
	{
		return false; // never done
	}

	public boolean runWhilePaused()
	{
		return false; // do not do this
	}
}
