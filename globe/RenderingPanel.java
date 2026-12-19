package globe;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import javax.swing.SwingUtilities;

import e3D.Scene;
import e3D.entity.Entity;
import e3D.math.Vector3;
import e3D.rendering.PerspectiveRenderer;
import e3D.rendering.models.Billboard;
import e3D.rendering.models.Particles;
import e3D.swing.RenderPanel;
import globe.sensor.SensorRegistry;
import globe.sensor.SensorView;
import globe.track.TrackRegistry;

/** Globe navigation, simulation and scene assembly for the Swing viewer. */
@SuppressWarnings("serial")
public class RenderingPanel extends RenderPanel {

    //========
    // Fields
    //========

    private final GlobeCamera camera = new GlobeCamera();
    private final List<Entity> entities = new ArrayList<>();
    private final List<Entity> markers = new ArrayList<>();
    private final MouseLookController input;
    private boolean showHelp = true;
    private Scene.Sky starfield;
    private BufferedImage globeTexture;
    private BufferedImage moonTexture;
    private GlobeScene scene;
    private final SensorRegistry sensors = new SensorRegistry();
    private final TrackRegistry tracks = new TrackRegistry();
    private List<Entity> sensorLines = List.of();
    private FocusTarget focusTarget;

    //==============
    // Constructors
    //==============

    public RenderingPanel(int width, int height) {
        super(width, height, createRenderer());
        setAnimationFps(10);

        input = new MouseLookController(this, camera, () -> {
            showHelp = !showHelp;
            repaint();
        }, () -> {
            Window w = SwingUtilities.getWindowAncestor(this);
            if (w != null) w.dispose();
        });
        input.attach();

        setup();
    }

    //===========
    // Overrides
    //===========

    @Override
    public void addNotify() {
        super.addNotify();
        SwingUtilities.invokeLater(this::requestFocusInWindow);
    }

    @Override
    protected void clearInput() { input.clear(); }

    @Override
    protected boolean hasMovementInput() { return input.hasMovementInput(); }

    @Override
    protected Scene snapshotScene() {
        camera.setViewport(getHeight(), getFieldOfView());
        if (!isAnimationEnabled()) camera.trackCenter(focusTarget.getFocusPosition());
        return scene.frame(camera.snapshot(), snapshotEntities());
    }

    @Override
    public void advanceSimulation(double seconds) {
        camera.setViewport(getHeight(), getFieldOfView());
        scene.advance(seconds);
        camera.trackCenter(focusTarget.getFocusPosition());
    }

    @Override
    protected void advanceCamera(double seconds) {
        camera.setViewport(getHeight(), getFieldOfView());
        input.update(seconds);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();

        if (camera.isFree() || camera.isSurfaceView()) {
            g.setColor(Color.WHITE);
            g.drawLine(getWidth() / 2 - 6, getHeight() / 2, getWidth() / 2 + 6, getHeight() / 2);
            g.drawLine(getWidth() / 2, getHeight() / 2 - 6, getWidth() / 2, getHeight() / 2 + 6);
        }

        g.dispose();
    }

    //=========
    // Methods
    //=========

    public void setup() {
        String focusedName = (focusTarget != null) ? focusTarget.getName() : "Earth";
        boolean orbitEnabled = scene == null || scene.isOrbitEnabled();
        GlobeEntity previousEarth = (scene == null) ? null : scene.getEarth().getEntity();
        entities.clear();
        clearFrame();

        BufferedImage image = (globeTexture != null) ? globeTexture : Test3DWindow.world;
        scene = new GlobeScene(image, (moonTexture != null) ? moonTexture : Test3DWindow.moon);
        scene.setBackground(starfield);
        scene.setOrbitEnabled(orbitEnabled);
        setSceneAnimation(scene.getAnimation());
        if (previousEarth != null) scene.getEarth().getEntity().copyMapSettings(previousEarth);

        for (CelestialBody body : scene.getBodies()) {
            entities.add(body.getEntity());
        }

        entities.addAll(markers);
        focusBody(("Moon".equals(focusedName)) ? "Moon" : "Earth");
        repaint();
    }

    public void focusBody(String name) {
        focusOn(scene.findBody(name));
    }

    /**
     * Public extension point for a future spacecraft target. Call on the EDT.
     */
    public void focusOn(FocusTarget target) {
        camera.focusOn(target);
        focusTarget = target;
        input.clear();
        invalidateFrame();
    }

    /**
     * Add/modify entities only from the EDT; geometry is immutable while a
     * frame is rendering.
     */
    public void addEntity(Entity entity) {
        entities.add(entity);
        requestRender();
    }

    public Entity addDot(String name, Vector3 position, Particles.Shape shape, int size, Color color) {
        Particles dot = Particles.dot(shape, size, color);
        return addMarker(name, position, dot);
    }

    public Entity addBillboard(String name, Vector3 position, int width, int height, Color color) {
        return addMarker(name, position, new Billboard(width, height, color));
    }
    public Entity addBillboard(String name, Vector3 position, int width, int height, BufferedImage image) {
        return addMarker(name, position, new Billboard(width, height, image));
    }

    public boolean removeMarker(Entity marker) {
        if (!markers.remove(marker)) return false;
        requestRender();
        return entities.remove(marker);
    }

    //==================
    // Internal Methods
    //==================

    private Entity addMarker(String name, Vector3 position, Particles model) {
        boolean valid = Float.isFinite(position.x) && Float.isFinite(position.y) && Float.isFinite(position.z);
        if (!valid) throw new IllegalArgumentException("Enter finite world coordinates");

        Entity marker = new Entity(name, model);
        marker.position.set(position.x, position.y, position.z);
        markers.add(marker);
        addEntity(marker);
        return marker;
    }

    List<Entity> snapshotEntities() {
        List<Entity> frame = new ArrayList<>();

        for (Entity live : entities) {
            if (live.getParent() == null) frame.add(live.snapshot());
        }

        frame.addAll(sensorLines);
        sensors.appendTo(frame, scene);
        tracks.appendTo(frame);
        return frame;
    }

    //=========
    // Getters
    //=========

    public GlobeScene getScene() { return scene; }
    public FocusTarget getFocusTarget() { return focusTarget; }
    public List<Entity> getMarkers() { return List.copyOf(markers); }
    public TrackRegistry getTracks() { return tracks; }
    public SensorRegistry getSensors() { return sensors; }
    public GlobeCamera getCamera() { return camera; }
    public MouseLookController getInputController() { return input; }

    //=========
    // Setters
    //=========

    public void setStarfield(Scene.Sky sky) {
        starfield = sky;
        scene.setBackground(sky);
        invalidateFrame();
    }

    public void setGlobeTexture(BufferedImage texture) {
        globeTexture = texture;
        scene.getEarth().setTexture(texture);
        invalidateFrame();
    }

    public void setMoonTexture(BufferedImage texture) {
        moonTexture = texture;
        scene.getMoon().setTexture(texture);
        invalidateFrame();
    }

    public void setSensor(SensorView sensor) {
        sensorLines = (sensor == null) ? List.of() : sensor.buildEntities();
        requestRender();
    }

    //=======================
    // Static Helper Methods
    //=======================

    private static PerspectiveRenderer createRenderer() {
        PerspectiveRenderer renderer = new PerspectiveRenderer(960, 640, new CountryBorders());
        renderer.setBackgroundCaching(true);
        return renderer;
    }

}
