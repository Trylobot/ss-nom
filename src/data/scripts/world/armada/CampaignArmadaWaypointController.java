package data.scripts.world.armada;
import com.fs.starfarer.api.Script;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetAssignment;
import com.fs.starfarer.api.campaign.JumpPointAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import data.scripts.world.armada.api.CampaignArmadaAPI;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;

public class CampaignArmadaWaypointController implements Script
{
	public CampaignArmadaWaypoint current_waypoint = null;
	
	private SectorAPI sector;
	
	private CampaignArmadaAPI armada;
	private Queue<CampaignArmadaWaypoint> waypoints = new LinkedList<>();
	private int min_trip_length;
	private int max_trip_length;
	
	public boolean stalled = false; // set when no waypoints could be found anywhere (un-bloody-likely)
    private float daysUntilCheck;
    private static final float MAX_LEG_DAYS = 180f;

    // Assignment callbacks can be lost when a target is destroyed or a fleet enters combat.
    void checkRoute(float days) {
        daysUntilCheck -= days;
        if (daysUntilCheck > 0f) return;
        daysUntilCheck = 1f;
        CampaignFleetAPI fleet = armada.getLeaderFleet();
        if (fleet == null || fleet.getBattle() != null || fleet.isInHyperspaceTransition()) return;
        var order = fleet.getCurrentAssignment();
        if (order == null) {
            run();
        } else if (order.getOnCompletion() == this &&
                (!validTarget(order.getTarget()) || order.getElapsedDays() >= MAX_LEG_DAYS)) {
            fleet.clearAssignments();
            startJourney();
        }
    }

    private static boolean accessible(LocationAPI location) {
        if (location == null) return false;
        if (location.isHyperspace()) return true;
        return !location.hasTag(Tags.THEME_HIDDEN) && !location.hasTag(Tags.SYSTEM_CUT_OFF_FROM_HYPER)
                && !location.getJumpPoints().isEmpty();
    }

    private static boolean validTarget(SectorEntityToken target) {
        return target != null && !target.isExpired() && accessible(target.getContainingLocation());
    }
	
	public CampaignArmadaWaypointController(
		SectorAPI sector,
		CampaignArmadaAPI armada,
		int min_trip_length,
		int max_trip_length )
	{
		this.sector = sector;
		this.armada = armada;
		this.min_trip_length = min_trip_length;
		this.max_trip_length = max_trip_length;
	}
	
	void startJourney() {
		waypoints.clear();
		run();
	}

	public void run() // used for fleet assignment oncomplete
	{
		current_waypoint = null;
		CampaignFleetAPI fleet = armada.getLeaderFleet();
		if( fleet == null )
		{
			// leader fleet is gone, armada is no longer tracking one (waiting to spawn, prolly)
			waypoints.clear();
			stalled = true;
			return;
		}
        while (!waypoints.isEmpty() && !validTarget(waypoints.peek().target)) waypoints.poll();
		if( waypoints.isEmpty() )
		{
			generate_waypoints( fleet );
		}
		CampaignArmadaWaypoint waypoint = waypoints.poll();
		if( waypoint == null )
		{
			stalled = true;
			return;
		}
		stalled = false;
		fleet.addAssignment(
			waypoint.fleet_assignment,
			waypoint.target,
			waypoint.duration_in_days,
			this );
    current_waypoint = waypoint;
    fleet.addFloatingText("Journeying to "+waypoint.target.getName(), new Color(234,214,124,255), 1.0f, false);
	}
	
	private void generate_waypoints( CampaignFleetAPI fleet )
	{
		List<LocationAPI> locations = new ArrayList<>(sector.getStarSystems());
        locations.add(sector.getHyperspace());
        locations.remove(fleet.getContainingLocation());
        Collections.shuffle(locations);
        for (LocationAPI location : locations) {
            if (!accessible(location)) continue;
            List<SectorEntityToken> pool = new ArrayList<>(location.getPlanets());
            pool.addAll(location.getOrbitalStations());
            pool.addAll(location.getEntities(JumpPointAPI.class));
            if (location instanceof StarSystemAPI system && system.getStar() != null
                    && !pool.contains(system.getStar())) pool.add(system.getStar());
            pool.removeIf(target -> target == null || target.isExpired());
            if (pool.isEmpty()) continue;
            Collections.shuffle(pool);
            int length = location == sector.getHyperspace() ? 1 :
                    min_trip_length + (int) (Math.random() * (max_trip_length - min_trip_length + 1));
            for (SectorEntityToken target : pool) {
                waypoints.add(new CampaignArmadaWaypoint(FleetAssignment.GO_TO_LOCATION, target, MAX_LEG_DAYS));
                if (waypoints.size() >= length) break;
            }
            return;
        }
	}

	public class CampaignArmadaWaypoint
	{
		public FleetAssignment fleet_assignment;
		public SectorEntityToken target;
		public float duration_in_days;
		
		public CampaignArmadaWaypoint(
			FleetAssignment fleet_assignment,
			SectorEntityToken target,
			float duration_in_days )
		{
			this.fleet_assignment = fleet_assignment;
			this.target = target;
			this.duration_in_days = duration_in_days;
		}
	}
}
