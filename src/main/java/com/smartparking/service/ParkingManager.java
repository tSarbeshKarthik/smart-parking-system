package com.smartparking.service;

import com.smartparking.exception.DuplicateReservationException;
import com.smartparking.exception.InvalidExitException;
import com.smartparking.exception.InvalidVehicleDetailsException;
import com.smartparking.exception.SlotUnavailableException;
import com.smartparking.exception.UnauthorizedCancellationException;
import com.smartparking.model.ParkingSlot;
import com.smartparking.model.ParkingTransaction;
import com.smartparking.model.Reservation;
import com.smartparking.model.User;
import com.smartparking.model.Vehicle;
import com.smartparking.model.VehicleType;
import com.smartparking.util.FileLogger;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Core coordinator. Every operation that reads or changes slot state runs inside
 * a synchronized block on a single lock so that two threads can never be given the same slot.
 */
public class ParkingManager {

    private static final Pattern VEHICLE_NUMBER = Pattern.compile("^[A-Z]{2}\\d{1,2}[A-Z]{1,3}\\d{4}$");

    private final Object lock = new Object();

    private final Map<String, ParkingSlot> slots = new HashMap<>();
    private final Set<Vehicle> activeVehicles = new HashSet<>();
    private final Queue<Vehicle> waitingQueue = new LinkedList<>();
    private final List<Reservation> reservations = new ArrayList<>();
    private final List<ParkingTransaction> transactions = new ArrayList<>();
    private final Map<String, ParkingTransaction> openTransactions = new HashMap<>();

    private final AllocationPolicy allocationPolicy;
    private final BillingService billingService;
    private final FileLogger fileLogger;               // may be null (no persistence)
    private volatile Consumer<String> eventListener = msg -> { };

    public ParkingManager(AllocationPolicy allocationPolicy, BillingService billingService, FileLogger fileLogger) {
        this.allocationPolicy = allocationPolicy;
        this.billingService = billingService;
        this.fileLogger = fileLogger;
    }

    public void setEventListener(Consumer<String> listener) {
        this.eventListener = listener;
    }

    public void addSlot(ParkingSlot slot) {
        synchronized (lock) {
            if (slots.putIfAbsent(slot.getSlotId(), slot) != null) {
                throw new IllegalArgumentException("Duplicate slot id: " + slot.getSlotId());
            }
        }
    }

    // ------------------------------------------------------------------ entry

    /** Overload: entry at the current time. */
    public Optional<ParkingSlot> enterVehicle(Vehicle vehicle) throws InvalidVehicleDetailsException {
        return enterVehicle(vehicle, LocalDateTime.now());
    }

    /**
     * Assigns a slot, or places the vehicle in the waiting queue when none is free.
     *
     * @return the assigned slot, or empty if the vehicle was queued
     */
    public Optional<ParkingSlot> enterVehicle(Vehicle vehicle, LocalDateTime entryTime)
            throws InvalidVehicleDetailsException {
        validate(vehicle);
        synchronized (lock) {
            return place(vehicle, entryTime, true);
        }
    }

    /** Strict variant: throws instead of queueing when no slot is available. */
    public ParkingSlot parkOrFail(Vehicle vehicle) throws InvalidVehicleDetailsException, SlotUnavailableException {
        validate(vehicle);
        synchronized (lock) {
            Optional<ParkingSlot> slot = place(vehicle, LocalDateTime.now(), false);
            if (slot.isEmpty()) {
                throw new SlotUnavailableException("No available slot for " + vehicle);
            }
            return slot.get();
        }
    }

    /** Called with the lock held. Assigns a slot, or queues the vehicle if allowed. */
    private Optional<ParkingSlot> place(Vehicle vehicle, LocalDateTime entryTime, boolean queueIfFull)
            throws InvalidVehicleDetailsException {
        if (activeVehicles.contains(vehicle) || waitingQueue.contains(vehicle)) {
            throw new InvalidVehicleDetailsException("Vehicle " + vehicle.getNumber() + " is already inside the facility");
        }
        ParkingSlot slot = findReservedSlot(vehicle);
        if (slot == null) {
            slot = allocationPolicy.selectSlot(vehicle, slots.values()).orElse(null);
        }
        if (slot == null) {
            if (queueIfFull) {
                waitingQueue.add(vehicle);
                emit("QUEUED    " + vehicle + " - no suitable slot free (queue size " + waitingQueue.size() + ")");
            }
            return Optional.empty();
        }
        assign(vehicle, slot, entryTime);
        emit("ENTERED   " + vehicle + " -> " + slot);
        return Optional.of(slot);
    }

