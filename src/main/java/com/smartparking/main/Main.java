package com.smartparking.main;

import com.smartparking.exception.DuplicateReservationException;
import com.smartparking.exception.InvalidExitException;
import com.smartparking.exception.InvalidVehicleDetailsException;
import com.smartparking.exception.ParkingException;
import com.smartparking.exception.SlotUnavailableException;
import com.smartparking.exception.UnauthorizedCancellationException;
import com.smartparking.model.Bike;
import com.smartparking.model.Car;
import com.smartparking.model.ElectricVehicle;
import com.smartparking.model.HeavyVehicle;
import com.smartparking.model.ParkingSlot;
import com.smartparking.model.ParkingTransaction;
import com.smartparking.model.Reservation;
import com.smartparking.model.User;
import com.smartparking.model.Vehicle;
import com.smartparking.model.VehicleType;
import com.smartparking.service.BillingService;
import com.smartparking.service.NearestSlotPolicy;
import com.smartparking.service.ParkingManager;
import com.smartparking.util.ConsolePrinter;
import com.smartparking.util.FileLogger;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Scanner;
import java.util.stream.Collectors;

/**
 * Console entry point. Runs a multithreaded simulation of simultaneous entries and exits,
 * waiting-queue promotion, reservations, exception handling, file persistence,
 * and an interactive console mode.
 *
 * Students: Sanjiv J (3122255001166), Sarbesh Karthik T (3122255001169).
 */
public class Main {

    /** Entry task executed by its own thread (Runnable implementation). */
    static class EntryTask implements Runnable {
        private final ParkingManager manager;
        private final Vehicle vehicle;

        EntryTask(ParkingManager manager, Vehicle vehicle) {
            this.manager = manager;
            this.vehicle = vehicle;
        }

        @Override
        public void run() {
            try {
                manager.enterVehicle(vehicle);
            } catch (InvalidVehicleDetailsException e) {
                ConsolePrinter.println("REJECTED  " + e.getMessage());
            }
        }
    }

    public static void main(String[] args) throws Exception {
        FileLogger logger = new FileLogger("data");
        logger.reset();

        ParkingManager manager = new ParkingManager(new NearestSlotPolicy(), new BillingService(), logger);
        manager.setEventListener(msg -> ConsolePrinter.println("  [" + Thread.currentThread().getName() + "] " + msg));
        buildFacility(manager);

        ConsolePrinter.banner("SMART PARKING & VEHICLE ALLOCATION MANAGEMENT SYSTEM");
        ConsolePrinter.println("  Sanjiv J (3122255001166)  |  Sarbesh Karthik T (3122255001169)");
        printAvailability(manager, "Initial availability");

        // ---------------- Phase 1: simultaneous entries ----------------
        ConsolePrinter.banner("PHASE 1: 14 vehicles arrive simultaneously (one thread each)");
        List<Vehicle> arrivals = createArrivals();
        List<Thread> threads = new ArrayList<>();
        for (Vehicle v : arrivals) {
            threads.add(new Thread(new EntryTask(manager, v), "Entry-" + v.getNumber()));
        }
        threads.forEach(Thread::start);
        for (Thread t : threads) {
            t.join();
        }
        printState(manager);

        // ---------------- Phase 2: simultaneous exits ----------------
        ConsolePrinter.banner("PHASE 2: five parked vehicles leave simultaneously; queue is promoted");
        List<String> parked = manager.getActiveAssignments().keySet().stream()
                .sorted().collect(Collectors.toList());
        List<String> leaving = new ArrayList<>();
        for (String prefix : new String[]{"TN01", "TN02", "TN03", "TN04", "TN01"}) {   // car, bike, EV, heavy, car
            parked.stream()
                    .filter(n -> n.startsWith(prefix) && !leaving.contains(n))
                    .findFirst()
                    .ifPresent(leaving::add);
        }
        long[] minutes = {45, 25, 190, 130, 600};
        List<Thread> exits = new ArrayList<>();
        List<ParkingTransaction> receipts = java.util.Collections.synchronizedList(new ArrayList<>());
        for (int i = 0; i < leaving.size(); i++) {
            final String number = leaving.get(i);
            final long stay = minutes[i];
            Runnable exitTask = () -> {                       // lambda as Runnable
                try {
                    LocalDateTime entry = manager.getEntryTime(number).orElseThrow();
                    receipts.add(manager.exitVehicle(number, entry.plusMinutes(stay)));
                } catch (InvalidExitException e) {
                    ConsolePrinter.println("EXIT FAILED " + e.getMessage());
                }
            };
            exits.add(new Thread(exitTask, "Exit-" + number));
        }
        exits.forEach(Thread::start);
        for (Thread t : exits) {
            t.join();
        }
        receipts.stream()
                .sorted((a, b) -> a.getTransactionId().compareTo(b.getTransactionId()))
                .forEach(r -> ConsolePrinter.println(ConsolePrinter.receipt(r)));
        printState(manager);

        // ---------------- Phase 3: reservations and exceptions ----------------
        ConsolePrinter.banner("PHASE 3: reservations and custom exception handling");
        demonstrateExceptions(manager);

        // ---------------- Phase 4: reports, streams, files ----------------
        ConsolePrinter.banner("PHASE 4: reports (streams / lambdas) and file persistence");
        printReport(manager);
        printFiles(logger);

        // ---------------- Phase 5: Interactive Console Mode ----------------
        runInteractiveMode(manager);
    }

