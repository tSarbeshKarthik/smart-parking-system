package com.smartparking.model;

import java.util.List;

public class ElectricVehicle extends Vehicle {

    private final int batteryPercent;

    public ElectricVehicle(String number) {
        this(number, "Guest", 50);
    }

    public ElectricVehicle(String number, String ownerName) {
        this(number, ownerName, 50);
    }

    public ElectricVehicle(String number, String ownerName, int batteryPercent) {
        super(number, ownerName);
        this.batteryPercent = Math.max(0, Math.min(100, batteryPercent));
    }

    public int getBatteryPercent() {
        return batteryPercent;
    }

    @Override
    public VehicleType getType() {
        return VehicleType.ELECTRIC;
    }

    /** Electric vehicles need a charging bay. */
    @Override
    public List<VehicleType> getCompatibleSlotTypes() {
        return List.of(VehicleType.ELECTRIC);
    }

    @Override
    public double getHourlyRate() {
        return 15.0;
    }
}
