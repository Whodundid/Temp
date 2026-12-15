package controller.globe.sensor;

/** Complete site and pointing sample. Longitude is east-positive and azimuth is clockwise from local north. */
public record SensorUpdate(
    String name,
    double latitudeDeg,
    double longitudeDeg,
    double altitudeKm,
    double azimuthDeg,
    double elevationDeg
){
    //==============
    // Constructors
    //==============
    
    public SensorUpdate {
        name = key(name);

        boolean validPosition = Math.abs(latitudeDeg) <= 90 && Double.isFinite(longitudeDeg);
        boolean validHeight = altitudeKm >= 0 && Double.isFinite(altitudeKm);
        boolean validFacing = Double.isFinite(azimuthDeg) && SensorView.validElevation(elevationDeg);

        // reject the entire sample before publishing any of its components
        if (!validPosition || !validHeight || !validFacing) {
            throw new IllegalArgumentException("Invalid sensor position or pointing angles for " + name);
        }

        longitudeDeg = Math.IEEEremainder(longitudeDeg, 360);
        if (longitudeDeg == 180) longitudeDeg = -180;

        azimuthDeg %= 360;
        if (azimuthDeg < 0) azimuthDeg += 360;
    }
    
    //================
    // Static Methods
    //================
    
    static String key(String name) {
        // unnamed samples cannot be routed to a site
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Sensor name required");

        return name.strip();
    }

}