    private static void runInteractiveMode(ParkingManager manager) {
        System.out.println("\n======================================================================");
        System.out.println("  INTERACTIVE CONSOLE MODE");
        System.out.println("======================================================================");

        Scanner scanner = new Scanner(System.in);
        while (true) {
            System.out.println("\nSelect Option: 1. Park Vehicle | 2. Exit Vehicle | 3. View Slots | 4. Exit Program");
            System.out.print("Choice: ");
            String choice = scanner.nextLine().trim();

            if ("1".equals(choice)) {
                System.out.print("Enter Vehicle Number (e.g., TN01AB1234): ");
                String regNo = scanner.nextLine().trim();
                System.out.print("Enter Owner Name: ");
                String owner = scanner.nextLine().trim();
                System.out.print("Select Type (1. CAR | 2. BIKE | 3. ELECTRIC | 4. HEAVY): ");
                String typeChoice = scanner.nextLine().trim();

                try {
                    Vehicle v = switch (typeChoice) {
                        case "1" -> new Car(regNo, owner);
                        case "2" -> new Bike(regNo, owner);
                        case "3" -> new ElectricVehicle(regNo, owner, 80);
                        case "4" -> new HeavyVehicle(regNo, owner, 2);
                        default -> throw new InvalidVehicleDetailsException("Invalid vehicle type selection.");
                    };
                    Optional<ParkingSlot> slot = manager.enterVehicle(v);
                    if (slot.isPresent()) {
                        System.out.println("SUCCESS: Vehicle parked in slot " + slot.get().getSlotId());
                    } else {
                        System.out.println("FULL: Facility full. Vehicle added to waiting queue.");
                    }
                } catch (Exception e) {
                    System.out.println("ERROR: " + e.getMessage());
                }
            } else if ("2".equals(choice)) {
                System.out.print("Enter Vehicle Number to Exit: ");
                String regNo = scanner.nextLine().trim();
                try {
                    LocalDateTime exitTime = LocalDateTime.now();
Optional<LocalDateTime> entryOpt = manager.getEntryTime(regNo);
if (entryOpt.isPresent() && exitTime.isBefore(entryOpt.get())) {
    exitTime = entryOpt.get().plusMinutes(1); // ensure exit is after entry
}
ParkingTransaction tx = manager.exitVehicle(regNo, exitTime);
                    System.out.println(ConsolePrinter.receipt(tx));
                } catch (Exception e) {
                    System.out.println("ERROR: " + e.getMessage());
                }
            } else if ("3".equals(choice)) {
                printState(manager);
            } else if ("4".equals(choice)) {
                System.out.println("Exiting Interactive Mode. Program ended.");
                break;
            } else {
                System.out.println("Invalid choice. Try again.");
            }
        }
    }

