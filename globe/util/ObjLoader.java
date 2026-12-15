package controller.globe.util;

import java.awt.Color;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import controller.globe.models.Model;
import controller.globe.models.Triangle;

public final class ObjLoader {

    //==============
    // Constructors
    //==============

    private ObjLoader() {}

    //================
    // Static Methods
    //================

    public static Model loadModelFromObjFile(String resource) {
        String path = (resource.startsWith("/")) ? resource : "/" + resource;
        try (InputStream input = ObjLoader.class.getResourceAsStream(path)) {
            if (input == null) throw new IOException("Missing OBJ resource: " + resource);
            return parse(new String(input.readAllBytes(), StandardCharsets.UTF_8));
        }
        catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static Model loadModelFromObjFile(File file) {
        try {
            return parse(Files.readString(file.toPath()));
        }
        catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static Model parse(String text) throws IOException {
        var data = ObjStuff.parseObj(text, true);
        Model model = new Model();

        for (var face : data.faces) {
            for (int i = 1; i + 1 < face.refs.size(); i++) {
                model.triangles.add(
                    new Triangle(
                        ObjStuff.makeVertex(data, face.refs.get(0)),
                        ObjStuff.makeVertex(data, face.refs.get(i)),
                        ObjStuff.makeVertex(data, face.refs.get(i + 1)),
                        Color.WHITE
                    )
                );
            }
        }

        return model;
    }

}
