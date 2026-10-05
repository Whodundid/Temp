package com.example.swingzoom.nativeui;

import java.awt.Dimension;
import java.awt.Color;
import java.awt.BasicStroke;
import java.awt.Cursor;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.Point2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.Objects;

/**
 * Canvas-native object, not an AWT component. Mutate the tree on the Swing EDT.
 * Bounds are parent-local logical units; zoom never changes them.
 */
public abstract class AbstractZoomableComponent {
    
    //========
    // Fields
    //========
    
    private double x;
    private double y;
    private double width;
    private double height;
    private boolean visible = true;
    private boolean enabled = true;
    private Dimension preferredSize;
    private Color borderColor;
    private double borderThickness;
    private boolean borderDashed;
    ZoomableContainer parent;
    Runnable repaintRequest;
    ZoomableComponentCanvas canvasHost;
    
    //==============
    // Constructors
    //==============
    
    protected AbstractZoomableComponent() {}
    
    //===========
    // Abstracts
    //===========
    
    protected abstract void paintComponent(Graphics2D graphics);
    
    //=========
    // Methods
    //=========
    
    public final void repaint() {
        if (parent != null) parent.repaint();
        else if (repaintRequest != null) repaintRequest.run();
    }
    
    public final void paint(Graphics2D graphics) {
        if (!visible || width == 0 || height == 0) return;
        Graphics2D local = (Graphics2D) graphics.create();
        try {
            local.translate(x, y);
            local.clip(new Rectangle2D.Double(0, 0, width, height));
            // content may change its transform or clip; keep the border in component coordinates
            Graphics2D content = (Graphics2D) local.create();
            try {
                paintComponent(content);
            }
            finally {
                content.dispose();
            }

            paintBorder(local);
        }
        finally {
            local.dispose();
        }
    }
    
    public final boolean isEffectivelyEnabled() {
        return isEnabled() && (parent == null || parent.isEffectivelyEnabled());
    }

    /** Converts local logical coordinates through ancestor content offsets (including scrolling). */
    public final Point2D localToWorld(Point2D point) {
        double px = point.getX();
        double py = point.getY();
        for (AbstractZoomableComponent current = this; current != null; current = current.parent) {
            px += current.getX();
            py += current.getY();
            if (current.parent != null) {
                px += current.parent.getContentOffsetX();
                py += current.parent.getContentOffsetY();
            }
        }
        return new Point2D.Double(px, py);
    }

    public final ZoomableComponentCanvas getCanvas() {
        return parent == null ? canvasHost : parent.getCanvas();
    }

    public final void requestFocus() {
        if (getCanvas() != null) getCanvas().setFocusedComponent(this);
    }

    /** Reveal this local rectangle in each enclosing viewport. */
    public final void scrollRectToVisible(Rectangle2D rectangle) {
        Rectangle2D current = (Rectangle2D) rectangle.clone();
        for (AbstractZoomableComponent child = this; child.parent != null; child = child.parent) {
            double x = current.getX() + child.getX();
            double y = current.getY() + child.getY();
            double w = current.getWidth();
            double h = current.getHeight();
            current.setRect(x, y, w, h);
            
            if (child.parent instanceof ZoomableViewport viewport) {
                viewport.reveal(current);
            }
            
            double ox = current.getX() + child.parent.getContentOffsetX();
            double oy = current.getY() + child.parent.getContentOffsetY();
            current.setRect(ox, oy, w, h);
        }
    }
    
    /** Coordinates passed to hitTest are local to this component. */
    public AbstractZoomableComponent hitTest(double localX, double localY) {
        return (visible && localX >= 0 && localY >= 0 && localX < width && localY < height) ? this : null;
    }
    
    //==================
    // Internal Methods
    //==================

    private void paintBorder(Graphics2D graphics) {
        // components without a border retain their existing appearance
        if (borderColor == null || borderThickness == 0) return;

        if (borderDashed) {
            float thickness = (float) borderThickness;
            float dash = Math.max(2, thickness * 4);
            graphics.setColor(borderColor);
            graphics.setStroke(new BasicStroke(
                thickness,
                BasicStroke.CAP_BUTT,
                BasicStroke.JOIN_MITER,
                10,
                new float[] { dash, dash },
                0
            ));
            double inset = borderThickness / 2;
            graphics.draw(new Rectangle2D.Double(
                inset,
                inset,
                Math.max(0, width - borderThickness),
                Math.max(0, height - borderThickness)
            ));
            return;
        }

        var outline = new Path2D.Double(Path2D.WIND_EVEN_ODD);
        var outer = new Rectangle2D.Double(0, 0, width, height);
        outline.append(outer, false);

        double innerWidth = width - borderThickness * 2;
        double innerHeight = height - borderThickness * 2;

        // a border thicker than the available space fills the component
        if (innerWidth > 0 && innerHeight > 0) {
            var inner = new Rectangle2D.Double(borderThickness, borderThickness, innerWidth, innerHeight);
            outline.append(inner, false);
        }

        graphics.setColor(borderColor);
        graphics.fill(outline);
    }
    
