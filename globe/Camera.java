package controller.globe;

import java.awt.event.KeyEvent;

import controller.globe.math.Matrix4;
import controller.globe.math.Quaternion;
import controller.globe.math.Vector3;

/** Right-handed, Y-up camera; local forward is -Z. AWT deltas use positive Y downward. */
public class Camera {

    //===============
    // Static Fields
    //===============

    private static final double MAX_SURFACE_TILT = Math.toRadians(85);

    //========
    // Fields
    //========

    public final Vector3 position = new Vector3();
    private Quaternion orientation = Quaternion.identity();
    private Vector3 center = new Vector3();
    private double radius = 10;
    private double latitude;
    private double longitude;
    private double distance;
    private boolean free;
    private boolean surfaceView;
    private Vector3 surfacePivot;
    private Vector3 surfaceNormal;
    private Vector3 surfaceAway;
    private double surfaceTilt;
    private double surfaceRange;
    private double viewRollDegrees;
    private int viewportHeight = 720;
    private float fov = 45;
    public boolean invertMouseY;
    public float moveSpeed = 1;
    public float rotSpeed = 2;
    public float mouseYawPerPixel = .172f;
    public float mousePitchPerPixel = .172f;

    //==============
    // Constructors
    //==============

    public Camera() { home(); }

    //=========
    // Methods
    //=========

    public void configureGlobe(Vector3 center, float radius) {
        if (!finite(center) || !Float.isFinite(radius) || radius <= 0)
            throw new IllegalArgumentException("Invalid globe bounds");

        this.center = new Vector3(center);
        this.radius = radius;
        home();
    }

    /** Switch focus and frame the new target in its home view. No live target is retained by snapshots. */
    public void focusOn(FocusTarget target) {
        if (target == null) throw new IllegalArgumentException("Focus target required");

        configureGlobe(target.getFocusPosition(), target.getFocusRadius());
    }

    /** Follow translation without resetting the user's pan, tilt, roll or zoom.
     * Free mode keeps the eye in world space, while still updating the center used for relocking.
     */
    public void trackCenter(Vector3 nextCenter) {
        if (!finite(nextCenter)) throw new IllegalArgumentException("Finite focus position required");

        Vector3 delta = nextCenter.sub(center);
        if (delta.x == 0 && delta.y == 0 && delta.z == 0) return;

        center.set(nextCenter);

        if (!free) {
            position.set(position.add(delta));
            if (surfaceView) surfacePivot = surfacePivot.add(delta);
        } else {
            // an animated focus body may move into a stationary free camera. Keep its clearance.
            Vector3 relative = position.sub(center);
            double range = length(relative);

            if (range < getMinimumDistance()) {
                Vector3 outward = (range > 1e-12) ? relative.mul((float) (1 / range)) : getForward().mul(-1);
                position.set(center.add(outward.mul((float) getMinimumDistance())));
            }
        }
    }

    public void home() {
        free = false;
        surfaceView = false;
        viewRollDegrees = 0;
        position.set(center.x, (float) (center.y + radius * .65), (float) (center.z + radius * 2.8));
        syncLockedPose();
    }

    void faceSite(Vector3 offset) {
        home();

        double siteDistance = length(offset);
        double eyeDistance = Math.max(radius * 2.8, siteDistance + radius * 1.8);
        Vector3 direction = offset.normalize();
        position.set(center.add(direction.mul((float) eyeDistance)));
        syncLockedPose();
    }

    public void toggleFree() {
        free = !free;
        surfaceView = false;

        if (!free) {
            viewRollDegrees = 0;
            syncLockedPose();
        }
    }

