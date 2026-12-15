package e3D.rendering;

/** Opaque RGB mip levels and the filter selected for the current rasterized triangle. */
final class MipMap {

    //===============
    // Static Fields
    //===============

    private static final int RED_BLUE = 0x00ff00ff;
    private static final int GREEN = 0x0000ff00;

    //==============================
    // Static Classes/Enums/Records
    //==============================

    private record Level(int width, int height, int[] pixels) {

        Level reduce() {
            int w = (width + 1) / 2;
            int h = (height + 1) / 2;
            int[] smaller = new int[w * h];

            for (int y = 0; y < h; y++) {
                int top = 2 * y * width;
                int bottom = Math.min(2 * y + 1, height - 1) * width;

                for (int x = 0; x < w; x++) {
                    int left = 2 * x;
                    int right = Math.min(left + 1, width - 1);
                    int first = mix(pixels[top + left], pixels[top + right], 128);
                    int second = mix(pixels[bottom + left], pixels[bottom + right], 128);
                    smaller[y * w + x] = mix(first, second, 128);
                }
            }

            return new Level(w, h, smaller);
        }

        int bilinear(double u, double v) {
            // wrap across the horizontal seam and clamp the vertical edges
            double x = u * width - .5;
            double y = Math.max(0, Math.min(height - 1, v * height - .5));
            int left = (int) Math.floor(x);
            int row = (int) y;
            int horizontal = (int) ((x - left) * 256);
            int vertical = (int) ((y - row) * 256);

            int right = (left + 1 == width) ? 0 : left + 1;
            if (left < 0) left = width - 1;
            int top = row * width;
            int bottom = Math.min(row + 1, height - 1) * width;

            int first = mix(pixels[top + left], pixels[top + right], horizontal);
            int second = mix(pixels[bottom + left], pixels[bottom + right], horizontal);
            return mix(first, second, vertical);
        }

    }

    //========
    // Fields
    //========

    private final Level[] levels;
    private Level fine;
    private Level coarse;
    private int weight;

    //==============
    // Constructors
    //==============

    MipMap(int width, int height, int[] pixels) {
        int largest = Math.max(width, height);
        int count = 1 + Integer.SIZE - Integer.numberOfLeadingZeros(largest - 1);
        levels = new Level[count];
        levels[0] = new Level(width, height, pixels);

        for (int i = 1; i < count; i++) levels[i] = levels[i - 1].reduce();
    }

    //=========
    // Methods
    //=========

    void select(double[] a, double[] b, double[] c, double inverseArea) {
        // the projected vertices store 1/w, u/w and v/w. Differentiate the
        // perspective divide at the centroid to estimate texels per screen pixel.
        double sum = a[3] + b[3] + c[3];
        double u = (a[4] + b[4] + c[4]) / sum;
        double v = (a[5] + b[5] + c[5]) / sum;
        double scale = 3 * inverseArea / sum;
        double ub = (b[4] - a[4] - u * (b[3] - a[3])) * levels[0].width;
        double uc = (c[4] - a[4] - u * (c[3] - a[3])) * levels[0].width;
        double vb = (b[5] - a[5] - v * (b[3] - a[3])) * levels[0].height;
        double vc = (c[5] - a[5] - v * (c[3] - a[3])) * levels[0].height;

        double duDx = (ub * (c[1] - a[1]) - uc * (b[1] - a[1])) * scale;
        double dvDx = (vb * (c[1] - a[1]) - vc * (b[1] - a[1])) * scale;
        double duDy = (uc * (b[0] - a[0]) - ub * (c[0] - a[0])) * scale;
        double dvDy = (vc * (b[0] - a[0]) - vb * (c[0] - a[0])) * scale;
        double footprint = Math.max(duDx * duDx + dvDx * dvDx, duDy * duDy + dvDy * dvDy);

        double lod = (footprint > 1) ? .5 * Math.log(footprint) / Math.log(2) : 0; // level of detail
        int index = Math.min(levels.length - 1, (int) lod);
        fine = levels[index];
        coarse = levels[Math.min(levels.length - 1, index + 1)];
        weight = (fine == coarse) ? 0 : (int) ((lod - index) * 256);
    }

    int sample(double u, double v) {
        u -= Math.floor(u);
        int color = fine.bilinear(u, v);
        if (weight == 0) return color;

        return mix(color, coarse.bilinear(u, v), weight);
    }

    //=======================
    // Static Helper Methods
    //=======================

    private static int mix(int first, int second, int weight) {
        // eight fractional bits leave room to interpolate red and blue in parallel
        int other = 256 - weight;
        int pair = (first & RED_BLUE) * other + (second & RED_BLUE) * weight + 0x00800080;
        int green = (first & GREEN) * other + (second & GREEN) * weight + 0x00008000;
        return 0xff000000 | ((pair >>> 8) & RED_BLUE) | ((green >>> 8) & GREEN);
    }

}
