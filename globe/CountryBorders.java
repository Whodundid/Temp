package globe;

import java.awt.Color;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Arrays;

import e3D.entity.Entity;
import e3D.rendering.camera.Camera;
import e3D.rendering.models.Sphere;
import e3D.rendering.PerspectiveRenderer;
import e3D.rendering.SurfaceOverlay;

/**
 * Natural Earth boundaries, coastlines and geographic grid on the Earth mesh.
 */
public final class CountryBorders implements SurfaceOverlay.Parallel {
    
    //===============
    // Static Fields
    //===============
    
    private static final float[][] BORDERS = loadSegments("/earth-borders.bin");
    private static final float[][] FINE = loadSegments("/earth-borders-fine.bin");
    private static final float[][] MEDIUM = loadSegments("/earth-borders-medium.bin");
    private static final float[][] COARSE = loadSegments("/earth-borders-coarse.bin");
    private static final float[][] LATITUDE = loadSegments("/earth-latitude.bin");
    private static final float[][] LONGITUDE = loadSegments("/earth-longitude.bin");
    
    //==============================
    // Static Classes/Enums/Records
    //==============================

    private record Settings(
        boolean borders,
        boolean parallels,
        boolean meridians,
        boolean latitudeLabels,
        boolean longitudeLabels,
        Color latitudeColor,
        Color longitudeColor
    ){}

    //========
    // Fields
    //========
    
    private float[][] boundaries;
    private boolean showBorders;
    private boolean showLatitude;
    private boolean showLongitude;
    private final int[] colors = new int[3];
    private int layer;
    private GridLabels labels;
    private int[] labelPixels = new int[0];
    private int width;
    private int height;
    private int[] coverage = new int[0];
    
    //===========
    // Overrides
    //===========

    @Override
    public Object cacheKey(Entity entity) {
        if (!(entity instanceof GlobeEntity body)) return null;

        return new Settings(
            body.countryBorders,
            body.latitudeLines,
            body.longitudeLines,
            body.latitudeLabels,
            body.longitudeLabels,
            body.latitudeColor,
            body.longitudeColor
        );
    }

    @Override
    public boolean begin(
        Entity entity,
        Camera camera,
        int width,
        int height,
        double focalLength,
        double near
    ){
        // the boundary resources index the triangles of the viewer's specific sphere grid
        if (!(entity instanceof GlobeEntity settings)) return false;
        if (!settings.countryBorders && !settings.latitudeLines && !settings.longitudeLines) return false;
        if (!(settings.model instanceof Sphere sphere)) return false;
        if (sphere.stackCount != 64 || sphere.sectorCount != 128) return false;

        double radius = sphere.radius * Math.max(
            Math.abs(settings.scale.x),
            Math.max(Math.abs(settings.scale.y), Math.abs(settings.scale.z))
        );
        double distance = camera.position.sub(settings.position).len();
        double nearest = Math.max(near, distance - radius);
        double pixelsPerDegree = Math.toRadians(1) * radius * focalLength / nearest;
        boundaries = selectBoundaries(pixelsPerDegree);
        showBorders = settings.countryBorders;
        showLatitude = settings.latitudeLines;
        showLongitude = settings.longitudeLines;

        colors[0] = 0xffffff;
        colors[1] = settings.latitudeColor.getRGB() & 0xffffff;
        colors[2] = settings.longitudeColor.getRGB() & 0xffffff;

        Color latitude = (showLatitude && settings.latitudeLabels) ? settings.latitudeColor : null;
        Color longitude = (showLongitude && settings.longitudeLabels) ? settings.longitudeColor : null;
        if (latitude == null && longitude == null) {
            labels = null;
        }
        else if (labels == null || !labels.matches(latitude, longitude)) {
            labels = new GridLabels(latitude, longitude);
        }

        this.width = width;
        this.height = height;
        
        int size = width * height;
        if (labels != null && labelPixels.length != size) labelPixels = new int[size];

        if (coverage.length != size) {
            coverage = new int[size];
        }
        else {
            Arrays.fill(coverage, 0);
        }

        return true;
    }

    @Override
    public void markSurface(int index, double u, double v) {
        // the high bit records that Earth passed the depth test at this pixel
        coverage[index] |= 256;
        if (labels != null) labelPixels[index] = labels.sample(u, v);
    }
    
    @Override
    public void composite(int[] pixels, int start, int end) {
        for (int i = start; i < end; i++) {
            int sample = coverage[i];

            // exclude pixels where another object won the depth test
            if ((sample & 256) == 0) continue;

            int alpha = sample & 255;
            if (alpha > 0) {
                int color = (alpha << 24) | colors[sample >>> 9];
                pixels[i] = PerspectiveRenderer.blend(color, pixels[i]);
            }

            if (labels != null && labelPixels[i] != 0) {
                pixels[i] = PerspectiveRenderer.blend(labelPixels[i], pixels[i]);
            }
        }
    }
    
