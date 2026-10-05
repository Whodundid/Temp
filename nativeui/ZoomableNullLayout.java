package com.example.swingzoom.nativeui;

import java.awt.Dimension;

/** Explicit child bounds. Passing null to setLayout has the same effect. */
public final class ZoomableNullLayout implements ZoomableLayout {
    
    //===============
    // Static Fields
    //===============
    
    public static final ZoomableNullLayout INSTANCE = new ZoomableNullLayout();
    
    //===========
    // Overrides
    //===========
    
    @Override
    public void layout(ZoomableContainer c) {
        // nothing
    }
    
    @Override
    public Dimension preferredSize(ZoomableContainer c) {
        double w = 0.0;
        double h = 0.0;
        
        for (var child : c.getChildren()) {
            if (!child.isVisible()) continue;
            w = Math.max(w, child.getX() + child.getWidth());
            h = Math.max(h, child.getY() + child.getHeight());
        }
        
        return new Dimension((int) Math.ceil(w), (int) Math.ceil(h));
    }
    
}
