package kz.narxoz.carrental.domain;

import java.util.UUID;

public record Location(UUID id, String city, String name, String address, double lat, double lng, int cars) {
}
