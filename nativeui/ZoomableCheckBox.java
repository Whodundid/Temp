package com.example.swingzoom.nativeui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;

public class ZoomableCheckBox extends ZoomableToggleButton {
    //==============
    // Constructors
    //==============

    public ZoomableCheckBox(String text) { super(text); }
    public ZoomableCheckBox(String text, boolean selected) { super(text, selected); }
    //================
    // Default Methods
    //================

    protected boolean isRound() { return false; }

    @Override protected Dimension computePreferredSize() {
        var size = super.computePreferredSize();
        return new Dimension(size.width + 28, Math.max(30, size.height));
    }

    @Override protected void paintComponent(Graphics2D g) {
        double y = (getHeight() - 18) / 2;
        var shape = isRound() ? new Ellipse2D.Double(5, y, 18, 18) : new Rectangle2D.Double(5, y, 18, 18);
        g.setColor(isSelected() ? new Color(67, 131, 201) : new Color(35, 43, 55));
        g.fill(shape);
        g.setColor(hasFocus() ? Color.WHITE : new Color(140, 160, 185));
        g.draw(shape);
        if (isSelected()) {
            g.setColor(isEffectivelyEnabled() ? Color.WHITE : Color.GRAY);
            if (isRound()) g.fill(new Ellipse2D.Double(10, y + 5, 8, 8));
            else {
                g.drawLine(9, (int) y + 9, 13, (int) y + 13);
                g.drawLine(13, (int) y + 13, 20, (int) y + 5);
            }
        }
        var content = (Graphics2D) g.create();
        try {
            content.translate(28, 0);
            paintContent(content, false);
        }
        finally { content.dispose(); }
    }
}
