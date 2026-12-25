package data.scripts;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.RepLevel;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import java.util.HashSet;
import java.util.Set;
import org.magiclib.achievements.MagicAchievementManager;
import org.magiclib.paintjobs.MagicPaintjobManager;

public final class NomadAchievements {
    private NomadAchievements() {}

    public static boolean enabled() {
        return Global.getSettings() != null && Global.getSettings().getModManager().isModEnabled("MagicLib");
    }

    public static void unlock(String id) {
        if (enabled()) MagicBridge.unlock(id);
    }

    public static void onLoad() {
        if (enabled()) Global.getSector().addTransientScript(new Milestones());
    }

    static boolean hasFlotilla(CampaignFleetAPI fleet) {
        Set<String> hulls = new HashSet<>();
        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
            if (member.isMothballed() || member.isFighterWing()) continue;
            String base = member.getHullSpec().getBaseHullId();
            if (base == null) base = member.getHullId();
            if (base.startsWith("nom_") && hulls.add(base) && hulls.size() >= 5) return true;
        }
        return false;
    }

    private static final class Milestones implements EveryFrameScript {
        private float delay;
        private boolean trusted, collected, contracts;
        @Override public boolean runWhilePaused() { return false; }
        @Override public boolean isDone() { return trusted && collected && contracts; }
        @Override public void advance(float amount) {
            var sector = Global.getSector();
            delay -= sector.getClock().convertToDays(amount);
            if (delay > 0 || sector.getPlayerFleet() == null) return;
            delay = 0.25f;
            if (!trusted && sector.getPlayerFaction().isAtWorst("nomads", RepLevel.WELCOMING)) {
                unlock("nom_welcoming");
                trusted = true;
            }
            if (!collected && hasFlotilla(sector.getPlayerFleet())) {
                unlock("nom_flotilla");
                collected = true;
            }
            var memory = sector.getMemoryWithoutUpdate();
            if (!contracts && memory.getBoolean("$nom_false_beacon_succeeded")
                    && memory.getBoolean("$nom_convoy_hunters_succeeded")
                    && memory.getBoolean("$nom_stolen_foundry_succeeded")) {
                unlock("nom_contracts");
                contracts = true;
            }
        }
    }

    // Keep all optional library types out of the classes loaded in vanilla campaigns.
    private static final class MagicBridge {
        static void unlock(String id) {
            var achievement = MagicAchievementManager.getInstance().getAchievement(id);
            if (achievement != null && !achievement.isComplete()) achievement.completeAchievement();
            switch (id) {
                case "nom_nur_visit" -> MagicPaintjobManager.unlockPaintjob("nom_royal_wurm");
                case "nom_welcoming" -> MagicPaintjobManager.unlockPaintjob("nom_royal_komodo");
                case "nom_flotilla" -> MagicPaintjobManager.unlockPaintjob("nom_royal_scorpion");
            }
        }
    }
}
