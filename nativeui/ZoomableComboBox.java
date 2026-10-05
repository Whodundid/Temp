package com.example.swingzoom.nativeui;

import java.awt.Dimension;
import java.awt.event.KeyEvent;
import java.util.Objects;
import javax.swing.ComboBoxModel;
import javax.swing.DefaultComboBoxModel;
import javax.swing.event.ListDataEvent;
import javax.swing.event.ListDataListener;

/** Non-editable model-backed combo using the canvas popup layer. */
public class ZoomableComboBox<E> extends ZoomableContainer {
    //========
    // Fields
    //========

    private ComboBoxModel<E> model;
    private final ZoomableButton button = new ZoomableButton("");
    private Runnable onAction = () -> {};
    private Object lastSelection;
    private int maximumRowCount = 8;
    private final ListDataListener listener = new ListDataListener() {
        @Override public void intervalAdded(ListDataEvent event) { update(); }
        @Override public void intervalRemoved(ListDataEvent event) { update(); }
        @Override public void contentsChanged(ListDataEvent event) { update(); }
    };

    //==============
    // Constructors
    //==============

    public ZoomableComboBox(E[] items) { this(new DefaultComboBoxModel<>(items)); }
    public ZoomableComboBox(ComboBoxModel<E> model) {
        add(button);
        button.setOnAction(this::showPopup);
        setModel(model);
    }
    //=========
    // Getters
    //=========

    public ComboBoxModel<E> getModel() { return model; }
    public Object getSelectedItem() { return model.getSelectedItem(); }
    public int getSelectedIndex() {
        for (int i = 0; i < model.getSize(); i++) {
            if (Objects.equals(model.getSelectedItem(), model.getElementAt(i))) {
                return i;
            }
        }
        return -1;
    }
    //=========
    // Setters
    //=========

    public void setSelectedIndex(int index) {
        if (index < -1 || index >= model.getSize()) throw new IllegalArgumentException("Invalid index");
        model.setSelectedItem(index < 0 ? null : model.getElementAt(index));
    }
    public void setSelectedItem(Object item) { model.setSelectedItem(item); }
    public void setOnAction(Runnable action) { onAction = Objects.requireNonNull(action); }
    public void setMaximumRowCount(int value) {
        if (value < 1) throw new IllegalArgumentException("Invalid row count");
        maximumRowCount = value;
    }
    public void setModel(ComboBoxModel<E> value) {
        Objects.requireNonNull(value);
        if (model != null) model.removeListDataListener(listener);
        if (getCanvas() != null) getCanvas().closePopup();
        model = value;
        lastSelection = model.getSelectedItem();
        model.addListDataListener(listener);
        update();
    }
    //=======================
    // Internal Helper Methods
    //=======================

    private void update() {
        button.setText(Objects.toString(model.getSelectedItem(), "") + "  ▾");
        Object selected = model.getSelectedItem();
        if (!Objects.equals(selected, lastSelection)) {
            lastSelection = selected;
            onAction.run();
        }
    }
    public void showPopup() {
        var canvas = getCanvas();
        if (canvas == null || !isEffectivelyEnabled() || model.getSize() == 0) return;
        var list = new ZoomableList<E>(model);
        list.setPreferredWidth((int) Math.max(100, getWidth() - 16));
        list.setOnAction(() -> {
            E selected = list.getSelectedValue();
            canvas.closePopup();
            model.setSelectedItem(selected);
        });
        var scroll = new ZoomableScrollPane(list);
        canvas.showPopup(this, scroll, Math.max(120, getWidth()), Math.min(maximumRowCount, model.getSize()) * 28 + 16);
        list.setSelectedIndex(getSelectedIndex());
    }
    @Override public void layoutTree() { button.setBounds(0, 0, getWidth(), getHeight()); }
    @Override protected Dimension computePreferredSize() { return new Dimension(200, 34); }
    @Override protected boolean keyEvent(KeyEvent event) {
        if (event.getID() != KeyEvent.KEY_PRESSED) return false;
        boolean openShortcut = event.getKeyCode() == KeyEvent.VK_F4
            || (event.isAltDown() && event.getKeyCode() == KeyEvent.VK_DOWN);
        if (openShortcut) {
            showPopup();
            return true;
        }
        boolean changesSelection = event.getKeyCode() == KeyEvent.VK_UP
            || event.getKeyCode() == KeyEvent.VK_DOWN;
        if (changesSelection && model.getSize() > 0) {
            int direction = event.getKeyCode() == KeyEvent.VK_DOWN ? 1 : -1;
            int nextIndex = Math.max(0, Math.min(model.getSize() - 1, getSelectedIndex() + direction));
            setSelectedIndex(nextIndex);
            return true;
        }
        return false;
    }
    @Override public void dispose() { model.removeListDataListener(listener); super.dispose(); }
}
