package com.example.swingzoom.nativeui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.util.Objects;
import javax.swing.BoundedRangeModel;
import javax.swing.DefaultBoundedRangeModel;
import javax.swing.event.ChangeListener;

/** Determinate progress. Model updates and component mutations belong on the EDT. */
public class ZoomableProgressBar extends AbstractZoomableComponent {
    //========
    // Fields
    //========

    private BoundedRangeModel model;
    private final ChangeListener modelListener = event -> repaint();
    private boolean stringPainted = true;
    private String string;

    //==============
    // Constructors
    //==============

    public ZoomableProgressBar() { this(0, 100); }
    public ZoomableProgressBar(int minimum, int maximum) {
        setModel(new DefaultBoundedRangeModel(minimum, 0, minimum, maximum));
    }

    //=========
    // Getters
    //=========

    public BoundedRangeModel getModel() { return model; }
    public int getValue() { return model.getValue(); }
    //=========
    // Setters
    //=========

    public void setValue(int value) { model.setValue(value); }
    public void setStringPainted(boolean value) { stringPainted = value; repaint(); }
    public void setString(String value) { string = value; repaint(); }
    public void setModel(BoundedRangeModel value) {
        Objects.requireNonNull(value);
        if (model != null) model.removeChangeListener(modelListener);
        model = value;
        model.addChangeListener(modelListener);
        repaint();
    }

    @Override protected Dimension computePreferredSize() { return new Dimension(200, 28); }
    @Override protected void paintComponent(Graphics2D g) {
        double span = (double) model.getMaximum() - model.getMinimum();
        double fraction = span == 0 ? 0 : (model.getValue() - (double) model.getMinimum()) / span;
        g.setColor(new Color(35, 43, 55));
        g.fill(new Rectangle2D.Double(0, 0, getWidth(), getHeight()));
        g.setColor(isEffectivelyEnabled() ? new Color(57, 150, 122) : Color.GRAY);
        g.fill(new Rectangle2D.Double(0, 0, getWidth() * fraction, getHeight()));
        if (stringPainted) {
            String text = string == null ? Math.round(fraction * 100) + "%" : string;
            g.setColor(Color.WHITE);
            var metrics = g.getFontMetrics();
            g.drawString(text, (float) (getWidth() - metrics.stringWidth(text)) / 2,
                (float) (getHeight() - metrics.getHeight()) / 2 + metrics.getAscent());
        }
    }
    @Override public void dispose() { model.removeChangeListener(modelListener); super.dispose(); }
}