    /** Value snapshot for a worker render thread; the live input camera stays on the EDT. */
    public Camera snapshot() {
        Camera c = new Camera();
        c.center = new Vector3(center);
        c.radius = radius;
        c.latitude = latitude;
        c.longitude = longitude;
        c.distance = distance;
        c.free = free;

        c.position.set(position);
        c.orientation = getOrientation();
        c.viewportHeight = viewportHeight;
        c.fov = fov;
        c.surfaceView = surfaceView;
        c.surfaceTilt = surfaceTilt;
        c.surfaceRange = surfaceRange;

        c.viewRollDegrees = viewRollDegrees;

        if (surfaceView) {
            c.surfacePivot = new Vector3(surfacePivot);
            c.surfaceNormal = new Vector3(surfaceNormal);
            c.surfaceAway = new Vector3(surfaceAway);
        }

        return c;
    }

    public void pan(double dx, double dy) {
        if (free || !Double.isFinite(dx) || !Double.isFinite(dy) || (dx == 0 && dy == 0)) return;

        if (isViewRelativePan()) {
            if (!surfaceView && !beginSurfaceOrbit()) return;

            panInView(dx, dy);

            return;
        }

        double speed = 2 * (distance - radius) * Math.tan(Math.toRadians(fov) / 2) / (radius * viewportHeight);
        orbitBy(dx, dy, speed);
    }

    public void orbit(double dx, double dy) { orbitBy(dx, dy, .004); }

    /** Capture the nearest globe intersection along the center viewing ray once per right-drag. */
    public boolean beginSurfaceOrbit() {
        if (free) return false;

        Vector3 forward = getForward(), relative = position.sub(center);
        double a = dot(forward, forward), b = dot(relative, forward),
            c = dot(relative, relative) - radius * radius;
        double discriminant = b * b - a * c;
        if (discriminant < 0 || a < 1e-12) return false;

        double rayDistance = (-b - Math.sqrt(discriminant)) / a;
        if (!(rayDistance > 0)) return false;

        Vector3 hit = position.add(forward.mul((float) rayDistance));
        surfaceNormal = hit.sub(center).normalize();
        surfacePivot = center.add(surfaceNormal.mul((float) radius));

        Vector3 offset = position.sub(surfacePivot);
        surfaceRange = length(offset);

        double normalDistance = dot(offset, surfaceNormal);
        Vector3 tangent = offset.sub(surfaceNormal.mul((float) normalDistance));
        double tangentLength = length(tangent);
        surfaceTilt = Math.atan2(tangentLength, normalDistance);
        if (tangentLength > surfaceRange * 1e-5) surfaceAway = tangent.normalize();
        else {
            // at nadir there is no position-derived heading. Preserve the camera's existing heading,
            // removing only its separately stored roll so that roll is not applied a second time.
            Vector3 unrolledUp = Quaternion.fromAxisAngle(forward, (float) Math.toRadians(-viewRollDegrees))
                .rotate(getUp());
            surfaceAway = unrolledUp.mul(-1).sub(surfaceNormal.mul((float) -dot(unrolledUp, surfaceNormal)))
                .normalize();
            if (length(surfaceAway) < 1e-6) surfaceAway = surfaceNormal.cross(getRight()).mul(-1).normalize();
        }

        surfaceView = true;

        return true;
    }

    /** Heading around the surface normal, tilt around a tangent axis. The surface pivot stays targeted. */
    public void orbitSurface(double dx, double dy) {
        if (free || !Double.isFinite(dx) || !Double.isFinite(dy) || (dx == 0 && dy == 0)) return;
        if (!surfaceView && !beginSurfaceOrbit()) return;

        double heading = Math.IEEEremainder(dx * .004, Math.PI * 2);
        surfaceAway = Quaternion.fromAxisAngle(surfaceNormal, (float) heading).rotate(surfaceAway);
        surfaceTilt = clamp(surfaceTilt + dy * .004, 0, MAX_SURFACE_TILT);
        applySurfacePose();
    }

    /** Ctrl + horizontal right-drag: unlimited roll about the actual look vector, with a fixed eye. */
    public void rollAroundLook(double dx) {
        if (Double.isFinite(dx)) addRollDegrees((float) Math.IEEEremainder(dx * .25, 360));
    }