    // ------------------------------------------------------------------- exit

    public ParkingTransaction exitVehicle(String vehicleNumber) throws InvalidExitException {
        return exitVehicle(vehicleNumber, LocalDateTime.now());
    }

    public ParkingTransaction exitVehicle(String vehicleNumber, LocalDateTime exitTime) throws InvalidExitException {
        String key = vehicleNumber == null ? "" : vehicleNumber.trim().toUpperCase();
        synchronized (lock) {
            ParkingTransaction txn = openTransactions.get(key);
            if (txn == null) {
                throw new InvalidExitException("Vehicle " + key + " is not parked in the facility");
            }
            if (exitTime.isBefore(txn.getEntryTime())) {
                throw new InvalidExitException("Exit time is before entry time for " + key);
            }
            double charge = billingService.charge(txn.getVehicle(), txn.getEntryTime(), exitTime);
            txn.complete(exitTime, charge);
            openTransactions.remove(key);
            activeVehicles.remove(txn.getVehicle());
            txn.getSlot().release();
            transactions.add(txn);
            persist(txn);
            emit("EXITED    " + txn.getVehicle() + " from " + txn.getSlot().getSlotId()
                    + " after " + txn.getDurationMinutes() + " min, charge Rs." + String.format("%.2f", charge));
            promoteWaitingVehicles(exitTime);
            return txn;
        }
    }

    /** Called with the lock held: gives freed slots to waiting vehicles in FIFO order. */
    private void promoteWaitingVehicles(LocalDateTime when) {
        Iterator<Vehicle> it = waitingQueue.iterator();
        while (it.hasNext()) {
            Vehicle waiting = it.next();
            Optional<ParkingSlot> slot = allocationPolicy.selectSlot(waiting, slots.values());
            if (slot.isPresent()) {
                it.remove();
                assign(waiting, slot.get(), when);
                emit("PROMOTED  " + waiting + " from waiting queue -> " + slot.get());
            }
        }
    }

    // ----------------------------------------------------------- reservations

    public Reservation reserveSlot(User user, Vehicle vehicle, String slotId)
            throws InvalidVehicleDetailsException, SlotUnavailableException, DuplicateReservationException {
        validate(vehicle);
        synchronized (lock) {
            for (Reservation r : reservations) {
                if (r.isActive() && r.getVehicle().equals(vehicle)) {
                    throw new DuplicateReservationException("Vehicle " + vehicle.getNumber()
                            + " already holds reservation " + r.getReservationId());
                }
            }
            ParkingSlot slot = slots.get(slotId);
            if (slot == null) {
                throw new SlotUnavailableException("Unknown slot " + slotId);
            }
            if (!slot.isAvailable()) {
                throw new SlotUnavailableException("Slot " + slotId + " is not available");
            }
            if (!vehicle.canPark(slot)) {
                throw new SlotUnavailableException("Slot " + slotId + " does not support " + vehicle.getType().getLabel());
            }
            slot.reserveFor(vehicle.getNumber());
            Reservation reservation = new Reservation(user, vehicle, slot);
            reservations.add(reservation);
            persist(reservation, "CREATED");
            emit("RESERVED  " + reservation + " for " + user);
            return reservation;
        }
    }

    public void cancelReservation(String reservationId, User requester) throws UnauthorizedCancellationException {
        synchronized (lock) {
            Reservation target = reservations.stream()
                    .filter(r -> r.getReservationId().equals(reservationId) && r.isActive())
                    .findFirst()
                    .orElseThrow(() -> new UnauthorizedCancellationException("No active reservation " + reservationId));
            if (!target.getUser().getUserId().equals(requester.getUserId())) {
                throw new UnauthorizedCancellationException(requester + " cannot cancel reservation owned by " + target.getUser());
            }
            target.setStatus(Reservation.Status.CANCELLED);
            target.getSlot().clearReservation();
            persist(target, "CANCELLED");
            emit("CANCELLED " + target);
            promoteWaitingVehicles(LocalDateTime.now());
        }
    }

    // ---------------------------------------------------------------- queries

    /** Stream + lambda filter of free slots, ordered by level and id (Unit V). */
    public List<ParkingSlot> getAvailableSlots() {
        synchronized (lock) {
            return slots.values().stream()
                    .filter(ParkingSlot::isAvailable)
                    .sorted()
                    .collect(Collectors.toList());
        }
    }

