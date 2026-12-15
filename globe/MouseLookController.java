package globe;

import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.util.BitSet;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;


/** EDT-owned held-button controls; AWT continues delivering drags outside the component. */
public final class MouseLookController extends MouseAdapter implements KeyListener, FocusListener {

    //========
    // Fields
    //========

    private final JComponent panel;
    private final GlobeCamera camera;
    private final Runnable toggleHelp;
    private final Runnable close;
    private final BitSet keys = new BitSet();
    private boolean left;
    private boolean right;
    private boolean surfaceGesture;
    private int lastX;
    private int lastY;

    //==============
    // Constructors
    //==============

    public MouseLookController(JComponent panel, GlobeCamera camera) {
        this(panel, camera, () -> {
        }, () -> {
        });
    }

    public MouseLookController(JComponent panel, GlobeCamera camera, Runnable toggleHelp, Runnable close) {
        this.panel = panel;
        this.camera = camera;
        this.toggleHelp = toggleHelp;
        this.close = close;
    }

    //===========
    // Overrides
    //===========

    @Override
    public void mousePressed(MouseEvent e) {
        panel.requestFocusInWindow();
        lastX = e.getX();
        lastY = e.getY();

        if (SwingUtilities.isMiddleMouseButton(e)) {
            camera.home();
            clear();

            return;
        }
        if (SwingUtilities.isLeftMouseButton(e)) left = true;

        if (SwingUtilities.isRightMouseButton(e)) {
            right = true;
            surfaceGesture = !camera.isFree() && !controlDown(e) && camera.beginSurfaceOrbit();
        }
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        if (SwingUtilities.isLeftMouseButton(e)) left = false;

        if (SwingUtilities.isRightMouseButton(e)) {
            right = false;
            surfaceGesture = false;
        }

        lastX = e.getX();
        lastY = e.getY();
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        int dx = e.getX() - lastX, dy = e.getY() - lastY;
        lastX = e.getX();
        lastY = e.getY();
        if (!left && !right) return;

        if (right && controlDown(e)) {
            camera.rollAroundLook(dx);
            surfaceGesture = false;
        } else if (camera.isFree()) camera.onMouseDelta(dx, dy);
        else if (right) {
            if (!surfaceGesture) surfaceGesture = camera.beginSurfaceOrbit();
            if (surfaceGesture) camera.orbitSurface(dx, dy);
        } else
            camera.pan(dx, dy);
    }

    @Override
    public void mouseWheelMoved(MouseWheelEvent e) { camera.zoom(-e.getPreciseWheelRotation()); }

    @Override
    public void keyPressed(KeyEvent e) {
        int key = e.getKeyCode();
        boolean repeat = keys.get(key);
        keys.set(key);
        if (repeat) return;

        switch (key) {
            case KeyEvent.VK_F -> {
                camera.toggleFree();
                left = right = surfaceGesture = false;
            }
            case KeyEvent.VK_HOME -> {
                camera.home();
                clear();
            }
            case KeyEvent.VK_H -> toggleHelp.run();
            case KeyEvent.VK_ESCAPE -> {
                clear();
                close.run();
            }
            default -> {
            }
        }
    }

    @Override
    public void keyReleased(KeyEvent e) { keys.clear(e.getKeyCode()); }

    @Override
    public void keyTyped(KeyEvent e) {}

    @Override
    public void focusLost(FocusEvent e) { clear(); }

    @Override
    public void focusGained(FocusEvent e) {}

    //=========
    // Methods
    //=========

    public void attach() {
        panel.setFocusable(true);
        panel.addMouseListener(this);
        panel.addMouseMotionListener(this);
        panel.addMouseWheelListener(this);
        panel.addKeyListener(this);
        panel.addFocusListener(this);
    }

    public boolean hasMovementInput() {
        if (!camera.isFree()) return false;

        return axis(KeyEvent.VK_W, KeyEvent.VK_S) != 0
            || axis(KeyEvent.VK_D, KeyEvent.VK_A) != 0
            || axis(KeyEvent.VK_E, KeyEvent.VK_Q) != 0;
    }

    public void update(double seconds) {
        camera.fly(
            axis(KeyEvent.VK_W, KeyEvent.VK_S),
            axis(KeyEvent.VK_D, KeyEvent.VK_A),
            axis(KeyEvent.VK_E, KeyEvent.VK_Q),
            keys.get(KeyEvent.VK_SHIFT),
            seconds
        );
    }

    public void clear() {
        keys.clear();
        left = right = surfaceGesture = false;
    }

    public void release() { clear(); }

    public void onSurfaceChanged() { clear(); }

    //==================
    // Internal Methods
    //==================

    private boolean controlDown(MouseEvent e) { return e.isControlDown() || keys.get(KeyEvent.VK_CONTROL); }

    private int axis(int positive, int negative) {
        return ((keys.get(positive)) ? 1 : 0)
            - ((keys.get(negative)) ? 1 : 0);
    }

}
