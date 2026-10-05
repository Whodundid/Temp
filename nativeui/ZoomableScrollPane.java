package com.example.swingzoom.nativeui;

import java.awt.Dimension;
import java.awt.event.MouseWheelEvent;
import javax.swing.Timer;

/** Both scrollbars stay visible; normal wheel scrolls, Shift+wheel scrolls horizontally. */
public class ZoomableScrollPane extends ZoomableContainer {
    //================
    // Static Fields
    //================

    public static final int AS_NEEDED = 0;
    public static final int ALWAYS = 1;
    public static final int NEVER = 2;
    public static final int AUTO_HIDE = 3;
    //========
    // Fields
    //========

    private final ZoomableViewport viewport = new ZoomableViewport();
    private final ZoomableScrollBar horizontal = new ZoomableScrollBar(ZoomableScrollBar.HORIZONTAL);
    private final ZoomableScrollBar vertical = new ZoomableScrollBar(ZoomableScrollBar.VERTICAL);
    private boolean layingOut;
    private int horizontalScrollBarPolicy = AS_NEEDED;
    private int verticalScrollBarPolicy = AS_NEEDED;
    private int autoHideDelay = 1200;
    private boolean autoHideActive;
    private final Timer autoHideTimer;
    private final Timer fadeTimer;
    private int fadeStep;

    //==============
    // Constructors
    //==============

    public ZoomableScrollPane() { this(null); }
    public ZoomableScrollPane(AbstractZoomableComponent view) {
        add(viewport);
        add(horizontal);
        add(vertical);
        viewport.setView(view);
        autoHideTimer = new Timer(autoHideDelay, event -> hideAutoScrollBars());
        autoHideTimer.setRepeats(false);
        fadeTimer = new Timer(40, event -> advanceFade());
        horizontal.getModel().addChangeListener(event -> {
            if (!layingOut) viewport.setViewPosition(horizontal.getValue(), viewport.getViewY());
        });
        vertical.getModel().addChangeListener(event -> {
            if (!layingOut) viewport.setViewPosition(viewport.getViewX(), vertical.getValue());
            revealAutoScrollBars();
        });
        horizontal.getModel().addChangeListener(event -> revealAutoScrollBars());
    }
    //=========
    // Getters
    //=========

    public ZoomableViewport getViewport() { return viewport; }
    public ZoomableScrollBar getVerticalScrollBar() { return vertical; }
    public ZoomableScrollBar getHorizontalScrollBar() { return horizontal; }
    public int getHorizontalScrollBarPolicy() { return horizontalScrollBarPolicy; }
    public int getVerticalScrollBarPolicy() { return verticalScrollBarPolicy; }
    public int getAutoHideDelay() { return autoHideDelay; }
    public void setViewportView(AbstractZoomableComponent view) { viewport.setView(view); }
    public void setHorizontalScrollBarPolicy(int policy) { horizontalScrollBarPolicy = validatePolicy(policy); revealAutoScrollBars(); invalidate(); }
    public void setVerticalScrollBarPolicy(int policy) { verticalScrollBarPolicy = validatePolicy(policy); revealAutoScrollBars(); invalidate(); }
    public void setAutoHideDelay(int milliseconds) {
        if (milliseconds < 0) throw new IllegalArgumentException("Auto-hide delay must be nonnegative");
        autoHideDelay = milliseconds;
        autoHideTimer.setInitialDelay(milliseconds);
        if (isAutoHidePolicy()) autoHideTimer.restart();
    }
    @Override protected Dimension computePreferredSize() { return new Dimension(260, 180); }
    @Override public void layoutTree() {
        if (layingOut) return;
        layingOut = true;
        try {
            var view = viewport.getView();
            double fullW = view == null ? getWidth() : view.getPreferredSize().width;
            double fullH = view == null ? getHeight() : view.getPreferredSize().height;
            boolean showVertical = shouldShow(verticalScrollBarPolicy, fullH, getHeight());
            boolean showHorizontal = shouldShow(horizontalScrollBarPolicy, fullW, getWidth());
            if (!showVertical && shouldShow(verticalScrollBarPolicy, fullH, getHeight() - 16)) showVertical = true;
            if (!showHorizontal && shouldShow(horizontalScrollBarPolicy, fullW, getWidth() - 16)) showHorizontal = true;
            double w = Math.max(0, getWidth() - (showVertical ? 16 : 0));
            double h = Math.max(0, getHeight() - (showHorizontal ? 16 : 0));
            viewport.setBounds(0, 0, w, h);
            horizontal.setBounds(0, h, w, 16);
            vertical.setBounds(w, 0, 16, h);
            horizontal.setVisible(showHorizontal);
            vertical.setVisible(showVertical);
            viewport.layoutTree();
            int contentW = (int) Math.ceil(view == null ? w : view.getWidth());
            int contentH = (int) Math.ceil(view == null ? h : view.getHeight());
            horizontal.getModel().setRangeProperties((int) viewport.getViewX(), (int) w, 0, contentW, horizontal.getModel().getValueIsAdjusting());
            vertical.getModel().setRangeProperties((int) viewport.getViewY(), (int) h, 0, contentH, vertical.getModel().getValueIsAdjusting());
        }
        finally { layingOut = false; }
    }
    @Override protected boolean mouseWheelMoved(MouseWheelEvent event) {
        layoutTree();
        var bar = event.isShiftDown() ? horizontal : vertical;
        bar.setValue(bar.getValue() + (int) Math.round(event.getPreciseWheelRotation() * 48));
        revealAutoScrollBars();
        // consume even at the edge so scrolling never unexpectedly changes zoom
        return true;
    }

    private boolean shouldShow(int policy, double content, double viewportSize) {
        return policy == ALWAYS || (policy == AUTO_HIDE && !autoHideActive) || (policy == AS_NEEDED && content > viewportSize);
    }

    private boolean isAutoHidePolicy() { return horizontalScrollBarPolicy == AUTO_HIDE || verticalScrollBarPolicy == AUTO_HIDE; }
    private void revealAutoScrollBars() {
        if (!isAutoHidePolicy()) return;
        autoHideActive = false;
        fadeTimer.stop();
        horizontal.setOpacity(1);
        vertical.setOpacity(1);
        horizontal.setVisible(horizontalScrollBarPolicy == AUTO_HIDE || horizontalScrollBarPolicy == ALWAYS || horizontal.isVisible());
        vertical.setVisible(verticalScrollBarPolicy == AUTO_HIDE || verticalScrollBarPolicy == ALWAYS || vertical.isVisible());
        invalidate();
        autoHideTimer.restart();
    }
    private void hideAutoScrollBars() {
        autoHideActive = true;
        fadeStep = 0;
        fadeTimer.start();
    }
    private void advanceFade() {
        fadeStep++;
        float opacity = Math.max(0, 1 - fadeStep / 6f);
        if (horizontalScrollBarPolicy == AUTO_HIDE) horizontal.setOpacity(opacity);
        if (verticalScrollBarPolicy == AUTO_HIDE) vertical.setOpacity(opacity);
        if (opacity == 0) {
            fadeTimer.stop();
            if (horizontalScrollBarPolicy == AUTO_HIDE) horizontal.setVisible(false);
            if (verticalScrollBarPolicy == AUTO_HIDE) vertical.setVisible(false);
            invalidate();
        }
    }
    private static int validatePolicy(int policy) {
        if (policy < AS_NEEDED || policy > AUTO_HIDE) throw new IllegalArgumentException("Invalid scrollbar policy");
        return policy;
    }
    @Override public void dispose() { autoHideTimer.stop(); fadeTimer.stop(); super.dispose(); }
}
