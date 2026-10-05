package com.example.swingzoom.nativeui;

import java.awt.Color;
import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.font.LineBreakMeasurer;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.text.AttributedString;
import java.util.ArrayList;
import java.util.List;

import javax.swing.text.AbstractDocument;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

/** Shared geometry for drawing, hit testing, selection, and caret movement. */
final class ZoomableTextLayout {

    //===============
    // Static Fields
    //===============

    static final FontRenderContext METRICS = new FontRenderContext(null, true, true);

    //========
    // Fields
    //========

    final List<Line> lines = new ArrayList<>();
    float width;
    float height;

    record Line(int start, int end, TextLayout layout, float top, float baseline, float height) {
        float caretX(int offset) {
            return (float) layout.getCaretShapes(Math.max(0, Math.min(end - start, offset - start)))[0].getBounds2D().getX();
        }
    }

    //==============
    // Constructors
    //==============

    ZoomableTextLayout(AbstractDocument document, String text, Font font, Color color, float wrapWidth) {
        int start = 0;
        while (start <= text.length()) {
            int newline = text.indexOf('\n', start);
            int end = newline < 0 ? text.length() : newline;
            
            if (start == end) {
                addLine(start, end, new TextLayout(" ", font, METRICS));
            }
            else {
                var attributed = new AttributedString(text.substring(start, end));
                attributed.addAttribute(TextAttribute.FONT, font);
                attributed.addAttribute(TextAttribute.FOREGROUND, color);
                
                if (document instanceof StyledDocument styled) {
                    int position = start;
                    while (position < end) {
                        var element = styled.getCharacterElement(position);
                        var attributes = element.getAttributes();
                        int limit = Math.min(end, element.getEndOffset());
                        
                        String family = attributes.isDefined(StyleConstants.FontFamily) ? StyleConstants.getFontFamily(attributes) : font.getFamily();
                        int size = attributes.isDefined(StyleConstants.FontSize) ? StyleConstants.getFontSize(attributes) : font.getSize();
                        boolean bold = attributes.isDefined(StyleConstants.Bold) ? StyleConstants.isBold(attributes) : font.isBold();
                        boolean italic = attributes.isDefined(StyleConstants.Italic) ? StyleConstants.isItalic(attributes) : font.isItalic();
                        
                        var runFont = new Font(family, (bold ? Font.BOLD : 0) | (italic ? Font.ITALIC : 0), size);
                        attributed.addAttribute(TextAttribute.FONT, runFont, position - start, limit - start);
                        
                        if (attributes.isDefined(StyleConstants.Foreground)) {
                            attributed.addAttribute(TextAttribute.FOREGROUND, StyleConstants.getForeground(attributes), position - start, limit - start);
                        }
                        
                        if (attributes.isDefined(StyleConstants.Background)) {
                            attributed.addAttribute(TextAttribute.BACKGROUND, StyleConstants.getBackground(attributes), position - start, limit - start);
                        }
                        
                        if (StyleConstants.isUnderline(attributes)) {
                            attributed.addAttribute(TextAttribute.UNDERLINE, TextAttribute.UNDERLINE_ON, position - start, limit - start);
                        }
                        
                        position = limit;
                    }
                }
                
                var measurer = new LineBreakMeasurer(attributed.getIterator(), METRICS);
                while (measurer.getPosition() < end - start) {
                    int lineStart = measurer.getPosition();
                    var line = measurer.nextLayout(Math.max(1, wrapWidth));
                    addLine(start + lineStart, start + measurer.getPosition(), line);
                }
            }
            
            if (newline < 0) break;
            start = end + 1;
        }
    }
    
    //==================
    // Internal Methods
    //==================

    Line lineAtOffset(int offset) {
        for (int i = 0; i < lines.size(); i++) {
            var line = lines.get(i);
            if (
                offset < line.end() ||
                i == lines.size() - 1 ||
                (offset == line.end() && lines.get(i + 1).start() > offset)
            ){
                return line;
            }
        }
        return lines.get(lines.size() - 1);
    }

    Line lineAtY(double y) {
        for (var line : lines) {
            if (y < line.top() + line.height()) {
                return line;
            }
        }
        return lines.get(lines.size() - 1);
    }

    int hit(double x, double y) {
        var line = lineAtY(y);
        if (line.start() == line.end()) {
            return line.start();
        }
        
        int insertion = line.layout().hitTestChar((float) x, (float) (y - line.baseline())).getInsertionIndex();
        return Math.min(line.end(), line.start() + insertion);
    }

    private void addLine(int start, int end, TextLayout layout) {
        float lineHeight = layout.getAscent() + layout.getDescent() + layout.getLeading();
        lines.add(new Line(start, end, layout, height, height + layout.getAscent(), lineHeight));
        height += lineHeight;
        width = Math.max(width, start == end ? 0 : layout.getAdvance());
    }
}
