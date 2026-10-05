package com.example.swingzoom.nativeui;

import java.awt.Dimension;

import javax.swing.DefaultListModel;
import javax.swing.JFrame;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;

import eutil.colors.EColors;

/** Interactive gallery for the native widget set. */
public final class NativeWidgetsDemoApp {
    //==============
    // Constructors
    //==============

    private NativeWidgetsDemoApp() {}

    //================
    // Static Methods
    //================

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            var frame = new JFrame("Zoomable component gallery");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setContentPane(new ZoomableComponentCanvas(createDemo()));
            frame.setSize(1320, 930);
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }

    public static ZoomableContainer createDemo() {
        var root = new ZoomableContainer(new ZoomableBoxLayout(ZoomableBoxLayout.Axis.Y, 24));
        root.setBounds(0, 0, 1210, 1740);
        root.add(new MissionPlannerComponent());

        var gallery = createWidgetGallery();
        gallery.setPreferredSize(new Dimension(1210, 1000));
        root.add(gallery);
        return root;
    }

    private static ZoomableContainer createWidgetGallery() {
        var root = new ZoomableContainer();
        root.setBounds(0, 0, 1260, 1000);
        var status = new ZoomableLabel("Tab: focus  |  Space/Enter: activate  |  Wheel: scroll  |  Ctrl+wheel: zoom  |  Right drag: pan");
        place(root, status, 0, 0, 1210, 32);

        var controls = panel(root, "Buttons, selection, values", 0, 50, 370, 290);
        var toggle = new ZoomableToggleButton("Toggle me");
        place(controls, toggle, 12, 42, 155, 34);
        var check = new ZoomableCheckBox("Enable progress", true);
        place(controls, check, 12, 88, 260, 34);
        var radioA = new ZoomableRadioButton("Option A", true);
        var radioB = new ZoomableRadioButton("Option B");
        var group = new ZoomableButtonGroup();
        group.add(radioA);
        group.add(radioB);
        place(controls, radioA, 12, 128, 155, 32);
        place(controls, radioB, 180, 128, 155, 32);
        var progress = new ZoomableProgressBar();
        progress.setValue(35);
        place(controls, progress, 12, 234, 342, 30);
        var spinner = new ZoomableSpinner(new SpinnerNumberModel(35, 0, 100, 5));
        spinner.getModel().addChangeListener(event -> progress.setValue(spinner.getModel().getNumber().intValue()));
        place(controls, spinner, 12, 176, 180, 42);
        check.setOnAction(() -> progress.setEnabled(check.isSelected()));
        toggle.setOnAction(() -> status.setText("Toggle selected: " + toggle.isSelected()));

        var popups = panel(root, "Combo box and menus", 390, 50, 360, 290);
        var combo = new ZoomableComboBox<>(new String[] { "Mercury", "Venus", "Earth", "Mars", "Jupiter", "Saturn", "Uranus", "Neptune" });
        combo.setMaximumRowCount(5);
        combo.setOnAction(() -> status.setText("Destination: " + combo.getSelectedItem()));
        place(popups, combo, 12, 44, 330, 38);
        var menuBar = new ZoomableMenuBar();
        var actions = new ZoomableMenu("Actions");
        actions.add(new ZoomableMenuItem("Reset progress", () -> spinner.setValue(0)));
        actions.add(new ZoomableMenuItem("Complete progress", () -> spinner.setValue(100)));
        var unavailable = new ZoomableMenuItem("Unavailable action");
        unavailable.setEnabled(false);
        actions.add(unavailable);
        menuBar.add(actions);
        var help = new ZoomableMenu("Help");
        help.add(new ZoomableMenuItem("Controls", () -> status.setText("Try zooming, then opening a combo or scrolling a list.")));
        menuBar.add(help);
        place(popups, menuBar, 12, 100, 330, 36);
        place(popups, new ZoomableLabel("Popups escape their parent's clip."), 12, 155, 340, 30);
        place(popups, new ZoomableLabel("Escape closes and restores focus."), 12, 191, 340, 30);

        var lists = panel(root, "List — 1,000 model rows", 770, 50, 440, 290);
        var listModel = new DefaultListModel<String>();
        for (int i = 1; i <= 1000; i++) listModel.addElement("Item " + i);
        var list = new ZoomableList<>(listModel);
        list.setOnAction(() -> status.setText("Selected " + list.getSelectedValue()));
        place(lists, new ZoomableScrollPane(list), 12, 42, 416, 235);

        var composition = panel(root, "Split pane, tabs, and tree", 0, 360, 590, 400);
        var treeRoot = new DefaultMutableTreeNode("Workspace");
        for (int i = 1; i <= 6; i++) {
            var branch = new DefaultMutableTreeNode("Folder " + i);
            for (int j = 1; j <= 8; j++) branch.add(new DefaultMutableTreeNode("Document " + i + "." + j));
            treeRoot.add(branch);
        }
        var tree = new ZoomableTree(new DefaultTreeModel(treeRoot));
        var tabs = new ZoomableTabbedPane();
        var note = new ZoomableTextArea("Drag the divider.\nUse the tab arrows.\nExpand tree folders with + or Right.\n\nAll of this stays in logical coordinates.");
        note.setLineWrap(true);
        tabs.addTab("Notes", note);
        var second = new ZoomableContainer(new ZoomableBoxLayout(ZoomableBoxLayout.Axis.Y, 8));
        second.add(new ZoomableCheckBox("Tab-local option"));
        second.add(new ZoomableTextField("Keyboard focus follows visible tabs"));
        tabs.addTab("Options", second);
        var split = new ZoomableSplitPane(ZoomableSplitPane.HORIZONTAL_SPLIT, new ZoomableScrollPane(tree), tabs);
        split.setDividerLocation(0.43);
        place(composition, split, 12, 42, 566, 345);

        var tables = panel(root, "Table — double-click/F2 to edit; drag header edges to resize", 610, 360, 600, 400);
        var tableModel = new DefaultTableModel(new Object[] { "Name", "Quantity", "Ready" }, 0) {
            @Override public Class<?> getColumnClass(int column) {
                return column == 1 ? Integer.class : column == 2 ? Boolean.class : String.class;
            }
        };
        for (int i = 1; i <= 120; i++) tableModel.addRow(new Object[] { "Part " + i, i * 3, i % 2 == 0 });
        var table = new ZoomableTable(tableModel);
        table.setColumnWidth(0, 260);
        table.setColumnWidth(1, 140);
        table.setColumnWidth(2, 150);
        place(tables, new ZoomableScrollPane(table), 12, 42, 576, 345);
        return root;
    }

    private static ZoomableContainer panel(ZoomableContainer root, String title, int x, int y, int width, int height) {
        var panel = new ZoomableContainer();
        panel.setBackground(EColors.dgray);
        place(root, panel, x, y, width, height);
        place(panel, new ZoomableLabel(title), 6, 4, width - 12, 30);
        return panel;
    }

    private static void place(ZoomableContainer parent, AbstractZoomableComponent component, int x, int y, int width, int height) {
        component.setBounds(x, y, width, height);
        component.setPreferredSize(new Dimension(width, height));
        parent.add(component);
    }
    
}
