package controller.globe.util;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;

/** Build-time conversion: decode the large source once and package a bounded, sharp JPEG. JDK only. */
public final class PrepareEarthTexture {

    //==============
    // Constructors
    //==============

    private PrepareEarthTexture() {}

    //================
    // Static Methods
    //================

    public static void main(String[] args) throws Exception {
        if (args.length != 3)
            throw new IllegalArgumentException("Usage: source.png output.jpg maximumDimension");

        Path source = Path.of(args[0]), target = Path.of(args[1]);
        BufferedImage decoded;
        try (var input = Files.newInputStream(source)) {
            decoded = TextureLoader.read(input, Integer.parseInt(args[2]));
        }

        BufferedImage rgb = new BufferedImage(
            decoded.getWidth(),
            decoded.getHeight(),
            BufferedImage.TYPE_INT_RGB
        );
        var graphics = rgb.createGraphics();
        graphics.drawImage(decoded, 0, 0, null);
        graphics.dispose();
        if (target.toAbsolutePath().getParent() != null)
            Files.createDirectories(target.toAbsolutePath().getParent());

        var writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        try (var output = ImageIO.createImageOutputStream(target.toFile())) {
            writer.setOutput(output);

            var params = writer.getDefaultWriteParam();
            params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            params.setCompressionQuality(.94f);
            writer.write(null, new IIOImage(rgb, null, null), params);
        } finally {
            writer.dispose();
        }
        System.out.println(
            "Prepared Earth texture: " + rgb.getWidth() + " x " + rgb.getHeight() + " -> "
                + target.toAbsolutePath()
        );
    }

}

