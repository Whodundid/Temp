package controller.globe.track;

import java.awt.Color;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;

import controller.globe.Entity;
import controller.globe.math.Vector3;
import controller.globe.models.Model;
import controller.globe.models.Particles;
import controller.globe.models.PositionCovariance;

/** Thread-safe latest track samples. Each identifier points to one shared track. */
public final class TrackRegistry {

    //===============
    // Static Fields
    //===============

    private static final Color SHELL_COLOR = new Color(45, 200, 245, 85);

    //==============================
    // Static Classes/Enums/Records
    //==============================

    private static final class Track {

        //========
        // Fields
        //========

        private TrackUpdate sample;
        private Model geometry;

        //==============
        // Constructors
        //==============

        private Track(TrackUpdate sample) { this.sample = sample; }

        //==================
        // Internal Methods
        //==================

        private void replace(Vector3 position, PositionCovariance covariance, Map<String, ?> properties) {
            TrackUpdate next = new TrackUpdate(sample.number(), sample.name(), position, covariance, properties);

            // position and metadata changes can reuse the same local wireframe and marker
            if (sample.covariance() != covariance) geometry = null;
            sample = next;
        }

        private void move(Vector3 position) {
            replace(position, sample.covariance(), sample.properties());
        }

        private void setMatrix(double[][] matrix) {
            PositionCovariance covariance = (matrix == null) ? null : new PositionCovariance(matrix);
            replace(sample.position(), covariance, sample.properties());
        }

        private void merge(Map<String, ?> changes) {
            Map<String, Object> merged = new LinkedHashMap<>(sample.properties());
            merged.putAll(changes);
            replace(sample.position(), sample.covariance(), merged);
        }

        private Entity snapshot() {
            if (geometry == null) {
                geometry = Particles.dot(Particles.Shape.DIAMOND, 13, Color.ORANGE);
                if (sample.covariance() != null) {
                    Model shell = sample.covariance().ellipsoid(2, SHELL_COLOR);
                    geometry.childModels.add(shell);
                }
            }

            String title = (sample.number() == null) ? sample.name() : "Track " + sample.number();
            if (sample.number() != null && sample.name() != null) title += " · " + sample.name();

            Entity entity = new Entity(title, geometry);
            entity.position.set(sample.position());
            entity.properties.putAll(sample.properties());
            return entity;
        }

    }

    //========
    // Fields
    //========

    private final Set<Track> tracks = new LinkedHashSet<>();
    private final Map<Long, Track> numbers = new HashMap<>();
    private final Map<String, Track> names = new HashMap<>();

    //=========
    // Methods
    //=========

    public void add(long number, Vector3 position) { add(number, null, position); }
    public void add(String name, Vector3 position) { add(new TrackUpdate(null, name, position, null, Map.of())); }
    public void add(long number, String name, Vector3 position) { add(new TrackUpdate(number, name, position, null, Map.of())); }
    public synchronized void add(TrackUpdate sample) {
        Long number = sample.number();
        String name = sample.name();

        // validate both aliases before publishing either one
        if (numbers.containsKey(number)) throw new IllegalArgumentException("Duplicate track number " + number);
        if (names.containsKey(name)) throw new IllegalArgumentException("Duplicate track name " + name);

        Track track = new Track(sample);
        tracks.add(track);
        if (number != null) numbers.put(number, track);
        if (name != null) names.put(name, track);
    }

    /** Replace pose, covariance and the complete property map while retaining registered identifiers. */
    public synchronized void update(TrackUpdate sample) {
        Long number = sample.number();
        String name = sample.name();
        Track track = (number == null) ? require(name) : require(number);

        // an inconsistent pair would otherwise silently update the wrong track
        if (name != null && !name.equals(track.sample.name())) {
            throw new IllegalArgumentException("Track number and name do not match");
        }

        track.replace(sample.position(), sample.covariance(), sample.properties());
    }

    public synchronized void updatePosition(long number, Vector3 position) { require(number).move(position); }
    public synchronized void updatePosition(String name, Vector3 position) { require(name).move(position); }

    public synchronized void updateCovariance(long number, double[][] matrix) { require(number).setMatrix(matrix); }
    public synchronized void updateCovariance(String name, double[][] matrix) { require(name).setMatrix(matrix); }

    public synchronized void updateProperties(long number, Map<String, ?> changes) { require(number).merge(changes); }
    public synchronized void updateProperties(String name, Map<String, ?> changes) { require(name).merge(changes); }

    public synchronized boolean remove(long number) { return discard(numbers.get(number)); }
    public synchronized boolean remove(String name) { return discard(names.get(TrackUpdate.key(name))); }

    /** Append independent transforms and property maps while sharing read-only geometry across frames. */
    public synchronized int appendTo(List<Entity> frame) {
        for (Track track : tracks) frame.add(track.snapshot());
        return tracks.size();
    }

    //==================
    // Internal Methods
    //==================

    private Track require(long number) {
        Track track = numbers.get(number);
        if (track == null) throw new NoSuchElementException("Unknown track number " + number);
        return track;
    }

    private Track require(String name) {
        Track track = names.get(TrackUpdate.key(name));
        if (track == null) throw new NoSuchElementException("Unknown track name " + name);
        return track;
    }

    private boolean discard(Track track) {
        if (track == null) return false;

        names.remove(track.sample.name());
        numbers.remove(track.sample.number());
        return tracks.remove(track);
    }

    //=========
    // Getters
    //=========

    public synchronized TrackUpdate get(long number) { return require(number).sample; }
    public synchronized TrackUpdate get(String name) { return require(name).sample; }
    public synchronized List<TrackUpdate> getTracks() { return tracks.stream().map(track -> track.sample).toList(); }

}
