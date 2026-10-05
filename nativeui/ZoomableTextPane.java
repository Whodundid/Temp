package com.example.swingzoom.nativeui;

import java.util.Objects;

import javax.swing.text.AttributeSet;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyledDocument;

/** Basic styled text. Supports character fonts, bold/italic, underline and colors. */
public class ZoomableTextPane extends AbstractZoomableTextComponent {

    //========
    // Fields
    //========

    private final SimpleAttributeSet inputAttributes = new SimpleAttributeSet();

    //==============
    // Constructors
    //==============

    public ZoomableTextPane() {
        this("");
    }

    public ZoomableTextPane(String text) {
        super(new DefaultStyledDocument(), true);
        setRows(5);
        setLineWrap(true);
        setText(text);
    }

    //===========
    // Overrides
    //===========

    @Override
    protected AttributeSet getInsertionAttributes() {
        var attributes = new SimpleAttributeSet();
        if (getDocument().getLength() > 0) {
            int position = Math.max(0, getSelectionStart() - 1);
            attributes.addAttributes(getStyledDocument().getCharacterElement(position).getAttributes());
        }
        attributes.addAttributes(inputAttributes);
        return attributes;
    }

    //=========
    // Getters
    //=========

    public StyledDocument getStyledDocument() {
        return (StyledDocument) getDocument();
    }

    public AttributeSet getInputAttributes() {
        return inputAttributes.copyAttributes();
    }

    //=========
    // Setters
    //=========

    /** Styles the selection, or sets attributes for subsequent typing if it is empty. */
    public void setCharacterAttributes(AttributeSet attributes, boolean replace) {
        Objects.requireNonNull(attributes);
        if (getSelectionStart() != getSelectionEnd()) {
            getStyledDocument().setCharacterAttributes(getSelectionStart(),
                getSelectionEnd() - getSelectionStart(), attributes, replace);
        }
        else {
            if (replace) inputAttributes.removeAttributes(inputAttributes);
            inputAttributes.addAttributes(attributes);
        }
    }
}
