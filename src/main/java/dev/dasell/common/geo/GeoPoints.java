package dev.dasell.common.geo;

import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;

/** WGS84(SRID 4326) 좌표. x는 경도, y는 위도다. */
public final class GeoPoints {
    private static final GeometryFactory FACTORY = new GeometryFactory(new PrecisionModel(), 4326);

    private GeoPoints() {
    }

    public static Point of(double lng, double lat) {
        return FACTORY.createPoint(new Coordinate(lng, lat));
    }
}
