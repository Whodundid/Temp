package controller.globe;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Objects;

/** Transparent equirectangular label layer sampled with the Earth's perspective-correct texture coordinates. */
final class GridLabels {

    //===============
    // Static Fields
    //===============

    private static final int SCALE = 8;
    private static final int WIDTH = 360 * SCALE;
    private static final int HEIGHT = 180 * SCALE;

    //========
    // Fields
    //========

    private final Color latitude;
    private final Color longitude;
    private final int[] pixels;

    //==============
    // Constructors
    //==============

    GridLabels(Color latitude, Color longitude) {
        this.latitude = latitude;
        this.longitude = longitude;

        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
        pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        Graphics2D graphics = image.createGraphics();

        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 20));
            graphics.setStroke(new BasicStroke(4, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

            if (latitude != null) drawParallels(graphics);
            if (longitude != null) drawMeridians(graphics);
        }
        finally {
            graphics.dispose();
        }
    }

    //=========
    // Methods
    //=========

    boolean matches(Color parallels, Color meridians) {
        return Objects.equals(latitude, parallels) && Objects.equals(longitude, meridians);
    }

    int sample(double u, double v) {
        double horizontal = u * WIDTH - 0.5;
        double vertical = v * HEIGHT - 0.5;
        int x = (int) Math.floor(horizontal);
        int y = (int) Math.floor(vertical);

        // the polar rows contain no labels
        if (y < 0 || y >= HEIGHT - 1) return 0;

        int left = y * WIDTH + Math.floorMod(x, WIDTH);
        int right = y * WIDTH + Math.floorMod(x + 1, WIDTH);
        int topLeft = pixels[left];
        int topRight = pixels[right];
        int bottomLeft = pixels[left + WIDTH];
        int bottomRight = pixels[right + WIDTH];

        // avoid filtering the large transparent regions between labels
        if ((topLeft | topRight | bottomLeft | bottomRight) == 0) return 0;

        double fraction = horizontal - x;
        int top = interpolate(topLeft, topRight, fraction);
        int bottom = interpolate(bottomLeft, bottomRight, fraction);
        return interpolate(top, bottom, vertical - y);
    }

    //==================
    // Internal Methods
    //==================

    private void drawParallels(Graphics2D graphics) {
        for (int degrees = -75; degrees <= 75; degrees += 15) {
            String text = coordinate(degrees, true);
            int y = (90 - degrees) * SCALE;

            // center labels between meridians to keep intersections visible
            for (double east = -172.5; east < 180; east += 60) {
                int x = (int) ((180 + east) * SCALE);
                draw(graphics, text, x, y, latitude);
            }
        }
    }

    private void drawMeridians(Graphics2D graphics) {
        for (int degrees = -180; degrees < 180; degrees += 15) {
            String text = coordinate(degrees, false);
            int x = (180 + degrees) * SCALE;

            for (double north = -52.5; north <= 60; north += 60) {
                int y = (int) ((90 - north) * SCALE);
                draw(graphics, text, x, y, longitude);

                // split the antimeridian label across both edges of the texture
                if (x == 0) draw(graphics, text, WIDTH, y, longitude);
            }
        }
    }

    private void draw(Graphics2D graphics, String text, int x, int y, Color color) {
        var glyphs = graphics.getFont().createGlyphVector(graphics.getFontRenderContext(), text);
        var bounds = glyphs.getVisualBounds();
        float left = (float) (x - bounds.getCenterX());
        float baseline = (float) (y - bounds.getCenterY());
        Shape outline = glyphs.getOutline(left, baseline);

        int brightness = color.getRed() + color.getGreen() + color.getBlue();
        graphics.setColor((brightness < 280) ? Color.WHITE : Color.BLACK);
        graphics.draw(outline);
        graphics.setColor(color);
        graphics.fill(outline);
    }

    //=======================
    // Static Helper Methods
    //=======================

    private static int interpolate(int first, int second, double fraction) {
        if (first == second) return first;

        double firstWeight = (first >>> 24) * (1 - fraction);
        double secondWeight = (second >>> 24) * fraction;
        double total = firstWeight + secondWeight;
        if (total < 0.5) return 0;

        int result = (int) Math.round(total) << 24;
        for (int shift = 0; shift <= 16; shift += 8) {
            double channel = ((first >>> shift) & 255) * firstWeight + ((second >>> shift) & 255) * secondWeight;
            result |= (int) Math.round(channel / total) << shift;
        }

        return result;
    }

    static String coordinate(int degrees, boolean latitude) {
        String value = Math.abs(degrees) + "°";

        // neither the origin nor the shared antimeridian needs a hemisphere
        if (degrees == 0 || Math.abs(degrees) == 180) return value;

        String positive = (latitude) ? "N" : "E";
        String negative = (latitude) ? "S" : "W";
        return value + ((degrees > 0) ? positive : negative);
    }

}
