package com.example.swingzoom.nativeui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import static com.example.swingzoom.nativeui.ZoomableBorderLayout.Region.*;

public final class NativeZoomPrototypeApp {
    //==============
    // Constructors
    //==============

    private NativeZoomPrototypeApp() {}

    //================
    // Static Methods
    //================
    
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            var frame = new JFrame("Canvas-native zoom prototype");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setContentPane(new ZoomableComponentCanvas(createDemo()));
            frame.setSize(1280, 800);
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
    
    public static ZoomableContainer createDemo() {
        var root = new ZoomableContainer();
        root.setBounds(0, 0, 1240, 900);
        
        var panel = new ZoomableContainer(new ZoomableBorderLayout(12, 12));
        panel.setBounds(0, 0, 740, 400);
        panel.setBackground(new Color(34, 40, 51));
        root.add(panel);
        panel.add(new ZoomableLabel("Canvas-native components | wheel: zoom | right/middle drag: pan"), NORTH);
        
        var status = new ZoomableLabel("Click a button at any zoom level.");
        panel.add(status, SOUTH);
        
        var sidebar = new ZoomableContainer(new ZoomableBoxLayout(ZoomableBoxLayout.Axis.Y, 8));
        sidebar.setPreferredSize(new Dimension(170, 160));
        panel.add(sidebar, WEST);
        sidebar.add(new ZoomableLabel("Vertical box"));
        
        var countButton = new ZoomableButton("Count clicks");
        var image = createDemoImage();
        countButton.setImage(image);
        countButton.setImageSize(24, 24);
        sidebar.add(countButton);
        int[] count = { 0 };
        
        countButton.setOnAction(() -> status.setText("Clicks: " + ++count[0]));
        var disabled = new ZoomableButton("Disabled");
        disabled.setImage(image);
        disabled.setImageSize(24, 24);
        disabled.setEnabled(false);
        sidebar.add(disabled);
        
        var grid = new ZoomableContainer(new ZoomableGridLayout(2, 2, 10, 10));
        panel.add(grid, CENTER);
        
        for (int i = 1; i <= 4; i++) {
            String name = "Grid " + i;
            var button = new ZoomableButton(name);
            button.setImage(image);
            button.setImageSize(48, 48);
            button.setImagePosition(ZoomableLabel.ImagePosition.values()[i - 1]);
            button.setOnAction(() -> status.setText(name + " clicked"));
            grid.add(button);
        }
        
        var free = new ZoomableButton("Null layout: explicit bounds");
        free.setBounds(80, 440, 280, 50);
        free.setOnAction(() -> status.setText("Free-positioned button clicked"));
        root.add(free);

        var imageOnly = new ZoomableButton("", image);
        imageOnly.setImageSize(36, 36);
        imageOnly.setBounds(400, 435, 64, 60);
        imageOnly.setOnAction(() -> status.setText("Image-only button clicked"));
        root.add(imageOnly);
        var imageLabel = new ZoomableLabel("BufferedImage label (shared image)", image);
        imageLabel.setImageSize(48, 48);
        imageLabel.setBounds(80, 520, 620, 65);
        root.add(imageLabel);

        addTextDemo(root, status);
        
        return root;
    }

    private static void addTextDemo(ZoomableContainer root, ZoomableLabel status) {
        var heading = new ZoomableLabel("Text field — Enter submits");
        heading.setBounds(780, 0, 400, 30);
        root.add(heading);
        var field = new ZoomableTextField("Edit me at any zoom level");
        field.setBounds(780, 35, 400, 40);
        field.setOnAction(() -> status.setText("Submitted: " + field.getText()));
        root.add(field);

        var areaHeading = new ZoomableLabel("Text area — wrapped plain text");
        areaHeading.setBounds(780, 90, 400, 30);
        root.add(areaHeading);
        var area = new ZoomableTextArea("Click to place the caret. Drag to select.\n"
            + "Shift + arrows extends selection; Ctrl+A/C/X/V and Ctrl+Z/Y edit.\n"
            + "Tab moves between editors. Longer text wraps and the caret scrolls into view.");
        area.setLineWrap(true);
        area.setBounds(780, 125, 400, 180);
        root.add(area);

        var paneHeading = new ZoomableLabel("Text pane — styled ranges");
        paneHeading.setBounds(780, 320, 400, 30);
        root.add(paneHeading);
        var pane = new ZoomableTextPane("Canvas-native rich text\nSelect a range and use Bold or Italic below.\n"
            + "Fonts, colors, selection and caret share the same zoom transform.");
        pane.setBounds(780, 355, 400, 185);
        var titleStyle = new SimpleAttributeSet();
        StyleConstants.setBold(titleStyle, true);
        StyleConstants.setFontSize(titleStyle, 22);
        StyleConstants.setForeground(titleStyle, new Color(125, 197, 247));
        pane.getStyledDocument().setCharacterAttributes(0, 23, titleStyle, false);
        root.add(pane);
        var bold = new ZoomableButton("Bold selection");
        bold.setBounds(780, 550, 195, 38);
        bold.setOnAction(() -> {
            var attributes = new SimpleAttributeSet();
            StyleConstants.setBold(attributes, true);
            pane.setCharacterAttributes(attributes, false);
        });
        root.add(bold);
        var italic = new ZoomableButton("Italic selection");
        italic.setBounds(985, 550, 195, 38);
        italic.setOnAction(() -> {
            var attributes = new SimpleAttributeSet();
            StyleConstants.setItalic(attributes, true);
            pane.setCharacterAttributes(attributes, false);
        });
        root.add(italic);
    }

    private static BufferedImage createDemoImage() {
        var image = new BufferedImage(96, 64, BufferedImage.TYPE_INT_ARGB);
        var g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(235, 164, 55));
            g.fillRoundRect(4, 4, 39, 26, 8, 8);
            g.fillRoundRect(4, 16, 88, 44, 8, 8);
            g.setColor(new Color(255, 209, 102));
            g.fillRoundRect(4, 25, 88, 35, 8, 8);
        }
        finally {
            g.dispose();
        }
        return image;
    }
    
}
