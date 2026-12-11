package com.smartparking.model;

/** Categories of vehicles / parking slots supported by the facility. */
public enum VehicleType {
    CAR("Car"),
    BIKE("Bike"),
    ELECTRIC("Electric Vehicle"),
    HEAVY("Heavy Vehicle");

    private final String label;

    VehicleType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
