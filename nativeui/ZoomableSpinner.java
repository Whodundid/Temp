package com.example.swingzoom.nativeui;

import java.awt.Dimension;
import java.awt.event.KeyEvent;
import java.math.BigDecimal;
import java.util.Objects;
import javax.swing.SpinnerNumberModel;
import javax.swing.event.ChangeListener;

/** Numeric spinner with bounded stepping and an editable, validated value. */
public class ZoomableSpinner extends ZoomableContainer {
    private SpinnerNumberModel model;
    private final ChangeListener modelListener = event -> updateEditor();
    private final ZoomableTextField editor;
    private final ZoomableButton increment = new ZoomableButton("+");
    private final ZoomableButton decrement = new ZoomableButton("−");

    public ZoomableSpinner() { this(new SpinnerNumberModel(0, null, null, 1)); }
    public ZoomableSpinner(SpinnerNumberModel model) {
        editor = new ZoomableTextField() {
            @Override protected boolean keyEvent(KeyEvent event) {
                if (event.getKeyCode() == KeyEvent.VK_UP || event.getKeyCode() == KeyEvent.VK_DOWN) return false;
                return super.keyEvent(event);
            }
            @Override protected void focusChanged(boolean value) {
                super.focusChanged(value);
                if (!value) commitEdit();
            }
        };
        add(editor);
        add(increment);
        add(decrement);
        editor.setOnAction(() -> commitEdit());
        increment.setOnAction(() -> step(true));
        decrement.setOnAction(() -> step(false));
        setModel(model);
    }

    @Override public void layoutTree() {
        double buttons = Math.min(30, getWidth());
        editor.setBounds(0, 0, Math.max(0, getWidth() - buttons), getHeight());
        increment.setBounds(getWidth() - buttons, 0, buttons, getHeight() / 2);
        decrement.setBounds(getWidth() - buttons, getHeight() / 2, buttons, getHeight() / 2);
    }
    @Override protected Dimension computePreferredSize() { return new Dimension(150, 42); }
    @Override protected boolean keyEvent(KeyEvent event) {
        if (event.getID() != KeyEvent.KEY_PRESSED) return false;
        if (event.getKeyCode() == KeyEvent.VK_UP || event.getKeyCode() == KeyEvent.VK_DOWN) {
            step(event.getKeyCode() == KeyEvent.VK_UP);
            return true;
        }
        return false;
    }

    public SpinnerNumberModel getModel() { return model; }
    public ZoomableTextField getEditor() { return editor; }
    public Object getValue() { return model.getValue(); }
    public void setValue(Number value) { model.setValue(value); }
    public void setModel(SpinnerNumberModel value) {
        Objects.requireNonNull(value);
        if (model != null) model.removeChangeListener(modelListener);
        model = value;
        model.addChangeListener(modelListener);
        updateEditor();
    }

    /** Invalid input restores the model's value and returns false. */
    public boolean commitEdit() {
        if (model == null) return false;
        try {
            var number = new BigDecimal(editor.getText().trim());
            if (model.getMinimum() instanceof Number minimum && number.compareTo(new BigDecimal(minimum.toString())) < 0
                || model.getMaximum() instanceof Number maximum && number.compareTo(new BigDecimal(maximum.toString())) > 0) {
                throw new IllegalArgumentException("Outside spinner range");
            }
            Number current = model.getNumber();
            Number parsed;
            if (current instanceof Integer) parsed = number.intValueExact();
            else if (current instanceof Long) parsed = number.longValueExact();
            else if (current instanceof Short) parsed = number.shortValueExact();
            else if (current instanceof Byte) parsed = number.byteValueExact();
            else if (current instanceof Float) {
                parsed = number.floatValue();
                if (!Float.isFinite(parsed.floatValue())) throw new IllegalArgumentException("Overflow");
            }
            else {
                parsed = number.doubleValue();
                if (!Double.isFinite(parsed.doubleValue())) throw new IllegalArgumentException("Overflow");
            }
            model.setValue(parsed);
            updateEditor();
            return true;
        }
        catch (IllegalArgumentException | ArithmeticException exception) {
            updateEditor();
            return false;
        }
    }

    private void step(boolean forward) {
        if (!isEffectivelyEnabled() || !commitEdit()) return;
        Object next = forward ? model.getNextValue() : model.getPreviousValue();
        if (next != null) model.setValue(next);
    }
    private void updateEditor() {
        if (editor != null && !editor.getText().equals(model.getValue().toString())) editor.setText(model.getValue().toString());
    }
    @Override public void dispose() { model.removeChangeListener(modelListener); super.dispose(); }

}
