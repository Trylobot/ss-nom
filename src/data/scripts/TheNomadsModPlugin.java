package data.scripts;

import com.fs.starfarer.api.BaseModPlugin;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.SectorAPI;
import data.scripts.world.systems.TheNomadsNur;
import data.scripts.world.systems.NurMarketListener;
import org.dark.shaders.light.LightData;
import org.dark.shaders.util.ShaderLib;
import org.dark.shaders.util.TextureData;

public class TheNomadsModPlugin extends BaseModPlugin {


    @Override
    public void onApplicationLoad() {
        if (Global.getSettings().getModManager().isModEnabled("shaderLib")) {
            ShaderLib.init();
            LightData.readLightDataCSV("data/lights/nom_light_data.csv");
            TextureData.readTextureDataCSV("data/lights/nom_texture_data.csv");
        }
    }

    @Override
    public void onNewGame() {
        SectorAPI sector = Global.getSector();
        new TheNomadsNur().generate(sector);
    }

    @Override
    public void onGameLoad(boolean newGame) {
        NomadAchievements.onLoad();
        Global.getSector().getListenerManager().addListener(new NurMarketListener(), true);
        if (!newGame) TheNomadsNur.repairLegacyColony(Global.getSector());
    }
}
