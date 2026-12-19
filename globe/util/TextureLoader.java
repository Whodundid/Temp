package globe.util;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.Random;

import e3D.rendering.PanoramicSky;
import e3D.rendering.TextureDecoder;
import e3D.rendering.TiledTexture;

/** Selects globe textures and supplies generated fallbacks for missing resources. */
public final class TextureLoader {

    //===============
    // Static Fields
    //===============

    public static final int DEFAULT_EARTH_TEXTURE_SIZE = 8192;
    public static final String EARTH_SOURCE = "/world.topo.bathy.200408.3x21600x10800.png";
    public static final String EARTH_PREPARED = "/earth-high.jpg";
    public static final String EARTH_SMALL = "/world.topo.bathy.200408x294x196.jpg";

    //==============
    // Constructors
    //==============

    private TextureLoader() {}

    //================
    // Static Methods
    //================

    /** The window and smoke renderer share the same Earth selection, including portable JARs. */
    public static BufferedImage earth() throws IOException {
        int limit = Integer.getInteger("globe.textureSize", DEFAULT_EARTH_TEXTURE_SIZE);
        if (limit < 1 || limit > 21600) {
            throw new IllegalArgumentException("globe.textureSize must be between 1 and 21600");
        }

        TiledTexture tiled = TiledTexture.open(TextureLoader.class, "/tiles-earth", limit);
        if (tiled != null) return tiled;

        limit = Math.min(limit, memoryLimit());
        for (String resource : new String[] { EARTH_PREPARED, EARTH_SOURCE, EARTH_SMALL }) {
            try {
                BufferedImage image = resource(resource, limit);

                if (image != null) {
                    System.out.println(
                        "Earth texture: " + resource + " (" + image.getWidth() + " x " + image.getHeight() + ")"
                    );

                    return image;
                }
            }
            catch (IOException failure) {
                System.err.println("Cannot read Earth texture " + resource + ": " + failure.getMessage());
            }
        }

        System.err.println("Earth image resources unavailable; using generated fallback");

        return fallback();
    }

    public static BufferedImage moon() throws IOException {
        TiledTexture tiled = TiledTexture.open(TextureLoader.class, "/tiles-moon");
        if (tiled != null) return tiled;

        int limit = Math.min(2048, memoryLimit() / 2);
        return resource("/2k_moon.jpg", limit);
    }

    public static PanoramicSky starfield() throws IOException {
        int limit = (Runtime.getRuntime().maxMemory() < 256L * 1024 * 1024) ? 2048 : 4096;
        BufferedImage image = resource("/stars_darker.jpg", limit);
        if (image == null) return null;

        return new PanoramicSky(image).withRotationDegrees(0, -45, 24).withBrightness(.85);
    }

    public static BufferedImage resource(String name, int maximumDimension) throws IOException {
        try (InputStream input = TextureLoader.class.getResourceAsStream((name.startsWith("/")) ? name : "/" + name)) {
            return (input == null) ? null : TextureDecoder.read(input, maximumDimension);
        }
    }

    /** Generated fallback keeps the program runnable when no texture resources were copied. */
    public static BufferedImage fallback() {
        int w = 1024, h = 512;
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(new Color(24, 67, 101));
        g.fillRect(0, 0, w, h);
        g.setColor(new Color(92, 142, 108));
        g.fillOval(90, 78, 225, 145);
        g.fillOval(226, 206, 95, 211);
        g.fillOval(460, 170, 124, 230);
        g.fillOval(465, 72, 378, 140);
        g.fillOval(615, 155, 112, 117);
        g.fillOval(806, 328, 126, 75);
        g.setColor(new Color(202, 222, 226));
        g.fillRect(0, 478, w, 34);

        g.setColor(new Color(190, 221, 228, 100));

        for (int lon = 0; lon <= 360; lon += 15) {
            g.drawLine(lon * w / 360, 0, lon * w / 360, h);
        }

        for (int lat = 0; lat <= 180; lat += 15) {
            g.drawLine(0, lat * h / 180, w, lat * h / 180);
        }

        g.setColor(new Color(231, 195, 112));
        g.drawLine(w / 2, 0, w / 2, h);
        g.drawLine(0, h / 2, w, h / 2);
        g.dispose();

        return image;
    }

    /** Small deterministic crater map for installations without the Moon resource. */
    public static BufferedImage moonFallback() {
        int w = 512, h = 256;
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(new Color(160, 158, 151));
        g.fillRect(0, 0, w, h);

        Random random = new Random(1971);

        for (int i = 0; i < 150; i++) {
            int x = random.nextInt(w), y = random.nextInt(h), size = 3 + random.nextInt(33);
            g.setColor(new Color(119, 118, 114));
            g.fillOval(x, y, size, size);
            g.setColor(new Color(191, 189, 180));
            g.drawOval(x, y, size, size);
        }

        g.dispose();

        return image;
    }

    //=======================
    // Static Helper Methods
    //=======================

    private static int memoryLimit() {
        // reserve most of the heap for geometry, render buffers and application data.
        // both 2:1 maps together need roughly six bytes per squared Earth width
        // including decoded images, renderer copies and mip levels.
        long heap = Runtime.getRuntime().maxMemory();
        long available = heap / 4;
        int width = (int) Math.sqrt(available / 6.0);
        return Math.max(512, Integer.highestOneBit(width));
    }

}