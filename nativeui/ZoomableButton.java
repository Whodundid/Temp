package com.example.swingzoom.nativeui;

import java.awt.image.BufferedImage;

/** Momentary action button with shared mouse and keyboard behavior. */
public class ZoomableButton extends AbstractZoomableButton {
    
    //==============
    // Constructors
    //==============

    public ZoomableButton(String text) { super(text, null); }
    public ZoomableButton(String text, BufferedImage image) { super(text, image); }

}
