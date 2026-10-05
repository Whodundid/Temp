package com.example.swingzoom.nativeui;

import java.awt.Dimension;

/**
 * North/south span width, west/east consume the middle band, center fills the
 * remainder.
 */
public final class ZoomableBorderLayout implements ZoomableLayout {
    
    //====================
    // Static Classes/Enums
    //====================

    public enum Region {
        NORTH,
        SOUTH,
        WEST,
        EAST,
        CENTER
    }
    
    //========
    // Fields
    //========

    private final int hgap;
    private final int vgap;
    
    //==============
    // Constructors
    //==============

    public ZoomableBorderLayout() {
        this(0, 0);
    }
    
    public ZoomableBorderLayout(int hgap, int vgap) {
        if (hgap < 0 || vgap < 0) throw new IllegalArgumentException("Negative gap");
        this.hgap = hgap;
        this.vgap = vgap;
    }
    
    //=======================
    // Internal Helper Methods
    //=======================

    private Region region(Object value) {
        return value == null ? Region.CENTER : (Region) value;
    }
    
    @Override
    public void validateConstraint(ZoomableContainer c, AbstractZoomableComponent child, Object value) {
        if (value != null && !(value instanceof Region)) {
            throw new IllegalArgumentException("Use a BorderLayout Region");
        }
        
        for (var other : c.getChildren()) {
            if (other != child && region(c.getConstraint(other)) == region(value)) {
                throw new IllegalArgumentException("Border region already occupied: " + region(value));
            }
        }
    }
    
    private AbstractZoomableComponent get(ZoomableContainer c, Region r) {
        for (var child : c.getChildren()) {
            if (child.isVisible() && region(c.getConstraint(child)) == r) {
                return child;
            }
        }
        return null;
    }
    
    @Override
    public Dimension preferredSize(ZoomableContainer c) {
        int w = 0;
        int h = 0;
        int count = 0;
        for (var r : new Region[] { Region.WEST, Region.CENTER, Region.EAST }) {
            var child = get(c, r);
            if (child != null) {
                var d = child.getPreferredSize();
                w += d.width;
                h = Math.max(h, d.height);
                count++;
            }
        }
        
        w += Math.max(0, count - 1) * hgap;
        boolean occupied = count > 0;
        for (var r : new Region[] { Region.NORTH, Region.SOUTH }) {
            var child = get(c, r);
            if (child != null) {
                var d = child.getPreferredSize();
                w = Math.max(w, d.width);
                h += d.height + (occupied ? vgap : 0);
                occupied = true;
            }
        }
        
        return new Dimension(w, h);
    }
    
    @Override
    public void layout(ZoomableContainer c) {
        double x = 0;
        double y = 0;
        double w = c.getWidth();
        double h = c.getHeight();
        
        var north = get(c, Region.NORTH);
        var south = get(c, Region.SOUTH);
        var west = get(c, Region.WEST);
        var east = get(c, Region.EAST);
        var center = get(c, Region.CENTER);
        
        if (north != null) {
            double size = Math.min(h, north.getPreferredSize().height);
            north.setBounds(x, y, w, size);
            double used = Math.min(h, size + (south != null || west != null || east != null || center != null ? vgap : 0));
            y += used;
            h -= used;
        }
        
        if (south != null) {
            double size = Math.min(h, south.getPreferredSize().height);
            south.setBounds(x, y + h - size, w, size);
            h = Math.max(0, h - size - (west != null || east != null || center != null ? vgap : 0));
        }
        
        if (west != null) {
            double size = Math.min(w, west.getPreferredSize().width);
            west.setBounds(x, y, size, h);
            double used = Math.min(w, size + (east != null || center != null ? hgap : 0));
            x += used;
            w -= used;
        }
        
        if (east != null) {
            double size = Math.min(w, east.getPreferredSize().width);
            east.setBounds(x + w - size, y, size, h);
            w = Math.max(0, w - size - (center != null ? hgap : 0));
        }
        
        if (center != null) {
            center.setBounds(x, y, w, h);
        }
    }
    
}
