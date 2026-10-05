package com.example.swingzoom.nativeui;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.event.ActionListener;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.Objects;
import java.util.ArrayList;
import java.util.List;
import javax.swing.ButtonModel;
import javax.swing.DefaultButtonModel;

import eutil.colors.EColors;

/** Shared action, focus, and selection behavior for native buttons. */
public abstract class AbstractZoomableButton extends ZoomableLabel {

    //========
    // Fields
    //========

    private final ButtonModel model = new DefaultButtonModel();
    private Runnable onAction = () -> {};
    private final List<ActionListener> actionListeners = new ArrayList<>();
    private boolean hovered;
    private boolean pressed;
    private boolean focused;
    private int armedKey;
    ZoomableButtonGroup group;

    //==============
    // Constructors
    //==============

    protected AbstractZoomableButton(String text, BufferedImage image) {
        super(text, image);
        model.addChangeListener(event -> repaint());
        model.addActionListener(event -> {
            onAction.run();
            String cmd = (model.getActionCommand() == null) ? getText() : model.getActionCommand();
            var action = new ActionEvent(this, ActionEvent.ACTION_PERFORMED, cmd, event.getWhen(), event.getModifiers());
            for (var listener : List.copyOf(actionListeners)) {
                listener.actionPerformed(action);
            }
        });
    }

    //===========
    // Overrides
    //===========

    @Override public boolean isFocusable() { return true; }
    @Override public boolean isEnabled() { return super.isEnabled() && model.isEnabled(); }

    @Override
    protected void pointerStateChanged(boolean hovered, boolean pressed) {
        this.hovered = hovered;
        this.pressed = pressed;
        repaint();
    }

    @Override
    protected void focusChanged(boolean value) {
        focused = value;
        if (!value) armedKey = 0;
        repaint();
    }

    @Override
    protected void pointerCancelled() {
        pressed = false;
        armedKey = 0;
        repaint();
    }

    @Override
    protected boolean keyEvent(KeyEvent event) {
        if (event.getKeyCode() != KeyEvent.VK_SPACE && event.getKeyCode() != KeyEvent.VK_ENTER) return false;
        if (event.getID() == KeyEvent.KEY_PRESSED && armedKey == 0) armedKey = event.getKeyCode();
        if (event.getID() == KeyEvent.KEY_RELEASED && armedKey == event.getKeyCode()) {
            armedKey = 0;
            doClick();
        }
        repaint();
        return true;
    }

    @Override protected void activate() { doClick(); }

    @Override
    protected void paintComponent(Graphics2D g) {
        Color color = EColors.pdgray;
        
        if (!isEffectivelyEnabled()) color = EColors.vdgray;
        if (pressed || armedKey != 0 || isSelected()) color = EColors.yellow;
        if (hovered) color = EColors.dgray;
        
        g.setColor(color);
        double w = Math.max(0, getWidth() - 1);
        double h = Math.max(0, getHeight() - 1);
        var shape = new RoundRectangle2D.Double(0.5, 0.5, w, h, 8, 8);
        g.fill(shape);
        g.setColor(focused ? EColors.lgray : EColors.dgray);
        g.draw(shape);
        paintContent(g, true);
    }
    
    @Override public void setEnabled(boolean value) {
        super.setEnabled(value);
        model.setEnabled(value);
        if (!value) pointerCancelled();
    }
    
    //=========
    // Methods
    //=========

    public void doClick() {
        if (!isEffectivelyEnabled()) return;
        if (isToggle()) {
            setSelected(group == null ? !isSelected() : true);
        }
        
        model.setArmed(true);
        model.setPressed(true);
        model.setPressed(false);
        model.setArmed(false);
    }

    public void addActionListener(ActionListener listener) { actionListeners.add(Objects.requireNonNull(listener)); }
    public void removeActionListener(ActionListener listener) { actionListeners.remove(listener); }
    protected boolean isToggle() { return false; }

    //=========
    // Getters
    //=========

    public ButtonModel getModel() { return model; }
    public boolean isSelected() { return model.isSelected(); }
    protected boolean hasFocus() { return focused; }

    //=========
    // Setters
    //=========

    public void setOnAction(Runnable action) { onAction = Objects.requireNonNull(action); }
    public void setSelected(boolean value) {
        if (group != null) group.setSelected(this, value);
        else model.setSelected(value);
    }
    
}
