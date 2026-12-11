package com.smartparking.model;

/** A single parking bay (Unit I: encapsulation, access modifiers). */
public class ParkingSlot implements Comparable<ParkingSlot> {

    private final String slotId;
    private final int level;
    private final VehicleType supportedType;
    private Vehicle currentVehicle;
    private String reservedFor;      // vehicle number holding a reservation, or null

    public ParkingSlot(String slotId, int level, VehicleType supportedType) {
        this.slotId = slotId;
        this.level = level;
        this.supportedType = supportedType;
    }

    public String getSlotId() {
        return slotId;
    }

    public int getLevel() {
        return level;
    }

    public VehicleType getSupportedType() {
        return supportedType;
    }

    public synchronized Vehicle getCurrentVehicle() {
        return currentVehicle;
    }

    public synchronized String getReservedFor() {
        return reservedFor;
    }

    public synchronized boolean isOccupied() {
        return currentVehicle != null;
    }

    /** Free, and not held by a reservation. */
    public synchronized boolean isAvailable() {
        return currentVehicle == null && reservedFor == null;
    }

    public synchronized void occupy(Vehicle vehicle) {
        if (currentVehicle != null) {
            throw new IllegalStateException("Slot " + slotId + " already occupied by " + currentVehicle);
        }
        this.currentVehicle = vehicle;
        this.reservedFor = null;
    }

    public synchronized void release() {
        this.currentVehicle = null;
    }

    public synchronized void reserveFor(String vehicleNumber) {
        this.reservedFor = vehicleNumber;
    }

    public synchronized void clearReservation() {
        this.reservedFor = null;
    }

    @Override
    public int compareTo(ParkingSlot other) {
        int byLevel = Integer.compare(level, other.level);
        return byLevel != 0 ? byLevel : slotId.compareTo(other.slotId);
    }

    @Override
    public String toString() {
        return slotId + "(" + supportedType + ", L" + level + ")";
    }
}
