package com.example.swingzoom.nativeui;

public final class ZoomableRadioButton extends ZoomableCheckBox {
    //==============
    // Constructors
    //==============

    public ZoomableRadioButton(String text) { super(text); }
    public ZoomableRadioButton(String text, boolean selected) { super(text, selected); }
    @Override protected boolean isRound() { return true; }

}
