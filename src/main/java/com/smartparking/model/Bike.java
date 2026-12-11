package com.smartparking.model;

import java.util.List;

public class Bike extends Vehicle {

    public Bike(String number) {
        super(number);
    }

    public Bike(String number, String ownerName) {
        super(number, ownerName);
    }

    @Override
    public VehicleType getType() {
        return VehicleType.BIKE;
    }

    /** A bike prefers a bike bay but may use a car bay when bike bays are full. */
    @Override
    public List<VehicleType> getCompatibleSlotTypes() {
        return List.of(VehicleType.BIKE, VehicleType.CAR);
    }

    @Override
    public double getHourlyRate() {
        return 10.0;
    }
}
