package com.smartparking.model;

import java.util.List;

public class HeavyVehicle extends Vehicle {

    private final int axles;

    public HeavyVehicle(String number) {
        this(number, "Guest", 2);
    }

    public HeavyVehicle(String number, String ownerName) {
        this(number, ownerName, 2);
    }

    public HeavyVehicle(String number, String ownerName, int axles) {
        super(number, ownerName);
        this.axles = Math.max(2, axles);
    }

    public int getAxles() {
        return axles;
    }

    @Override
    public VehicleType getType() {
        return VehicleType.HEAVY;
    }

    @Override
    public List<VehicleType> getCompatibleSlotTypes() {
        return List.of(VehicleType.HEAVY);
    }

    @Override
    public double getHourlyRate() {
        return 50.0;
    }

    /** Rs.30 handling fee plus Rs.10 for every axle beyond two. */
    @Override
    public double getFlatFee() {
        return 30.0 + 10.0 * (axles - 2);
    }
}
