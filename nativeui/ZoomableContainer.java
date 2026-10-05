package com.example.swingzoom.nativeui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Ordered children: last added paints on top. Children are clipped to the
 * container.
 */
public class ZoomableContainer extends AbstractZoomableComponent {
    
    //========
    // Fields
    //========
    
    private final List<AbstractZoomableComponent> children = new ArrayList<>();
    private final Map<AbstractZoomableComponent, Object> constraints = new IdentityHashMap<>();
    private ZoomableLayout layout;
    private boolean layoutDirty = true;
    private Color background;
    
    //==============
    // Constructors
    //==============
    
    public ZoomableContainer() {
        this(null);
    }
    public ZoomableContainer(ZoomableLayout layout) {
        this.layout = layout;
    }
    
    //===========
    // Overrides
    //===========
    
    @Override
    protected void paintComponent(Graphics2D g) {
        layoutTree();
        if (background != null) {
            g.setColor(background);
            g.fill(new Rectangle2D.Double(0, 0, getWidth(), getHeight()));
        }
        g.translate(getContentOffsetX(), getContentOffsetY());
        for (var child : children) {
            child.paint(g);
        }
    }
    
    @Override
    protected Dimension computePreferredSize() {
        return ((layout == null) ? ZoomableNullLayout.INSTANCE : layout).preferredSize(this);
    }
    
    @Override
    public AbstractZoomableComponent hitTest(double x, double y) {
        if (super.hitTest(x, y) == null) return null;
        
        layoutTree();
        for (int i = children.size() - 1; i >= 0; i--) {
            var child = children.get(i);
            var hit = child.hitTest(x - getContentOffsetX() - child.getX(), y - getContentOffsetY() - child.getY());
            
            if (hit != null) {
                return hit;
            }
        }
        
        return this;
    }
    
    //=========
    // Methods
    //=========
    
    public void add(AbstractZoomableComponent child) {
        add(child, null);
    }
    
    public void add(AbstractZoomableComponent child, Object constraint) {
        Objects.requireNonNull(child);
        for (AbstractZoomableComponent p = this; p != null; p = p.parent) {
            if (p == child) {
                throw new IllegalArgumentException("Component tree cannot contain cycles");
            }
        }
        
        if (child.parent != null || child.repaintRequest != null) {
            throw new IllegalArgumentException("Remove component from its owner first");
        }
        
        if (layout != null) {
            layout.validateConstraint(this, child, constraint);
        }
        
        children.add(child);
        constraints.put(child, constraint);
        child.parent = this;
        invalidate();
    }
    
    public void remove(AbstractZoomableComponent child) {
        if (children.remove(child)) {
            constraints.remove(child);
            child.parent = null;
            invalidate();
        }
    }

    @Override public void dispose() {
        for (var child : List.copyOf(children)) child.dispose();
        super.dispose();
    }
    
    public void layoutTree() {
        if (layoutDirty) {
            if (layout != null) {
                layout.layout(this);
            }
            layoutDirty = false;
        }
        
        for (var child : children) {
            if (child.isVisible() && child instanceof ZoomableContainer c) {
                c.layoutTree();
            }
        }
    }
    
    //==================
    // Internal Methods
    //==================
    
    protected void invalidateLayout() {
        layoutDirty = true;
        if (parent != null) {
            parent.invalidateLayout();
        }
    }
    
    //=========
    // Getters
    //=========
    
    public List<AbstractZoomableComponent> getChildren() {
        return Collections.unmodifiableList(children);
    }
    
    public Object getConstraint(AbstractZoomableComponent child) {
        return constraints.get(child);
    }

    public double getContentOffsetX() { return 0; }
    public double getContentOffsetY() { return 0; }
    
    //=========
    // Setters
    //=========
    
    public void setLayout(ZoomableLayout value) {
        if (value != null) {
            for (var child : children) {
                value.validateConstraint(this, child, constraints.get(child));
            }
        }
        
        layout = value;
        invalidate();
    }
    
    public void setBackground(Color color) {
        background = color;
        repaint();
    }
    
}
