package com.example.swingzoom.nativeui;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.Objects;

import eutil.strings.EStringUtil;

/** Single-line text and/or an image, clipped to component bounds. */
public class ZoomableLabel extends AbstractZoomableComponent {
    
    //===============
    // Static Fields
    //===============
    
    private static final FontRenderContext METRICS = new FontRenderContext(null, true, true);

    /** Image position relative to the text. */
    public enum ImagePosition { LEFT, RIGHT, ABOVE, BELOW }
    
    //========
    // Fields
    //========
    
    private String text;
    private Font font = new Font(Font.SANS_SERIF, Font.PLAIN, 16);
    private Color foreground = new Color(230, 235, 245);
    private BufferedImage image;
    private Dimension imageSize;
    private ImagePosition imagePosition = ImagePosition.LEFT;
    private int imageTextGap = 8;
    
    //==============
    // Constructors
    //==============
    
    public ZoomableLabel() {}
    public ZoomableLabel(String text) {
        this.text = text;
    }
    public ZoomableLabel(String text, BufferedImage image) {
        this.text = text;
        this.image = image;
    }
    
    //===========
    // Overrides
    //===========
    
    @Override
    protected void paintComponent(Graphics2D g) {
        paintContent(g, false);
    }
    
    @Override
    protected Dimension computePreferredSize() {
        var content = measureContent();
        return new Dimension((int) Math.ceil(content.width()) + 16, (int) Math.ceil(content.height()) + 12);
    }
    
    //=========
    // Getters
    //=========
    
    public String getText() { return text; }
    public BufferedImage getImage() { return image; }
    public ImagePosition getImagePosition() { return imagePosition; }
    public int getImageTextGap() { return imageTextGap; }
    public Dimension getImageSize() { return imageSize == null ? null : new Dimension(imageSize); }

    //=========
    // Setters
    //=========
    
    public void setText(String value) {
        text = Objects.requireNonNull(value);
        invalidate();
    }
    
    public void setFont(Font value) {
        font = Objects.requireNonNull(value);
        invalidate();
    }
    
    public void setForeground(Color value) {
        foreground = Objects.requireNonNull(value);
        repaint();
    }

    /** The image is shared, not copied. Call repaint() after editing its pixels. Null clears it. */
    public void setImage(BufferedImage value) {
        image = value;
        invalidate();
    }

    /** Fit inside this logical box, preserving aspect ratio. Null restores natural image size. */
    public void setImageSize(Dimension value) {
        if (value != null && (value.width <= 0 || value.height <= 0)) {
            throw new IllegalArgumentException("Image size must be positive");
        }
        imageSize = value == null ? null : new Dimension(value);
        invalidate();
    }

    public void setImageSize(int width, int height) {
        setImageSize(new Dimension(width, height));
    }

    public void setImagePosition(ImagePosition value) {
        imagePosition = Objects.requireNonNull(value);
        invalidate();
    }

    public void setImageTextGap(int value) {
        if (value < 0) throw new IllegalArgumentException("Image/text gap must be nonnegative");
        imageTextGap = value;
        invalidate();
    }
    
    //==================
    // Internal Methods
    //==================
    
    /** Paint the image and text as one aligned group; buttons center this group. */
    protected final void paintContent(Graphics2D graphics, boolean centered) {
        if (image == null) {
            paintText(graphics, centered);
            return;
        }
        var content = measureContent();
        double x = centered ? (getWidth() - content.width()) / 2 : 8;
        double y = (getHeight() - content.height()) / 2;
        double imageX = x + (content.width() - content.imageWidth()) / 2;
        double imageY = y + (content.height() - content.imageHeight()) / 2;
        double textX = x + (content.width() - content.textWidth()) / 2;
        double textY = y + (content.height() - content.textHeight()) / 2;
        switch (imagePosition) {
        case LEFT:
            imageX = x;
            textX = x + content.imageWidth() + content.gap();
            break;
        case RIGHT:
            textX = x;
            imageX = x + content.textWidth() + content.gap();
            break;
        case ABOVE:
            imageY = y;
            textY = y + content.imageHeight() + content.gap();
            break;
        case BELOW:
            textY = y;
            imageY = y + content.textHeight() + content.gap();
            break;
        }

        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            var transform = AffineTransform.getTranslateInstance(imageX, imageY);
            transform.scale(content.imageWidth() / image.getWidth(), content.imageHeight() / image.getHeight());
            var originalComposite = g.getComposite();
            if (!isEffectivelyEnabled()) {
                float alpha = originalComposite instanceof AlphaComposite composite ? composite.getAlpha() : 1;
                g.setComposite(AlphaComposite.SrcOver.derive(alpha * .4f));
            }
            g.drawImage(image, transform, null);
            g.setComposite(originalComposite);
            if (EStringUtil.isPopulated(text)) {
                g.setFont(font);
                g.setColor(isEffectivelyEnabled() ? foreground : new Color(130, 136, 146));
                float ascent = font.getLineMetrics(text, METRICS).getAscent();
                g.drawString(text, (float) textX, (float) textY + ascent);
            }
        }
        finally {
            g.dispose();
        }
    }

    private ContentSize measureContent() {
        boolean hasText = EStringUtil.isPopulated(text);
        // Retain a normal text row for an empty label, but no phantom row beside an image.
        double textWidth = hasText ? font.getStringBounds(text, METRICS).getWidth() : 0;
        double textHeight = hasText || image == null ? font.getLineMetrics("Mg", METRICS).getHeight() : 0;
        double imageWidth = image == null ? 0 : image.getWidth();
        double imageHeight = image == null ? 0 : image.getHeight();
        if (image != null && imageSize != null) {
            double scale = Math.min(imageSize.width / imageWidth, imageSize.height / imageHeight);
            imageWidth *= scale;
            imageHeight *= scale;
        }
        double gap = image != null && hasText ? imageTextGap : 0;
        boolean horizontal = imagePosition == ImagePosition.LEFT || imagePosition == ImagePosition.RIGHT;
        double width = horizontal ? imageWidth + gap + textWidth : Math.max(imageWidth, textWidth);
        double height = horizontal ? Math.max(imageHeight, textHeight) : imageHeight + gap + textHeight;
        return new ContentSize(width, height, imageWidth, imageHeight, textWidth, textHeight, gap);
    }

    private record ContentSize(double width, double height, double imageWidth, double imageHeight,
                               double textWidth, double textHeight, double gap) {}

    protected final void paintText(Graphics2D g, boolean centered) {
        if (EStringUtil.isNotPopulated(text)) return;
        
        g.setFont(font);
        g.setColor(isEffectivelyEnabled() ? foreground : new Color(130, 136, 146));
        
        var metrics = g.getFontMetrics();
        float x = centered ? (float) ((getWidth() - metrics.stringWidth(text)) / 2) : 8;
        float baseline = (float) ((getHeight() - metrics.getHeight()) / 2 + metrics.getAscent());
        g.drawString(text, x, baseline);
    }

}
