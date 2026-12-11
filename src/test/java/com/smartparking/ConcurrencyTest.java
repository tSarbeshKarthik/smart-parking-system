package com.smartparking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.smartparking.model.Car;
import com.smartparking.model.ParkingSlot;
import com.smartparking.model.VehicleType;
import com.smartparking.service.BillingService;
import com.smartparking.service.NearestSlotPolicy;
import com.smartparking.service.ParkingManager;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ConcurrencyTest {

    private static final int SLOTS = 20;
    private static final int VEHICLES = 100;

    private ParkingManager manager;

    @BeforeEach
    void setUp() {
        manager = new ParkingManager(new NearestSlotPolicy(), new BillingService(), null);
        for (int i = 1; i <= SLOTS; i++) {
            manager.addSlot(new ParkingSlot(String.format("C%02d", i), 1, VehicleType.CAR));
        }
    }

    private static String number(int i) {
        return String.format("TN%02dAB%04d", i % 100, 1000 + i);
    }

    private void runTogether(List<Runnable> jobs) throws InterruptedException {
        CountDownLatch ready = new CountDownLatch(jobs.size());
        CountDownLatch go = new CountDownLatch(1);
        List<Thread> threads = new ArrayList<>();
        for (Runnable job : jobs) {
            Thread t = new Thread(() -> {
                ready.countDown();
                try {
                    go.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
                job.run();
            });
            threads.add(t);
            t.start();
        }
        ready.await();
        go.countDown();
        for (Thread t : threads) {
            t.join();
        }
    }

    @Test
    void noSlotIsAssignedTwiceWhenManyThreadsEnterAtOnce() throws InterruptedException {
        AtomicInteger errors = new AtomicInteger();
        List<Runnable> jobs = new ArrayList<>();
        for (int i = 0; i < VEHICLES; i++) {
            final int n = i;
            jobs.add(() -> {
                try {
                    manager.enterVehicle(new Car(number(n)));
                } catch (Exception e) {
                    errors.incrementAndGet();
                }
            });
        }
        runTogether(jobs);

        Map<String, String> assignments = manager.getActiveAssignments();
        Set<String> distinctSlots = new HashSet<>(assignments.values());

        assertEquals(0, errors.get());
        assertEquals(SLOTS, assignments.size());
        assertEquals(SLOTS, distinctSlots.size());          // no duplicate slot assignment
        assertEquals(SLOTS, manager.getActiveVehicleCount());
        assertEquals(VEHICLES - SLOTS, manager.getWaitingVehicles().size());
        assertTrue(manager.getAvailableSlots().isEmpty());
    }

    @Test
    void simultaneousExitsPromoteWaitingVehiclesWithoutConflicts() throws InterruptedException {
        List<Runnable> entries = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            final int n = i;
            entries.add(() -> {
                try {
                    manager.enterVehicle(new Car(number(n)));
                } catch (Exception ignored) {
                    // validated in the other test
                }
            });
        }
        runTogether(entries);
        assertEquals(SLOTS, manager.getActiveVehicleCount());
        assertEquals(20, manager.getWaitingVehicles().size());

        List<String> parked = new ArrayList<>(manager.getActiveAssignments().keySet());
        List<String> leaving = parked.subList(0, 10);
        AtomicInteger failures = new AtomicInteger();
        List<Runnable> exits = new ArrayList<>();
        for (String vehicleNumber : leaving) {
            exits.add(() -> {
                try {
                    LocalDateTime entry = manager.getEntryTime(vehicleNumber).orElseThrow();
                    manager.exitVehicle(vehicleNumber, entry.plusMinutes(30));
                } catch (Exception e) {
                    failures.incrementAndGet();
                }
            });
        }
        runTogether(exits);

        Map<String, String> assignments = manager.getActiveAssignments();
        assertEquals(0, failures.get());
        assertEquals(10, manager.getTransactions().size());
        assertEquals(SLOTS, assignments.size());                                 // 10 promoted from the queue
        assertEquals(SLOTS, new HashSet<>(assignments.values()).size());          // still no duplicates
        assertEquals(10, manager.getWaitingVehicles().size());
    }

    @Test
    void mixedEntriesAndExitsKeepStateConsistent() throws InterruptedException {
        // park 10 cars first
        for (int i = 0; i < 10; i++) {
            try {
                manager.enterVehicle(new Car(number(i)));
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        }
        List<Runnable> jobs = new ArrayList<>();
        for (int i = 10; i < 70; i++) {
            final int n = i;
            jobs.add(() -> {
                try {
                    manager.enterVehicle(new Car(number(n)));
                } catch (Exception ignored) {
                    // not expected
                }
            });
        }
        for (int i = 0; i < 10; i++) {
            final String vehicleNumber = number(i);
            jobs.add(() -> {
                try {
                    manager.exitVehicle(vehicleNumber);
                } catch (Exception ignored) {
                    // not expected
                }
            });
        }
        runTogether(jobs);

        Map<String, String> assignments = manager.getActiveAssignments();
        assertEquals(assignments.size(), new HashSet<>(assignments.values()).size());
        assertEquals(manager.getActiveVehicleCount(), assignments.size());
        assertTrue(assignments.size() <= SLOTS);
        // every vehicle that is in the facility is either parked, queued, or has left: totals add up
        assertEquals(70, assignments.size() + manager.getWaitingVehicles().size() + manager.getTransactions().size());
    }
}
