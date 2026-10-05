package com.example.swingzoom.nativeui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;

/** Two children with a draggable, keyboard-focusable divider. */
public class ZoomableSplitPane extends ZoomableContainer {
    //========
    // Fields
    //========

    public static final int VERTICAL_SPLIT = 0;
    public static final int HORIZONTAL_SPLIT = 1;
    private final int orientation;
    private AbstractZoomableComponent first;
    private AbstractZoomableComponent second;
    private final AbstractZoomableComponent divider;
    private double proportion = .5;
    private double minimumPaneSize = 30;
    private static final int DIVIDER_SIZE = 8;

    //==============
    // Constructors
    //==============

    public ZoomableSplitPane(int orientation, AbstractZoomableComponent first, AbstractZoomableComponent second) {
        if (orientation != HORIZONTAL_SPLIT && orientation != VERTICAL_SPLIT) throw new IllegalArgumentException("Invalid orientation");
        this.orientation = orientation;
        divider = new AbstractZoomableComponent() {
            private boolean focused;
            @Override public boolean isFocusable() { return true; }
            @Override protected void focusChanged(boolean value) { focused = value; repaint(); }
            @Override protected void paintComponent(Graphics2D g) {
                g.setColor(focused ? new Color(167, 211, 255) : new Color(96, 119, 146));
                g.fill(new Rectangle2D.Double(0, 0, getWidth(), getHeight()));
            }
            @Override protected void pointerDragged(double x, double y, MouseEvent event) {
                double local = orientation == HORIZONTAL_SPLIT ? getX() + x : getY() + y;
                setDividerLocation((int) local);
            }
            @Override protected boolean keyEvent(KeyEvent event) {
                if (event.getID() != KeyEvent.KEY_PRESSED) return false;
                switch (event.getKeyCode()) {
                case KeyEvent.VK_LEFT: case KeyEvent.VK_UP: setDividerLocation(getDividerLocation() - 10); break;
                case KeyEvent.VK_RIGHT: case KeyEvent.VK_DOWN: setDividerLocation(getDividerLocation() + 10); break;
                case KeyEvent.VK_HOME: setDividerLocation(0); break;
                case KeyEvent.VK_END: setDividerLocation((int) span()); break;
                default: return false;
                }
                return true;
            }
        };
        setLeftComponent(first);
        setRightComponent(second);
        add(divider);
    }
    public AbstractZoomableComponent getLeftComponent() { return first; }
    public AbstractZoomableComponent getRightComponent() { return second; }
    public void setLeftComponent(AbstractZoomableComponent value) { first = replace(first, value); }
    public void setRightComponent(AbstractZoomableComponent value) { second = replace(second, value); }
    public void setDividerLocation(double fraction) {
        if (!Double.isFinite(fraction) || fraction < 0 || fraction > 1) throw new IllegalArgumentException("Expected fraction 0..1");
        proportion = fraction;
        invalidate();
    }
    public void setDividerLocation(int pixels) {
        proportion = span() == 0 ? .5 : Math.max(0, Math.min(1, pixels / span()));
        invalidate();
    }
    public int getDividerLocation() {
        double minimum = Math.min(minimumPaneSize, span() / 2);
        return (int) Math.round(Math.max(minimum, Math.min(span() - minimum, span() * proportion)));
    }
    public void setMinimumPaneSize(double value) {
        if (!Double.isFinite(value) || value < 0) throw new IllegalArgumentException("Invalid minimum");
        minimumPaneSize = value;
        invalidate();
    }
    private double span() { return Math.max(0, (orientation == HORIZONTAL_SPLIT ? getWidth() : getHeight()) - DIVIDER_SIZE); }
    private AbstractZoomableComponent replace(AbstractZoomableComponent old, AbstractZoomableComponent value) {
        if (old == value) return old;
        if (value != null) add(value);
        if (old != null) remove(old);
        invalidate();
        return value;
    }
    @Override protected Dimension computePreferredSize() { return new Dimension(500, 220); }
    @Override public void layoutTree() {
        double position = getDividerLocation();
        double size = Math.min(DIVIDER_SIZE, orientation == HORIZONTAL_SPLIT ? getWidth() : getHeight());
        if (orientation == HORIZONTAL_SPLIT) {
            if (first != null) first.setBounds(0, 0, position, getHeight());
            divider.setBounds(position, 0, size, getHeight());
            if (second != null) second.setBounds(position + size, 0, Math.max(0, getWidth() - position - size), getHeight());
        }
        else {
            if (first != null) first.setBounds(0, 0, getWidth(), position);
            divider.setBounds(0, position, getWidth(), size);
            if (second != null) second.setBounds(0, position + size, getWidth(), Math.max(0, getHeight() - position - size));
        }
        if (first instanceof ZoomableContainer container) container.layoutTree();
        if (second instanceof ZoomableContainer container) container.layoutTree();
    }
}
