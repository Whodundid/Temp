package com.example.swingzoom.nativeui;

import java.awt.Dimension;
import java.awt.Font;
import java.util.ArrayList;
import java.util.List;

import javax.swing.SpinnerNumberModel;

import com.example.swingzoom.nativeui.ZoomableBorderLayout.Region;
import com.example.swingzoom.nativeui.ZoomableBoxLayout.Axis;

import eutil.colors.EColors;

/** A self-contained composition example. Add a fresh instance to any layout-managed container. */
public final class MissionPlannerComponent extends ZoomableContainer {

    //========
    // Fields
    //========

    private final ZoomableTextField missionName = new ZoomableTextField("Northern survey");
    private final ZoomableComboBox<String> destination = new ZoomableComboBox<>(
        new String[] { "North ridge", "Dry basin", "Relay station", "Coastal shelf" }
    );
    private final ZoomableSpinner crew = new ZoomableSpinner(new SpinnerNumberModel(4, 1, 12, 1));
    private final ZoomableProgressBar readiness = new ZoomableProgressBar();
    private final ZoomableLabel crewSummary = new ZoomableLabel();
    private final ZoomableLabel destinationSummary = new ZoomableLabel();
    private final ZoomableLabel status = new ZoomableLabel("Prepare the checklist, then queue your mission.");
    private final ZoomableTextArea notes = new ZoomableTextArea("Survey the ridge before moving into the basin.\nRecord anything unusual.");
    private final ZoomableTextArea activity = new ZoomableTextArea("Planner ready. Each instance has its own state.\n");
    private final List<ZoomableCheckBox> checks = new ArrayList<>();
    private int queuedMissions;

    //==============
    // Constructors
    //==============

    public MissionPlannerComponent() {
        super(new ZoomableBorderLayout(12, 12));
        setPreferredSize(new Dimension(1180, 680));
        setBounds(0, 0, 1180, 680);
        setBackground(EColors.dgray);
        setBorder(EColors.turquoise, 2);

        var header = createHeader();
        var body = createBody();
        var footer = createFooter();
        add(header, Region.NORTH);
        add(body, Region.CENTER);
        add(footer, Region.SOUTH);

        destination.setOnAction(this::updateSummary);
        crew.getModel().addChangeListener(event -> updateSummary());
        updateSummary();
    }

    //==================
    // Internal Methods
    //==================