    public List<ParkingSlot> getAvailableSlots(VehicleType type) {
        synchronized (lock) {
            return slots.values().stream()
                    .filter(s -> s.isAvailable() && s.getSupportedType() == type)
                    .sorted()
                    .collect(Collectors.toList());
        }
    }

    public Map<VehicleType, Long> availableCountByType() {
        synchronized (lock) {
            Map<VehicleType, Long> counts = new EnumMap<>(VehicleType.class);
            for (VehicleType t : VehicleType.values()) {
                counts.put(t, 0L);
            }
            slots.values().stream().filter(ParkingSlot::isAvailable)
                    .forEach(s -> counts.merge(s.getSupportedType(), 1L, Long::sum));
            return counts;
        }
    }

    public Map<VehicleType, Double> revenueByType() {
        synchronized (lock) {
            Map<VehicleType, Double> revenue = new EnumMap<>(VehicleType.class);
            transactions.forEach(t -> revenue.merge(t.getVehicle().getType(), t.getCharge(), Double::sum));
            return revenue;
        }
    }

    public List<ParkingTransaction> getTransactionsSortedByCharge() {
        synchronized (lock) {
            return transactions.stream()
                    .sorted(Comparator.comparingDouble(ParkingTransaction::getCharge).reversed())
                    .collect(Collectors.toList());
        }
    }

    public List<ParkingTransaction> getTransactions() {
        synchronized (lock) {
            return new ArrayList<>(transactions);
        }
    }

    public List<Vehicle> getWaitingVehicles() {
        synchronized (lock) {
            return new ArrayList<>(waitingQueue);
        }
    }

    /** Snapshot of vehicle number -> slot id for every parked vehicle. */
    public Map<String, String> getActiveAssignments() {
        synchronized (lock) {
            Map<String, String> result = new HashMap<>();
            openTransactions.forEach((number, txn) -> result.put(number, txn.getSlot().getSlotId()));
            return result;
        }
    }

    public Optional<LocalDateTime> getEntryTime(String vehicleNumber) {
        synchronized (lock) {
            ParkingTransaction txn = openTransactions.get(vehicleNumber);
            return txn == null ? Optional.empty() : Optional.of(txn.getEntryTime());
        }
    }

    public int getActiveVehicleCount() {
        synchronized (lock) {
            return activeVehicles.size();
        }
    }

    public int getTotalSlotCount() {
        synchronized (lock) {
            return slots.size();
        }
    }

    public ParkingSlot getSlot(String slotId) {
        synchronized (lock) {
            return slots.get(slotId);
        }
    }

    public List<Reservation> getReservations() {
        synchronized (lock) {
            return new ArrayList<>(reservations);
        }
    }

    // ---------------------------------------------------------------- helpers

    private void validate(Vehicle vehicle) throws InvalidVehicleDetailsException {
        if (vehicle == null) {
            throw new InvalidVehicleDetailsException("Vehicle details are missing");
        }
        String number = vehicle.getNumber();
        if (number == null || !VEHICLE_NUMBER.matcher(number).matches()) {
            throw new InvalidVehicleDetailsException("Invalid vehicle number: " + number);
        }
    }

    private ParkingSlot findReservedSlot(Vehicle vehicle) {
        for (Reservation r : reservations) {
            if (r.isActive() && r.getVehicle().equals(vehicle)) {
                r.setStatus(Reservation.Status.FULFILLED);
                persist(r, "FULFILLED");
                return r.getSlot();
            }
        }
        return null;
    }

    private void assign(Vehicle vehicle, ParkingSlot slot, LocalDateTime time) {
        slot.occupy(vehicle);
        activeVehicles.add(vehicle);
        openTransactions.put(vehicle.getNumber(), new ParkingTransaction(vehicle, slot, time));
    }

    private void persist(ParkingTransaction txn) {
        if (fileLogger == null) {
            return;
        }
        try {
            fileLogger.logTransaction(txn);
        } catch (IOException e) {
            emit("WARNING   could not save transaction " + txn.getTransactionId() + ": " + e.getMessage());
        }
    }

    private void persist(Reservation reservation, String action) {
        if (fileLogger == null) {
            return;
        }
        try {
            fileLogger.logReservation(reservation, action);
        } catch (IOException e) {
            emit("WARNING   could not save reservation " + reservation.getReservationId() + ": " + e.getMessage());
        }
    }

    private void emit(String message) {
        eventListener.accept(message);
    }
}
