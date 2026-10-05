package com.example.swingzoom.nativeui;

import java.awt.Dimension;
import java.awt.geom.Rectangle2D;

/** A single child remains in content coordinates while the viewport translates its rendering. */
public class ZoomableViewport extends ZoomableContainer {
    //========
    // Fields
    //========

    private AbstractZoomableComponent view;
    private double viewX;
    private double viewY;

    //=========
    // Getters
    //=========

    public AbstractZoomableComponent getView() { return view; }
    public double getViewX() { return viewX; }
    public double getViewY() { return viewY; }
    @Override public double getContentOffsetX() { return -viewX; }
    @Override public double getContentOffsetY() { return -viewY; }

    //=========
    // Setters
    //=========

    public void setView(AbstractZoomableComponent value) {
        if (value == view) return;
        if (value != null && (value.getParent() != null || value.getCanvas() != null)) throw new IllegalArgumentException("View already owned");
        if (view != null) remove(view);
        view = value;
        if (view != null) add(view);
        setViewPosition(0, 0);
        invalidate();
    }
    public void setViewPosition(double x, double y) {
        if (!Double.isFinite(x) || !Double.isFinite(y)) throw new IllegalArgumentException("Invalid view position");
        double nextX = Math.max(0, Math.min(x, view == null ? 0 : Math.max(0, view.getWidth() - getWidth())));
        double nextY = Math.max(0, Math.min(y, view == null ? 0 : Math.max(0, view.getHeight() - getHeight())));
        if (viewX == nextX && viewY == nextY) return;
        viewX = nextX;
        viewY = nextY;
        repaint();
    }
    @Override public void layoutTree() {
        if (view == null) return;
        var size = view.getPreferredSize();
        view.setBounds(0, 0, Math.max(getWidth(), size.width), Math.max(getHeight(), size.height));
        if (view instanceof ZoomableContainer container) container.layoutTree();
        setViewPosition(viewX, viewY);
    }
    @Override protected Dimension computePreferredSize() { return new Dimension(240, 160); }
    public void reveal(Rectangle2D rectangle) {
        double x = viewX;
        double y = viewY;
        if (rectangle.getX() < x) x = rectangle.getX();
        else if (rectangle.getMaxX() > x + getWidth()) x = rectangle.getMaxX() - getWidth();
        if (rectangle.getY() < y) y = rectangle.getY();
        else if (rectangle.getMaxY() > y + getHeight()) y = rectangle.getMaxY() - getHeight();
        setViewPosition(x, y);
    }
}
