package controller.globe;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import controller.globe.input.MouseLookController;
import controller.globe.sensor.SensorRegistry;
import controller.globe.sensor.SensorView;

/**
 * Input/simulation on Swing's EDT; one worker owns rendering and a
 * reusable pair of framebuffers.
 */
@SuppressWarnings("serial")
public class RenderingPanel extends JPanel {
    
    //========
    // Fields
    //========
    
    private final Camera camera = new Camera();
    private final PerspectiveRenderer renderer = new PerspectiveRenderer(960, 640);
    private final List<Entity> entities = new ArrayList<>();
    private final MouseLookController input;
    private final Timer timer;
    private ExecutorService worker;
    private BufferedImage front;
    private BufferedImage spare;
    private boolean lightingEnabled = true;
    private boolean busy;
    private boolean showHelp = true;
    private long previousTime;
    private long generation;
    private String error;
    private BufferedImage globeTexture;
    private BufferedImage moonTexture;
    private GlobeScene scene;
    private final SensorRegistry sensors = new SensorRegistry();
    private List<Entity> sensorLines = List.of();
    private FocusTarget focusTarget;
    
    //==============
    // Constructors
    //==============
    
    public RenderingPanel(int width, int height) {
        setPreferredSize(new Dimension(width, height));
        setBackground(Color.BLACK);
        renderer.setEarthCaching(true);
        input = new MouseLookController(this, camera, () -> {
            showHelp = !showHelp;
            repaint();
        }, () -> {
            Window w = SwingUtilities.getWindowAncestor(this);
            if (w != null) w.dispose();
        });
        input.attach();
        timer = new Timer(16, e -> tick());
        timer.setCoalesce(true);
        setup();
    }
    
    //===========
    // Overrides
    //===========
    
    @Override
    public void addNotify() {
        super.addNotify();
        worker = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "globe-software-renderer");
            t.setDaemon(true);
            
