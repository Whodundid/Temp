package com.example.swingzoom.nativeui;

public class ZoomableMenuItem extends ZoomableButton {
    //==============
    // Constructors
    //==============

    public ZoomableMenuItem(String text) { super(text); }
    public ZoomableMenuItem(String text, Runnable action) {
        super(text);
        setOnAction(action);
    }

}
