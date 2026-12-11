package com.smartparking.model;

import java.util.List;

/**
 * Abstract base class for every vehicle (Unit I static counter, this, constructors
 * overloading; Unit II abstract class, overriding, polymorphism).
 */
public abstract class Vehicle {

    private static int totalCreated = 0;          // static counter (Unit I)

    private final int sequenceId;
    private final String number;
    private final String ownerName;

    protected Vehicle(String number) {
        this(number, "Guest");                    // constructor chaining with this
    }

    protected Vehicle(String number, String ownerName) {
        this.sequenceId = nextSequence();
        this.number = (number == null) ? null : number.trim().toUpperCase();
        this.ownerName = (ownerName == null || ownerName.isBlank()) ? "Guest" : ownerName.trim();
    }

    private static synchronized int nextSequence() {
        return ++totalCreated;
    }

    public static synchronized int getTotalCreated() {
        return totalCreated;
    }

    public int getSequenceId() {
        return sequenceId;
    }

    public String getNumber() {
        return number;
    }

    public String getOwnerName() {
        return ownerName;
    }

    /** Type of vehicle - implemented by every subclass. */
    public abstract VehicleType getType();

    /** Slot types this vehicle may use, most preferred first. */
    public abstract List<VehicleType> getCompatibleSlotTypes();

    /** Hourly parking rate in rupees. */
    public abstract double getHourlyRate();

    /** One-time fee added to the bill (default none). */
    public double getFlatFee() {
        return 0.0;
    }

    /** Overloaded: can this vehicle use the given slot type? */
    public boolean canPark(VehicleType slotType) {
        return getCompatibleSlotTypes().contains(slotType);
    }

    /** Overloaded: can this vehicle use the given slot? */
    public boolean canPark(ParkingSlot slot) {
        return slot != null && canPark(slot.getSupportedType());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Vehicle)) {
            return false;
        }
        Vehicle other = (Vehicle) o;
        return number != null && number.equals(other.number);
    }

    @Override
    public int hashCode() {
        return number == null ? 0 : number.hashCode();
    }

    @Override
    public String toString() {
        return getType().getLabel() + "[" + number + ", owner=" + ownerName + "]";
    }
}
