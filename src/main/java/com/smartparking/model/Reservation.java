package com.smartparking.model;

import java.time.LocalDateTime;

public class Reservation {

    public enum Status { ACTIVE, CANCELLED, FULFILLED }

    private static int counter = 0;

    private final String reservationId;
    private final User user;
    private final Vehicle vehicle;
    private final ParkingSlot slot;
    private final LocalDateTime createdAt;
    private Status status;

    public Reservation(User user, Vehicle vehicle, ParkingSlot slot) {
        this.reservationId = String.format("R%03d", nextId());
        this.user = user;
        this.vehicle = vehicle;
        this.slot = slot;
        this.createdAt = LocalDateTime.now();
        this.status = Status.ACTIVE;
    }

    private static synchronized int nextId() {
        return ++counter;
    }

    public String getReservationId() {
        return reservationId;
    }

    public User getUser() {
        return user;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public ParkingSlot getSlot() {
        return slot;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public boolean isActive() {
        return status == Status.ACTIVE;
    }

    public String toCsv(String action) {
        return String.join(",", reservationId, user.getUserId(), vehicle.getNumber(),
                slot.getSlotId(), action, createdAt.toString());
    }

    @Override
    public String toString() {
        return reservationId + "[" + vehicle.getNumber() + " -> " + slot.getSlotId() + ", " + status + "]";
    }
}
