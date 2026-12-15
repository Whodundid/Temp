package globe;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.NoSuchElementException;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;

import globe.sensor.SensorBody;
import globe.sensor.SensorRegistry;
import globe.sensor.SensorUpdate;

/** Edits named sites without pausing camera movement or the Moon orbit. */
@SuppressWarnings("serial")
final class SensorDialog extends JDialog {

    //========
    // Fields
    //========

    private final RenderingPanel panel;
    private final SensorRegistry sensors;
    private final JComboBox<String> focus;
    private final JComboBox<String> sites = new JComboBox<>();
    private final JComboBox<SensorBody> body = new JComboBox<>(SensorBody.values());
    private final JTextField name = new JTextField(15);
    private final JTextField latitude = new JTextField("25");
    private final JTextField longitude = new JTextField("20");
    private final JTextField altitude = new JTextField("0");
    private final JTextField azimuth = new JTextField("90");
    private final JTextField elevation = new JTextField("45");
    private final JTextField minimum = new JTextField("100");
    private final JTextField maximum = new JTextField("2000");
    private final JButton save = new JButton("Add");
    private final JButton locate = new JButton("Show");
    private final JButton remove = new JButton("Remove");
    private boolean refreshing;

    //==============
    // Constructors
    //==============

    SensorDialog(Test3DWindow owner, JComboBox<String> focus) {
        super(owner, "Sensors", false);
        this.focus = focus;
        panel = owner.getRenderingPanel();
        sensors = panel.getSensors();
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel content = new JPanel(new BorderLayout(8, 12));
        content.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        setContentPane(content);

        JPanel header = new JPanel(new BorderLayout(8, 0));
        JButton refresh = new JButton("Refresh");
        refresh.addActionListener(e -> reload(selected()));
        sites.addActionListener(e -> loadSelection());
        header.add(sites, BorderLayout.CENTER);
        header.add(refresh, BorderLayout.EAST);
        content.add(header, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridLayout(0, 2, 8, 6));
        form.add(new JLabel("Name"));
        form.add(name);
        form.add(new JLabel("Body"));
        form.add(body);
        form.add(new JLabel("Latitude (° N)"));
        form.add(latitude);
        form.add(new JLabel("Longitude (° E)"));
        form.add(longitude);
        form.add(new JLabel("Altitude (km)"));
        form.add(altitude);

        form.add(new JLabel("Azimuth (°)"));
        form.add(azimuth);
        form.add(new JLabel("Elevation (20–80°)"));
        form.add(elevation);
        form.add(new JLabel("Minimum range (km)"));
        form.add(minimum);
        form.add(new JLabel("Maximum range (km)"));
        form.add(maximum);
        content.add(form, BorderLayout.CENTER);

        JPanel actions = new JPanel();
        JButton create = new JButton("New");
        create.addActionListener(e -> reload(null));
        save.addActionListener(e -> saveSite());
        locate.addActionListener(e -> showSite());
        remove.addActionListener(e -> removeSite());
        actions.add(create);
        actions.add(save);
        actions.add(locate);
        actions.add(remove);
        content.add(actions, BorderLayout.SOUTH);

        reload(null);
        getRootPane().setDefaultButton(save);
        pack();
        setLocationRelativeTo(owner);
        if (owner.getWidth() > getWidth() * 2) {
            setLocation(owner.getX() + 16, getY());
        }
    }

    //==================
    // Internal Methods
    //==================

    private void reload(String selection) {
        refreshing = true;
        sites.removeAllItems();
        sites.addItem("Add a sensor…");
        for (String key : sensors.getNames()) sites.addItem(key);

        if (selection != null) sites.setSelectedItem(selection);
        refreshing = false;
        loadSelection();
    }

    private void loadSelection() {
        // rebuilding the dropdown fires intermediate selection events
        if (refreshing) return;

        String key = selected();
        boolean creating = key == null;
        name.setEditable(creating);
        save.setText((creating) ? "Add" : "Apply");
        locate.setEnabled(!creating);
        remove.setEnabled(!creating);

        if (creating) {
            var names = sensors.getNames();
            int number = 1;
            while (names.contains("Sensor " + number)) number++;

            name.setText("Sensor " + number);
            boolean lunar = panel.getFocusTarget() == panel.getScene().getMoon();
            body.setSelectedItem((lunar) ? SensorBody.MOON : SensorBody.EARTH);
            latitude.setText("25");
            longitude.setText(Double.toString(20 - 35.0 * (number - 1)));
            altitude.setText("0");
            azimuth.setText("90");
            elevation.setText("45");
            minimum.setText("100");
            maximum.setText((lunar) ? "550" : "2000");
            return;
        }

        try {
            var entry = sensors.getEntry(key);
            SensorUpdate sample = entry.sample();
            name.setText(sample.name());
            body.setSelectedItem(entry.body());
            latitude.setText(Double.toString(sample.latitudeDeg()));
            longitude.setText(Double.toString(sample.longitudeDeg()));
            altitude.setText(Double.toString(sample.altitudeKm()));

            azimuth.setText(Double.toString(sample.azimuthDeg()));
            elevation.setText(Double.toString(sample.elevationDeg()));
            minimum.setText(Double.toString(entry.minimumKm()));
            maximum.setText(Double.toString(entry.maximumKm()));
        } catch (NoSuchElementException e) {
            reload(null);
        }
    }

    private void saveSite() {
        try {
            SensorBody host = (SensorBody) body.getSelectedItem();
            SensorUpdate sample = new SensorUpdate(
                name.getText(),
                number(latitude),
                number(longitude),
                number(altitude),
                number(azimuth),
                number(elevation)
            );

            double near = number(minimum);
            double far = number(maximum);
            if (selected() == null) {
                sensors.add(sample, host, near, far);
            } else {
                sensors.configure(sample, host, near, far);
            }

            reload(sample.name());
            panel.requestRender();
        } catch (IllegalArgumentException | NoSuchElementException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Sensor settings", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void showSite() {
        try {
            var entry = sensors.getEntry(selected());
            focus.setSelectedItem(entry.body().toString());
            var offset = entry.view().point(0, 0, 0);
            panel.getCamera().faceOffset(offset);
            panel.requestRender();
        } catch (NoSuchElementException e) {
            reload(null);
        }
    }

    private void removeSite() {
        String key = selected();
        int answer = JOptionPane.showConfirmDialog(
            this,
            "Remove " + key + "?",
            "Sensors",
            JOptionPane.YES_NO_OPTION
        );
        if (answer != JOptionPane.YES_OPTION) return;

        sensors.remove(key);
        panel.requestRender();
        reload(null);
    }

    //=========================
    // Internal Helper Methods
    //=========================

    private String selected() {
        return (sites.getSelectedIndex() > 0) ? (String) sites.getSelectedItem() : null;
    }

    private double number(JTextField field) {
        return Double.parseDouble(field.getText().strip());
    }

}
