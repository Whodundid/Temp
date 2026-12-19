package globe.util;

import java.nio.file.Path;

import javax.imageio.ImageIO;

import e3D.rendering.TiledTexture;

public final class PrepareTiles {

    //================
    // Static Methods
    //================

    public static void main(String[] args) throws Exception {
        var image = ImageIO.read(Path.of(args[0]).toFile());
        TiledTexture.write(image, Path.of(args[1]));
    }

}