    private static void buildFacility(ParkingManager manager) {
        for (int i = 1; i <= 3; i++) {
            manager.addSlot(new ParkingSlot(String.format("L1-C%02d", i), 1, VehicleType.CAR));
        }
        for (int i = 1; i <= 2; i++) {
            manager.addSlot(new ParkingSlot(String.format("L1-B%02d", i), 1, VehicleType.BIKE));
        }
        for (int i = 1; i <= 2; i++) {
            manager.addSlot(new ParkingSlot(String.format("L2-C%02d", i), 2, VehicleType.CAR));
        }
        manager.addSlot(new ParkingSlot("L2-E01", 2, VehicleType.ELECTRIC));
        manager.addSlot(new ParkingSlot("L2-H01", 2, VehicleType.HEAVY));
    }

    private static List<Vehicle> createArrivals() {
        List<Vehicle> list = new ArrayList<>();
        String[] carOwners = {"Arun", "Bala", "Chitra", "Deepa", "Elan", "Farah"};
        for (int i = 0; i < carOwners.length; i++) {
            list.add(new Car("TN01AB" + (1001 + i), carOwners[i]));
        }
        list.add(new Bike("TN02CD2001", "Gokul"));
        list.add(new Bike("TN02CD2002", "Hema"));
        list.add(new Bike("TN02CD2003", "Imran"));
        list.add(new ElectricVehicle("TN03EV3001", "Jaya", 35));
        list.add(new ElectricVehicle("TN03EV3002", "Karthik", 80));
        list.add(new HeavyVehicle("TN04HV4001", "Lorry Co.", 3));
        list.add(new HeavyVehicle("TN04HV4002", "Mani Transports"));
        list.add(new Car("BAD-NUMBER", "Invalid Owner"));
        return list;
    }

    private static void demonstrateExceptions(ParkingManager manager) {
        User asha = new User("Asha", "98400-00001");
        User ravi = new User("Ravi", "98400-00002");

        List<ParkingSlot> freeCarSlots = manager.getAvailableSlots(VehicleType.CAR);
        String freeSlot = freeCarSlots.isEmpty() ? "L1-C01" : freeCarSlots.get(0).getSlotId();
        Vehicle vip = new Car("TN09ZZ9999", "Asha");
        String occupiedSlot = manager.getActiveAssignments().values().stream().sorted().findFirst().orElse("L1-C01");

        Reservation reservation = null;
        try {
            reservation = manager.reserveSlot(asha, vip, freeSlot);
            ConsolePrinter.println("  Reservation created: " + reservation);
        } catch (ParkingException e) {
            ConsolePrinter.println("  Reservation failed: " + e.getMessage());
        }

        try {
            manager.reserveSlot(asha, vip, freeSlot);
        } catch (DuplicateReservationException e) {
            ConsolePrinter.println("  DuplicateReservationException   -> " + e.getMessage());
        } catch (ParkingException e) {
            ConsolePrinter.println("  Unexpected: " + e.getMessage());
        }

        try {
            manager.reserveSlot(ravi, new Car("TN09YY8888", "Ravi"), occupiedSlot);
        } catch (SlotUnavailableException e) {
            ConsolePrinter.println("  SlotUnavailableException        -> " + e.getMessage());
        } catch (ParkingException e) {
            ConsolePrinter.println("  Unexpected: " + e.getMessage());
        }

        try {
            manager.enterVehicle(new Car("12-ABC", "Nobody"));
        } catch (InvalidVehicleDetailsException e) {
            ConsolePrinter.println("  InvalidVehicleDetailsException  -> " + e.getMessage());
        }

        try {
            manager.exitVehicle("TN99XX0000");
        } catch (InvalidExitException e) {
            ConsolePrinter.println("  InvalidExitException            -> " + e.getMessage());
        }

        if (reservation != null) {
            try {
                manager.cancelReservation(reservation.getReservationId(), ravi);
            } catch (UnauthorizedCancellationException e) {
                ConsolePrinter.println("  UnauthorizedCancellationException -> " + e.getMessage());
            }
            try {
                manager.cancelReservation(reservation.getReservationId(), asha);
                ConsolePrinter.println("  Reservation cancelled by its owner: " + reservation);
            } catch (UnauthorizedCancellationException e) {
                ConsolePrinter.println("  Unexpected: " + e.getMessage());
            }
        }
    }

