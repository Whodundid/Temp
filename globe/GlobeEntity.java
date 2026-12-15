package globe;

import java.awt.Color;

import e3D.entity.Entity;
import e3D.rendering.models.Model;

/** Display options that belong to a mapped celestial body. */
public final class GlobeEntity extends Entity {

    //========
    // Fields
    //========

    public boolean countryBorders;
    public boolean latitudeLines;
    public boolean longitudeLines;
    public boolean latitudeLabels;
    public boolean longitudeLabels;
    public Color latitudeColor = Color.WHITE;
    public Color longitudeColor = Color.WHITE;

    //==============
    // Constructors
    //==============

    public GlobeEntity(String name, Model model) { super(name, model); }

    //===========
    // Overrides
    //===========

    @Override
    public GlobeEntity snapshot() {
        GlobeEntity copy = new GlobeEntity(name, model);
        copyStateTo(copy);
        copy.copyMapSettings(this);
        return copy;
    }

    //==================
    // Internal Methods
    //==================

    void copyMapSettings(GlobeEntity source) {
        countryBorders = source.countryBorders;
        latitudeLines = source.latitudeLines;
        longitudeLines = source.longitudeLines;
        latitudeLabels = source.latitudeLabels;
        longitudeLabels = source.longitudeLabels;
        latitudeColor = source.latitudeColor;
        longitudeColor = source.longitudeColor;
    }

}