    /** Positive notches zoom in. Free mode dollies along the look direction. */
    public void zoom(double notches) {
        if (!Double.isFinite(notches)) return;

        if (!free && surfaceView) {
            surfaceRange = length(position.sub(surfacePivot)) * Math.exp(clamp(-notches * .18, -50, 50));
            applySurfacePose();

            return;
        }

        double current = length(position.sub(center));
        double target = clamp(
            radius + (current - radius) * Math.exp(clamp(-notches * .18, -50, 50)),
            getMinimumDistance(),
            getMaximumDistance()
        );
        if (free) move(getForward().mul((float) (current - target)));
        else {
            distance = target;
            position.set(center.add(position.sub(center).normalize().mul((float) target)));
        }
    }

    public void onMouseDelta(int dx, int dy) {
        if (!free) return;

        Quaternion.Basis b = orientation.toBasis();
        Quaternion yaw = Quaternion.fromAxisAngle(b.up, (float) Math.toRadians(-dx * mouseYawPerPixel));
        Quaternion pitch = Quaternion.fromAxisAngle(
            yaw.rotate(b.right),
            (float) Math.toRadians(((invertMouseY) ? dy : -dy) * mousePitchPerPixel)
        );
        orientation = pitch.mul(yaw).mul(orientation).normalize();
    }

    public void fly(double forward, double right, double rise, boolean fast, double seconds) {
        if (!free || !Double.isFinite(seconds) || seconds <= 0) return;

        Vector3 delta = getForward().mul((float) forward).add(getRight().mul((float) right))
            .add(position.sub(center).normalize().mul((float) rise));
        double speed = Math.max(radius * .025, getAltitude() * .8) * ((fast) ? 4 : 1);
        if (length(delta) > 1e-12) move(delta.normalize().mul((float) (speed * Math.min(seconds, .05))));
    }

    /** Sweep the entire segment, then slide along the sphere. Endpoint checks alone allow tunneling. */
    void move(Vector3 delta) {
        if (!finite(delta)) return;

        Vector3 start = position.sub(center);
        double a = dot(delta, delta), b = dot(start, delta);
        if (a < 1e-20) return;

        double minimum = getMinimumDistance(), c = Math.max(0, dot(start, start) - minimum * minimum),
            disc = b * b - a * c;
        Vector3 end = start.add(delta);

        if (b < 0 && disc >= 0) {
            double t = (-b - Math.sqrt(disc)) / a;

            if (t >= 0 && t <= 1) {
                Vector3 hit = start.add(delta.mul((float) t)), normal = hit.normalize(),
                    rest = delta.mul((float) (1 - t));
                rest = rest.sub(normal.mul((float) Math.min(0, dot(rest, normal))));
                end = hit.add(rest);
            }
        }

        double length = length(end), bounded = clamp(length, minimum, getMaximumDistance());
        end = (length < 1e-12) ? start.normalize().mul((float) minimum) : end.mul((float) (bounded / length));
        position.set(center.add(end));
    }

    public void moveLocal(float dx, float dy, float dz) {
        if (free) move(getRight().mul(dx).add(getUp().mul(dy)).add(getForward().mul(dz)));
    }

    public void moveWorld(float dx, float dy, float dz) { if (free) move(new Vector3(dx, dy, dz)); }

    public void onKeyPressed(int key) {
        fly(
            (key == KeyEvent.VK_W)
                ? 1
                : (key == KeyEvent.VK_S)
                    ? -1
                    : 0,
            (key == KeyEvent.VK_D)
                ? 1
                : (key == KeyEvent.VK_A)
                    ? -1
                    : 0,
            (key == KeyEvent.VK_E || key == KeyEvent.VK_SPACE)
                ? 1
                : (key == KeyEvent.VK_Q)
                    ? -1
                    : 0,
            false,
            1.0 / 60
        );
    }

