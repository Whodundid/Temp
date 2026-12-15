package controller.globe.sensor;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import controller.globe.Entity;
import controller.globe.math.Vector3;
import controller.globe.models.Line3D;

/** Site in host-body coordinates. Angles use degrees clockwise from north and above the horizon. */
public final class SensorView {

    //===============
    // Static Fields
    //===============

    private static final Color VIOLET = new Color(199, 128, 255);
    private static final double HALF_WIDTH = 15;
    private static final double HALF_HEIGHT = 10;
    private static final double FLOOR = 10;

    //==============================
    // Static Classes/Enums/Records
    //==============================

    public record Look(double rangeKm, double azimuth, double elevation, double offBoresight) {}

    //========
    // Fields
    //========

    private final double scale;
    private final Vector3 site;
    private final Vector3 east;
    private final Vector3 north;
    private final Vector3 up;
    private final double minimum;
    private final double maximum;
    private final double azimuth;
    private final double elevation;

    //==============
    // Constructors
    //==============

    public SensorView(
        double latitude,
        double longitude,
        double minimumKm,
        double maximumKm,
        double azimuth,
        double elevation
    ){
        this(SensorBody.EARTH, latitude, longitude, 0, minimumKm, maximumKm, azimuth, elevation);
    }

    public SensorView(
        SensorBody body,
        double latitude,
        double longitude,
        double altitudeKm,
        double minimumKm,
        double maximumKm,
        double azimuth,
        double elevation
    ){
        boolean validHeight = altitudeKm >= 0 && Double.isFinite(altitudeKm);
        boolean validSite = validHeight && Math.abs(latitude) <= 90 && Double.isFinite(longitude);
        boolean validRange = minimumKm >= 0 && minimumKm < maximumKm && Double.isFinite(maximumKm);
        boolean validTilt = validElevation(elevation);

        // keep the entire beam within the field of regard
        if (!validSite || !validRange || !validTilt || !Double.isFinite(azimuth)) {
            throw new IllegalArgumentException("Invalid sensor site, range or pointing angles");
        }

        double parallel = Math.toRadians(latitude);
        double meridian = Math.toRadians(longitude);
        float sine = (float) Math.sin(meridian);
        float cosine = (float) Math.cos(meridian);
        float horizontal = (float) Math.cos(parallel);

        up = new Vector3(horizontal * sine, (float) Math.sin(parallel), horizontal * cosine);
        east = new Vector3(cosine, 0, -sine);

        north = up.cross(east);

        scale = body.getScale();
        float radius = (float) (body.getRadius() + altitudeKm * scale);
        site = up.mul(radius);

        minimum = minimumKm;
        maximum = maximumKm;
        this.azimuth = azimuth % 360;
        this.elevation = elevation;
    }

    //=========
    // Methods
    //=========

    public String legend() {
        return String.format(
            Locale.ROOT,
            "Cyan FOV %.0f x %.0f°   |   Yellow boresight   |   Violet regard 360° / %.0f–90°   |   %.0f–%.0f km",
            HALF_WIDTH * 2,
            HALF_HEIGHT * 2,
            FLOOR,
            minimum,
            maximum
        );
    }

    /** Converts local look angles and slant range to a body-relative point. */
    public Vector3 point(double rangeKm, double bearing, double tilt) {
        float distance = (float) (rangeKm * scale);
        return site.add(direction(bearing, tilt).mul(distance));
    }

    /** Measures a target in host coordinates from the site and beam axis. */
    public Look measure(Vector3 target) {
        Vector3 offset = target.sub(site);
        double range = offset.len() / scale;

        // a coincident target has no look direction
        if (range == 0) throw new IllegalArgumentException("Target coincides with site");

        double right = offset.dot(east);
        double forward = offset.dot(north);
        double horizontal = Math.hypot(right, forward);
        double bearing = Math.toDegrees(Math.atan2(right, forward));
        double tilt = Math.toDegrees(Math.atan2(offset.dot(up), horizontal));

        Vector3 axis = direction(azimuth, elevation);
        double separation = Math.atan2(axis.cross(offset).len(), axis.dot(offset));

        return new Look(range, (bearing + 360) % 360, tilt, Math.toDegrees(separation));
    }

    public boolean inRegard(Look look) {
        boolean withinRange = look.rangeKm >= minimum && look.rangeKm <= maximum;
        return withinRange && look.elevation >= FLOOR && look.elevation <= 90;
    }

    public boolean covers(Look look) {
        double difference = Math.IEEEremainder(look.azimuth - azimuth, 360);
        boolean withinWidth = Math.abs(difference) <= HALF_WIDTH || look.elevation == 90;
        return inRegard(look) && withinWidth && Math.abs(look.elevation - elevation) <= HALF_HEIGHT;
    }

    /** Build once per configuration. Each strip is independent so disconnected edges stay separate. */
    public List<Entity> buildEntities() {
        List<Entity> lines = new ArrayList<>();
        double left = azimuth - HALF_WIDTH;
        double right = azimuth + HALF_WIDTH;
        double low = elevation - HALF_HEIGHT;
        double high = elevation + HALF_HEIGHT;

        for (double range : new double[] { minimum, maximum }) {
            lines.add(arc(VIOLET, range, 0, FLOOR, 360, FLOOR));
            lines.add(arc(Color.CYAN, range, left, low, right, low));
            lines.add(arc(Color.CYAN, range, left, high, right, high));
            lines.add(arc(Color.CYAN, range, left, low, left, high));
            lines.add(arc(Color.CYAN, range, right, low, right, high));
        }

        for (int bearing = 0; bearing < 360; bearing += 90) {
            lines.add(arc(VIOLET, maximum, bearing, FLOOR, bearing, 90));
            lines.add(edge(VIOLET, bearing, FLOOR));
        }

        for (double bearing : new double[] { left, right }) {
            lines.add(edge(Color.CYAN, bearing, low));
            lines.add(edge(Color.CYAN, bearing, high));
        }

        Vector3 tip = point(maximum, azimuth, elevation);
        lines.add(new Entity("Boresight", new Line3D(Color.YELLOW, site, tip)));

        return lines;
    }

    //==================
    // Internal Methods
    //==================

    private Vector3 direction(double bearing, double tilt) {
        double heading = Math.toRadians(bearing);
        double pitch = Math.toRadians(tilt);
        double horizontal = Math.cos(pitch);

        Vector3 vertical = up.mul((float) Math.sin(pitch));
        Vector3 lateral = east.mul((float) (horizontal * Math.sin(heading)));

        return vertical.add(lateral).add(north.mul((float) (horizontal * Math.cos(heading))));
    }

    private Entity edge(Color color, double bearing, double tilt) {
        Vector3 start = point(minimum, bearing, tilt);
        Vector3 end = point(maximum, bearing, tilt);

        return new Entity("Range edge", new Line3D(color, start, end));
    }

    private Entity arc(
        Color color,
        double range,
        double startBearing,
        double startTilt,
        double endBearing,
        double endTilt
    ){
        Line3D strip = new Line3D(color);
        int steps = (endBearing - startBearing == 360) ? 48 : 12;

        for (int i = 0; i <= steps; i++) {
            double fraction = (double) i / steps;
            double bearing = startBearing + fraction * (endBearing - startBearing);
            double tilt = startTilt + fraction * (endTilt - startTilt);
            strip.addPoint(point(range, bearing, tilt));
        }

        return new Entity("Sensor arc", strip);
    }

    //================
    // Static Methods
    //================

    static boolean validElevation(double elevation) {
        return elevation >= FLOOR + HALF_HEIGHT && elevation <= 90 - HALF_HEIGHT;
    }

}
