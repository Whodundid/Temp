package globe;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GridLayout;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JColorChooser;
import javax.swing.JPanel;

import e3D.swing.SceneSettingsDialog;

/** Live display options for a single globe window. */
@SuppressWarnings("serial")
final class GlobeSettingsDialog extends SceneSettingsDialog {

    //========
    // Fields
    //========

    private final RenderingPanel panel;

    //==============
    // Constructors
    //==============

    GlobeSettingsDialog(Test3DWindow owner) {
        super(owner, owner.getRenderingPanel());
        panel = owner.getRenderingPanel();

        JCheckBox borders = new JCheckBox("Borders", getEarth().countryBorders);
        borders.setToolTipText("International boundaries and coastlines");
        borders.addActionListener(e -> {
            getEarth().countryBorders = borders.isSelected();
            panel.requestRender();
        });

        JPanel map = new JPanel(new BorderLayout(0, 6));
        map.add(borders, BorderLayout.NORTH);
        JPanel grid = new JPanel(new GridLayout(2, 3, 8, 8));
        grid.setBorder(BorderFactory.createTitledBorder("Geographic grid (15°)"));
        addGridRow(grid, true);
        addGridRow(grid, false);
        map.add(grid, BorderLayout.CENTER);
        add(map, BorderLayout.CENTER);

        pack();
        setLocationRelativeTo(owner);
    }

    //==================
    // Internal Methods
    //==================

    private void addGridRow(JPanel grid, boolean latitude) {
        GlobeEntity earth = getEarth();
        String name = (latitude) ? "Latitude" : "Longitude";
        boolean visible = (latitude) ? earth.latitudeLines : earth.longitudeLines;
        boolean labeled = (latitude) ? earth.latitudeLabels : earth.longitudeLabels;
        Color color = (latitude) ? earth.latitudeColor : earth.longitudeColor;

        JCheckBox lines = new JCheckBox(name, visible);
        JCheckBox labels = new JCheckBox("Labels", labeled);
        labels.setEnabled(visible);
        labels.getAccessibleContext().setAccessibleName(name + " labels");

        lines.addActionListener(e -> {
            boolean selected = lines.isSelected();
            labels.setEnabled(selected);

            // resolve the current entity because the scene can be rebuilt with this dialog open
            if (latitude) getEarth().latitudeLines = selected;
            else getEarth().longitudeLines = selected;
            panel.requestRender();
        });

        labels.addActionListener(e -> {
            if (latitude) getEarth().latitudeLabels = labels.isSelected();
            else getEarth().longitudeLabels = labels.isSelected();
            panel.requestRender();
        });

        JButton swatch = new JButton();
        swatch.setToolTipText("Choose " + name.toLowerCase(Locale.ROOT) + " line and label color");
        swatch.getAccessibleContext().setAccessibleName(name + " color");
        updateSwatch(swatch, color);
        swatch.addActionListener(e -> {
            Color selected = JColorChooser.showDialog(this, name + " color", swatch.getBackground(), false);

            // cancellation keeps the current color
            if (selected == null) return;

            if (latitude) getEarth().latitudeColor = selected;
            else getEarth().longitudeColor = selected;

            updateSwatch(swatch, selected);
            panel.requestRender();
        });

        grid.add(lines);
        grid.add(swatch);
        grid.add(labels);
    }

    private void updateSwatch(JButton button, Color color) {
        int brightness = 299 * color.getRed() + 587 * color.getGreen() + 114 * color.getBlue();
        button.setBackground(color);
        button.setForeground((brightness > 140000) ? Color.BLACK : Color.WHITE);
        button.setText(String.format(Locale.ROOT, "#%06X", color.getRGB() & 0xffffff));
    }

    //=========
    // Getters
    //=========

    private GlobeEntity getEarth() { return panel.getScene().getEarth().getEntity(); }

}
