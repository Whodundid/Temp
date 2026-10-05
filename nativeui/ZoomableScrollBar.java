package com.example.swingzoom.nativeui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.util.Objects;
import javax.swing.BoundedRangeModel;
import javax.swing.DefaultBoundedRangeModel;
import javax.swing.event.ChangeListener;

public class ZoomableScrollBar extends AbstractZoomableComponent {
    //===============
    // Static Fields
    //===============

    public static final int HORIZONTAL = 0;
    public static final int VERTICAL = 1;
    //========
    // Fields
    //========

    private final int orientation;
    private BoundedRangeModel model;
    private final ChangeListener listener = event -> repaint();
    private double dragOffset = -1;
    private int unitIncrement = 24;
    private boolean focused;
    private float opacity = 1;

    //==============
    // Constructors
    //==============

    public ZoomableScrollBar(int orientation) {
        if (orientation != HORIZONTAL && orientation != VERTICAL) throw new IllegalArgumentException("Invalid orientation");
        this.orientation = orientation;
        setModel(new DefaultBoundedRangeModel(0, 10, 0, 100));
    }
    //=========
    // Getters
    //=========

    public BoundedRangeModel getModel() { return model; }
    public int getValue() { return model.getValue(); }
    public float getOpacity() { return opacity; }
    //=========
    // Setters
    //=========

    public void setValue(int value) { model.setValue(value); }
    public void setOpacity(float value) {
        if (!Float.isFinite(value) || value < 0 || value > 1) throw new IllegalArgumentException("Opacity must be between zero and one");
        opacity = value;
        repaint();
    }
    public void setUnitIncrement(int value) {
        if (value <= 0) throw new IllegalArgumentException("Increment must be positive");
        unitIncrement = value;
    }
    public void setModel(BoundedRangeModel value) {
        Objects.requireNonNull(value);
        if (model != null) model.removeChangeListener(listener);
        model = value;
        model.addChangeListener(listener);
        repaint();
    }
    @Override public boolean isFocusable() { return true; }
    @Override protected void focusChanged(boolean value) { focused = value; repaint(); }
    @Override protected Dimension computePreferredSize() {
        return orientation == VERTICAL ? new Dimension(16, 100) : new Dimension(100, 16);
    }
    //=======================
    // Internal Helper Methods
    //=======================

    private double length() { return orientation == VERTICAL ? getHeight() : getWidth(); }
    private double thumbLength() {
        double span = (double) model.getMaximum() - model.getMinimum();
        return span <= 0 ? length() : Math.min(length(), Math.max(16, length() * model.getExtent() / span));
    }
    private double thumbPosition() {
        double span = (double) model.getMaximum() - model.getMinimum() - model.getExtent();
        return span <= 0 ? 0 : (length() - thumbLength()) * (model.getValue() - (double) model.getMinimum()) / span;
    }
    @Override protected void paintComponent(Graphics2D g) {
        var originalComposite = g.getComposite();
        g.setComposite(java.awt.AlphaComposite.SrcOver.derive(opacity));
        g.setColor(new Color(29, 35, 45));
        g.fill(new Rectangle2D.Double(0, 0, getWidth(), getHeight()));
        g.setColor(!isEffectivelyEnabled() ? Color.GRAY : focused ? new Color(167, 211, 255) : new Color(100, 132, 170));
        var thumb = orientation == VERTICAL
            ? new Rectangle2D.Double(2, thumbPosition(), Math.max(0, getWidth() - 4), thumbLength())
            : new Rectangle2D.Double(thumbPosition(), 2, thumbLength(), Math.max(0, getHeight() - 4));
        g.fill(thumb);
        g.setComposite(originalComposite);
    }
    @Override protected void pointerPressed(double x, double y, MouseEvent event) {
        double position = orientation == VERTICAL ? y : x;
        if (position >= thumbPosition() && position < thumbPosition() + thumbLength()) {
            dragOffset = position - thumbPosition();
            model.setValueIsAdjusting(true);
        }
        else setValue(getValue() + (position < thumbPosition() ? -1 : 1) * Math.max(1, model.getExtent()));
    }
    @Override protected void pointerDragged(double x, double y, MouseEvent event) {
        double travel = length() - thumbLength();
        if (dragOffset < 0 || travel <= 0) return;
        double position = (orientation == VERTICAL ? y : x) - dragOffset;
        double span = (double) model.getMaximum() - model.getMinimum() - model.getExtent();
        setValue((int) Math.round(model.getMinimum() + Math.max(0, Math.min(1, position / travel)) * span));
    }
    @Override protected void pointerReleased(double x, double y, MouseEvent event) { pointerCancelled(); }
    @Override protected void pointerCancelled() { dragOffset = -1; model.setValueIsAdjusting(false); }
    @Override protected boolean keyEvent(KeyEvent event) {
        if (event.getID() != KeyEvent.KEY_PRESSED) return false;
        switch (event.getKeyCode()) {
        case KeyEvent.VK_UP: case KeyEvent.VK_LEFT: setValue(getValue() - unitIncrement); break;
        case KeyEvent.VK_DOWN: case KeyEvent.VK_RIGHT: setValue(getValue() + unitIncrement); break;
        case KeyEvent.VK_PAGE_UP: setValue(getValue() - model.getExtent()); break;
        case KeyEvent.VK_PAGE_DOWN: setValue(getValue() + model.getExtent()); break;
        case KeyEvent.VK_HOME: setValue(model.getMinimum()); break;
        case KeyEvent.VK_END: setValue(model.getMaximum() - model.getExtent()); break;
        default: return false;
        }
        return true;
    }
    @Override public void dispose() { model.removeChangeListener(listener); super.dispose(); }
}
