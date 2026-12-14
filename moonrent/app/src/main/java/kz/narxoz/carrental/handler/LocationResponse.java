package kz.narxoz.carrental.handler;

import java.util.UUID;
import kz.narxoz.carrental.domain.Location;

public record LocationResponse(UUID id, String city, String name, String address, double lat, double lng,
                               int cars) {

    public static LocationResponse from(Location location) {
        return new LocationResponse(location.id(), location.city(), location.name(), location.address(),
                location.lat(), location.lng(), location.cars());
    }
}