    @Override
    public void project(int face, double[][] vertices) {
        layer = 0;
        if (showBorders) project(boundaries[face], vertices, 255);
        layer = 1;
        if (showLatitude) project(LATITUDE[face], vertices, 115);
        layer = 2;
        if (showLongitude) project(LONGITUDE[face], vertices, 115);
    }

    //==================
    // Internal Methods
    //==================

    private void project(float[] weights, double[][] vertices, int opacity) {
        if (weights == null) return;
        
        double[] first = vertices[0];
        double[] second = vertices[1];
        double[] third = vertices[2];
        double previousX = 0;
        double previousY = 0;
        double previousDepth = 0;
        
        // interpolate before perspective division so the texture and borders share a projection
        for (int i = 0; i < weights.length; i += 2) {
            double b = weights[i]; // second vertex weight
            double c = weights[i + 1]; // third vertex weight
            double a = 1 - b - c; // first vertex weight
            double x = a * first[0] + b * second[0] + c * third[0];
            double y = a * first[1] + b * second[1] + c * third[1];
            double depth = a * first[3] + b * second[3] + c * third[3];
            
            if (i % 4 == 2 && previousDepth > 0 && depth > 0) {
                stroke(
                    (0.5 + 0.5 * previousX / previousDepth) * width,
                    (0.5 - 0.5 * previousY / previousDepth) * height,
                    (0.5 + 0.5 * x / depth) * width,
                    (0.5 - 0.5 * y / depth) * height,
                    opacity
                );
            }
            
            previousX = x;
            previousY = y;
            previousDepth = depth;
        }
    }
    
    private void stroke(double x, double y, double endX, double endY, int opacity) {
        // pixel centers are half a pixel beyond their indices. only centers within
        // one pixel of the segment can contribute to the antialiasing ramp.
        int left = Math.max(0, (int) Math.ceil(Math.min(x, endX) - 1.5));
        int right = Math.min(width - 1, (int) Math.floor(Math.max(x, endX) + .5));
        int top = Math.max(0, (int) Math.ceil(Math.min(y, endY) - 1.5));
        int bottom = Math.min(height - 1, (int) Math.floor(Math.max(y, endY) + .5));
        
        double deltaX = endX - x;
        double deltaY = endY - y;
        double squaredLength = deltaX * deltaX + deltaY * deltaY;
        
        for (int row = top; row <= bottom; row++) {
            for (int column = left; column <= right; column++) {
                double horizontal = column + .5 - x;
                double vertical = row + .5 - y;
                double along = horizontal * deltaX + vertical * deltaY;
                // most short border segments sample the end caps, which need no division
                double fraction = 0;
                if (along > 0 && squaredLength > 0) {
                    fraction = (along >= squaredLength) ? 1 : along / squaredLength;
                }
                
                horizontal -= fraction * deltaX;
                vertical -= fraction * deltaY;
                double squaredDistance = horizontal * horizontal + vertical * vertical;
                if (squaredDistance >= 1) continue;
                
                // shared endpoints contribute once, even where several countries meet
                int index = row * width + column;
                int alpha = (int) Math.round(opacity * (1 - Math.sqrt(squaredDistance)));
                if (alpha > (coverage[index] & 255)) {
                    coverage[index] = (coverage[index] & 256) | (layer << 9) | alpha;
                }
            }
        }
    }
    
    //=======================
    // Static Helper Methods
    //=======================
    
    static int boundarySegmentCount(double pixelsPerDegree) {
        int total = 0;
        for (float[] weights : selectBoundaries(pixelsPerDegree)) {
            if (weights != null) total += weights.length / 4;
        }

        return total;
    }

    private static float[][] selectBoundaries(double pixelsPerDegree) {
        // keep the maximum map simplification error below about 0.7 pixels at the nearest point
        if (pixelsPerDegree <= 2 && COARSE != null) return COARSE;
        if (pixelsPerDegree <= 7 && MEDIUM != null) return MEDIUM;
        if (pixelsPerDegree <= 28 && FINE != null) return FINE;

        return BORDERS;
    }

    private static float[][] loadSegments(String path) {
        float[][] faces = new float[2 * 63 * 128][];
        var resource = CountryBorders.class.getResourceAsStream(path);
        
        // allow a source-only launch without the packaged map
        if (resource == null) {
            if (path.startsWith("/earth-borders-")) return null;
            return faces;
        }
        
        try (var input = new DataInputStream(new BufferedInputStream(resource))) {
            for (int i = 0; i < faces.length; i++) {
                int count = input.readUnsignedShort();
                if (count == 0) continue;
                
                float[] weights = new float[count * 4];
                for (int j = 0; j < weights.length; j++) {
                    weights[j] = input.readUnsignedShort() / 65535f;
                }
                
                faces[i] = weights;
            }
        }
        catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        
        return faces;
    }
    
}
