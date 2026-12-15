package controller.globe.util;

import java.util.List;

import controller.globe.models.Triangle;

public class DrawBatch {

    //========
    // Fields
    //========

    public final Material material; // may be null
    public final Texture diffuseTexture; // may be null
    public final List<Triangle> triangles; // triangles in this batch

    //==============
    // Constructors
    //==============

    public DrawBatch(Material m, Texture t, List<Triangle> tris) {
        material = m;
        diffuseTexture = t;
        triangles = tris;
    }

}

