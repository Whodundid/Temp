package controller.globe;

import java.awt.image.BufferedImage;

import controller.globe.math.Vector3;
import controller.globe.models.Sphere;

/** Spherical focus target with one render entity, in scene units. Owned by the EDT. */
public final class CelestialBody implements FocusTarget {

    //========
    // Fields
    //========

    private final String name;
    private final float radius;
    private final Entity entity;

    //==============
    // Constructors
    //==============

    public CelestialBody(String name, float radius, Vector3 position, BufferedImage texture) {
        if (name == null || name.isBlank() || !Float.isFinite(radius) || radius <= 0)
            throw new IllegalArgumentException("A named body with a positive radius is required");

        this.name = name;
        this.radius = radius;
        entity = new Entity(name, null);
        setPosition(position);
        setTexture(texture);
    }

    //===========
    // Overrides
    //===========

    @Override
    public String getName() { return name; }

    @Override
    public float getFocusRadius() { return radius; }

    @Override
    public Vector3 getFocusPosition() { return new Vector3(entity.position); }

    @Override
    public String toString() { return name; }

    //=========
    // Getters
    //=========

    public Entity getEntity() { return entity; }

    //=========
    // Setters
    //=========

    public void setPosition(Vector3 position) {
        if (
            position == null || !Float.isFinite(position.x) || !Float.isFinite(position.y)
                || !Float.isFinite(position.z)
        ) throw new IllegalArgumentException("Finite body position required");

        entity.position.set(position);
    }

    public void setTexture(BufferedImage texture) {
        Sphere sphere = new Sphere(radius, 64, 128, texture);
        sphere.minimumBrightness = .35f;
        entity.model = sphere;
    }

}

