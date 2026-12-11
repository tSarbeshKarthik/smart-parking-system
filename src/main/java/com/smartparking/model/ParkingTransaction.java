package com.smartparking.model;

import java.time.Duration;
import java.time.LocalDateTime;

public class ParkingTransaction {

    private static int counter = 0;

    private final String transactionId;
    private final Vehicle vehicle;
    private final ParkingSlot slot;
    private final LocalDateTime entryTime;
    private LocalDateTime exitTime;
    private double charge;

    public ParkingTransaction(Vehicle vehicle, ParkingSlot slot, LocalDateTime entryTime) {
        this.transactionId = String.format("T%04d", nextId());
        this.vehicle = vehicle;
        this.slot = slot;
        this.entryTime = entryTime;
    }

    private static synchronized int nextId() {
        return ++counter;
    }

    public void complete(LocalDateTime exitTime, double charge) {
        this.exitTime = exitTime;
        this.charge = charge;
    }

    public boolean isCompleted() {
        return exitTime != null;
    }

    public long getDurationMinutes() {
        return exitTime == null ? 0 : Duration.between(entryTime, exitTime).toMinutes();
    }

    public String getTransactionId() {
        return transactionId;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public ParkingSlot getSlot() {
        return slot;
    }

    public LocalDateTime getEntryTime() {
        return entryTime;
    }

    public LocalDateTime getExitTime() {
        return exitTime;
    }

    public double getCharge() {
        return charge;
    }

    /** Pipe-separated line used in transactions.txt. */
    public String toRecord() {
        return String.join("|", transactionId, vehicle.getNumber(), vehicle.getType().name(),
                slot.getSlotId(), entryTime.toString(), String.valueOf(exitTime),
                String.valueOf(getDurationMinutes()), String.format("%.2f", charge));
    }

    @Override
    public String toString() {
        return transactionId + "[" + vehicle.getNumber() + " @ " + slot.getSlotId()
                + ", Rs." + String.format("%.2f", charge) + "]";
    }
}