    public void resetPosition() { home(); }

    public void resetOrientation() {
        viewRollDegrees = 0;
        if (free) orientation = Quaternion.identity();
        else if (surfaceView) applySurfacePose();
        else
            lookAtCenter();
    }

    public void zeroRollKeepForward() {
        viewRollDegrees = 0;
        setOrientationLook(getForward(), new Vector3(0, 1, 0), 0);
    }

    public void addRollDegrees(float degrees) {
        if (!Float.isFinite(degrees)) return;
        if (!free) viewRollDegrees = Math.IEEEremainder(viewRollDegrees + degrees, 360);

        orientation = Quaternion.fromAxisAngle(getForward(), (float) Math.toRadians(degrees)).mul(orientation)
            .normalize();
    }

    public void slerpTo(Quaternion target, float t) { orientation = Quaternion.slerp(orientation, target, t); }

    //==================
    // Internal Methods
    //==================

    private void syncLockedPose() {
        Vector3 relative = position.sub(center);
        double length = length(relative);

        if (!(length > 0)) {
            relative.set(0, 0, (float) getMinimumDistance());
            length = getMinimumDistance();
        }

        distance = clamp(length, getMinimumDistance(), getMaximumDistance());
        latitude = Math.atan2(relative.y, Math.hypot(relative.x, relative.z));
        longitude = Math.atan2(relative.x, relative.z);
        if (length != distance) position.set(center.add(relative.mul((float) (distance / length))));

        lookAtCenter();
    }

    private void lookAtCenter() {
        Vector3 north = new Vector3(
            (float) (-Math.sin(latitude) * Math.sin(longitude)),
            (float) Math.cos(latitude),
            (float) (-Math.sin(latitude) * Math.cos(longitude))
        );
        setOrientationLook(center.sub(position), north, (float) viewRollDegrees);
    }

    /** Translate a screen drag onto the local ground, then transport the entire camera/surface frame.
     * Inverting the screen projection (rather than projecting/normalizing each axis independently)
     * also handles tilted views with arbitrary roll without introducing sideways drift.
     */
    private void panInView(double dx, double dy) {
        double pixels = Math.hypot(dx, dy);
        if (!Double.isFinite(pixels)) return;

        Vector3 right = getRight(), up = getUp(), forward = getForward(), normal = surfaceNormal;
        // move the camera opposite the drag, so the ground follows the pointer. AWT Y is downward.
        double x = -right.x * (dx / pixels) + up.x * (dy / pixels);
        double y = -right.y * (dx / pixels) + up.y * (dy / pixels);
        double z = -right.z * (dx / pixels) + up.z * (dy / pixels);
        double incidence = dot(normal, forward);
        if (Math.abs(incidence) < 1e-6) return; // no finite ground displacement at an exact horizon.
        double alongView = (normal.x * x + normal.y * y + normal.z * z) / incidence;
        x -= forward.x * alongView;
        y -= forward.y * alongView;
        z -= forward.z * alongView;

        double tangentLength = Math.sqrt(x * x + y * y + z * z);
        if (!(tangentLength > 1e-12) || !Double.isFinite(tangentLength)) return;

        Vector3 tangent = new Vector3(
            (float) (x / tangentLength),
            (float) (y / tangentLength),
            (float) (z / tangentLength)
        );
        Vector3 axis = normal.cross(tangent).normalize();
        double focusRange = length(position.sub(surfacePivot));
        double radiansPerPixel = 2 * focusRange * Math.tan(Math.toRadians(fov) / 2) * tangentLength
            / (viewportHeight * radius);
        // bound angular sensitivity at distant, grazing views; scale the whole vector equally
        // so the direction on screen remains correct and speed is independent of event batching.
        radiansPerPixel = Math.min(radiansPerPixel, .002);

        Quaternion transport = Quaternion
            .fromAxisAngle(axis, (float) Math.IEEEremainder(pixels * radiansPerPixel, Math.PI * 2));
        surfaceNormal = transport.rotate(surfaceNormal).normalize();
        surfaceAway = transport.rotate(surfaceAway);
        surfacePivot = center.add(surfaceNormal.mul((float) radius));
        applySurfacePose();
    }

