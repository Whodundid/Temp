package controller.globe.models;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.Objects;

import controller.globe.math.Vector3;

/** An upright rectangular pane anchored at the entity origin, sized in viewport pixels. */
public final class Billboard extends Particles {

    //==============
    // Constructors
    //==============

    public Billboard(int width, int height, Color color) {
        super(Shape.RECTANGLE, width, height, color, new Vector3());
    }

    public Billboard(int width, int height, BufferedImage image) {
        this(width, height, Color.WHITE);
        setTexture(Objects.requireNonNull(image));
    }

    public Billboard(BufferedImage image) {
        this(image.getWidth(), image.getHeight(), image);
    }

    //===========
    // Overrides
    //===========

    @Override
    public Billboard copy() {
        Billboard copy = new Billboard(width, height, color);
        copySettingsTo(copy);
        return copy;
    }

}