            return t;
        });
        previousTime = System.nanoTime();
        timer.start();
        SwingUtilities.invokeLater(this::requestFocusInWindow);
    }
    
    @Override
    public void removeNotify() {
        timer.stop();
        input.clear();
        generation++;
        if (worker != null) worker.shutdownNow();
        
        super.removeNotify();
    }
    
    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        if (front != null) g.drawImage(front, 0, 0, getWidth(), getHeight(), null);
        
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        
        if (camera.isFree() || camera.isSurfaceView()) {
            g.setColor(Color.WHITE);
            g.drawLine(getWidth() / 2 - 6, getHeight() / 2, getWidth() / 2 + 6, getHeight() / 2);
            g.drawLine(getWidth() / 2, getHeight() / 2 - 6, getWidth() / 2, getHeight() / 2 + 6);
        }
        
        if (error != null) {
            g.setColor(Color.RED);
            g.drawString(error, 28, 115);
        }
        
        g.dispose();
    }
    
    //=========
    // Methods
    //=========
    
    public void setup() {
        String focusedName = (focusTarget != null) ? focusTarget.getName() : "Earth";
        boolean orbitEnabled = scene == null || scene.isOrbitEnabled();
        Entity previousEarth = (scene == null) ? null : scene.getEarth().getEntity();
        entities.clear();
        generation++;
        error = null;
        
        BufferedImage image = (globeTexture != null) ? globeTexture : Test3DWindow.world;
        scene = new GlobeScene(image, (moonTexture != null) ? moonTexture : Test3DWindow.moon);
        scene.setOrbitEnabled(orbitEnabled);
        if (previousEarth != null) scene.getEarth().getEntity().copyMapSettings(previousEarth);
        
        for (CelestialBody body : scene.getBodies()) {
            entities.add(body.getEntity());
        }
        
        focusBody(("Moon".equals(focusedName)) ? "Moon" : "Earth");
        repaint();
    }
    
    public void focusBody(String name) {
        focusOn(scene.findBody(name));
    }
    
    /**
     * Public extension point for a future spacecraft target. Call on the
     * EDT.
     */
    public void focusOn(FocusTarget target) {
        camera.focusOn(target);
        focusTarget = target;
        input.clear();
        generation++;
        repaint();
    }
    
    /**
     * Simulation and target sampling precede input and the render
     * snapshot, all on the EDT.
     */
    public void advanceSimulation(double seconds) {
        scene.advance(seconds);
        camera.trackCenter(focusTarget.getFocusPosition());
        input.update(seconds);
    }
    
    /**
     * Add/modify entities only from the EDT; geometry is immutable while a
     * frame is rendering.
     */
    public void addEntity(Entity entity) {
        entities.add(entity);
    }
    
    //==================
    // Internal Methods
    //==================
    
    private void tick() {
        long now = System.nanoTime();
        double seconds = (now - previousTime) / 1e9;
        previousTime = now;
        camera.setViewport(getHeight(), renderer.getFOV());
        advanceSimulation(seconds);
        if (!busy && error == null && getWidth() > 0 && getHeight() > 0) {
            requestFrame();
        }
    }
    
    List<Entity> snapshotEntities() {
        List<Entity> frame = new ArrayList<>();
        
        for (Entity live : entities) {
            Entity copy = new Entity(live.name, live.model);
            copy.position.set(live.position);
            copy.rotation.set(live.rotation);
            copy.scale.set(live.scale);
            copy.hidden = live.hidden;
            copy.copyMapSettings(live);
            frame.add(copy);
        }

        frame.addAll(sensorLines);
        sensors.appendTo(frame, scene);
        return frame;
    }

    private void requestFrame() {
        // bound CPU work on large/HiDPI windows, while preserving the window's aspect ratio.
        double scale = Math.min(1, Math.sqrt(960.0 * 640 / (getWidth() * (double) getHeight())));
        int width = Math.max(1, (int) (getWidth() * scale)), height = Math.max(1, (int) (getHeight() * scale));
        
        BufferedImage target = spare;
        if (target == null || target.getWidth() != width || target.getHeight() != height) {
            target = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        }
        
        spare = null;
        busy = true;
        
        final BufferedImage next = target;
        Camera snapshot = camera.snapshot();
        List<Entity> scene = snapshotEntities();

        int viewportWidth = getWidth(), viewportHeight = getHeight();
        long requestedGeneration = generation;
        boolean frameLighting = lightingEnabled;

        
        worker.execute(() -> {
            try {
                renderer.setLightingEnabled(frameLighting);
                renderer.render(snapshot, scene, next, viewportWidth, viewportHeight, true, false);
                
                SwingUtilities.invokeLater(() -> {
                    if (requestedGeneration == generation) {
                        spare = front;
                        front = next;
                    }
                    else spare = next;
                    
                    busy = false;
                    repaint();
                });
            }
            catch (RuntimeException failure) {
                failure.printStackTrace();
                SwingUtilities.invokeLater(() -> {
                    error = "Render failed: " + failure.getMessage();
                    busy = false;
                    repaint();
                });
            }
        });
    }
    
    //=========
    // Getters
    //=========
    
    public boolean isLightingEnabled() { return lightingEnabled; }
    public GlobeScene getScene() { return scene; }
    public FocusTarget getFocusTarget() { return focusTarget; }
    public SensorRegistry getSensors() { return sensors; }
    public Camera getCamera() { return camera; }
    public MouseLookController getInputController() { return input; }
    
    //=========
    // Setters
    //=========
    
    public void setLightingEnabled(boolean enabled) {
        if (lightingEnabled == enabled) return;

        // discard any frame still rendering with the previous lighting setting
        lightingEnabled = enabled;
        generation++;
    }

    public void setGlobeTexture(BufferedImage texture) {
        globeTexture = texture;
        scene.getEarth().setTexture(texture);
        generation++;
        repaint();
    }
    
    public void setMoonTexture(BufferedImage texture) {
        moonTexture = texture;
        scene.getMoon().setTexture(texture);
        generation++;
        repaint();
    }
    
    public void setSensor(SensorView sensor) {
        sensorLines = (sensor == null) ? List.of() : sensor.buildEntities();
    }
    
}