    private void orbitBy(double dx, double dy, double speed) {
        if (free || !Double.isFinite(dx) || !Double.isFinite(dy) || (dx == 0 && dy == 0)) return;

        if (surfaceView) {
            panSurface(dx, dy, speed);

            return;
        }

        longitude = Math.IEEEremainder(longitude - dx * speed, Math.PI * 2);
        latitude = clamp(latitude + dy * speed, -Math.PI / 2 + .001, Math.PI / 2 - .001);

        double ring = distance * Math.cos(latitude);
        position.set(
            (float) (center.x + ring * Math.sin(longitude)),
            (float) (center.y + distance * Math.sin(latitude)),
            (float) (center.z + ring * Math.cos(longitude))
        );
        lookAtCenter();
    }

    /** Rotate both eye and surface frame around the globe for geographic left-drag panning. */
    private void panSurface(double dx, double dy, double speed) {
        double oldLat = Math.atan2(surfaceNormal.y, Math.hypot(surfaceNormal.x, surfaceNormal.z));
        double oldLon = Math.atan2(surfaceNormal.x, surfaceNormal.z);
        double newLat = clamp(oldLat + dy * speed, -Math.PI / 2 + .001, Math.PI / 2 - .001);
        double deltaLon = Math.IEEEremainder(-dx * speed, Math.PI * 2), newLon = oldLon + deltaLon;
        Quaternion yaw = Quaternion.fromAxisAngle(new Vector3(0, 1, 0), (float) deltaLon);
        Vector3 east = new Vector3((float) Math.cos(newLon), 0, (float) -Math.sin(newLon));
        Quaternion transport = Quaternion.fromAxisAngle(east, (float) (oldLat - newLat)).mul(yaw);

        surfaceAway = transport.rotate(surfaceAway);
        surfaceNormal = new Vector3(
            (float) (Math.cos(newLat) * Math.sin(newLon)),
            (float) Math.sin(newLat),
            (float) (Math.cos(newLat) * Math.cos(newLon))
        );
        surfacePivot = center.add(surfaceNormal.mul((float) radius));
        applySurfacePose();
    }

    private void applySurfacePose() {
        surfaceNormal = surfaceNormal.normalize();
        surfaceAway = surfaceAway.sub(surfaceNormal.mul(surfaceAway.dot(surfaceNormal))).normalize();

        double cosine = Math.cos(surfaceTilt), sine = Math.sin(surfaceTilt);
        // solve |normal*R + viewOffset*d| = limit for d. This keeps the point fixed even when
        // tilting at minimum clearance; a radial position clamp would move the point off-screen.
        double minSquared = getMinimumDistance() * getMinimumDistance() - radius * radius;
        double minRange = minSquared
            / (Math.sqrt(radius * radius * cosine * cosine + minSquared) + radius * cosine);
        double maxRange = -radius * cosine
            + Math.sqrt(getMaximumDistance() * getMaximumDistance() - radius * radius * sine * sine);
        double range = clamp(surfaceRange, minRange, maxRange);
        Vector3 offset = surfaceNormal.mul((float) (cosine * range))
            .add(surfaceAway.mul((float) (sine * range)));
        position.set(surfacePivot.add(offset));

        Vector3 forward = surfacePivot.sub(position).normalize();
        Vector3 right = surfaceNormal.cross(surfaceAway).normalize();
        setOrientationLook(forward, right.cross(forward).normalize(), (float) viewRollDegrees);

        Vector3 relative = position.sub(center);
        distance = length(relative);
        latitude = Math.atan2(relative.y, Math.hypot(relative.x, relative.z));
        longitude = Math.atan2(relative.x, relative.z);
    }

