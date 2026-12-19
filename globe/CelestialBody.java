package globe;

import java.awt.image.BufferedImage;

import e3D.math.Vector3;
import e3D.rendering.models.Sphere;
import e3D.rendering.models.MeshIndex;

/** Spherical focus target with one render entity, in scene units. Owned by the EDT. */
public final class CelestialBody implements FocusTarget {

    //========
    // Fields
    //========

    private final String name;
    private final float radius;
    private final GlobeEntity entity;
    private final MeshIndex.Type index;

    //==============
    // Constructors
    //==============

    public CelestialBody(String name, float radius, Vector3 position, BufferedImage texture) {
        this(name, radius, position, texture, MeshIndex.Type.BVH);
    }

    CelestialBody(String name, float radius, Vector3 position, BufferedImage texture, MeshIndex.Type index) {
        this.index = index;
        if (name == null || name.isBlank() || !Float.isFinite(radius) || radius <= 0) {
            throw new IllegalArgumentException("A named body with a positive radius is required");
        }

        this.name = name;
        this.radius = radius;
        entity = new GlobeEntity(name, null);
        setPosition(position);
        setTexture(texture);
    }

    //===========
    // Overrides
    //===========

    @Override public String getName() { return name; }
    @Override public float getFocusRadius() { return radius; }
    @Override public Vector3 getFocusPosition() { return new Vector3(entity.position); }
    @Override public String toString() { return name; }

    //=========
    // Getters
    //=========

    public GlobeEntity getEntity() { return entity; }

    //=========
    // Setters
    //=========

    public void setPosition(Vector3 position) {
        if (position == null || !Float.isFinite(position.x) || !Float.isFinite(position.y) || !Float.isFinite(position.z)) {
            throw new IllegalArgumentException("Finite body position required");
        }

        entity.position.set(position);
    }

    public void setTexture(BufferedImage texture) {
        Sphere sphere = new Sphere(radius, 64, 128, texture);
        sphere.rebuildMeshIndex(index);
        sphere.minimumBrightness = .35f;
        entity.model = sphere;
    }

}
