package com.example.swingzoom.nativeui;

import java.awt.Dimension;

/**
 * Equal cells in row-major order. Positive rows take precedence; zero rows uses
 * columns.
 */
public final class ZoomableGridLayout implements ZoomableLayout {
    
    //========
    // Fields
    //========
    
    private final int rows;
    private final int columns;
    private final int hgap;
    private final int vgap;
    
    //==============
    // Constructors
    //==============
    
    public ZoomableGridLayout(int rows, int columns, int hgap, int vgap) {
        if (rows < 0 || columns < 0 || (rows == 0 && columns == 0) || hgap < 0 || vgap < 0) {
            throw new IllegalArgumentException("Specify positive rows or columns and nonnegative gaps");
        }
        
        this.rows = rows;
        this.columns = columns;
        this.hgap = hgap;
        this.vgap = vgap;
    }
    
    //===========
    // Overrides
    //===========
    
    @Override
    public Dimension preferredSize(ZoomableContainer c) {
        int w = 0;
        int h = 0;
        int n = 0;
        
        for (var child : c.getChildren()) {
            if (child.isVisible()) {
                var d = child.getPreferredSize();
                w = Math.max(w, d.width);
                h = Math.max(h, d.height);
                n++;
            }
        }
        
        if (n == 0) {
            return new Dimension();
        }
        
        var s = shape(n);
        return new Dimension(s[1] * w + (s[1] - 1) * hgap, s[0] * h + (s[0] - 1) * vgap);
    }
    
    @Override
    public void layout(ZoomableContainer c) {
        var children = c.getChildren().stream().filter(AbstractZoomableComponent::isVisible).toList();
        if (children.isEmpty()) return;
        
        var s = shape(children.size());
        double w = Math.max(0, (c.getWidth() - (s[1] - 1) * hgap) / s[1]);
        double h = Math.max(0, (c.getHeight() - (s[0] - 1) * vgap) / s[0]);
        
        for (int i = 0; i < children.size(); i++) {
            children.get(i).setBounds((i % s[1]) * (w + hgap), (i / s[1]) * (h + vgap), w, h);
        }
    }
    
    //==================
    // Internal Methods
    //==================
    
    private int[] shape(int n) {
        int r = rows > 0 ? rows : (n + columns - 1) / columns;
        return new int[] { r, rows > 0 ? (n + rows - 1) / rows : columns };
    }
    
}
