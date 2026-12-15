package controller.globe;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;

import controller.globe.math.Vector3;
import controller.globe.models.Model;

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
    public boolean countryBorders;
    public boolean latitudeLines;
    public boolean longitudeLines;
    public boolean latitudeLabels;
    public boolean longitudeLabels;
    public Color latitudeColor = Color.WHITE;
    public Color longitudeColor = Color.WHITE;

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

    void copyMapSettings(Entity source) {
        countryBorders = source.countryBorders;
        latitudeLines = source.latitudeLines;
        longitudeLines = source.longitudeLines;
        latitudeLabels = source.latitudeLabels;
        longitudeLabels = source.longitudeLabels;
        latitudeColor = source.latitudeColor;
        longitudeColor = source.longitudeColor;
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

