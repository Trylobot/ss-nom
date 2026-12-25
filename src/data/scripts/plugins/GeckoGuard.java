package data.scripts.plugins;

import com.fs.starfarer.api.combat.ShipAPI;
import org.magiclib.subsystems.MagicSubsystem;
import org.magiclib.subsystems.MagicSubsystemsManager;
import java.util.HashSet;
import java.util.Set;
import java.util.List;

/** Temporarily redirect the existing Gecko screen to missile and fighter defense. */
public final class GeckoGuard extends MagicSubsystem {
    private static final String MOD = "nom_gecko_guard";
    private final Set<ShipAPI> boosted = new HashSet<>();

    public static void install(ShipAPI oasis) {
        MagicSubsystemsManager.addSubsystemToShip(oasis, new GeckoGuard(oasis));
    }

    public GeckoGuard(ShipAPI ship) { super(ship); }
    @Override public String getDisplayText() { return "Gecko Guard"; }
    @Override public String getBriefText() { return "6s defense and Gecko point defense boost"; }
    @Override public float getBaseActiveDuration() { return 6f; }
    @Override public float getBaseCooldownDuration() { return 24f; }
    @Override public float getFluxCostPercentOnActivation() { return 0.05f; }

    private boolean deployed(ShipAPI drone) {
        return drone != null && drone.isAlive() && drone.getOwner() == ship.getOwner()
                && "nom_gecko".equals(drone.getHullSpec().getHullId());
    }

    private List<ShipAPI> drones() {
        List<ShipAPI> drones = ship.getDeployedDrones();
        return drones == null ? List.of() : drones;
    }

    private int droneCount() {
        int count = 0;
        for (ShipAPI drone : drones()) if (deployed(drone)) count++;
        return count;
    }

    @Override public boolean canActivate() { return ship.isAlive() && droneCount() > 0; }

    @Override public boolean shouldActivateAI(float amount) {
        return ship.getFluxLevel() >= 0.65f || (ship.getHullLevel() < 0.6f && ship.getFluxLevel() >= 0.25f);
    }

    @Override public String getExtraInfoText() {
        String warning = super.getExtraInfoText();
        if (warning != null && !warning.isEmpty()) return warning;
        return droneCount() + " Geckos";
    }

    @Override public void onActivate() {
        stats.getArmorDamageTakenMult().modifyMult(MOD, 0.80f);
        stats.getHullDamageTakenMult().modifyMult(MOD, 0.80f);
        updateDrones();
    }

    private void updateDrones() {
        var current = drones();
        boosted.removeIf(drone -> {
            if (deployed(drone) && current.contains(drone)) return false;
            clearDrone(drone);
            return true;
        });
        for (ShipAPI drone : current) {
            if (!deployed(drone) || !boosted.add(drone)) continue;
            drone.getMutableStats().getDamageToMissiles().modifyMult(MOD, 1.5f);
            drone.getMutableStats().getDamageToFighters().modifyMult(MOD, 1.5f);
        }
    }

    @Override public void advance(float amount, boolean paused) {
        if (!paused && isOn() && ship.isAlive()) updateDrones();
    }

    @Override public void onFinished() {
        stats.getArmorDamageTakenMult().unmodify(MOD);
        stats.getHullDamageTakenMult().unmodify(MOD);
        boosted.forEach(GeckoGuard::clearDrone);
        boosted.clear();
    }

    private static void clearDrone(ShipAPI drone) {
        drone.getMutableStats().getDamageToMissiles().unmodify(MOD);
        drone.getMutableStats().getDamageToFighters().unmodify(MOD);
    }
}
