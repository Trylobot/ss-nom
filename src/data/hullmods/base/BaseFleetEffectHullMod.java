package data.hullmods.base;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.fleet.FleetMemberAPI;

public abstract class BaseFleetEffectHullMod extends BaseHullMod {
    public CampaignFleetAPI findFleet(FleetMemberAPI member) {
        FleetDataAPI data = member == null ? null : member.getFleetData();
        return data == null ? null : data.getFleet();
    }
}
