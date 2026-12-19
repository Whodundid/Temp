package globe;

import e3D.Scene;
import e3D.math.Matrix4;
import e3D.math.Vector3;

/** A stylized Earth sky. All distances are relative to the globe's radius. */
record EarthAtmosphere(float x, float y, float z, float radius, Scene.Sky background) implements Scene.Sky {

    //===========
    // Overrides
    //===========

    @Override
    public void paint(int[] pixels, int width, int height, Matrix4 view, Matrix4 projection) {
        shade(pixels, null, width, height, view, projection);
    }

    @Override
    public void composite(
        int[] pixels,
        float[] depth,
        int width,
        int height,
        Matrix4 view,
        Matrix4 projection
    ){
        shade(pixels, depth, width, height, view, projection);
    }

    //==================
    // Internal Methods
    //==================

    private void shade(
        int[] pixels,
        float[] depth,
        int width,
        int height,
        Matrix4 view,
        Matrix4 projection
    ){
        Vector3 center = view.multiply(new Vector3(x, y, z));
        double horizontal = center.x / radius;
        double vertical = center.y / radius;
        double forward = -center.z / radius;
        double squared = horizontal * horizontal + vertical * vertical + forward * forward;
        double distance = Math.sqrt(squared);

        // fade the sky in smoothly between orbit and the camera's minimum clearance
        double air = smooth((1.09 - distance) / .085);
        // the same transmission attenuates the starfield and distant opaque bodies
        if (depth == null && background != null && air < 1) {
            background.paint(pixels, width, height, view, projection);
        }
        if (air == 0 && forward < -1.09) return;

        double stepX = 2.0 / (width * projection.m00);
        double stepY = 2.0 / (height * projection.m11);
        double inverseDistance = 1 / Math.max(distance, .00001);
        double shell = squared - 1.09 * 1.09;

        for (int row = 0; row < height; row++) {
            double up = (height * .5 - row - .5) * stepY;
            double rowDot = vertical * up + forward;
            double rowLength = 1 + up * up;

            for (int column = 0; column < width; column++) {
                int index = row * width + column;
                // empty pixels already contain the sky from the background pass
                if (depth != null && !Float.isFinite(depth[index])) continue;

                double right = (column + .5 - width * .5) * stepX;
                double dot = horizontal * right + rowDot;
                double length = rowLength + right * right;

                // outside the shell, most rays miss it entirely
                if (air == 0 && (dot <= 0 || dot * dot <= shell * length)) continue;

                // compare the visible surface to the ray's closest approach to Earth.
                // the ray has unit forward component, so its parameter is camera depth.
                if (depth != null) {
                    if (dot <= 0) continue;

                    double tangent = radius * dot / length;
                    double projected = projection.m23 / tangent - projection.m22;
                    if (depth[index] <= projected) continue;
                }

                double along = dot / Math.sqrt(length);
                double closest = squared - Math.max(0, along) * Math.max(0, along);
                double altitude = Math.max(0, Math.sqrt(Math.max(0, closest)) - 1);
                if (depth != null && altitude == 0) continue;
                double rim = smooth(1 - altitude / .09);
                rim *= rim * rim;

                // looking up gives a deep blue zenith, grazing paths give pale horizon haze
                double elevation = Math.max(0, -along * inverseDistance);
                double haze = 1 / (1 + 8 * elevation + 4 * elevation * elevation);
                double glow = (1 - air) * rim;
                int red = (int) (glow * (26 + 89 * rim) + air * (50 + 128 * haze));
                int green = (int) (glow * (113 + 92 * rim) + air * (139 + 80 * haze));
                int blue = (int) (glow * 255 + air * (237 + 18 * haze));

                if (depth != null || background != null) {
                    int surface = pixels[index];
                    double transmission = 1 - glow - air;
                    red += (int) (((surface >>> 16) & 255) * transmission);
                    green += (int) (((surface >>> 8) & 255) * transmission);
                    blue += (int) ((surface & 255) * transmission);
                }

                pixels[index] = 0xff000000 | red << 16 | green << 8 | blue;
            }
        }
    }

    //=======================
    // Static Helper Methods
    //=======================

    private static double smooth(double value) {
        double amount = Math.max(0, Math.min(1, value));
        return amount * amount * (3 - 2 * amount);
    }

}

