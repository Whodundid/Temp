package e3D.entity;

import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;

import e3D.math.Vector3;
import e3D.rendering.models.Model;

public class Entity {

    //========
    // Fields
    //========

    public String name;
    public Model model;
    public BufferedImage texture;
    public Vector3 position = new Vector3();
    public Vector3 rotation = new Vector3();
    public Vector3 scale = new Vector3(1, 1, 1);
    public float movementSpeed;
    public float rotationSpeed;
    public boolean hidden;
    /** Displayed in insertion order when hovering over this entity. */
    public Map<String, Object> properties = new LinkedHashMap<>();

    //==============
    // Constructors
    //==============

    public Entity(Model model) { this(null, model); }
    public Entity(String name, Model model) {
        this.name = name;
        this.model = model;
    }

    //=========
    // Methods
    //=========

    public void update(float dt) {}

    public Entity property(String key, Object value) {
        properties.put(key, value);
        return this;
    }

    /** Copy per-frame state while sharing the model and texture with the render worker. */
    public Entity snapshot() {
        Entity copy = new Entity(name, model);
        copyStateTo(copy);
        return copy;
    }

    //==================
    // Internal Methods
    //==================

    protected final void copyStateTo(Entity copy) {
        copy.position.set(position);
        copy.rotation.set(rotation);
        copy.scale.set(scale);
        copy.hidden = hidden;
        copy.texture = texture;
        copy.movementSpeed = movementSpeed;
        copy.rotationSpeed = rotationSpeed;

        if (properties != null) copy.properties.putAll(properties);
    }

    //=========
    // Getters
    //=========

    public String getName() { return name; }
    public Model getModel() { return model; }

    //=========
    // Setters
    //=========

    public void setPosition(float x, float y, float z) { position.set(x, y, z); }
    public void setScale(float x, float y, float z) { scale.set(x, y, z); }
    public void setScale(float s) { scale.set(s, s, s); }
    
    public void setRotationDegrees(float x, float y, float z) {
        rotation.set((float) Math.toRadians(x), (float) Math.toRadians(y), (float) Math.toRadians(z));
    }

}
