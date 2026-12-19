package globe;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;

import e3D.entity.Entity;
import e3D.math.Vector3;
import e3D.rendering.PanoramicSky;
import e3D.rendering.PerspectiveRenderer;
import e3D.rendering.models.Model;
import e3D.rendering.models.Particles;
import globe.track.PositionCovariance;
import globe.sensor.SensorRegistry;
import globe.track.TrackRegistry;
import globe.util.TextureLoader;

/** Standalone entry point, also callable by the surrounding launcher with new Test3DWindow(). */
@SuppressWarnings("serial")
public class Test3DWindow extends JFrame {

    //===============
    // Static Fields
    //===============

    // Kept for existing scene experiments; large textures are never decoded at full resolution.
    public static BufferedImage world;
    public static BufferedImage worldBig;
    public static BufferedImage stars;
    public static BufferedImage moon;
    public static BufferedImage sun;
    public static BufferedImage mercury;
    public static BufferedImage venus;
    public static BufferedImage mars;
    public static BufferedImage jupiter;
    public static BufferedImage saturn;
    public static BufferedImage uranus;
    public static BufferedImage neptune;

    //========
    // Fields
    //========

    private RenderingPanel drawPanel;
    private GlobeSettingsDialog settingsDialog;
    private SensorDialog sensorDialog;
    private MarkerDialog markerDialog;

    //==============
    // Constructors
    //==============

    public Test3DWindow() {
        super("Test3DWindow | JDK-only globe");
        if (SwingUtilities.isEventDispatchThread()) initialize();
        else
            try {
                SwingUtilities.invokeAndWait(this::initialize);
            } catch (Exception e) {
                throw new IllegalStateException("Cannot open globe window", e);
            }
    }

    //==================
    // Internal Methods
    //==================

    private void initialize() {
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout());
        drawPanel = new RenderingPanel(1180, 760);

        JPanel toolbar = new JPanel();
        JComboBox<String> focus = new JComboBox<>(new String[] { "Earth", "Moon" });
        focus.setToolTipText("Choose the body the camera follows");
        focus.addActionListener(e -> {
            drawPanel.focusBody((String) focus.getSelectedItem());
            drawPanel.requestFocusInWindow();
        });

        JCheckBox orbit = new JCheckBox("Orbit Moon", drawPanel.getScene().isOrbitEnabled());
        orbit.setToolTipText("Keeps the scene updating even when continuous rendering is off");
        orbit.addActionListener(e -> {
            drawPanel.getScene().setOrbitEnabled(orbit.isSelected());
            drawPanel.requestFocusInWindow();
        });

        JButton home = new JButton("Home");
        home.addActionListener(e -> {
            drawPanel.getCamera().home();
            drawPanel.getInputController().clear();
            drawPanel.requestRender();
            drawPanel.requestFocusInWindow();
        });

        JButton mode = new JButton("Free camera (F)");
        mode.addActionListener(e -> {
            drawPanel.getCamera().toggleFree();
            drawPanel.getInputController().clear();
            drawPanel.requestRender();
            drawPanel.requestFocusInWindow();
        });

        Entity example = createCloudExample();
        drawPanel.addEntity(example);

        JCheckBox cloud = new JCheckBox("Cloud");
        cloud.setToolTipText("Show a sample track, Gaussian particles and its two-sigma ellipsoid");
        cloud.addActionListener(e -> {
            example.hidden = !cloud.isSelected();
            drawPanel.requestRender();
            drawPanel.requestFocusInWindow();
        });

        JButton rebuild = new JButton("Rebuild scene");
        rebuild.addActionListener(e -> {
            drawPanel.setup();
            drawPanel.addEntity(example);
            drawPanel.requestFocusInWindow();
        });
        toolbar.add(new JLabel("Focus:"));
        toolbar.add(focus);
        toolbar.add(orbit);

        JButton settings = new JButton("Settings");
        settings.addActionListener(e -> {
            if (settingsDialog == null || !settingsDialog.isDisplayable()) {
                settingsDialog = new GlobeSettingsDialog(this);
            }

            settingsDialog.setVisible(true);
            settingsDialog.toFront();
        });

