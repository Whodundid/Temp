package controller.globe;

import java.util.Arrays;

import controller.globe.math.Matrix4;
import controller.globe.math.Vector3;
import controller.globe.models.Sphere;

/** Snapshot of the viewer inputs for an immutable Earth mesh and texture. */
final class EarthFrameKey {

    //========
    // Fields
    //========

    private final Sphere mesh;
    private final Object[] appearance;
    private final float[] transforms;

    //==============
    // Constructors
    //==============

    EarthFrameKey(
        Entity earth,
        Sphere sphere,
        Matrix4 projection,
        int width,
        int height,
        boolean lighting,
        Vector3 light
    ){
        mesh = sphere;
        appearance = new Object[] {
            width, height, lighting, sphere.texture, sphere.color, sphere.secondaryColor,
            sphere.fullBright, sphere.minimumBrightness, sphere.insideOut,
            sphere.radius, sphere.sectorCount, sphere.stackCount,
            earth.countryBorders, earth.latitudeLines, earth.longitudeLines,
            earth.latitudeLabels, earth.longitudeLabels, earth.latitudeColor, earth.longitudeColor
        };

        Vector3 position = earth.position;
        Vector3 rotation = earth.rotation;
        Vector3 scale = earth.scale;
        transforms = new float[] {
            position.x, position.y, position.z,
            rotation.x, rotation.y, rotation.z,
            scale.x, scale.y, scale.z,
            light.x, light.y, light.z,
            projection.m00, projection.m01, projection.m02, projection.m03,
            projection.m10, projection.m11, projection.m12, projection.m13,
            projection.m20, projection.m21, projection.m22, projection.m23,
            projection.m30, projection.m31, projection.m32, projection.m33
        };
    }

    //===========
    // Overrides
    //===========

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof EarthFrameKey key) || mesh != key.mesh) return false;

        return Arrays.equals(transforms, key.transforms) && Arrays.equals(appearance, key.appearance);
    }

    @Override
    public int hashCode() {
        int hash = 31 * System.identityHashCode(mesh) + Arrays.hashCode(transforms);
        return 31 * hash + Arrays.hashCode(appearance);
    }

}
