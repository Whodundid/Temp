package com.example.swingzoom.nativeui;

import java.awt.Dimension;

/**
 * Layout measures and places visible children in logical units, independent of
 * camera zoom.
 */
public interface ZoomableLayout {
    //=========
    // Methods
    //=========

    Dimension preferredSize(ZoomableContainer container);
    
    void layout(ZoomableContainer container);
    
    default void validateConstraint(
        ZoomableContainer parent,
        AbstractZoomableComponent child,
        Object constraint
    ) {}
    
}
