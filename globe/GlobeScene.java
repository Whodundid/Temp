package globe;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.List;

import e3D.Scene;
import e3D.SceneAnimation;
import e3D.entity.Entity;
import e3D.rendering.camera.Camera;
import e3D.rendering.models.MeshIndex;
import e3D.math.Vector3;
import globe.util.TextureLoader;

/** Deliberately compact Earth/Moon demonstration, without physical scale or gravity simulation. */
public final class GlobeScene {

    //===============
    // Static Fields
    //===============

    public static final float EARTH_RADIUS = 10;
    public static final float MOON_RADIUS = 3.2f;
    public static final float MOON_ORBIT_RADIUS = 26;
    public static final double MOON_ORBIT_PERIOD_SECONDS = 120;

    //========
    // Fields
    //========

    private Scene.Sky background;
    private final CelestialBody earth;
    private final CelestialBody moon;
    private final List<CelestialBody> bodies;
    private double phase = -Math.PI / 4;
    private final SceneAnimation orbit = new SceneAnimation(true);

    //==============
    // Constructors
    //==============

    public GlobeScene(BufferedImage earthTexture, BufferedImage moonTexture) {
        earth = new CelestialBody(
            "Earth",
            EARTH_RADIUS,
            new Vector3(),
            (earthTexture != null) ? earthTexture : TextureLoader.fallback(),
            MeshIndex.Type.OCTREE
        );
        moon = new CelestialBody(
            "Moon",
            MOON_RADIUS,
            new Vector3(),
            (moonTexture != null) ? moonTexture : TextureLoader.moonFallback()
        );
        earth.getEntity().countryBorders = true;
        bodies = List.of(earth, moon);
        updateMoonPosition();
    }

    //=========
    // Methods
    //=========

    void setBackground(Scene.Sky value) { background = value; }

    Scene frame(Camera camera, List<? extends Entity> entities) {
        Vector3 center = earth.getFocusPosition();
        var sky = new EarthAtmosphere(center.x, center.y, center.z, EARTH_RADIUS, background);
        GlobeEntity body = earth.getEntity();
        boolean layerVisible = body.getLayer() == null || body.getLayer().isVisible();
        boolean visible = layerVisible && !body.hidden && body.model != null && body.model.visible;

        return new Scene(camera, entities, Color.BLACK, new SceneAnimation(), (visible) ? sky : background);
    }

    public CelestialBody findBody(String name) {
        return bodies.stream().filter(body -> body.getName().equals(name)).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Unknown body: " + name));
    }

    public void advance(double seconds) {
        if (!Double.isFinite(seconds) || seconds < 0) {
            throw new IllegalArgumentException("Finite nonnegative time required");
        }
        
        if (orbit.isActive()) {
            phase = Math.IEEEremainder(phase + 2 * Math.PI * (seconds % MOON_ORBIT_PERIOD_SECONDS) / MOON_ORBIT_PERIOD_SECONDS, 2 * Math.PI);
        }

        updateMoonPosition();
    }

    //==================
    // Internal Methods
    //==================

    private void updateMoonPosition() {
        float x = (float) (MOON_ORBIT_RADIUS * Math.cos(phase));
        float y = 0.0f;
        float z = (float) (MOON_ORBIT_RADIUS * Math.sin(phase));
        Vector3 offset = new Vector3(x, y, z);
        moon.setPosition(earth.getFocusPosition().add(offset));
    }

    //=========
    // Getters
    //=========

    public List<CelestialBody> getBodies() { return bodies; }
    public CelestialBody getEarth() { return earth; }
    public CelestialBody getMoon() { return moon; }
    SceneAnimation getAnimation() { return orbit; }
    public boolean isOrbitEnabled() { return orbit.isActive(); }

    //=========
    // Setters
    //=========

    public void setOrbitEnabled(boolean enabled) { orbit.setActive(enabled); }

}
