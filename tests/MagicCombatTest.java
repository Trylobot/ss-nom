package data.scripts;

import com.fs.starfarer.api.campaign.*;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import data.scripts.plugins.GeckoGuard;
import java.util.*;
import java.lang.reflect.Proxy;

public class MagicCombatTest {
    static <T> T stub(Class<T> type, java.util.function.Function<String,Object> handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (proxy, method, args) -> switch (method.getName()) {
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    default -> handler.apply(method.getName());
                }));
    }

    static ShipAPI ship(String hull, int owner, List<ShipAPI> drones) {
        Map<String, MutableStat> stats = new HashMap<>();
        var mutable = stub(MutableShipStatsAPI.class, key -> stats.computeIfAbsent(key, k -> new MutableStat(1f)));
        return stub(ShipAPI.class, method -> switch (method) {
            case "getMutableStats" -> mutable;
            case "getOwner" -> owner;
            case "getHullSpec" -> stub(ShipHullSpecAPI.class, key -> hull);
            case "isAlive" -> true;
            case "getDeployedDrones" -> drones;
            case "getFluxLevel" -> 0.8f;
            default -> throw new AssertionError(method);
        });
    }

    static FleetMemberAPI member(String id, boolean mothballed, boolean wing) {
        return stub(FleetMemberAPI.class, method -> switch (method) {
            case "getHullSpec" -> stub(ShipHullSpecAPI.class, key -> id);
            case "isMothballed" -> mothballed;
            case "isFighterWing" -> wing;
            default -> throw new AssertionError(method);
        });
    }

    public static void main(String[] args) {
        List<FleetMemberAPI> ships = new ArrayList<>();
        var fleet = stub(CampaignFleetAPI.class, n -> stub(FleetDataAPI.class, k -> ships));
        for (String hull : List.of("nom_wurm","nom_komodo","nom_scorpion","nom_oasis","nom_wurm","wolf"))
            ships.add(member(hull, false, false));
        ships.add(member("nom_roadrunner", true, false));
        ships.add(member("nom_gecko", false, true));
        assert !NomadAchievements.hasFlotilla(fleet);
        ships.add(member("nom_roadrunner", false, false));
        assert NomadAchievements.hasFlotilla(fleet);

        var drones = new ArrayList<ShipAPI>();
        var oasis = ship("nom_oasis", 0, drones);
        com.fs.starfarer.api.Global.setSettings(stub(com.fs.starfarer.api.SettingsAPI.class, name -> switch (name) {
            case "getBoolean" -> false;
            case "getInt" -> 1;
            case "getFloat" -> 1f;
            case "getColor" -> java.awt.Color.WHITE;
            case "getString" -> "test";
            default -> throw new AssertionError(name);
        }));
        var guard = new GeckoGuard(oasis);
        assert !guard.canActivate();
        var enemy = ship("nom_gecko", 1, null);
        drones.add(enemy);
        drones.add(ship("other", 0, null));
        assert !guard.canActivate();
        var gecko = ship("nom_gecko", 0, null);
        drones.add(gecko);
        assert guard.canActivate() && guard.shouldActivateAI(1f);
        guard.onActivate();
        guard.onActivate();
        assert oasis.getMutableStats().getArmorDamageTakenMult().getModifiedValue() == 0.8f;
        assert gecko.getMutableStats().getDamageToFighters().getModifiedValue() == 1.5f;
        assert enemy.getMutableStats().getDamageToMissiles().getModifiedValue() == 1f;
        drones.remove(gecko);
        guard.onActivate();
        assert gecko.getMutableStats().getDamageToMissiles().getModifiedValue() == 1f;
        drones.add(gecko);
        guard.onActivate();
        guard.onShipDeath();
        assert oasis.getMutableStats().getHullDamageTakenMult().getModifiedValue() == 1f;
        assert gecko.getMutableStats().getDamageToFighters().getModifiedValue() == 1f;
        System.out.println("Passed flotilla and Gecko Guard tests");
    }
}