    private static void printAvailability(ParkingManager manager, String title) {
        Map<VehicleType, Long> counts = manager.availableCountByType();
        ConsolePrinter.println("  " + title + ": " + counts);
    }

    private static void printState(ParkingManager manager) {
        ConsolePrinter.println("\n  --- Facility state ---");
        ConsolePrinter.println("  Parked vehicles : " + manager.getActiveVehicleCount() + " / " + manager.getTotalSlotCount() + " slots");
        Map<String, String> assignments = manager.getActiveAssignments();
        assignments.entrySet().stream()
                .sorted(Map.Entry.comparingByValue())
                .forEach(e -> ConsolePrinter.println(String.format("    %-8s <- %s", e.getValue(), e.getKey())));
        List<Vehicle> waiting = manager.getWaitingVehicles();
        ConsolePrinter.println("  Waiting queue   : " + waiting.size() + " "
                + waiting.stream().map(Vehicle::getNumber).collect(Collectors.toList()));
        ConsolePrinter.println("  Free slots      : " + manager.getAvailableSlots());
    }

    private static void printReport(ParkingManager manager) {
        List<ParkingTransaction> byCharge = manager.getTransactionsSortedByCharge();
        ConsolePrinter.println("  Completed transactions (highest charge first):");
        byCharge.forEach(t -> ConsolePrinter.println(String.format("    %-6s %-11s %-7s %4d min  Rs.%8.2f",
                t.getTransactionId(), t.getVehicle().getNumber(), t.getSlot().getSlotId(),
                t.getDurationMinutes(), t.getCharge())));

        ConsolePrinter.println("  Revenue by vehicle type: " + manager.revenueByType());
        BillingService billing = new BillingService();
        ParkingTransaction[] all = byCharge.toArray(new ParkingTransaction[0]);
        ConsolePrinter.println(String.format("  Total revenue (var-args): Rs.%.2f", billing.totalRevenue(all)));

        List<String> longStays = byCharge.stream()
                .filter(t -> t.getDurationMinutes() > 120)
                .map(t -> t.getVehicle().getNumber())
                .collect(Collectors.toList());
        ConsolePrinter.println("  Stays longer than 2 hours: " + longStays);
        ConsolePrinter.println("  Available slots now (stream): " + manager.getAvailableSlots());
    }

    private static void printFiles(FileLogger logger) {
        try {
            List<String> txns = logger.readTransactions();
            List<String> res = logger.readReservations();
            ConsolePrinter.println("\n  data/transactions.txt (" + txns.size() + " records):");
            txns.forEach(l -> ConsolePrinter.println("    " + l));
            ConsolePrinter.println("  data/reservations.csv (" + res.size() + " records):");
            res.forEach(l -> ConsolePrinter.println("    " + l));
        } catch (IOException e) {
            ConsolePrinter.println("  Could not read data files: " + e.getMessage());
        }
        ConsolePrinter.println("\n  Simulation complete.");
    }
}