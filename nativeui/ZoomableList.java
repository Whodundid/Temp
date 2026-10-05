package com.example.swingzoom.nativeui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.util.Objects;
import javax.swing.DefaultListModel;
import javax.swing.DefaultListSelectionModel;
import javax.swing.ListModel;
import javax.swing.ListSelectionModel;
import javax.swing.event.ListDataEvent;
import javax.swing.event.ListDataListener;

/** Model-backed rows. Only rows intersecting the paint clip are rendered. */
public class ZoomableList<E> extends AbstractZoomableComponent {
    //========
    // Fields
    //========

    private ListModel<E> model;
    private final DefaultListSelectionModel selection = new DefaultListSelectionModel();
    private final ListDataListener modelListener = new ListDataListener() {
        @Override public void intervalAdded(ListDataEvent event) {
            selection.insertIndexInterval(event.getIndex0(), event.getIndex1() - event.getIndex0() + 1, true);
            invalidate();
        }
        @Override public void intervalRemoved(ListDataEvent event) {
            selection.removeIndexInterval(event.getIndex0(), event.getIndex1());
            invalidate();
        }
        @Override public void contentsChanged(ListDataEvent event) {
            if (selection.getMaxSelectionIndex() >= model.getSize()) selection.clearSelection();
            invalidate();
        }
    };
    private ZoomableCellRenderer<? super E> renderer = ZoomableList::paintDefaultCell;
    private int rowHeight = 28;
    private int preferredWidth = 240;
    private boolean focused;
    private Runnable onAction = () -> {};

    //==============
    // Constructors
    //==============

    public ZoomableList() { this(new DefaultListModel<>()); }
    public ZoomableList(ListModel<E> model) {
        selection.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        selection.addListSelectionListener(event -> repaint());
        setModel(model);
    }
    public ZoomableList(E[] values) {
        this();
        var items = new DefaultListModel<E>();
        for (var value : values) items.addElement(value);
        setModel(items);
    }
    public ListModel<E> getModel() { return model; }
    public ListSelectionModel getSelectionModel() { return selection; }
    public int getSelectedIndex() { return selection.getMinSelectionIndex(); }
    public E getSelectedValue() { return getSelectedIndex() < 0 ? null : model.getElementAt(getSelectedIndex()); }
    public int getRowHeight() { return rowHeight; }
    public void setOnAction(Runnable action) { onAction = Objects.requireNonNull(action); }
    public void setCellRenderer(ZoomableCellRenderer<? super E> value) { renderer = Objects.requireNonNull(value); repaint(); }
    public void setRowHeight(int value) {
        if (value <= 0) throw new IllegalArgumentException("Invalid row height");
        rowHeight = value;
        invalidate();
    }
    public void setPreferredWidth(int value) {
        if (value <= 0) throw new IllegalArgumentException("Invalid width");
        preferredWidth = value;
        invalidate();
    }
    public void setModel(ListModel<E> value) {
        Objects.requireNonNull(value);
        if (model != null) model.removeListDataListener(modelListener);
        model = value;
        model.addListDataListener(modelListener);
        selection.clearSelection();
        invalidate();
    }
    public void setSelectedIndex(int index) {
        if (index < -1 || index >= model.getSize()) throw new IllegalArgumentException("Invalid row");
        if (index < 0) selection.clearSelection();
        else selection.setSelectionInterval(index, index);
        ensureIndexIsVisible(index);
    }
    public void ensureIndexIsVisible(int index) {
        if (index >= 0 && index < model.getSize()) scrollRectToVisible(new Rectangle2D.Double(0, (double) index * rowHeight, 1, rowHeight));
    }
    @Override public boolean isFocusable() { return true; }
    @Override protected Dimension computePreferredSize() {
        return new Dimension(preferredWidth, (int) Math.min(Integer.MAX_VALUE, (long) rowHeight * model.getSize()));
    }
    @Override protected void focusChanged(boolean value) { focused = value; repaint(); }
    @Override protected void activate() { if (getSelectedIndex() >= 0 && isEffectivelyEnabled()) onAction.run(); }
    @Override protected void paintComponent(Graphics2D graphics) {
        graphics.setColor(new Color(29, 35, 45));
        graphics.fill(new Rectangle2D.Double(0, 0, getWidth(), getHeight()));
        var clip = graphics.getClipBounds();
        int first = Math.max(0, clip == null ? 0 : clip.y / rowHeight);
        int last = Math.min(model.getSize(), clip == null ? model.getSize() : (int) Math.ceil(clip.getMaxY() / rowHeight));
        for (int row = first; row < last; row++) {
            var g = (Graphics2D) graphics.create();
            try {
                g.translate(0, (double) row * rowHeight);
                g.clip(new Rectangle2D.Double(0, 0, getWidth(), rowHeight));
                renderer.paintCell(g, model.getElementAt(row), row, selection.isSelectedIndex(row), focused, getWidth(), rowHeight);
            }
            finally { g.dispose(); }
        }
    }
    public static void paintDefaultCell(Graphics2D g, Object value, int row, boolean selected, boolean focused, double width, double height) {
        g.setFont(new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.PLAIN, 14));
        g.setColor(selected ? new Color(53, 95, 150) : row % 2 == 0 ? new Color(29, 35, 45) : new Color(34, 41, 52));
        g.fill(new Rectangle2D.Double(0, 0, width, height));
        g.setColor(new Color(232, 237, 245));
        g.drawString(Objects.toString(value, ""), 8, (float) (height / 2 + g.getFontMetrics().getAscent() / 2.0 - 2));
        if (selected && focused) {
            g.setColor(new Color(142, 190, 244));
            g.draw(new Rectangle2D.Double(.5, .5, Math.max(0, width - 1), height - 1));
        }
    }
    @Override protected void pointerPressed(double x, double y, MouseEvent event) {
        int index = (int) (y / rowHeight);
        if (index < 0 || index >= model.getSize()) return;
        if (event.isShiftDown() && selection.getAnchorSelectionIndex() >= 0) {
            selection.setSelectionInterval(selection.getAnchorSelectionIndex(), index);
        }
        else if (event.isControlDown()) {
            if (selection.isSelectedIndex(index)) selection.removeSelectionInterval(index, index);
            else selection.addSelectionInterval(index, index);
        }
        else setSelectedIndex(index);
    }
    @Override protected boolean keyEvent(KeyEvent event) {
        if (event.getID() != KeyEvent.KEY_PRESSED || model.getSize() == 0) return false;
        int current = selection.getLeadSelectionIndex();
        int next;
        switch (event.getKeyCode()) {
        case KeyEvent.VK_UP: next = Math.max(0, current - 1); break;
        case KeyEvent.VK_DOWN: next = Math.min(model.getSize() - 1, current + 1); break;
        case KeyEvent.VK_HOME: next = 0; break;
        case KeyEvent.VK_END: next = model.getSize() - 1; break;
        case KeyEvent.VK_PAGE_UP: next = Math.max(0, current - 8); break;
        case KeyEvent.VK_PAGE_DOWN: next = Math.min(model.getSize() - 1, current + 8); break;
        case KeyEvent.VK_ENTER: case KeyEvent.VK_SPACE: activate(); return true;
        default: return false;
        }
        if (event.isShiftDown() && selection.getAnchorSelectionIndex() >= 0) selection.setSelectionInterval(selection.getAnchorSelectionIndex(), next);
        else setSelectedIndex(next);
        ensureIndexIsVisible(next);
        return true;
    }
    @Override public void dispose() { model.removeListDataListener(modelListener); super.dispose(); }
}
