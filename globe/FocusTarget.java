package globe;

import e3D.math.Vector3;

/**
 * World-space camera focus. Positions
 * must be returned by value. The radius defines the camera's framing, zoom
 * scale and spherical clearance.
 */
public interface FocusTarget {

    //===========
    // Abstracts
    //===========

    String getName();
    Vector3 getFocusPosition();
    float getFocusRadius();

}
