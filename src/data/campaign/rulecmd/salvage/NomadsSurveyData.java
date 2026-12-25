package data.campaign.rulecmd.salvage;

import data.scripts.NomadAchievements;

import static com.fs.starfarer.api.impl.campaign.rulecmd.BaseCommandPlugin.getEntityMemory;

import java.util.List;
import java.util.Map;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoPickerListener;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.OptionPanelAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.TextPanelAPI;
import com.fs.starfarer.api.campaign.econ.CommoditySpecAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.CoreReputationPlugin.CustomRepImpact;
import com.fs.starfarer.api.impl.campaign.CoreReputationPlugin.RepActionEnvelope;
import com.fs.starfarer.api.impl.campaign.CoreReputationPlugin.RepActions;
import com.fs.starfarer.api.impl.campaign.ids.Commodities;
import com.fs.starfarer.api.impl.campaign.ids.Ranks;
import com.fs.starfarer.api.impl.campaign.ids.Strings;
import com.fs.starfarer.api.impl.campaign.rulecmd.AddRemoveCommodity;
import com.fs.starfarer.api.impl.campaign.rulecmd.BaseCommandPlugin;
import com.fs.starfarer.api.impl.campaign.rulecmd.FireBest;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import com.fs.starfarer.api.util.Misc.Token;

/**
 * NotifyEvent $eventHandle <params> 
 * 
 */
public class NomadsSurveyData extends BaseCommandPlugin
{
  protected String commodity = Commodities.SURVEY_DATA;
  
	protected CampaignFleetAPI playerFleet;
	protected SectorEntityToken entity;
	protected FactionAPI playerFaction;
	protected FactionAPI entityFaction;
	protected TextPanelAPI text;
	protected OptionPanelAPI options;
	protected CargoAPI playerCargo;
	protected MemoryAPI memory;
	protected InteractionDialogAPI dialog;
	protected Map<String, MemoryAPI> memoryMap;
	protected PersonAPI person;
	protected FactionAPI faction;

	protected boolean buysCommodity;
	protected float valueMult;
	protected float repMult;
	
  @Override
	public boolean execute(String ruleId, InteractionDialogAPI dialog, List<Token> params, Map<String, MemoryAPI> memoryMap) {
		
		if (dialog == null || dialog.getInteractionTarget() == null || params.isEmpty()) return false;
		this.dialog = dialog;
		this.memoryMap = memoryMap;
		
		String command = params.get(0).getString(memoryMap);
		if (command == null)
      return false;
		
		memory = getEntityMemory(memoryMap);
		
		entity = dialog.getInteractionTarget();
		text = dialog.getTextPanel();
		options = dialog.getOptionPanel();
		
		playerFleet = Global.getSector().getPlayerFleet();
		playerCargo = playerFleet.getCargo();
		
		playerFaction = Global.getSector().getPlayerFaction();
		entityFaction = entity.getFaction();
		
		person = dialog.getInteractionTarget().getActivePerson();
		if (person == null || person.getFaction() == null || !"nomads".equals(person.getFaction().getId())) return false;
		faction = person.getFaction();
		
		buysCommodity = faction.getCustomBoolean("buysSurveyData");
		valueMult = faction.getCustomFloat("SurveyDataValueMult");
		repMult = faction.getCustomFloat("SurveyDataRepMult");
		
    switch (command) {
      case "selectSurveyData":
        if (!personCanAcceptCommodity() || !playerHas(commodity)) return false;
        selectCommodityToGive();
        break;
      case "playerHasSurveyData":
        return playerHas(commodity);
      case "personCanAcceptSurveyData":
        return personCanAcceptCommodity();
    }
		
		return true;
	}

	protected boolean personCanAcceptCommodity() {
    // Must be a person of a nomad fleet containing an Oasis
    //   generally this will be the Colony Fleet.
    // Edge case: a random Nomad fleet who has salvaged an Oasis, which was purchased by the player, and later lost.
    //   this has never happened, and furthermore is actually fine.
		if (person == null || !buysCommodity || !(entity instanceof CampaignFleetAPI))
      return false; // no active person / doesn't want it / not speaking directly to a person
		CampaignFleetAPI interactionFleet = (CampaignFleetAPI) entity;
		if (interactionFleet == null)
      return false; // must be a fleet
    boolean hasOasis = false;
    for (FleetMemberAPI ship : interactionFleet.getMembersWithFightersCopy()) {
      if ("nom_oasis".equals(ship.getHullId())) {
        hasOasis = true;
        break;
      }
    }
    return hasOasis;
	}

