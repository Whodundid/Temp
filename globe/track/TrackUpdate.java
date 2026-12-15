package controller.globe.track;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import controller.globe.math.Vector3;
import controller.globe.models.PositionCovariance;

/** Complete world-space sample. A null covariance hides the uncertainty surface. */
public record TrackUpdate(
    Long number,
    String name,
    Vector3 position,
    PositionCovariance covariance,
    Map<String, ?> properties
){
    public TrackUpdate {
        if (name != null) name = key(name);

        // at least one stable identifier is required to route subsequent samples
        if (number == null && name == null) throw new IllegalArgumentException("Missing track number or name");

        Objects.requireNonNull(position, "Track position");
        boolean horizontal = Float.isFinite(position.x) && Float.isFinite(position.z);
        if (!horizontal || !Float.isFinite(position.y)) throw new IllegalArgumentException("Nonfinite position");

        position = new Vector3(position.x, position.y, position.z);
        properties = Collections.unmodifiableMap(new LinkedHashMap<>(properties));
    }

    public TrackUpdate(
        long number,
        String name,
        Vector3 position,
        PositionCovariance covariance,
        Map<String, ?> properties
    ){
        this(Long.valueOf(number), name, position, covariance, properties);
    }

    @Override
    public Vector3 position() { return new Vector3(position); }

    static String key(String name) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Blank track name");

        return name.strip();
    }

}
