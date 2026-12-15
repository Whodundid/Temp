package controller.globe;

import controller.globe.math.Vector3;

/**
 * World-space focus sampled on the EDT each simulation step; positions
 * must be returned by value. The radius defines the camera's framing, zoom
 * scale and spherical clearance. Moving scene objects can implement this
 * without becoming a celestial body.
 */
public interface FocusTarget {

    //===========
    // Abstracts
    //===========

    String getName();
    Vector3 getFocusPosition();
    float getFocusRadius();

}
