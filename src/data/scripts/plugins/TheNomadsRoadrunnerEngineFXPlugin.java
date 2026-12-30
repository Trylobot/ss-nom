package data.scripts.plugins;

import com.fs.starfarer.api.AnimationAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEnginePlugin;
import com.fs.starfarer.api.combat.EveryFrameCombatPlugin;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipEngineControllerAPI;
import com.fs.starfarer.api.combat.ViewportAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.Global;
import data.scripts.NomadAchievements;
import org.magiclib.plugins.MagicTrailPlugin;
import org.lwjgl.util.vector.Vector2f;
import java.awt.Color;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map.Entry;

public class TheNomadsRoadrunnerEngineFXPlugin implements CombatEnginePlugin, EveryFrameCombatPlugin {
    private CombatEngineAPI engine;
    private HashMap<ShipAPI, EngineFX> tracker = new HashMap<>();
    private float accumulator = 0.0f;
    private static final float MIN_EXPENSIVE_UPDATE_DELAY_SEC = 1.0f;

    private static final class Wake {
        private static final Color GOLD = new Color(255, 198, 103);
        private final HashMap<ShipEngineControllerAPI.ShipEngineAPI, Float> trails = new HashMap<>();
        private float elapsed;

        void advance(ShipAPI ship, float amount) {
            elapsed += amount;
            if (elapsed < 0.04f) return;
            elapsed = 0;
            if (ship.getVelocity().lengthSquared() < 6400f || ship.isPhased()) {
                trails.clear();
                return;
            }
            for (var nozzle : ship.getEngineController().getShipEngines()) {
                if (nozzle.getEngineSlot() == null || nozzle.getEngineSlot().getWidth() < 30f) continue;
                if (nozzle.isDisabled() || !nozzle.isActive()) {
                    trails.remove(nozzle);
                    continue;
                }
                float id = trails.computeIfAbsent(nozzle, key -> MagicTrailPlugin.getUniqueID());
                MagicTrailPlugin.addTrailMemberSimple(ship, id,
                        Global.getSettings().getSprite("fx", "base_trail_smooth"),
                        new Vector2f(nozzle.getLocation()), 28f, ship.getFacing() + nozzle.getEngineSlot().getAngle(),
                        16f, 2f, GOLD, 0.45f, 0.02f, 0.08f, 0.32f, true);
            }
        }
    }

    private static final float ENGINE_MIN_FPS__FRAME_DELAY = 1f / 10f;
    private static final float ENGINE_MAX_FPS__FRAME_DELAY = 1f / 100f;
    private static final float SPEED_DETECT_MIN = 10f;
    private static final float SPEED_DETECT_MAX = 230f;

    public class EngineFX {
        ShipAPI ship;
        ShipEngineControllerAPI ship_engine;
        AnimationAPI ship_engine_anim;
        float accumulator = 0.0f;
        private final Wake wake = NomadAchievements.enabled() ? new Wake() : null;

        public EngineFX(ShipAPI ship, ShipEngineControllerAPI engine, AnimationAPI engine_anim) {
            this.ship = ship;
            this.ship_engine = engine;
            this.ship_engine_anim = engine_anim;
        }

        public void advance(float amount) {
            if (wake != null) wake.advance(ship, amount);
            accumulator += amount;
            float frame_delay = ENGINE_MIN_FPS__FRAME_DELAY;
            if (ship_engine.isAccelerating()) {
                float speed = ship.getVelocity().length();
                float pct = 0f;
                if (speed >= SPEED_DETECT_MIN && speed <= SPEED_DETECT_MAX)
                    pct = (speed - SPEED_DETECT_MIN) / SPEED_DETECT_MAX;
                else if (speed >= SPEED_DETECT_MIN)
                    pct = 1f;
                frame_delay = ENGINE_MAX_FPS__FRAME_DELAY + ((1 - pct) * (ENGINE_MIN_FPS__FRAME_DELAY - ENGINE_MAX_FPS__FRAME_DELAY));
            }
            if (accumulator >= frame_delay) {
                accumulator -= frame_delay;
                next_frame();
            }
        }

        public void next_frame() {
            int f = ship_engine_anim.getFrame() + 1;
            if (f >= ship_engine_anim.getNumFrames())
                f = 0;
            ship_engine_anim.setFrame(f);
        }
    }

    @Override
    public void init(CombatEngineAPI engine) {
        this.engine = engine;
        tracker.clear();
    }

    @Override
    public void advance(float amount, List events) {
        if (engine == null || engine.isPaused())
            return;
        accumulator += amount;
        if (accumulator < MIN_EXPENSIVE_UPDATE_DELAY_SEC) {
            do_cheap_update(amount);
        } else {
            accumulator -= MIN_EXPENSIVE_UPDATE_DELAY_SEC;
            do_expensive_update();
            do_cheap_update(amount);
        }
    }

    public void do_expensive_update() {
        if (engine == null || engine.isPaused())
            return;

        for (Iterator<ShipAPI> s = engine.getShips().iterator(); s.hasNext(); ) {
            ShipAPI ship = s.next();
            if (tracker.containsKey(ship))
                continue;
            if (ship == null || ship.isHulk() || !"nom_roadrunner".equals(ship.getHullSpec().getHullId()))
                continue;
            WeaponAPI engine_fx = get_weapon_by_slot_name(ship, "engine_fx");
            if (engine_fx == null)
                continue;
            AnimationAPI anim = engine_fx.getAnimation();
            if (anim == null)
                continue;
            tracker.put(ship, new EngineFX(ship, ship.getEngineController(), anim));
        }
    }

    public void do_cheap_update(float amount) {
        for (Iterator<Entry<ShipAPI, EngineFX>> e = tracker.entrySet().iterator(); e.hasNext(); ) {
            Entry<ShipAPI, EngineFX> entry = e.next();
            ShipAPI ship = entry.getKey();
            if (ship.isHulk() || !engine.isEntityInPlay(ship)) {
                e.remove();
                continue;
            }
            EngineFX fx = entry.getValue();
            fx.advance(amount);
        }
    }

    public WeaponAPI get_weapon_by_slot_name(ShipAPI ship, String slot_name) {
        for (Iterator<WeaponAPI> w = ship.getAllWeapons().iterator(); w.hasNext(); ) {
            WeaponAPI weapon = w.next();
            if (slot_name.equals(weapon.getSlot().getId())) {
                return weapon;
            }
        }
        return null;
    }

    @Override
    public void processInputPreCoreControls(float amount, List<InputEventAPI> events) {
        // No input processing needed currently, so leave empty
    }

    @Override
    public void renderInWorldCoords(ViewportAPI vapi) {
        // Implement rendering in world coordinates if needed
    }

    @Override
    public void renderInUICoords(ViewportAPI vapi) {
        // Implement rendering in UI coordinates if needed
    }
}
