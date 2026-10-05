package com.example.swingzoom.nativeui;

import javax.swing.text.PlainDocument;

/** Multiline plain text, with optional word wrapping and caret-following scrolling. */
public class ZoomableTextArea extends AbstractZoomableTextComponent {

    //==============
    // Constructors
    //==============

    public ZoomableTextArea() {
        this("");
    }

    public ZoomableTextArea(String text) {
        super(new PlainDocument(), true);
        setRows(5);
        setText(text);
    }

    public ZoomableTextArea(String text, int rows, int columns) {
        this(text);
        setRows(rows);
        setColumns(columns);
    }

    //=========
    // Methods
    //=========

    public void append(String text) {
        replaceRange(text, getDocument().getLength(), getDocument().getLength());
    }

    public void insert(String text, int position) {
        replaceRange(text, position, position);
    }
}
