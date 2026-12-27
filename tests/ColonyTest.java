package data.scripts.world.systems;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.*;
import com.fs.starfarer.api.campaign.econ.*;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.MutableStatWithTempMods;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.util.Pair;
import com.fs.starfarer.api.impl.campaign.ids.*;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.function.BiFunction;

/** Run with build.ps1 -Test. Unexpected API calls and duplicate additions fail the test. */
public class ColonyTest {
    static <T> T stub(Class<T> type, BiFunction<String, Object[], Object> handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (proxy, method, args) -> handler.apply(method.getName(), args)));
    }

    final Set<String> industries = new HashSet<>(), subs = new HashSet<>(), conditions = new HashSet<>();
    final MutableStat tariff = new MutableStat(0);
    final Set<String> tags = new HashSet<>();
    boolean player, surveyed;
    int reapplied;
    String faction = "nomads";
    final MarketAPI market = stub(MarketAPI.class, (name, args) -> switch (name) {
        case "getSize" -> 6;
        case "hasTag" -> tags.contains(args[0]);
        case "addTag" -> tags.add((String)args[0]);
        case "getFactionId" -> faction;
        case "getFaction" -> stub(FactionAPI.class, (n, a) -> 0.3f);
        case "getPrimaryEntity" -> stub(SectorEntityToken.class, (n, a) -> "nur_fabricator_station");
        case "isPlayerOwned" -> player;
        case "getTariff" -> tariff;
        case "getIndustries" -> new ArrayList<>(industries);
        case "getConditions" -> List.of(stub(MarketConditionAPI.class, (n, a) -> surveyed = (boolean)a[0]));
        case "hasIndustry" -> industries.contains(args[0]);
        case "hasSubmarket" -> subs.contains(args[0]);
        case "hasCondition" -> conditions.contains(args[0]);
        case "addIndustry", "addSubmarket", "addCondition" -> {
            var set = name.equals("addIndustry") ? industries : name.equals("addCondition") ? conditions : subs;
            if (!set.add((String)args[0])) throw new AssertionError(args[0]);
            yield null;
        }
        case "removeCondition" -> conditions.remove(args[0]);
        case "setPlanetConditionMarketOnly" -> { assert Boolean.FALSE.equals(args[0]); yield null; }
        case "setSurveyLevel" -> { assert args[0] == MarketAPI.SurveyLevel.FULL; yield null; }
        case "reapplyConditions", "reapplyIndustries" -> reapplied++;
        default -> throw new AssertionError(name);
    });
    final SectorAPI sector = stub(SectorAPI.class, (n, a) -> stub(EconomyAPI.class,
            (method, args) -> "naera_station_market".equals(args[0]) ? market : null));

    void verify() {
        assert conditions.equals(Set.of(Conditions.POPULATION_6));
        assert industries.equals(Set.of(Industries.POPULATION, Industries.SPACEPORT,
                Industries.MILITARYBASE, Industries.HEAVYINDUSTRY, Industries.ORBITALSTATION,
                NurFacility.SHIPBREAKING, NurFacility.FRONTIER, NurFacility.VICE, NurFacility.BIOSPHERE));
        assert subs.equals(Set.of(Submarkets.SUBMARKET_OPEN, Submarkets.SUBMARKET_BLACK,
                Submarkets.GENERIC_MILITARY, Submarkets.SUBMARKET_STORAGE));
        assert surveyed && tariff.getModifiedValue() == 0.3f;
    }

    static void testRestock() {
        long[] day = {0};
        int[] stock = {0};
        CampaignClockAPI clock = stub(CampaignClockAPI.class, (n, a) -> switch (n) {
            case "getTimestamp" -> day[0];
            case "getElapsedDaysSince" -> (float)(day[0] - (long)a[0]);
            default -> throw new AssertionError(n);
        });
        Global.setSector(stub(SectorAPI.class, (n, a) -> clock));
        var inventory = new ArrayList<FleetMemberAPI>();
        var ships = stub(FleetDataAPI.class, (n, a) -> inventory);
        var variant = stub(com.fs.starfarer.api.combat.ShipVariantAPI.class, (n, a) -> "nom_wurm_assault");
        var ship = stub(FleetMemberAPI.class, (n, a) -> variant);
        CargoAPI cargo = stub(CargoAPI.class, (n, a) -> switch (n) {
            case "getMothballedShips" -> ships;
            case "addMothballedShip" -> inventory.add(ship);
            case "getNumFighters" -> stock[0];
            case "addFighters" -> stock[0] += (int)a[1];
            default -> throw new AssertionError(n);
        });
        MarketAPI colony = stub(MarketAPI.class, (n, a) -> switch (n) {
            case "isInEconomy" -> true;
            case "getFactionId" -> "nomads";
            case "getSubmarket" -> {
                assert Submarkets.GENERIC_MILITARY.equals(a[0]);
                yield stub(SubmarketAPI.class, (method, args) -> cargo);
            }
            default -> throw new AssertionError(n);
        });
        StockDescriptor item = new StockDescriptor(new String(StockDescriptor.FIGHTER_LPC), "nom_ant_wing", 1, 2);
        var hull = new StockDescriptor(StockDescriptor.SHIP, "nom_wurm_assault", 1, 2);
        var script = new TheNomadsNurStationRestocker(new StockDescriptor[]{item, hull},
                stub(SectorEntityToken.class, (n, a) -> colony), Submarkets.GENERIC_MILITARY);
        day[0] = 1;
        script.advance(1);
        assert stock[0] == 0;
        day[0] = 2;
        script.advance(1);
        assert stock[0] == 1;
        day[0] = 4;
        script.advance(1);
        assert stock[0] == 1;
        assert inventory.size() == 1;
        inventory.clear();
        script.restoreAfterRefresh(cargo);
        script.restoreAfterRefresh(cargo);
        assert inventory.size() == 1;
        script.recordPurchase(inventory.remove(0));
        script.restoreAfterRefresh(cargo);
        assert inventory.isEmpty();
        day[0] = 6;
        script.advance(1);
        assert inventory.size() == 1;
        Global.setSector(null);
    }

    static void testFacilities() {
        var stability = new MutableStatWithTempMods(5);
        var colonyIncome = new MutableStat(1);
        class Facility extends NurFacility {
            int missing;
            boolean online = true;
            Map<String, Integer> output = new HashMap<>();
            Facility(String type) {
                id = type;
                market = stub(MarketAPI.class, (n, a) -> switch (n) {
                    case "getSize" -> 6;
                    case "getStability" -> stability;
                    case "getIncomeMult" -> colonyIncome;
                    default -> throw new AssertionError(n);
                });
            }
            public String getNameForModifier() { return id; }
            protected String getModId() { return id; }
            public boolean isFunctional() { return online; }
            public void demand(String commodity, int amount) { assert amount > 0; }
            public void supply(String commodity, int amount) { output.put(commodity, amount); }
            public Pair<String,Integer> getMaxDeficit(String... ids) { return new Pair<>(ids[0], missing); }
            protected void applyDeficitToProduction(int index, Pair<String,Integer> deficit, String... ids) {
                assert ids.length == 2 && deficit.one.equals(Commodities.HEAVY_MACHINERY);
            }
        }
        var biosphere = new Facility(NurFacility.BIOSPHERE);
        biosphere.applyFacility();
        assert biosphere.output.equals(Map.of(Commodities.FOOD, 6, Commodities.ORGANICS, 5,
                Commodities.DOMESTIC_GOODS, 5));
        biosphere.output.clear();
        biosphere.online = false;
        biosphere.applyFacility();
        assert biosphere.output.isEmpty();
        var yard = new Facility(NurFacility.SHIPBREAKING);
        yard.applyFacility();
        assert yard.output.equals(Map.of(Commodities.METALS, 6, Commodities.RARE_METALS, 4));
        var frontier = new Facility(NurFacility.FRONTIER);
        var vice = new Facility(NurFacility.VICE);
        for (var facility : List.of(frontier, vice)) {
            facility.applyFacility();
            facility.applyFacility();
        }
        assert stability.getModifiedValue() == 6 && colonyIncome.getModifiedValue() == 1.1f;
        frontier.missing = 1;
        vice.online = false;
        frontier.applyFacility();
        vice.applyFacility();
        assert stability.getModifiedValue() == 5 && colonyIncome.getModifiedValue() == 1f;
    }

    static void testSale() {
        var stock = new ArrayList<FleetMemberAPI>();
        var tags = new HashSet<String>();
        var oasis = stub(FleetMemberAPI.class, (n, a) -> "nom_oasis");
        var ships = stub(FleetDataAPI.class, (n, a) -> switch (n) {
            case "getMembersListCopy" -> new ArrayList<>(stock);
            case "removeFleetMember" -> stock.removeIf(ship -> ship == a[0]);
            default -> throw new AssertionError(n);
        });
        var cargo = stub(CargoAPI.class, (n, a) -> switch (n) {
            case "getMothballedShips" -> ships;
            case "addMothballedShip" -> stock.add(oasis);
            default -> throw new AssertionError(n);
        });
        var open = stub(SubmarketAPI.class, (n, a) -> n.equals("getCargo") ? cargo : Submarkets.SUBMARKET_OPEN);
        var station = stub(MarketAPI.class, (n, a) -> switch (n) {
            case "getId" -> TheNomadsNur.MARKET_ID;
            case "getContainingLocation" -> null;
            case "getFactionId" -> "nomads";
            case "hasTag" -> tags.contains(a[0]);
            case "removeTag" -> tags.remove(a[0]);
            case "getSubmarket" -> open;
            default -> throw new AssertionError(n);
        });
        var listener = new NurMarketListener();
        tags.add(TheNomadsNur.OASIS_FOR_SALE);
        listener.reportPlayerOpenedMarketAndCargoUpdated(station);
        assert stock.size() == 1;
        stock.clear();
        listener.reportPlayerOpenedMarketAndCargoUpdated(station);
        listener.reportPlayerOpenedMarketAndCargoUpdated(station);
        assert stock.size() == 1;
        Global.setFactory(stub(com.fs.starfarer.api.FactoryAPI.class, (n, a) -> cargo));
        var purchase = new PlayerMarketTransaction(station, open, null);
        Global.setFactory(null);
        purchase.getShipsBought().add(new PlayerMarketTransaction.ShipSaleInfo(stock.remove(0), 1f));
        listener.reportPlayerMarketTransaction(purchase);
        listener.reportPlayerOpenedMarketAndCargoUpdated(station);
        assert stock.isEmpty();
    }

    static void testScan() {
        var cargo = stub(CargoAPI.class, (n, a) -> {
            if (!n.equals("getCommodityQuantity")) throw new AssertionError(n);
            return 1f;
        });
        var fleet = stub(CampaignFleetAPI.class, (n, a) -> switch (n) {
            case "getCargo" -> cargo;
            case "isInHyperspace" -> true;
            case "getIndicatorColor" -> java.awt.Color.WHITE;
            case "addFloatingText" -> null;
            default -> throw new AssertionError(n);
        });
        Global.setSector(stub(SectorAPI.class, (n, a) -> List.of()));
        class Scan extends data.campaign.abilities.OasisScanAbility {
            Scan() { entity = fleet; }
            public void deactivate() { turnedOn = false; }
            void loseSignal() { turnedOn = true; applyEffect(1, 1); }
        }
        var scan = new Scan();
        assert !scan.isUsable();
        scan.loseSignal();
        assert !scan.isActive();
        assert scan.getIndex(360) == 0 && scan.getIndex(-1) == 359;
        Global.setSector(null);
    }

    static void testRoute() {
        int[] orders = {0};
        var target = stub(SectorEntityToken.class, (n, a) -> switch (n) {
            case "isExpired" -> false;
            case "getName" -> "destination";
            default -> throw new AssertionError(n);
        });
        var hidden = stub(StarSystemAPI.class, (n, a) -> {
            if (n.equals("isHyperspace")) return false;
            if (n.equals("hasTag")) return Tags.SYSTEM_CUT_OFF_FROM_HYPER.equals(a[0]);
            throw new AssertionError(n);
        });
        var hyper = stub(LocationAPI.class, (n, a) -> switch (n) {
            case "isHyperspace" -> true;
            case "getPlanets", "getOrbitalStations" -> List.of();
            case "getEntities" -> List.of(target);
            default -> throw new AssertionError(n);
        });
        var sector = stub(SectorAPI.class, (n, a) -> n.equals("getStarSystems") ? List.of(hidden) : hyper);
        var fleet = stub(CampaignFleetAPI.class, (n, a) -> switch (n) {
            case "getContainingLocation", "addFloatingText" -> null;
            case "addAssignment" -> {
                assert a[1] == target && (float)a[2] == 180f;
                orders[0]++;
                yield null;
            }
            default -> throw new AssertionError(n);
        });
        var armada = stub(data.scripts.world.armada.api.CampaignArmadaAPI.class, (n, a) -> fleet);
        new data.scripts.world.armada.CampaignArmadaWaypointController(sector, armada, 1, 6).run();
        assert orders[0] == 1;
    }

    public static void main(String[] args) {
        var oasis = stub(com.fs.starfarer.api.combat.ShipAPI.class, (n, a) ->
                stub(com.fs.starfarer.api.combat.ShipHullSpecAPI.class, (key, params) -> "nom_oasis"));
        new data.hullmods.TheNomadsBiosphere().applyEffectsAfterShipCreation(oasis, "biosphere");
        new data.scripts.plugins.TheNomadsRoadrunnerEngineFXPlugin();
        testScan();
        testRoute();
        testFacilities();
        testSale();
        testRestock();
        var fresh = new ColonyTest();
        TheNomadsNur.configureColony(fresh.market);
        fresh.verify();
        var current = new ColonyTest();
        current.conditions.add(Conditions.POPULATION_6);
        current.industries.addAll(Set.of(Industries.POPULATION, Industries.SPACEPORT,
                Industries.MILITARYBASE, Industries.HEAVYINDUSTRY, Industries.ORBITALSTATION));
        current.subs.add(Submarkets.SUBMARKET_STORAGE);
        TheNomadsNur.repairLegacyColony(current.sector);
        assert current.industries.size() == 8 && fresh.industries.containsAll(current.industries);
        assert !current.industries.contains(NurFacility.BIOSPHERE);
        assert current.subs.equals(Set.of(Submarkets.SUBMARKET_STORAGE));
        assert current.tariff.getModifiedValue() == 0f;
        current.industries.remove(NurFacility.FRONTIER);
        TheNomadsNur.repairLegacyColony(current.sector);
        assert !current.industries.contains(NurFacility.FRONTIER) && current.reapplied == 2;
        var old = new ColonyTest();
        old.conditions.add(Conditions.POPULATION_5);
        old.subs.add(Submarkets.SUBMARKET_STORAGE);
        old.player = true;
        TheNomadsNur.repairLegacyColony(old.sector);
        old.player = false;
        old.faction = "pirates";
        TheNomadsNur.repairLegacyColony(old.sector);
        old.faction = "nomads";
        old.industries.add(Industries.MINING);
        TheNomadsNur.repairLegacyColony(old.sector);
        assert old.industries.equals(Set.of(Industries.MINING)) && old.reapplied == 0;
        old.industries.clear();
        TheNomadsNur.repairLegacyColony(old.sector);
        TheNomadsNur.repairLegacyColony(old.sector);
        old.verify();
        assert old.reapplied == 2;
        System.out.println("Colony tests passed");
    }
}
