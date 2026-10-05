package com.example.swingzoom.nativeui;

import java.awt.Dimension;
import java.util.Objects;

/**
 * Preferred size along the axis; stretches across it. Overflow is clipped, not
 * shrunk.
 */
public final class ZoomableBoxLayout implements ZoomableLayout {
    
    //==============
    // Static Enums
    //==============

    public enum Axis {
        X, Y
    }
    
    //========
    // Fields
    //========

    private final Axis axis;
    private final int gap;
    
    //==============
    // Constructors
    //==============

    public ZoomableBoxLayout(Axis axis, int gap) {
        this.axis = Objects.requireNonNull(axis);
        if (gap < 0) throw new IllegalArgumentException("Negative gap");
        this.gap = gap;
    }
    
    @Override
    public Dimension preferredSize(ZoomableContainer c) {
        int main = 0;
        int cross = 0;
        int count = 0;
        
        for (var child : c.getChildren()) {
            if (child.isVisible()) {
                var d = child.getPreferredSize();
                main += axis == Axis.X ? d.width : d.height;
                cross = Math.max(cross, axis == Axis.X ? d.height : d.width);
                count++;
            }
        }
        
        main += Math.max(0, count - 1) * gap;
        
        return (axis == Axis.X)
            ? new Dimension(main, cross)
            : new Dimension(cross, main);
    }
    
    @Override
    public void layout(ZoomableContainer c) {
        double position = 0;
        for (var child : c.getChildren()) {
            if (!child.isVisible()) continue;
            
            var d = child.getPreferredSize();
            if (axis == Axis.X) {
                child.setBounds(position, 0, d.width, c.getHeight());
            }
            else {
                child.setBounds(0, position, c.getWidth(), d.height);
            }
            
            position += (axis == Axis.X ? d.width : d.height) + gap;
        }
    }
    
}
