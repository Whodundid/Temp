package com.example.swingzoom.nativeui;

import java.awt.Graphics2D;

/** Paints one cell in local coordinates; it is not a retained child component. */
@FunctionalInterface
public interface ZoomableCellRenderer<T> {
    
    //=========
    // Methods
    //=========

    void paintCell(
        Graphics2D graphics,
        T value,
        int row,
        boolean selected,
        boolean focused,
        double width,
        double height
    );
}