        toolbar.add(settings);
        toolbar.add(home);
        toolbar.add(mode);

        toolbar.add(rebuild);

        JButton sensors = new JButton("Sensors");
        sensors.addActionListener(e -> {
            if (sensorDialog == null || !sensorDialog.isDisplayable()) {
                sensorDialog = new SensorDialog(this, focus);
            }

            sensorDialog.setVisible(true);
            sensorDialog.toFront();
        });
        toolbar.add(sensors);
        JButton markers = new JButton("Markers");
        markers.addActionListener(e -> {
            if (markerDialog == null || !markerDialog.isDisplayable()) {
                markerDialog = new MarkerDialog(this);
            }

            markerDialog.setVisible(true);
            markerDialog.toFront();
        });
        toolbar.add(markers);
        toolbar.add(cloud);

        add(toolbar, BorderLayout.NORTH);
        add(drawPanel, BorderLayout.CENTER);
        setMinimumSize(new Dimension(680, 500));
        pack();
        setLocationByPlatform(true);
        setVisible(true);
        // decode and copy the panorama off the event thread
        new SwingWorker<PanoramicSky, Void>() {

            //===========
            // Overrides
            //===========

            @Override
            protected PanoramicSky doInBackground() throws IOException {
                return TextureLoader.starfield();
            }

            @Override
            protected void done() {
                try {
                    PanoramicSky sky = get();
                    if (sky != null && isDisplayable()) drawPanel.setStarfield(sky);
                }
                catch (Exception e) {
                    System.err.println("Starfield unavailable. " + e.getMessage());
                }
            }

        }.execute();

        // disk/image decoding never blocks the EDT; missing resources keep the generated fallback.
        new SwingWorker<BufferedImage, Void>() {
            @Override
            protected BufferedImage doInBackground() throws IOException { return TextureLoader.earth(); }

            @Override
            protected void done() {
                try {
                    BufferedImage image = get();

                    if (image != null && isDisplayable()) {
                        world = worldBig = image;
                        drawPanel.setGlobeTexture(image);
                    }
                } catch (Exception e) {
                    System.err
                        .println("Earth texture unavailable; using generated fallback: " + e.getMessage());
                }
            }
        }.execute();