    //=========
    // Getters
    //=========

    public boolean isFree() { return free; }

    public boolean isSurfaceView() { return surfaceView; }

    public boolean isViewRelativePan() { return surfaceView || Math.abs(viewRollDegrees) > 1e-7; }

    public Vector3 getSurfacePivot() { return (surfaceView) ? new Vector3(surfacePivot) : null; }

    public double getRadius() { return radius; }

    public double getMinimumDistance() { return radius * 1.005; }

    public double getMaximumDistance() { return radius * 20; }

    public double getAltitude() { return length(position.sub(center)) - radius; }

    public double getLatitudeDegrees() {
        return Math.toDegrees(
            Math.atan2(position.y - center.y, Math.hypot(position.x - center.x, position.z - center.z))
        );
    }

    public double getLongitudeDegrees() {
        return Math.toDegrees(Math.atan2(position.x - center.x, position.z - center.z));
    }

    public Vector3 getCenter() { return new Vector3(center); }

    public Vector3 getForward() { return orientation.toBasis().forward; }

    public Vector3 getRight() { return orientation.toBasis().right; }

    public Vector3 getUp() { return orientation.toBasis().up; }

    public Matrix4 getViewMatrix() { return Matrix4.lookAt(position, position.add(getForward()), getUp()); }

    public Quaternion getOrientation() {
        return new Quaternion(orientation.x, orientation.y, orientation.z, orientation.w);
    }

    //=========
    // Setters
    //=========

    public void setViewport(int height, float fov) {
        if (!(fov > 0 && fov < 180)) throw new IllegalArgumentException("Invalid FOV");

        viewportHeight = Math.max(1, height);
        this.fov = fov;
    }

    public void setOrientation(Quaternion q) { orientation = new Quaternion(q.x, q.y, q.z, q.w).normalize(); }

    public void setOrientationLook(Vector3 forward, Vector3 upHint, float roll) {
        Vector3 f = forward.normalize();
        if (f.len() == 0) throw new IllegalArgumentException("Zero look direction");

        Vector3 r = f.cross(upHint).normalize();
        if (r.len() < 1e-6f)
            r = f.cross((Math.abs(f.y) < .9) ? new Vector3(0, 1, 0) : new Vector3(1, 0, 0)).normalize();

        orientation = Quaternion.fromBasis(r, r.cross(f).normalize(), f);
        if (
            roll != 0
        ) orientation = Quaternion.fromAxisAngle(f, (float) Math.toRadians(roll)).mul(orientation).normalize();
    }

    public void setOrientationYawPitchRollDeg(float yaw, float pitch, float roll) {
        Quaternion q = Quaternion.fromAxisAngle(new Vector3(0, 1, 0), (float) Math.toRadians(yaw));
        q = Quaternion.fromAxisAngle(q.toBasis().right, (float) Math.toRadians(pitch)).mul(q);
        setOrientation(Quaternion.fromAxisAngle(q.toBasis().forward, (float) Math.toRadians(roll)).mul(q));
    }

    public void setEulerDegrees(Vector3 e) { setOrientationYawPitchRollDeg(e.y, e.x, e.z); }

    //=======================
    // Static Helper Methods
    //=======================

    private static double clamp(double x, double low, double high) { return Math.max(low, Math.min(high, x)); }

    private static double dot(Vector3 a, Vector3 b) {
        return (double) a.x * b.x + (double) a.y * b.y + (double) a.z * b.z;
    }

    private static double length(Vector3 v) { return Math.sqrt(dot(v, v)); }

    private static boolean finite(Vector3 v) {
        return v != null && Float.isFinite(v.x) && Float.isFinite(v.y) && Float.isFinite(v.z);
    }

}

