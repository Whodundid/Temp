package com.example.swingzoom.nativeui;

import java.util.Objects;

import javax.swing.text.PlainDocument;

/** Single-line editor; Enter invokes the action instead of inserting a newline. */
public class ZoomableTextField extends AbstractZoomableTextComponent {

    //========
    // Fields
    //========

    private Runnable onAction = () -> {};

    //==============
    // Constructors
    //==============

    public ZoomableTextField() {
        this("");
    }

    public ZoomableTextField(String text) {
        super(new PlainDocument(), false);
        setText(text);
    }

    public ZoomableTextField(String text, int columns) {
        this(text);
        setColumns(columns);
    }

    //===========
    // Overrides
    //===========

    @Override
    protected void enterPressed() {
        if (isEffectivelyEnabled()) onAction.run();
    }

    //=========
    // Setters
    //=========

    public void setOnAction(Runnable action) {
        onAction = Objects.requireNonNull(action);
    }
}
