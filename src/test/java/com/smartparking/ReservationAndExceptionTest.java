package com.smartparking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.smartparking.exception.DuplicateReservationException;
import com.smartparking.exception.InvalidExitException;
import com.smartparking.exception.InvalidVehicleDetailsException;
import com.smartparking.exception.SlotUnavailableException;
import com.smartparking.exception.UnauthorizedCancellationException;
import com.smartparking.model.Bike;
import com.smartparking.model.Car;
import com.smartparking.model.ElectricVehicle;
import com.smartparking.model.ParkingSlot;
import com.smartparking.model.ParkingTransaction;
import com.smartparking.model.Reservation;
import com.smartparking.model.User;
import com.smartparking.model.VehicleType;
import com.smartparking.service.BillingService;
import com.smartparking.service.NearestSlotPolicy;
import com.smartparking.service.ParkingManager;
import com.smartparking.util.FileLogger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ReservationAndExceptionTest {

    private ParkingManager manager;
    private User asha;
    private User ravi;

    @BeforeEach
    void setUp() {
        manager = new ParkingManager(new NearestSlotPolicy(), new BillingService(), null);
        manager.addSlot(new ParkingSlot("C1", 1, VehicleType.CAR));
        manager.addSlot(new ParkingSlot("C2", 1, VehicleType.CAR));
        manager.addSlot(new ParkingSlot("B1", 1, VehicleType.BIKE));
        asha = new User("Asha");
        ravi = new User("Ravi");
    }

    @Test
    void duplicateReservationForSameVehicleThrows() throws Exception {
        Car car = new Car("TN01AB1001");
        manager.reserveSlot(asha, car, "C1");
        assertThrows(DuplicateReservationException.class, () -> manager.reserveSlot(asha, car, "C2"));
    }

    @Test
    void reservingAnOccupiedSlotThrowsSlotUnavailable() throws Exception {
        manager.enterVehicle(new Car("TN01AB1001"));          // takes C1 (lowest id)
        assertThrows(SlotUnavailableException.class,
                () -> manager.reserveSlot(ravi, new Car("TN01AB1002"), "C1"));
    }

    @Test
    void reservingAnAlreadyReservedSlotThrowsSlotUnavailable() throws Exception {
        manager.reserveSlot(asha, new Car("TN01AB1001"), "C1");
        assertThrows(SlotUnavailableException.class,
                () -> manager.reserveSlot(ravi, new Car("TN01AB1002"), "C1"));
    }

    @Test
    void reservingWrongSlotTypeOrUnknownSlotThrows() {
        assertThrows(SlotUnavailableException.class,
                () -> manager.reserveSlot(asha, new Car("TN01AB1001"), "B1"));
        assertThrows(SlotUnavailableException.class,
                () -> manager.reserveSlot(asha, new Car("TN01AB1001"), "ZZ9"));
    }

    @Test
    void parkOrFailThrowsWhenNoSlotMatches() throws Exception {
        // no electric slot exists in this facility
        assertThrows(SlotUnavailableException.class, () -> manager.parkOrFail(new ElectricVehicle("TN03EV3001")));
        assertTrue(manager.getWaitingVehicles().isEmpty());
    }

    @Test
    void invalidVehicleNumberIsRejected() {
        assertThrows(InvalidVehicleDetailsException.class, () -> manager.enterVehicle(new Car("12-ABC")));
        assertThrows(InvalidVehicleDetailsException.class, () -> manager.enterVehicle(new Car(null)));
        assertThrows(InvalidVehicleDetailsException.class, () -> manager.enterVehicle(null));
    }

    @Test
    void enteringTwiceIsRejected() throws Exception {
        manager.enterVehicle(new Car("TN01AB1001"));
        assertThrows(InvalidVehicleDetailsException.class, () -> manager.enterVehicle(new Car("TN01AB1001")));
    }

    @Test
    void exitOfUnknownVehicleThrowsInvalidExit() {
        assertThrows(InvalidExitException.class, () -> manager.exitVehicle("TN99XX0000"));
    }

    @Test
    void exitBeforeEntryTimeThrowsInvalidExit() throws Exception {
        LocalDateTime entry = LocalDateTime.now();
        manager.enterVehicle(new Car("TN01AB1001"), entry);
        assertThrows(InvalidExitException.class, () -> manager.exitVehicle("TN01AB1001", entry.minusMinutes(5)));
    }

    @Test
    void onlyTheOwnerCanCancelAReservation() throws Exception {
        Reservation r = manager.reserveSlot(asha, new Car("TN01AB1001"), "C1");
        assertThrows(UnauthorizedCancellationException.class,
                () -> manager.cancelReservation(r.getReservationId(), ravi));
        manager.cancelReservation(r.getReservationId(), asha);
        assertEquals(Reservation.Status.CANCELLED, r.getStatus());
        assertTrue(manager.getSlot("C1").isAvailable());
        assertThrows(UnauthorizedCancellationException.class,
                () -> manager.cancelReservation(r.getReservationId(), asha));   // already cancelled
    }

    @Test
    void reservedVehicleReceivesItsReservedSlot() throws Exception {
        Car car = new Car("TN01AB1001");
        manager.reserveSlot(asha, car, "C2");
        Optional<ParkingSlot> slot = manager.enterVehicle(car);
        assertTrue(slot.isPresent());
        assertEquals("C2", slot.get().getSlotId());
    }

    @Test
    void otherVehiclesCannotTakeAReservedSlot() throws Exception {
        manager.reserveSlot(asha, new Car("TN01AB1001"), "C1");
        manager.reserveSlot(asha, new Car("TN01AB1002"), "C2");
        Optional<ParkingSlot> slot = manager.enterVehicle(new Car("TN01AB1003"));
        assertFalse(slot.isPresent());
        assertEquals(1, manager.getWaitingVehicles().size());
    }

    @Test
    void waitingVehicleIsPromotedWhenASlotIsFreed() throws Exception {
        manager.enterVehicle(new Car("TN01AB1001"));
        manager.enterVehicle(new Car("TN01AB1002"));
        assertFalse(manager.enterVehicle(new Car("TN01AB1003")).isPresent());     // queued
        ParkingTransaction t = manager.exitVehicle("TN01AB1001");
        assertNotNull(t);
        assertTrue(manager.getWaitingVehicles().isEmpty());
        assertEquals(2, manager.getActiveVehicleCount());
        assertTrue(manager.getActiveAssignments().containsKey("TN01AB1003"));
    }

    @Test
    void bikePrefersBikeBayThenFallsBackToCarBay() throws Exception {
        assertEquals("B1", manager.enterVehicle(new Bike("TN02CD2001")).get().getSlotId());
        assertEquals("C1", manager.enterVehicle(new Bike("TN02CD2002")).get().getSlotId());
    }

    @Test
    void exitBillsAndRecordsTransaction() throws Exception {
        LocalDateTime entry = LocalDateTime.now();
        manager.enterVehicle(new Car("TN01AB1001"), entry);
        ParkingTransaction t = manager.exitVehicle("TN01AB1001", entry.plusMinutes(130));
        assertEquals(60.0, t.getCharge(), 0.001);
        assertEquals(130, t.getDurationMinutes());
        assertEquals(1, manager.getTransactions().size());
        assertEquals(0, manager.getActiveVehicleCount());
    }

    @Test
    void transactionsAndReservationsArePersistedToFiles() throws IOException, Exception {
        Path dir = Files.createTempDirectory("parking-test");
        FileLogger logger = new FileLogger(dir.toString());
        ParkingManager persisted = new ParkingManager(new NearestSlotPolicy(), new BillingService(), logger);
        persisted.addSlot(new ParkingSlot("C1", 1, VehicleType.CAR));
        persisted.addSlot(new ParkingSlot("C2", 1, VehicleType.CAR));

        persisted.reserveSlot(asha, new Car("TN01AB1002"), "C2");
        LocalDateTime entry = LocalDateTime.now();
        persisted.enterVehicle(new Car("TN01AB1001"), entry);
        persisted.exitVehicle("TN01AB1001", entry.plusMinutes(50));

        List<String> txns = logger.readTransactions();
        List<String> reservations = logger.readReservations();
        assertEquals(1, txns.size());
        assertTrue(txns.get(0).contains("TN01AB1001"));
        assertTrue(txns.get(0).endsWith("20.00"));
        assertEquals(1, reservations.size());
        assertTrue(reservations.get(0).contains("CREATED"));
    }

    @Test
    void streamFilterReportsOnlyAvailableSlotsOfRequestedType() throws Exception {
        manager.enterVehicle(new Car("TN01AB1001"));
        List<ParkingSlot> freeCar = manager.getAvailableSlots(VehicleType.CAR);
        assertEquals(1, freeCar.size());
        assertEquals("C2", freeCar.get(0).getSlotId());
        assertEquals(2, manager.getAvailableSlots().size());
    }
}
