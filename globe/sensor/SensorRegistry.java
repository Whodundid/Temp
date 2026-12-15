package controller.globe.sensor;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

import controller.globe.Entity;
import controller.globe.GlobeScene;
import controller.globe.math.Vector3;

/** Thread-safe, latest-sample storage. A render frame only builds geometry for changed sensors. */
public final class SensorRegistry {

    //==============================
    // Static Classes/Enums/Records
    //==============================

    public record Entry(
        SensorUpdate sample,
        SensorBody body,
        double minimumKm,
        double maximumKm,
        SensorView view
    ){}

    //========
    // Fields
    //========

    private String legend;
    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private final Map<String, List<Entity>> geometry = new LinkedHashMap<>();

    //=========
    // Methods
    //=========

    public synchronized void add(SensorUpdate sample, double minimumKm, double maximumKm) {
        add(sample, SensorBody.EARTH, minimumKm, maximumKm);
    }

    public synchronized void add(
        SensorUpdate sample,
        SensorBody body,
        double minimumKm,
        double maximumKm
    ){
        String name = sample.name();

        // protect existing range settings from accidental replacement
        if (entries.containsKey(name)) throw new IllegalArgumentException("Duplicate sensor " + name);

        store(sample, body, minimumKm, maximumKm);
    }

    public synchronized void configure(
        SensorUpdate sample,
        SensorBody body,
        double minimumKm,
        double maximumKm
    ){
        require(sample.name());
        store(sample, body, minimumKm, maximumKm);
    }

    public synchronized void update(SensorUpdate sample) {
        Entry current = require(sample.name());

        // repeated samples can reuse the existing wireframe
        if (current.sample.equals(sample)) return;

        store(sample, current.body, current.minimumKm, current.maximumKm);
    }

    public synchronized void updateFacing(String name, double azimuthDeg, double elevationDeg) {
        SensorUpdate current = require(name).sample;
        SensorUpdate next = new SensorUpdate(
            current.name(),
            current.latitudeDeg(),
            current.longitudeDeg(),
            current.altitudeKm(),
            azimuthDeg,
            elevationDeg
        );

        update(next);
    }

    public synchronized void updatePosition(
        String name,
        double latitudeDeg,
        double longitudeDeg,
        double altitudeKm
    ){
        SensorUpdate current = require(name).sample;
        SensorUpdate next = new SensorUpdate(
            current.name(),
            latitudeDeg,
            longitudeDeg,
            altitudeKm,
            current.azimuthDeg(),
            current.elevationDeg()
        );

        update(next);
    }

    public synchronized boolean remove(String name) {
        String key = SensorUpdate.key(name);
        geometry.remove(key);

        boolean removed = entries.remove(key) != null;
        if (removed) legend = null;

        return removed;
    }

    /** Append body-relative models for callers rendering a host at the origin. */
    public synchronized int appendTo(List<Entity> frame) {
        return appendTo(frame, null);
    }

    /** Resolve the live host on every frame so orbit motion and scene rebuilds preserve placement. */
    public synchronized int appendTo(List<Entity> frame, GlobeScene scene) {
        for (Entry entry : entries.values()) {
            String name = entry.sample.name();
            List<Entity> lines = geometry.computeIfAbsent(name, key -> entry.view.buildEntities());
            if (scene == null) {
                frame.addAll(lines);
                continue;
            }

            Vector3 center = scene.findBody(entry.body.toString()).getFocusPosition();

            // snapshot transforms while sharing immutable line models with the render worker
            for (Entity line : lines) {
                Entity copy = new Entity(name, line.model);
                copy.position.set(center);
                copy.property("Body", entry.body);
                copy.property("Geometry", line.name);
                copy.property("Azimuth (°)", entry.sample.azimuthDeg());
                copy.property("Elevation (°)", entry.sample.elevationDeg());
                copy.property("Range (km)", entry.minimumKm + " – " + entry.maximumKm);
                frame.add(copy);
            }
        }

        return entries.size();
    }

    public synchronized String appendFrame(List<Entity> frame, String fallback) {
        int count = appendTo(frame);

        // retain the standalone overlay when no named sites are active
        if (count == 0) return fallback;
        if (fallback != null)
            return (count + 1) + " sensors  |  Cyan FOV  |  Yellow boresight  |  Violet regard";
        if (legend != null) return legend;

        if (count == 1) {
            legend = entries.values().iterator().next().view.legend();
        }
        else {
            legend = count + " sensors  |  Cyan FOV 30 x 20°  |  Yellow boresight  |  Violet regard 360° / 10–90°";
        }

        return legend;
    }

    //==================
    // Internal Methods
    //==================

    private Entry require(String name) {
        Entry entry = entries.get(SensorUpdate.key(name));

        // a late update must never recreate a removed sensor
        if (entry == null) throw new NoSuchElementException("Unknown sensor " + name);

        return entry;
    }

    private void store(SensorUpdate sample, SensorBody body, double minimumKm, double maximumKm) {
        SensorView view = new SensorView(
            body,
            sample.latitudeDeg(),
            sample.longitudeDeg(),
            sample.altitudeKm(),
            minimumKm,
            maximumKm,
            sample.azimuthDeg(),
            sample.elevationDeg()
        );

        Entry next = new Entry(sample, body, minimumKm, maximumKm, view);
        entries.put(sample.name(), next);
        geometry.remove(sample.name());
        legend = null;
    }

    //=========
    // Getters
    //=========

    public synchronized SensorUpdate get(String name) { return require(name).sample; }
    public synchronized SensorView getView(String name) { return require(name).view; }
    public synchronized Entry getEntry(String name) { return require(name); }
    public synchronized List<String> getNames() { return List.copyOf(entries.keySet()); }

}
