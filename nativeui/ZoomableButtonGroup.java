package com.example.swingzoom.nativeui;

import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.event.ChangeListener;

/** Exclusive selection independent of visual containment. */
public final class ZoomableButtonGroup {
    //========
    // Fields
    //========

    private final Map<AbstractZoomableButton, ChangeListener> buttons = new LinkedHashMap<>();
    private AbstractZoomableButton selection;
    private boolean updating;

    //=========
    // Methods
    //=========

    public void add(AbstractZoomableButton button) {
        if (buttons.containsKey(button)) return;
        if (button.group != null) button.group.remove(button);
        button.group = this;
        ChangeListener listener = event -> {
            if (updating) return;
            if (button.isSelected()) select(button);
            else if (selection == button) selection = null;
        };
        buttons.put(button, listener);
        button.getModel().addChangeListener(listener);
        if (button.isSelected()) {
            if (selection == null) select(button);
            else button.getModel().setSelected(false);
        }
    }

    public void remove(AbstractZoomableButton button) {
        var listener = buttons.remove(button);
        if (listener == null) return;
        button.getModel().removeChangeListener(listener);
        button.group = null;
        if (selection == button) selection = null;
    }

    //=========
    // Getters
    //=========

    public AbstractZoomableButton getSelection() { return selection; }

    //=========
    // Setters
    //=========

    public void clearSelection() { select(null); }
    public void setSelected(AbstractZoomableButton button, boolean selected) {
        if (!buttons.containsKey(button)) throw new IllegalArgumentException("Button not in group");
        if (selected) select(button);
        else if (selection != button) button.getModel().setSelected(false);
    }

    private void select(AbstractZoomableButton button) {
        updating = true;
        try {
            selection = button;
            for (var item : buttons.keySet()) item.getModel().setSelected(item == button);
        }
        finally { updating = false; }
    }
}
