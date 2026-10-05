package com.example.swingzoom.nativeui;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** A simple action menu. Item definitions can be reused on each opening. */
public class ZoomableMenu extends ZoomableButton {
    //========
    // Fields
    //========

    private final List<ZoomableMenuItem> items = new ArrayList<>();

    //==============
    // Constructors
    //==============

    public ZoomableMenu(String title) {
        super(title);
        setOnAction(this::showPopup);
    }
    public void add(ZoomableMenuItem item) { items.add(Objects.requireNonNull(item)); }
    public void remove(ZoomableMenuItem item) { items.remove(item); }
    public List<ZoomableMenuItem> getItems() { return List.copyOf(items); }
    public void showPopup() {
        var canvas = getCanvas();
        if (canvas == null || !isEffectivelyEnabled() || items.isEmpty()) return;
        var contents = new ZoomableContainer(new ZoomableBoxLayout(ZoomableBoxLayout.Axis.Y, 2)) {
            @Override protected boolean keyEvent(java.awt.event.KeyEvent event) {
                if (event.getID() != java.awt.event.KeyEvent.KEY_PRESSED) return false;
                int direction = switch (event.getKeyCode()) {
                    case java.awt.event.KeyEvent.VK_UP -> -1;
                    case java.awt.event.KeyEvent.VK_DOWN -> 1;
                    default -> 0;
                };
                if (direction == 0) return false;
                var available = getChildren().stream().filter(child -> child.isFocusable() && child.isEffectivelyEnabled()).toList();
                if (available.isEmpty()) return true;
                int index = available.indexOf(canvas.getFocusedComponent());
                var next = available.get(Math.floorMod(index + direction, available.size()));
                next.requestFocus();
                next.scrollRectToVisible(new java.awt.geom.Rectangle2D.Double(0, 0, next.getWidth(), next.getHeight()));
                return true;
            }
        };
        int width = 180;
        for (var item : items) {
            width = Math.max(width, item.getPreferredSize().width);
            var row = new ZoomableMenuItem(item.getText(), () -> {
                canvas.closePopup();
                item.doClick();
            });
            row.setImage(item.getImage());
            row.setImageSize(item.getImageSize());
            row.setEnabled(item.isEnabled());
            contents.add(row);
        }
        var scroll = new ZoomableScrollPane(contents);
        canvas.showPopup(this, scroll, width + 16, Math.min(320, contents.getPreferredSize().height + 16));
    }
}