        new SwingWorker<BufferedImage, Void>() {
            @Override
            protected BufferedImage doInBackground() throws IOException {
                return TextureLoader.moon();
            }

            @Override
            protected void done() {
                try {
                    BufferedImage image = get();

                    if (image != null && isDisplayable()) {
                        moon = image;
                        drawPanel.setMoonTexture(image);
                    }
                } catch (Exception e) {
                    System.err.println("Moon texture unavailable; using generated fallback: " + e.getMessage());
                }
            }
        }.execute();
    }

    private Entity createCloudExample() {
        double[][] matrix = { { 1.44, .72, 0 }, { .72, .5625, 0 }, { 0, 0, .36 } };
        PositionCovariance covariance = new PositionCovariance(matrix);
        Vector3[] samples = covariance.sample(600, new Random(42));
        Color tint = new Color(96, 220, 255, 150);

        Model group = new Model();
        group.childModels.add(Particles.dot(Particles.Shape.DIAMOND, 15, Color.ORANGE));
        group.childModels.add(new Particles(Particles.Shape.GAUSSIAN, 9, 6, tint, samples));

        group.childModels.add(covariance.ellipsoid(2, new Color(45, 200, 245, 85)));

        Entity example = new Entity("Sample track", group);
        example.property("Particles", samples.length);
        example.property("Uncertainty", "2σ");
        example.setPosition(-5, 3, 12);
        example.hidden = true;

        return example;
    }

    //=========
    // Getters
    //=========

    public TrackRegistry getTracks() { return drawPanel.getTracks(); }
    public SensorRegistry getSensors() { return drawPanel.getSensors(); }

    public RenderingPanel getRenderingPanel() { return drawPanel; }

    //================
    // Static Methods
    //================

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("--smoke-test")) {
            Path path = Path.of((args.length > 1) ? args[1] : "globe-smoke.png");
            renderSmoke(path);

            return;
        }

        SwingUtilities.invokeLater(() -> {
            Test3DWindow window = new Test3DWindow();

            if (args.length > 0 && args[0].equals("--window-smoke-test")) {
                Timer timer = new Timer(1800, e -> {
                    try {
                        RenderingPanel panel = window.drawPanel;
                        BufferedImage screenshot = new BufferedImage(
                            panel.getWidth(),
                            panel.getHeight(),
                            BufferedImage.TYPE_INT_RGB
                        );
                        var g = screenshot.createGraphics();
                        panel.paint(g);
                        g.dispose();
                        ImageIO.write(
                            screenshot,
                            "png",
                            Path.of((args.length > 1) ? args[1] : "globe-window.png").toFile()
                        );
                    } catch (IOException failure) {
                        failure.printStackTrace();
                    }
                    window.dispose();
                });
                timer.setRepeats(false);
                timer.start();
            }
        });
    }

    //=======================
    // Static Helper Methods
    //=======================

    private static void renderSmoke(Path path) throws IOException {
        BufferedImage texture = TextureLoader.earth();
        GlobeScene scene = new GlobeScene(texture, TextureLoader.moon());
        PanoramicSky starfield = TextureLoader.starfield();
        if (starfield == null) throw new IOException("Missing starfield panorama");
        scene.setBackground(starfield);
        GlobeCamera camera = new GlobeCamera();
        camera.focusOn(scene.getEarth());

        PerspectiveRenderer renderer = new PerspectiveRenderer(800, 600, new CountryBorders());
        BufferedImage image = new BufferedImage(800, 600, BufferedImage.TYPE_INT_ARGB);
        var bodies = scene.getBodies().stream().map(CelestialBody::getEntity).toList();
        var frame = scene.frame(camera, bodies);
        renderer.render(frame, image);
        if (path.toAbsolutePath().getParent() != null)
            Files.createDirectories(path.toAbsolutePath().getParent());

        ImageIO.write(image, "png", path.toFile());

        GlobeEntity earth = scene.getEarth().getEntity();
        earth.latitudeLines = true;
        earth.longitudeLines = true;

        renderer.render(frame, image);

        Path gridPath = path.resolveSibling("grid-" + path.getFileName());
        ImageIO.write(image, "png", gridPath.toFile());
        earth.latitudeColor = new Color(255, 208, 90);
        earth.longitudeColor = new Color(90, 225, 255);
        earth.latitudeLabels = true;
        earth.longitudeLabels = true;
        renderer.render(frame, image);
        Path labelPath = path.resolveSibling("labels-" + path.getFileName());
        ImageIO.write(image, "png", labelPath.toFile());

        earth.latitudeLines = false;
        earth.longitudeLines = false;

        renderer.setLightingEnabled(false);
        renderer.render(frame, image);
        Path brightPath = path.resolveSibling("full-bright-" + path.getFileName());
        ImageIO.write(image, "png", brightPath.toFile());

        renderer.setLightingEnabled(true);
        // face along the local horizon with the camera just above the surface
        var up = new Vector3(0, .56f, .8285f).normalize();
        var north = new Vector3(0, up.z, -up.y);
        camera.position.set(up.mul(GlobeScene.EARTH_RADIUS * 1.005f));
        camera.setOrientationLook(north.sub(up.mul(.12f)), up, 0);
        renderer.render(frame, image);
        Path horizonPath = path.resolveSibling("horizon-" + path.getFileName());
        ImageIO.write(image, "png", horizonPath.toFile());

        camera.focusOn(scene.getMoon());
        renderer.render(frame, image);

        Path moonPath = path.resolveSibling("moon-" + path.getFileName());
        ImageIO.write(image, "png", moonPath.toFile());
        System.out.println("Moon focus render -> " + moonPath.toAbsolutePath());
        System.out.println(
            "Software render: " + renderer.trianglesDrawn + " triangles, " + renderer.pixelsDrawn
                + " fragments -> " + path.toAbsolutePath()
        );
    }

}
