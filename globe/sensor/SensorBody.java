package controller.globe.sensor;

import controller.globe.GlobeScene;

/** Each display sphere has its own conversion from physical kilometers to scene units. */
public enum SensorBody {

    EARTH("Earth", GlobeScene.EARTH_RADIUS, 6371),
    MOON("Moon", GlobeScene.MOON_RADIUS, 1737.4)

    ;

    //========
    // Fields
    //========

    private final String name;
    private final float radius;
    private final double scale;

    //==============
    // Constructors
    //==============

    SensorBody(String name, float radius, double radiusKm) {
        this.name = name;
        this.radius = radius;
        scale = radius / radiusKm;
    }

    //===========
    // Overrides
    //===========

    @Override
    public String toString() { return name; }

    //=========
    // Getters
    //=========

    public float getRadius() { return radius; }
    public double getScale() { return scale; }

}