    private ZoomableContainer createHeader() {
        var header = new ZoomableContainer(new ZoomableBorderLayout(12, 0));
        var heading = new ZoomableContainer(new ZoomableBoxLayout(Axis.Y, 0));
        var title = new ZoomableLabel("MISSION PLANNER");
        title.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 24));
        heading.add(title);
        heading.add(new ZoomableLabel("Configure a survey, prepare equipment, and queue a local mission."));
        header.add(heading, Region.CENTER);

        var badge = new ZoomableLabel("COMPOSITION EXAMPLE");
        badge.setForeground(EColors.turquoise);
        header.add(badge, Region.EAST);
        return header;
    }

    private ZoomableContainer createBody() {
        var details = createDetails();
        var setup = createSetup();
        var split = new ZoomableSplitPane(ZoomableSplitPane.HORIZONTAL_SPLIT, setup, details);
        split.setDividerLocation(0.32);

        var body = new ZoomableContainer(new ZoomableBorderLayout(12, 12));
        body.add(createSummary(), Region.NORTH);
        body.add(split, Region.CENTER);
        return body;
    }

    private ZoomableContainer createSummary() {
        var summary = new ZoomableContainer(new ZoomableGridLayout(1, 3, 12, 0));
        summary.setPreferredSize(new Dimension(900, 86));
        summary.add(section("DESTINATION", destinationSummary));
        summary.add(section("CREW", crewSummary));
        summary.add(section("PREPARATION", readiness));
        return summary;
    }

    private ZoomableContainer createSetup() {
        var fields = new ZoomableContainer(new ZoomableBoxLayout(Axis.Y, 12));
        fields.add(field("Mission name", missionName));
        fields.add(field("Destination", destination));
        fields.add(field("Crew members", crew));

        var mode = new ZoomableContainer(new ZoomableGridLayout(1, 2, 8, 0));
        var cautious = new ZoomableRadioButton("Cautious", true);
        var rapid = new ZoomableRadioButton("Rapid");
        var group = new ZoomableButtonGroup();
        group.add(cautious);
        group.add(rapid);
        cautious.setOnAction(() -> status.setText("Cautious survey: prioritize coverage."));
        rapid.setOnAction(() -> status.setText("Rapid survey: prioritize travel time."));
        mode.add(cautious);
        mode.add(rapid);
        fields.add(field("Survey approach", mode));

        return section("MISSION SETUP", new ZoomableScrollPane(fields));
    }

    private ZoomableTabbedPane createDetails() {
        var tabs = new ZoomableTabbedPane();
        var preparation = new ZoomableContainer(new ZoomableBorderLayout(10, 10));
        var checklist = new ZoomableContainer(new ZoomableBoxLayout(Axis.Y, 10));
        String[] equipment = {
            "Navigation route uploaded", "Medical kit stocked", "Survey drones charged",
            "Radio frequencies checked", "Sample containers packed", "Emergency beacon tested",
            "Weather report reviewed", "Extraction route marked", "Rations loaded", "Tools calibrated"
        };

        for (int i = 0; i < equipment.length; i++) {
            var check = new ZoomableCheckBox(equipment[i], i < 3);
            check.setOnAction(this::updateSummary);
            checks.add(check);
            checklist.add(check);
        }

        preparation.add(new ZoomableLabel("Complete all checks before queueing."), Region.NORTH);
        preparation.add(new ZoomableScrollPane(checklist), Region.CENTER);

        var actions = new ZoomableContainer(new ZoomableGridLayout(1, 2, 8, 0));
        actions.add(button("Mark all ready", () -> setChecks(true)));
        actions.add(button("Clear checks", () -> setChecks(false)));
        preparation.add(actions, Region.SOUTH);
        tabs.addTab("Preparation", preparation);

        notes.setLineWrap(true);
        tabs.addTab("Field notes", section("EDITABLE BRIEFING", new ZoomableScrollPane(notes)));
        activity.setEditable(false);
        activity.setLineWrap(true);
        tabs.addTab("Activity", section("LOCAL SESSION LOG", new ZoomableScrollPane(activity)));
        return tabs;
    }

    private ZoomableContainer createFooter() {
        var footer = new ZoomableContainer(new ZoomableBorderLayout(12, 0));
        status.setPreferredSize(new Dimension(600, 38));
        footer.add(status, Region.CENTER);
        footer.add(button("Queue mission", this::queueMission), Region.EAST);
        return footer;
    }

    private void updateSummary() {
        int ready = 0;
        for (var check : checks) {
            if (check.isSelected()) ready++;
        }

        readiness.setValue(ready * 100 / checks.size());
        readiness.setString(ready + " / " + checks.size() + " ready");
        destinationSummary.setText(String.valueOf(destination.getSelectedItem()));
        crewSummary.setText(crew.getModel().getNumber() + " crew assigned");
    }

    private void setChecks(boolean selected) {
        for (var check : checks) check.setSelected(selected);
        updateSummary();
    }

    private void queueMission() {
        String name = missionName.getText().strip();

        // a mission needs a name and a complete checklist before it can be queued
        if (name.isEmpty()) {
            status.setText("Enter a mission name first.");
            missionName.requestFocus();
            return;
        }
        if (readiness.getValue() < 100) {
            status.setText("Complete the preparation checklist first.");
            return;
        }

        queuedMissions++;
        String entry = name + " -> " + destination.getSelectedItem() + " (" + crew.getValue() + " crew)";
        activity.append("Queued #" + queuedMissions + ": " + entry + "\n");
        status.setText("Mission queued locally. Total queued: " + queuedMissions);
    }

    //=======================
    // Static Helper Methods
    //=======================

    private static ZoomableContainer section(String title, AbstractZoomableComponent content) {
        var section = new ZoomableContainer(new ZoomableBorderLayout(8, 8));
        section.setBackground(EColors.pdgray);
        section.setBorder(EColors.lsteel);
        var label = new ZoomableLabel(title);
        label.setForeground(EColors.turquoise);
        section.add(label, Region.NORTH);
        section.add(content, Region.CENTER);
        return section;
    }

    private static ZoomableContainer field(String title, AbstractZoomableComponent content) {
        var field = section(title, content);
        field.setPreferredSize(new Dimension(310, 76));
        return field;
    }

    private static ZoomableButton button(String title, Runnable action) {
        var button = new ZoomableButton(title);
        button.setOnAction(action);
        return button;
    }

}