    protected Dimension computePreferredSize() {
        return new Dimension(80, 28);
    }
    
    protected final void invalidate() {
        if (this instanceof ZoomableContainer container) container.invalidateLayout();
        if (parent != null) parent.invalidateLayout();
        repaint();
    }
    
    protected void pointerStateChanged(boolean hovered, boolean pressed) {}
    protected void pointerPressed(double x, double y, MouseEvent event) {}
    protected void pointerDragged(double x, double y, MouseEvent event) {}
    protected void pointerReleased(double x, double y, MouseEvent event) {}
    protected void pointerCancelled() {}
    protected boolean mouseWheelMoved(MouseWheelEvent event) { return false; }
    protected void focusChanged(boolean focused) {}
    protected void caretTick() {}
    protected boolean keyEvent(KeyEvent event) { return false; }
    protected void activate() {}

    /** Permanently release external model subscriptions; remove from its owner before disposal. */
    public void dispose() {
        pointerCancelled();
        focusChanged(false);
    }
    
    //=========
    // Getters
    //=========
    
    public boolean isVisible() { return visible; }
    public boolean isEnabled() { return enabled; }
    public boolean isFocusable() { return false; }
    /** Cursor requested while this component is the deepest hovered target. */
    public Cursor getCursorHint() { return null; }
    public ZoomableContainer getParent() { return parent; }
    public double getX() { return x; }
    public double getY() { return y; }
    public double getWidth() { return width; }
    public double getHeight() { return height; }
    public Rectangle2D getBounds() { return new Rectangle2D.Double(x, y, width, height); }
    public Color getBorderColor() { return borderColor; }
    public double getBorderThickness() { return borderThickness; }
    public boolean isBorderDashed() { return borderDashed; }
    
    public Dimension getPreferredSize() {
        return preferredSize == null ? computePreferredSize() : new Dimension(preferredSize);
    }
    
    //=========
    // Setters
    //=========

    /** Paints an inside border over the content, without changing layout or hit bounds. */
    public void setBorder(Color color, double thickness) {
        setBorder(color, thickness, false);
    }

    /** Sets an inside border and optionally renders it with a repeating dash pattern. */
    public void setBorder(Color color, double thickness, boolean dashed) {
        Objects.requireNonNull(color, "Border color");

        // reject invalid dimensions before changing the current border
        if (!Double.isFinite(thickness) || thickness < 0) {
            throw new IllegalArgumentException("Border thickness must be finite and nonnegative");
        }

        borderColor = color;
        borderThickness = thickness;
        borderDashed = dashed;
        repaint();
    }

    /** Adds a one-logical-pixel border. */
    public void setBorder(Color color) {
        setBorder(color, 1);
    }

    public void clearBorder() {
        borderColor = null;
        borderThickness = 0;
        borderDashed = false;
        repaint();
    }
    
    public void setVisible(boolean value) {
        visible = value;
        invalidate();
    }
    
    public void setEnabled(boolean value) {
        enabled = value;
        repaint();
    }
    
    public void setX(double x) { setBounds(x, y, width, height); }
    public void setY(double y) { setBounds(x, y, width, height); }
    public void setWidth(double width) { setBounds(x, y, width, height); }
    public void setHeight(double height) { setBounds(x, y, width, height); }
    
    public void setBounds(double x, double y, double width, double height) {
        if (!Double.isFinite(x) ||
            !Double.isFinite(y) ||
            !Double.isFinite(width) ||
            !Double.isFinite(height) ||
            width < 0 ||
            height < 0
        ){
            throw new IllegalArgumentException("Bounds must be finite with nonnegative size");
        }
        
        if (this.x == x &&
            this.y == y &&
            this.width == width &&
            this.height == height
        ){
            return;
        }
        
        boolean resized = this.width != width || this.height != height;
        
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        
        if (resized && this instanceof ZoomableContainer container) {
            container.invalidateLayout();
        }
        if (parent != null) {
            parent.invalidateLayout();
        }
        
        repaint();
    }
    
    public final void setPreferredSize(Dimension size) {
        if (size != null && (size.width < 0 || size.height < 0)) {
            throw new IllegalArgumentException("Negative size");
        }
        
        preferredSize = size == null ? null : new Dimension(size);
        invalidate();
    }
    
}
