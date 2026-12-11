package com.smartparking.model;

import java.util.List;

public class Car extends Vehicle {

    public Car(String number) {
        super(number);
    }

    public Car(String number, String ownerName) {
        super(number, ownerName);
    }

    @Override
    public VehicleType getType() {
        return VehicleType.CAR;
    }

    @Override
    public List<VehicleType> getCompatibleSlotTypes() {
        return List.of(VehicleType.CAR);
    }

    @Override
    public double getHourlyRate() {
        return 20.0;
    }
}
