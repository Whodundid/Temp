package com.example.swingzoom.nativeui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;

public class ZoomableTabbedPane extends ZoomableContainer {
    //====================
    // Static Classes/Enums
    //====================

    private record Tab(String title, AbstractZoomableComponent component) {}
    //========
    // Fields
    //========

    private final List<Tab> tabs = new ArrayList<>();
    private final List<ChangeListener> listeners = new ArrayList<>();
    private int selectedIndex = -1;
    private final AbstractZoomableComponent strip = new AbstractZoomableComponent() {
        private boolean focused;
        @Override public boolean isFocusable() { return true; }
        @Override protected void focusChanged(boolean value) { focused = value; repaint(); }
        @Override protected void paintComponent(Graphics2D g) {
            if (tabs.isEmpty()) return;
            double width = getWidth() / tabs.size();
            for (int i = 0; i < tabs.size(); i++) {
                var item = (Graphics2D) g.create();
                try {
                    item.clip(new java.awt.geom.Rectangle2D.Double(i * width, 0, width, getHeight()));
                    item.setColor(i == selectedIndex ? new Color(55, 94, 145) : new Color(40, 48, 62));
                    item.fill(new java.awt.geom.Rectangle2D.Double(i * width, 0, width - 1, getHeight()));
                    item.setColor(Color.WHITE);
                    item.setFont(new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.PLAIN, 14));
                    item.drawString(tabs.get(i).title(), (float) (i * width + 8), 21);
                    if (focused && i == selectedIndex) item.draw(new java.awt.geom.Rectangle2D.Double(i * width + .5, .5, Math.max(0, width - 2), getHeight() - 1));
                }
                finally { item.dispose(); }
            }
        }
        @Override protected void pointerPressed(double x, double y, MouseEvent event) {
            if (!tabs.isEmpty() && getWidth() > 0) setSelectedIndex(Math.min(tabs.size() - 1, (int) (x * tabs.size() / getWidth())));
        }
        @Override protected boolean keyEvent(KeyEvent event) {
            if (event.getID() != KeyEvent.KEY_PRESSED || tabs.isEmpty()) return false;
            int direction = switch (event.getKeyCode()) {
                case KeyEvent.VK_LEFT, KeyEvent.VK_UP -> -1;
                case KeyEvent.VK_RIGHT, KeyEvent.VK_DOWN -> 1;
                default -> 0;
            };
            if (direction == 0) return false;
            setSelectedIndex(Math.floorMod(selectedIndex + direction, tabs.size()));
            return true;
        }
    };

    //==============
    // Constructors
    //==============

    public ZoomableTabbedPane() { add(strip); }
    public void addTab(String title, AbstractZoomableComponent component) {
        java.util.Objects.requireNonNull(title);
        add(component);
        tabs.add(new Tab(title, component));
        component.setVisible(false);
        if (selectedIndex < 0) setSelectedIndex(0);
        invalidate();
    }
    public void removeTabAt(int index) {
        var tab = tabs.remove(index);
        boolean restoreFocus = false;
        if (getCanvas() != null) {
            for (var current = getCanvas().getFocusedComponent(); current != null; current = current.getParent()) {
                if (current == tab.component()) restoreFocus = true;
            }
        }
        remove(tab.component());
        int next = tabs.isEmpty() ? -1 : Math.min(selectedIndex > index ? selectedIndex - 1 : selectedIndex, tabs.size() - 1);
        selectedIndex = next;
        for (int i = 0; i < tabs.size(); i++) tabs.get(i).component().setVisible(i == next);
        if (restoreFocus) strip.requestFocus();
        invalidate();
        for (var listener : List.copyOf(listeners)) listener.stateChanged(new ChangeEvent(this));
    }
    public int getTabCount() { return tabs.size(); }
    public int getSelectedIndex() { return selectedIndex; }
    public AbstractZoomableComponent getComponentAt(int index) { return tabs.get(index).component(); }
    public void addChangeListener(ChangeListener listener) { listeners.add(listener); }
    public void removeChangeListener(ChangeListener listener) { listeners.remove(listener); }
    public void setSelectedIndex(int index) {
        if (index < -1 || index >= tabs.size() || (index == -1 && !tabs.isEmpty())) throw new IllegalArgumentException("Invalid tab index");
        if (selectedIndex == index) return;
        boolean moveFocus = false;
        if (getCanvas() != null && selectedIndex >= 0) {
            var selected = tabs.get(selectedIndex).component();
            for (var current = getCanvas().getFocusedComponent(); current != null; current = current.getParent()) {
                if (current == selected) moveFocus = true;
            }
        }
        selectedIndex = index;
        for (int i = 0; i < tabs.size(); i++) tabs.get(i).component().setVisible(i == index);
        if (moveFocus) strip.requestFocus();
        invalidate();
        for (var listener : List.copyOf(listeners)) listener.stateChanged(new ChangeEvent(this));
    }
    @Override protected Dimension computePreferredSize() { return new Dimension(400, 260); }
    @Override public void layoutTree() {
        double header = Math.min(32, getHeight());
        strip.setBounds(0, 0, getWidth(), header);
        for (var tab : tabs) {
            tab.component().setBounds(0, header, getWidth(), Math.max(0, getHeight() - header));
            if (tab.component().isVisible() && tab.component() instanceof ZoomableContainer container) container.layoutTree();
        }
    }
}
