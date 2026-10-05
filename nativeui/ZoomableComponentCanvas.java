package com.example.swingzoom.nativeui;

import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.awt.event.MouseWheelEvent;
import java.awt.event.MouseWheelListener;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import eutil.colors.EColors;

/**
 * Sole Swing drawing surface. No backing Swing widgets, caches, or global event
 * hooks.
 */
public final class ZoomableComponentCanvas
    extends JComponent
    implements MouseListener, MouseWheelListener, MouseMotionListener, KeyListener
{
    //========
    // Fields
    //========
    
    private final ZoomableContainer root;
    private double zoom = 1;
    private double offsetX = 30;
    private double offsetY = 30;
    private Point panAnchor;
    private AbstractZoomableComponent hovered;
    private AbstractZoomableComponent captured;
    private AbstractZoomableComponent focused;
    private final Timer caretTimer;
    private ZoomableContainer popup;
    private AbstractZoomableComponent popupOwner;
    private AbstractZoomableComponent popupPreviousFocus;
    private Point2D popupAnchor;
    private boolean wheelScrollsContent = true;
    
    //==============
    // Constructors
    //==============
    
    public ZoomableComponentCanvas(ZoomableContainer root) {
        this.root = Objects.requireNonNull(root);
        if (root.parent != null || root.repaintRequest != null) {
            throw new IllegalArgumentException("Root already owned");
        }
        
        root.repaintRequest = this::repaint;
        root.canvasHost = this;
        setOpaque(true);
        setBackground(EColors.lsteel);
        setFocusable(true);
        
        addMouseListener(this);
        addMouseMotionListener(this);
        addMouseWheelListener(this);
        addKeyListener(this);
        setFocusTraversalKeysEnabled(false);
        
        caretTimer = new Timer(500, e -> {
            validateFocus();
            if (focused != null) focused.caretTick();
        });
        
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                cancelPointer();
                panAnchor = null;
                caretTimer.stop();
                if (focused != null) focused.focusChanged(false);
                closePopup();
            }
            @Override
            public void focusGained(FocusEvent e) {
                validateFocus();
                if (focused != null) {
                    focused.focusChanged(true);
                    caretTimer.start();
                }
            }
        });
    }
    
    //===========
    // Overrides
    //===========
    
    @Override public void mouseClicked(MouseEvent e) {}
    @Override public void mouseEntered(MouseEvent e) {}
    @Override public void keyPressed(KeyEvent event) { routeKeyEvent(event); }
    @Override public void keyReleased(KeyEvent event) { routeKeyEvent(event); }
    @Override public void keyTyped(KeyEvent event) { routeKeyEvent(event); }
    
    @Override
    public void mouseWheelMoved(MouseWheelEvent e) {
        updateHover(e.getPoint());
        if (popup != null && !isInPopup(hovered)) {
            closePopup();
            updateHover(e.getPoint());
        }
        
        if (wheelScrollsContent && !e.isControlDown()) {
            for (var current = hovered; current != null; current = current.getParent()) {
                if (current.isEffectivelyEnabled() && current.mouseWheelMoved(e)) {
                    e.consume();
                    updateHover(e.getPoint());
                    return;
                }
            }
        }
        
        zoomAt(e.getPoint(), zoom * Math.pow(1.12, -e.getPreciseWheelRotation()));
        updateHover(e.getPoint());
    }
    
    @Override
    public void mousePressed(MouseEvent e) {
        requestFocusInWindow();
        if (SwingUtilities.isMiddleMouseButton(e) || SwingUtilities.isRightMouseButton(e)) {
            closePopup();
            cancelPointer();
            panAnchor = e.getPoint();
        }
        else if (SwingUtilities.isLeftMouseButton(e) && panAnchor == null) {
            updateHover(e.getPoint());
            if (popup != null && !isInPopup(hovered)) {
                closePopup();
                // Dismissal consumes the click; do not activate content behind a popup.
                return;
            }
            
            captured = (hovered != null && hovered.isEffectivelyEnabled()) ? hovered : null;
            setFocusedComponent(captured != null && captured.isFocusable() ? captured : null);
            if (captured != null) {
                var local = screenToLocal(captured, e.getPoint());
                captured.pointerPressed(local.getX(), local.getY(), e);
            }
            
            refreshPointer();
        }
    }
    
    @Override
    public void mouseDragged(MouseEvent e) {
        if (panAnchor != null) {
            offsetX += e.getX() - panAnchor.x;
            offsetY += e.getY() - panAnchor.y;
            panAnchor = e.getPoint();
            repaint();
        }
        else {
            updateHover(e.getPoint());
            if (captured != null && isAttachedAndActive(captured)) {
                var local = screenToLocal(captured, e.getPoint());
                captured.pointerDragged(local.getX(), local.getY(), e);
            }
        }
    }
    
    @Override
    public void mouseMoved(MouseEvent e) {
        updateHover(e.getPoint());
    }
    
    @Override
    public void mouseExited(MouseEvent e) {
        setHovered(null);
    }
    
    @Override
    public void mouseReleased(MouseEvent e) {
        if (SwingUtilities.isMiddleMouseButton(e) || SwingUtilities.isRightMouseButton(e)) {
            panAnchor = null;
            updateHover(e.getPoint());
        }
        else if (SwingUtilities.isLeftMouseButton(e)) {
            updateHover(e.getPoint());
            var target = captured;
            captured = null;
            if (target != null) {
                target.pointerStateChanged(target == hovered, false);
                if (isAttachedAndActive(target)) {
                    var local = screenToLocal(target, e.getPoint());
                    target.pointerReleased(local.getX(), local.getY(), e);
                }
                else {
                    target.pointerCancelled();
                }
            }
            
            if (target != null && target == hovered && target.isEffectivelyEnabled()) {
                target.activate();
            }
        }
    }
    
    @Override
    public void removeNotify() {
        cancelPointer();
        closePopup();
        setFocusedComponent(null);
        caretTimer.stop();
        panAnchor = null;
        super.removeNotify();
    }
    
    @Override
    protected void paintComponent(Graphics graphics) {
        root.layoutTree();
        validateFocus();
        
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setColor(getBackground());
            g.fillRect(0, 0, getWidth(), getHeight());
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            g.transform(getViewTransform());
            root.paint(g);
            
            if (popup != null) {
                popup.paint(g);
            }
        }
        finally {
            g.dispose();
        }
    }
    
    //=========
    // Methods
    //=========
    
    public Point2D screenToWorld(Point2D screen) {
        return new Point2D.Double((screen.getX() - offsetX) / zoom, (screen.getY() - offsetY) / zoom);
    }
    
    public void zoomAt(Point2D anchor, double requestedZoom) {
        if (!Double.isFinite(requestedZoom) || requestedZoom <= 0) {
            throw new IllegalArgumentException("Invalid zoom");
        }
        
        Point2D world = screenToWorld(anchor);
        closePopup();
        zoom = Math.max(0.1, Math.min(4, requestedZoom));
        offsetX = anchor.getX() - world.getX() * zoom;
        offsetY = anchor.getY() - world.getY() * zoom;
        cancelPointer();
        repaint();
    }
    
    //=========
    // Getters
    //=========
    
    public ZoomableContainer getRoot() { return root; }
    public double getZoom() { return zoom; }
    public AbstractZoomableComponent getFocusedComponent() {
        validateFocus();
        return focused;
    }

    public AffineTransform getViewTransform() {
        var transform = AffineTransform.getTranslateInstance(offsetX, offsetY);
        transform.scale(zoom, zoom);
        return transform;
    }
    
    //=========
    // Setters
    //=========

    /** Logical focus inside this canvas; native window focus remains on the canvas. */
    public void setFocusedComponent(AbstractZoomableComponent component) {
        if (component != null && (!component.isFocusable() || !isAttachedAndActive(component))) {
            throw new IllegalArgumentException("Focus target must be an enabled, visible descendant");
        }
        
        if (focused == component) return;
        
        if (focused != null) {
            focused.focusChanged(false);
        }
        
        focused = component;
        if (focused != null) {
            focused.focusChanged(isFocusOwner());
        }
        
        if (focused != null && isFocusOwner()) {
            caretTimer.start();
        }
        else {
            caretTimer.stop();
        }
        
        repaint();
    }

    public void setWheelScrollsContent(boolean value) { wheelScrollsContent = value; }
    public boolean isPopupVisible() { return popup != null; }

    /** One canvas-owned popup above ancestor clips. Contents must be unowned. */
    public void showPopup(AbstractZoomableComponent owner, AbstractZoomableComponent contents, double width, double height) {
        if (!isAttachedAndActive(owner)) return;
        
        if (!Double.isFinite(width) || !Double.isFinite(height) || width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Invalid popup size");
        }
        
        if (contents.getParent() != null || contents.getCanvas() != null) {
            throw new IllegalArgumentException("Popup content already owned");
        }
        
        closePopup();
        root.layoutTree();
        
        var anchor = owner.localToWorld(new Point2D.Double(0, owner.getHeight()));
        var topLeft = screenToWorld(new Point2D.Double(0, 0));
        var bottomRight = screenToWorld(new Point2D.Double(getWidth(), getHeight()));
        
        width = Math.min(width, Math.max(1, bottomRight.getX() - topLeft.getX()));
        height = Math.min(height, Math.max(1, bottomRight.getY() - topLeft.getY()));
        double x = Math.max(topLeft.getX(), Math.min(anchor.getX(), bottomRight.getX() - width));
        double y = anchor.getY();
        
        if (y + height > bottomRight.getY()) {
            y = anchor.getY() - owner.getHeight() - height;
        }
        y = Math.max(topLeft.getY(), Math.min(y, bottomRight.getY() - height));
        
        popupPreviousFocus = focused;
        popupOwner = owner;
        popupAnchor = anchor;
        popup = new ZoomableContainer(new ZoomableBorderLayout());
        popup.setBounds(x, y, width, height);
        popup.repaintRequest = this::repaint;
        popup.canvasHost = this;
        popup.add(contents);
        popup.layoutTree();
        
        var targets = new ArrayList<AbstractZoomableComponent>();
        collectFocusTargets(popup, targets);
        
        if (!targets.isEmpty()) {
            setFocusedComponent(targets.get(0));
        }
        
        repaint();
    }

    public void closePopup() {
        if (popup == null) return;
        if (isInPopup(captured)) cancelPointer();
        if (isInPopup(focused)) setFocusedComponent(null);
        
        var restore = popupPreviousFocus;
        var old = popup;
        popup = null;
        popupOwner = null;
        popupAnchor = null;
        popupPreviousFocus = null;
        
        for (var child : List.copyOf(old.getChildren())) {
            old.remove(child);
            child.dispose();
        }
        
        old.canvasHost = null;
        old.repaintRequest = null;
        
        if (restore != null && isAttachedAndActive(restore)) {
            setFocusedComponent(restore);
        }
        
        setHovered(null);
        repaint();
    }

    //==================
    // Internal Methods
    //==================
    
    private void routeKeyEvent(KeyEvent event) {
        validateFocus();
        if (popup != null && event.getID() == KeyEvent.KEY_PRESSED && event.getKeyCode() == KeyEvent.VK_ESCAPE) {
            closePopup();
            event.consume();
            return;
        }
        if (event.getKeyCode() == KeyEvent.VK_TAB && event.getID() == KeyEvent.KEY_PRESSED) {
            var targets = new ArrayList<AbstractZoomableComponent>();
            collectFocusTargets(popup == null ? root : popup, targets);
            if (!targets.isEmpty()) {
                int index = targets.indexOf(focused);
                int next = index < 0 ? (event.isShiftDown() ? targets.size() - 1 : 0) : Math.floorMod(index + (event.isShiftDown() ? -1 : 1), targets.size());
                setFocusedComponent(targets.get(next));
                focused.scrollRectToVisible(new Rectangle2D.Double(0, 0, Math.min(32, focused.getWidth()), Math.min(32, focused.getHeight())));
            }
            else if (event.isShiftDown()) transferFocusBackward();
            else transferFocus();
            event.consume();
        }
        else {
            for (var current = focused; current != null; current = current.getParent()) {
                if (current.keyEvent(event)) {
                    event.consume();
                    break;
                }
            }
        }
    }

    private void collectFocusTargets(AbstractZoomableComponent component,
                                     List<AbstractZoomableComponent> targets) {
        if (!component.isVisible() || !component.isEnabled()) return;
        if (component.isFocusable()) targets.add(component);
        if (component instanceof ZoomableContainer container) {
            for (var child : container.getChildren()) collectFocusTargets(child, targets);
        }
    }

    private boolean isAttachedAndActive(AbstractZoomableComponent component) {
        for (var current = component; current != null; current = current.getParent()) {
            if (!current.isVisible() || !current.isEnabled()) return false;
            if (current == root || current == popup) return true;
        }
        return false;
    }

    private void validateFocus() {
        if (popupOwner != null && (!isAttachedAndActive(popupOwner)
            || !popupOwner.localToWorld(new Point2D.Double(0, popupOwner.getHeight())).equals(popupAnchor))) closePopup();
        if (focused != null && !isAttachedAndActive(focused)) setFocusedComponent(null);
        if (captured != null && !isAttachedAndActive(captured)) cancelPointer();
    }

    private Point2D screenToLocal(AbstractZoomableComponent component, Point2D screen) {
        var point = screenToWorld(screen);
        var origin = component.localToWorld(new Point2D.Double());
        return new Point2D.Double(point.getX() - origin.getX(), point.getY() - origin.getY());
    }
    
    private void updateHover(Point p) {
        validateFocus();
        if (!contains(p)) {
            setHovered(null);
            return;
        }
        
        var world = screenToWorld(p);
        if (popup != null) {
            var hit = popup.hitTest(world.getX() - popup.getX(), world.getY() - popup.getY());
            if (hit != null) {
                setHovered(hit);
                return;
            }
        }
        setHovered(root.hitTest(world.getX() - root.getX(), world.getY() - root.getY()));
    }
    
    private void setHovered(AbstractZoomableComponent next) {
        if (hovered != next && hovered != null) {
            hovered.pointerStateChanged(false, false);
        }
        
        hovered = next;
        
        var cursor = (next == null || next.getCursorHint() == null) ? Cursor.getDefaultCursor() : next.getCursorHint();
        setCursor(cursor);
        refreshPointer();
    }
    
    private void refreshPointer() {
        if (captured != null && captured != hovered) {
            captured.pointerStateChanged(false, false);
        }
        
        if (hovered != null) {
            hovered.pointerStateChanged(true, hovered == captured && hovered.isEffectivelyEnabled());
        }
    }
    
    private void cancelPointer() {
        if (captured != null) {
            captured.pointerStateChanged(false, false);
            captured.pointerCancelled();
        }
        
        captured = null;
        setHovered(null);
    }

    private boolean isInPopup(AbstractZoomableComponent component) {
        for (var current = component; current != null; current = current.getParent()) {
            if (current == popup) return true;
        }
        return false;
    }
    
}
