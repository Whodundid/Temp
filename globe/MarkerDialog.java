package globe;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GridLayout;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.text.ParseException;
import java.util.List;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JColorChooser;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingWorker;

import e3D.entity.Entity;
import e3D.math.Vector3;
import e3D.rendering.models.Particles;

/** Places independent world-space annotations in the active viewer. */
@SuppressWarnings("serial")
final class MarkerDialog extends JDialog {

    //========
    // Fields
    //========

    private final RenderingPanel panel;
    private final JTextField name = new JTextField(15);
    private final JTextField x = new JTextField();
    private final JTextField y = new JTextField();
    private final JTextField z = new JTextField();
    private final JComboBox<String> type = new JComboBox<>(new String[] {"Dot", "Solid pane", "Image pane"});
    private final JComboBox<Particles.Shape> shape = new JComboBox<>(Particles.Shape.values());
    private final JSpinner width = new JSpinner(new SpinnerNumberModel(15, 1, 8192, 1));
    private final JSpinner height = new JSpinner(new SpinnerNumberModel(64, 1, 8192, 1));
    private final JButton color = new JButton("Choose color");
    private final JButton image = new JButton("Choose image…");
    private final JButton place = new JButton("Place");
    private final JComboBox<String> placed = new JComboBox<>();
    private final JButton remove = new JButton("Remove");
    private List<Entity> entries;
    private BufferedImage texture;
    private boolean loading;

    //==============
    // Constructors
    //==============

    MarkerDialog(Test3DWindow owner) {
        super(owner, "Markers", false);
        panel = owner.getRenderingPanel();
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel content = new JPanel(new BorderLayout(8, 12));
        content.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        setContentPane(content);

        JPanel form = new JPanel(new GridLayout(0, 2, 8, 6));
        form.add(new JLabel("Name"));
        form.add(name);
        form.add(new JLabel("Type"));
        form.add(type);
        form.add(new JLabel("Shape"));
        form.add(shape);
        form.add(new JLabel("Size / width (px)"));
        form.add(width);
        form.add(new JLabel("Height (px)"));
        form.add(height);
        form.add(color);
        form.add(image);

        form.add(new JLabel("World X"));
        form.add(x);
        form.add(new JLabel("World Y"));
        form.add(y);
        form.add(new JLabel("World Z"));
        form.add(z);

        JButton center = new JButton("Use view center");
        center.addActionListener(e -> centerPosition());
        form.add(center);
        form.add(place);
        content.add(form, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout(8, 0));
        footer.setBorder(BorderFactory.createTitledBorder("Placed markers"));
        footer.add(placed, BorderLayout.CENTER);
        footer.add(remove, BorderLayout.EAST);
        content.add(footer, BorderLayout.SOUTH);

        color.setBackground(Color.ORANGE);
        color.addActionListener(e -> chooseColor());
        image.addActionListener(e -> chooseImage());
        type.addActionListener(e -> updateControls());
        place.addActionListener(e -> placeMarker());
        remove.addActionListener(e -> {
            int index = placed.getSelectedIndex();
            if (index >= 0) panel.removeMarker(entries.get(index));
            refresh();
        });

        refresh();
        centerPosition();
        updateControls();
        pack();
        setLocationRelativeTo(owner);
        if (owner.getWidth() > getWidth() * 2) setLocation(owner.getX() + 16, getY());
    }

    //==================
    // Internal Methods
    //==================

    private void centerPosition() {
        GlobeCamera camera = panel.getCamera();
        float distance = (float) Math.max(.01, camera.getAltitude() * .9);
        Vector3 point = camera.position.add(camera.getForward().mul(distance));

        x.setText(Float.toString(point.x));
        y.setText(Float.toString(point.y));
        z.setText(Float.toString(point.z));
    }

    private void updateControls() {
        boolean dot = type.getSelectedIndex() == 0;
        boolean textured = type.getSelectedIndex() == 2;
        shape.setEnabled(dot);
        color.setEnabled(!textured);
        height.setEnabled(!dot);
        image.setEnabled(textured && !loading);
        place.setEnabled(!textured || (!loading && texture != null));
    }

    private void chooseColor() {
        Color value = JColorChooser.showDialog(this, "Marker color", color.getBackground(), false);
        if (value == null) return;

        color.setBackground(value);
        int brightness = value.getRed() + value.getGreen() + value.getBlue();
        color.setForeground((brightness < 360) ? Color.WHITE : Color.BLACK);
    }

    private void chooseImage() {
        JFileChooser chooser = new JFileChooser();
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;

        File file = chooser.getSelectedFile();
        loading = true;
        updateControls();

        new SwingWorker<BufferedImage, Void>() {
            @Override
            protected BufferedImage doInBackground() throws IOException {
                BufferedImage result = ImageIO.read(file);
                if (result == null) throw new IOException("Unsupported image format");

                return result;
            }

            @Override
            protected void done() {
                if (!isDisplayable()) return;

                try {
                    texture = get();
                    image.setText("Change image...");
                    image.setToolTipText(file.getName());
                    double scale = Math.min(1, 192.0 / Math.max(texture.getWidth(), texture.getHeight()));
                    width.setValue(Math.max(1, (int) Math.round(texture.getWidth() * scale)));
                    height.setValue(Math.max(1, (int) Math.round(texture.getHeight() * scale)));
                }
                catch (Exception e) {
                    JOptionPane.showMessageDialog(MarkerDialog.this, "Cannot load " + file.getName());
                }
                finally {
                    loading = false;
                    updateControls();
                }
            }

        }.execute();
    }

    private void placeMarker() {
        try {
            width.commitEdit();
            height.commitEdit();
            int w = (int) width.getValue();
            int h = (int) height.getValue();
            String label = name.getText().strip();
            if (label.isEmpty()) throw new IllegalArgumentException("Enter a marker name");

            Vector3 position = new Vector3(
                Float.parseFloat(x.getText()),
                Float.parseFloat(y.getText()),
                Float.parseFloat(z.getText())
            );

            Color tint = color.getBackground();
            Particles.Shape selected = (Particles.Shape) shape.getSelectedItem();
            switch (type.getSelectedIndex()) {
                case 0 -> panel.addDot(label, position, selected, w, tint);
                case 1 -> panel.addBillboard(label, position, w, h, tint);
                case 2 -> panel.addBillboard(label, position, w, h, texture);
            }

            refresh();
        }
        catch (IllegalArgumentException | ParseException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Marker", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void refresh() {
        entries = panel.getMarkers();
        placed.removeAllItems();
        for (Entity entry : entries) placed.addItem(entry.name);

        placed.setSelectedIndex(entries.size() - 1);
        remove.setEnabled(!entries.isEmpty());
        int number = entries.size() + 1;
        List<String> names = entries.stream().map(Entity::getName).toList();
        while (names.contains("Marker " + number)) number++;
        name.setText("Marker " + number);
    }

}
