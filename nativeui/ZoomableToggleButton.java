package com.example.swingzoom.nativeui;

public class ZoomableToggleButton extends AbstractZoomableButton {
    //==============
    // Constructors
    //==============

    public ZoomableToggleButton(String text) { super(text, null); }
    public ZoomableToggleButton(String text, boolean selected) {
        this(text);
        setSelected(selected);
    }
    //===========
    // Overrides
    //===========

    @Override protected boolean isToggle() { return true; }

}
