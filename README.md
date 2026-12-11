# Smart Parking & Vehicle Allocation Management System

Java mini project by **Sanjiv J and **Sarbesh Karthik T.

A console application that allocates parking slots by vehicle type, queues vehicles when the facility is
full, bills on exit, supports reservations, saves records to files, and stays correct when many threads
enter and leave at the same time.

## Key Architecture & Features

- **Optimal Slot Allocation:** Uses `PriorityQueue` and `HashMap` structures via `NearestSlotPolicy` for fast lookups and nearest-slot assignment.
- **Thread-Safe Concurrency:** Implements `synchronized` critical sections in `ParkingManager` to prevent race conditions during simultaneous multi-threaded vehicle entries and exits.
- **Extensible OOP Design:** Separates domain models, custom exception hierarchies (`ParkingException` + 5 subclasses), allocation/billing policies, and file logging utilities.
- **Automated Test Suite:** Verified with 28 JUnit 5 unit and concurrency tests.

## Requirements

- JDK 17 or newer
- Maven 3.8+ (only needed for the tests; the program itself compiles with plain `javac`)

## Run with plain javac (no Maven)

```
# Linux / macOS
mkdir -p out
javac -d out $(find src/main -name "*.java")
java -cp out com.smartparking.main.Main

# Windows (PowerShell)
mkdir out
javac -d out (Get-ChildItem -Recurse src/main -Filter *.java).FullName
java -cp out com.smartparking.main.Main
```

Run from the project root so the `data/` folder is created next to `src/`.

## Run with Maven

```
mvn compile exec:java      # run the simulation
mvn test                   # run the JUnit 5 tests (28 tests)
```

## Package layout

| Package                      | Contents                                                                                                           |
| ---------------------------- | ------------------------------------------------------------------------------------------------------------------ |
| `com.smartparking.model`     | Vehicle, Car, Bike, ElectricVehicle, HeavyVehicle, ParkingSlot, User, Reservation, ParkingTransaction, VehicleType |
| `com.smartparking.exception` | ParkingException and its five subclasses                                                                           |
| `com.smartparking.service`   | AllocationPolicy, NearestSlotPolicy, BillingPolicy, BillingService, ParkingManager                                 |
| `com.smartparking.util`      | FileLogger, ConsolePrinter                                                                                         |
| `com.smartparking.main`      | Main (multithreaded simulation)                                                                                    |

## Billing rules

Part hours round up, minimum one hour. Car Rs.20/h, Bike Rs.10/h, Electric Rs.15/h,
Heavy Rs.50/h plus Rs.30 handling fee (+Rs.10 per axle beyond two).

## Vehicle number format

Two letters, 1-2 digits, 1-3 letters, four digits (for example `TN01AB1001`).
