package controller.globe;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import controller.globe.input.MouseLookController;
import controller.globe.math.Vector3;
import controller.globe.models.Billboard;
import controller.globe.models.Line3D;
import controller.globe.models.Particles;
import controller.globe.sensor.SensorRegistry;
import controller.globe.sensor.SensorView;
import controller.globe.track.TrackRegistry;

/**
 * Input/simulation on Swing's EDT; one worker owns rendering and a
 * reusable pair of frame buffers.
 */
@SuppressWarnings("serial")
public class RenderingPanel extends JPanel {
    
    //========
    // Fields
    //========
    
    private final Camera camera = new Camera();
    private final PerspectiveRenderer renderer = new PerspectiveRenderer(960, 640);
    private final List<Entity> entities = new ArrayList<>();
    private final List<Entity> markers = new ArrayList<>();
    private final MouseLookController input;
    private final Timer timer;
    private ExecutorService worker;
    private EntityHits visibleHits = new EntityHits();
    private EntityHits spareHits = new EntityHits();
    private Point pointer;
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
    private final TrackRegistry tracks = new TrackRegistry();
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

        MouseAdapter hover = new MouseAdapter() {
            @Override public void mouseMoved(MouseEvent event) { pointer = event.getPoint(); }
            @Override public void mousePressed(MouseEvent event) { pointer = null; }
            @Override public void mouseExited(MouseEvent event) { pointer = null; }
        };
        addMouseListener(hover);
        addMouseMotionListener(hover);
        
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
        
        if (pointer != null) {
            Entity hovered = visibleHits.pick(pointer.x, pointer.y, getWidth(), getHeight(), 4);
            if (hovered != null) drawEntityInfo(g, hovered);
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
        entities.add(marker);
        return marker;
    }

    private void drawEntityInfo(Graphics2D graphics, Entity entity) {
        List<String> rows = new ArrayList<>();
        boolean named = entity.name != null && !entity.name.isBlank();
        String fallback = (entity.model instanceof Line3D) ? "Line" : "Entity";
        rows.add((named) ? entity.name : fallback);

        if (entity.properties != null) {
            entity.properties.forEach((key, value) -> rows.add(key + "  " + value));
        }

        graphics.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        var metrics = graphics.getFontMetrics();
        int rowHeight = metrics.getHeight();
        int widest = rows.stream().mapToInt(metrics::stringWidth).max().orElse(0);
        int w = Math.min(getWidth(), widest + 24);
        int h = Math.min(getHeight(), rows.size() * rowHeight + 16);

        int x = pointer.x + 15;
        int y = pointer.y + 18;
        if (x + w > getWidth()) x = Math.max(0, pointer.x - w - 12);
        if (y + h > getHeight()) y = Math.max(0, pointer.y - h - 12);

        graphics.setColor(new Color(12, 20, 32, 235));
        graphics.fillRoundRect(x, y, w, h, 12, 12);
        graphics.clipRect(x, y, w, h);

        int baseline = y + 8 + metrics.getAscent();
        graphics.setColor(new Color(121, 218, 255));
        for (String row : rows) {
            graphics.drawString(row, x + 12, baseline);
            graphics.setColor(Color.WHITE);
            baseline += rowHeight;
        }
    }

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
            if (live.properties != null) copy.properties.putAll(live.properties);
            frame.add(copy);
        }

        frame.addAll(sensorLines);
        sensors.appendTo(frame, scene);
        tracks.appendTo(frame);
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
        EntityHits nextHits = spareHits;

        
        worker.execute(() -> {
            try {
                renderer.setLightingEnabled(frameLighting);
                renderer.render(snapshot, scene, next, viewportWidth, viewportHeight, true, false, nextHits);
                
                SwingUtilities.invokeLater(() -> {
                    if (requestedGeneration == generation) {
                        spare = front;
                        front = next;
                        // publish the image and its hit map together on the event thread
                        spareHits = visibleHits;
                        visibleHits = nextHits;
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
    public List<Entity> getMarkers() { return List.copyOf(markers); }
    public TrackRegistry getTracks() { return tracks; }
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