	protected void selectCommodityToGive() {
		CargoAPI copy = Global.getFactory().createCargo(false);
		//copy.addAll(cargo);
		for (CargoStackAPI stack : playerCargo.getStacksCopy()) {
			CommoditySpecAPI spec = stack.getResourceIfResource();
			if (spec != null && Commodities.SURVEY_DATA.equals(spec.getDemandClass())) {
				copy.addFromStack(stack);
			}
		}
		copy.sort();
		
		final float width = 310f;
		dialog.showCargoPickerDialog("Select Survey Data to transfer", "Confirm", "Cancel", true, width, copy, 
      
      new CargoPickerListener()
      {
        public void pickedCargo(CargoAPI cargo)
        {
          cargo.sort();
          for (CargoStackAPI stack : cargo.getStacksCopy()) {
            playerCargo.removeItems(stack.getType(), stack.getData(), stack.getSize());
            if (stack.isCommodityStack()) { // should be always, but just in case
              AddRemoveCommodity.addCommodityLossText(stack.getCommodityId(), (int) stack.getSize(), text);
            }
          }

          float bounty = computeCreditValue(cargo, commodity);
          float repChange = computeReputationValue(cargo, commodity);

          if (bounty > 0) {
            playerCargo.getCredits().add(bounty);
            AddRemoveCommodity.addCreditsGainText((int)bounty, text);
          }

          if (repChange >= 1f) {
            CustomRepImpact impact = new CustomRepImpact();
            impact.delta = repChange * 0.01f;
            Global.getSector().adjustPlayerReputation(
                new RepActionEnvelope(RepActions.CUSTOM, impact,
                            null, text, true), 
                            faction.getId());

            impact.delta *= 0.25f;
            if (impact.delta >= 0.01f) {
              Global.getSector().adjustPlayerReputation(
                  new RepActionEnvelope(RepActions.CUSTOM, impact,
                              null, text, true), 
                              person);
            }
          }

          if (bounty > 0 || repChange >= 1f) NomadAchievements.unlock("nom_chart_trade");
          FireBest.fire(null, dialog, memoryMap, "NomadsSurveyDataTurnedIn");
        }
        public void cancelledCargoSelection() {
        }
        public void recreateTextPanel(TooltipMakerAPI panel, CargoAPI cargo, CargoStackAPI pickedUp, boolean pickedUpFromSource, CargoAPI combined)
        {
          float bounty = computeCreditValue(combined, commodity);
          float repChange = computeReputationValue(combined, commodity);

          float pad = 3f;
          float small = 5f;
          float opad = 10f;

          panel.setParaOrbitronLarge();
          panel.addPara(Misc.ucFirst(faction.getDisplayName()), faction.getBaseUIColor(), opad);
          //panel.addPara(faction.getDisplayNameLong(), faction.getBaseUIColor(), opad);
          //panel.addPara(faction.getDisplayName() + " (" + entity.getMarket().getName() + ")", faction.getBaseUIColor(), opad);
          panel.setParaFontDefault();

          panel.addImage(faction.getLogo(), width * 1f, pad);


          //panel.setParaFontColor(Misc.getGrayColor());
          //panel.setParaSmallInsignia();
          //panel.setParaInsigniaLarge();
          panel.addPara("Compared to dealing with other factions, turning Survey Data in to " + 
              faction.getDisplayNameLongWithArticle() + " " +
              "will result in:", opad);
          panel.beginGridFlipped(width, 1, 40f, 10f);
          //panel.beginGrid(150f, 1);
          panel.addToGrid(0, 0, "Bounty value", "" + (int)(valueMult * 100f) + "%");
          panel.addToGrid(0, 1, "Reputation gain", "" + (int)(repMult * 100f) + "%");
          panel.addGrid(pad);

          panel.addPara("If you turn in this Survey Data, you will receive a %s bounty " +
              "and your standing with " + faction.getDisplayNameWithArticle() + " will improve by %s points.",
              opad * 1f, Misc.getHighlightColor(),
              Misc.getWithDGS(bounty) + Strings.C,
              "" + (int) repChange);


          //panel.addPara("Bounty: %s", opad, Misc.getHighlightColor(), Misc.getWithDGS(bounty) + Strings.C);
          //panel.addPara("Reputation: %s", pad, Misc.getHighlightColor(), "+12");
        }
      }
    );
	}

	protected float computeCreditValue(CargoAPI cargo, String commodity_demandClass) {
		float bounty = 0;
		for (CargoStackAPI stack : cargo.getStacksCopy()) {
			CommoditySpecAPI spec = stack.getResourceIfResource();
			if (spec != null && commodity_demandClass.equals(spec.getDemandClass())) {
				bounty += spec.getBasePrice() * stack.getSize();
			}
		}
		bounty *= valueMult;
		return bounty;
	}
	
	protected float computeReputationValue(CargoAPI cargo, String commodity_demandClass) {
		float rep = 0;
		for (CargoStackAPI stack : cargo.getStacksCopy()) {
			CommoditySpecAPI spec = stack.getResourceIfResource();
			if (spec != null && commodity_demandClass.equals(spec.getDemandClass())) {
				rep += getBaseRepValue(spec.getId()) * stack.getSize();
			}
		}
		rep *= repMult;
		//if (rep < 1f) rep = 1f;
		return rep;
	}
	
	public static float getBaseRepValue(String commodity_type) {
    switch (commodity_type) {
      case Commodities.SURVEY_DATA_5: return 5f;
      case Commodities.SURVEY_DATA_4: return 2.5f;
      case Commodities.SURVEY_DATA_3: return 1.25f;
      case Commodities.SURVEY_DATA_2: return 1.125f;
      case Commodities.SURVEY_DATA_1: return 1f;
      default:                        return 1f;
    }
	}
	
	protected boolean playerHas(String commodity_demandClass) {
		for (CargoStackAPI stack : playerCargo.getStacksCopy()) {
			CommoditySpecAPI spec = stack.getResourceIfResource();
			if (spec != null && commodity_demandClass.equals(spec.getDemandClass())) {
				return true;
			}
		}
		return false;
	}  
}
