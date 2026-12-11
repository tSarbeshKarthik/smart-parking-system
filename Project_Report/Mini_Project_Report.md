# Smart Parking & Vehicle Allocation Management System
### Java Mini Project Report

| | |
|---|---|
| **Student 1** | Sanjiv J, Register No. 3122255001166, CSE-C |
| **Student 2** | Sarbesh Karthik T, Register No. 3122255001169, CSE-C |
| **Language / Tools** | Java 17+, JUnit 5, Maven (optional) |

---

## 1. Abstract

The Smart Parking & Vehicle Allocation Management System automates a multi-level parking facility. When a
vehicle arrives, its details are validated and a suitable slot is chosen according to its type (car, bike,
electric vehicle or heavy vehicle). If no suitable slot is free, the vehicle joins a waiting queue and is
promoted automatically when a slot is released. On exit the system calculates the charge from the vehicle
type and the parking duration, issues a receipt, and stores the transaction in a file. The system also
supports reservations and cancellations, and reports problems through custom exceptions.

Many vehicles can arrive or leave at the same moment, so all slot allocation and release happens inside
synchronized sections. This guarantees that two vehicles are never given the same slot. The project is
tested with JUnit 5, including a test that starts 100 threads at once against 20 slots.

## 2. Syllabus Coverage Matrix

| Unit | Topic | Where it is used |
|---|---|---|
| **I** | Classes, objects | `Vehicle`, `ParkingSlot`, `User`, `Reservation`, `ParkingTransaction` |
| I | Constructors and overloading | `Car(number)` / `Car(number, owner)`; `ElectricVehicle` with 1, 2 or 3 arguments; `canPark(VehicleType)` vs `canPark(ParkingSlot)`; `enterVehicle` / `exitVehicle` with and without a time |
| I | `this`, constructor chaining | `this(number, "Guest")` in `Vehicle`; `this.slotId = slotId` in `ParkingSlot` |
| I | Static members | `Vehicle.totalCreated`, id counters in `User`, `Reservation`, `ParkingTransaction` |
| I | Arrays | `long[] minutes`, `String[] carOwners`, `ParkingTransaction[]` passed to var-args in `Main` |
| I | Access modifiers | private fields with public getters; `protected` constructors in `Vehicle` |
| **II** | Abstract class | `Vehicle` with abstract `getType()`, `getCompatibleSlotTypes()`, `getHourlyRate()` |
| II | Inheritance and overriding | `Car`, `Bike`, `ElectricVehicle`, `HeavyVehicle` override these; `HeavyVehicle` overrides `getFlatFee()` |
| II | Interfaces | `AllocationPolicy` (implemented by `NearestSlotPolicy`), `BillingPolicy` |
| II | Polymorphism | `ParkingManager` and `BillingService` work on `Vehicle` references only |
| **III** | Custom exceptions | `ParkingException` plus `SlotUnavailableException`, `InvalidVehicleDetailsException`, `DuplicateReservationException`, `InvalidExitException`, `UnauthorizedCancellationException` |
| III | Packages | `model`, `exception`, `service`, `util`, `main` |
| III | File handling | `FileLogger` uses `BufferedWriter`/`FileWriter` and `BufferedReader`/`FileReader`; writes `transactions.txt` and `reservations.csv` |
| **IV** | Generics and collections | `HashMap<String, ParkingSlot>`, `HashSet<Vehicle>`, `Queue<Vehicle>` (`LinkedList`), `PriorityQueue<ParkingSlot>`, `ArrayList<Reservation>`, `ArrayList<ParkingTransaction>`, `EnumMap` |
| IV | Iterators | explicit `Iterator` with `remove()` in `promoteWaitingVehicles` |
| **V** | Multithreading | `EntryTask implements Runnable`, `new Thread(...)`, `join()` in `Main` |
| V | Synchronization | `synchronized (lock)` blocks in `ParkingManager`; synchronized methods in `ParkingSlot`, `FileLogger` |
| V | Lambdas, functional interfaces, streams | `BillingPolicy` lambda, `Consumer<String>` event listener, stream filters in `getAvailableSlots`, `Collectors.toList()` collection, revenue-by-type report using `merge`, sorting by charge |
| V | Var-args | `BillingService.totalRevenue(ParkingTransaction...)` |
| V | JUnit 5 | `BillingServiceTest`, `ConcurrencyTest`, `ReservationAndExceptionTest` |

## 3. Class Diagram

```mermaid
classDiagram
    class Vehicle {
        <<abstract>>
        -int sequenceId
        -String number
        -String ownerName
        -static int totalCreated
        +getType() VehicleType*
        +getCompatibleSlotTypes() List*
        +getHourlyRate() double*
        +getFlatFee() double
        +canPark(VehicleType) boolean
        +canPark(ParkingSlot) boolean
    }
    class Car
    class Bike
    class ElectricVehicle { -int batteryPercent }
    class HeavyVehicle { -int axles }
    Vehicle <|-- Car
    Vehicle <|-- Bike
    Vehicle <|-- ElectricVehicle
    Vehicle <|-- HeavyVehicle

    class VehicleType { <<enumeration>> CAR BIKE ELECTRIC HEAVY }
    class ParkingSlot {
        -String slotId
        -int level
        -VehicleType supportedType
        -Vehicle currentVehicle
        -String reservedFor
        +isAvailable() boolean
        +occupy(Vehicle)
        +release()
    }
    class User
    class Reservation { -Status status }
    class ParkingTransaction {
        -LocalDateTime entryTime
        -LocalDateTime exitTime
        -double charge
    }

    class AllocationPolicy { <<interface>> +selectSlot(Vehicle, Collection) Optional }
    class BillingPolicy { <<interface>> +calculate(Vehicle, long) double }
    class NearestSlotPolicy
    AllocationPolicy <|.. NearestSlotPolicy

    class BillingService { +charge(Vehicle, long) double  +totalRevenue(ParkingTransaction...) double }
    class ParkingManager {
        -HashMap slots
        -HashSet activeVehicles
        -Queue waitingQueue
        -ArrayList reservations
        -ArrayList transactions
        +enterVehicle(Vehicle) Optional
        +exitVehicle(String) ParkingTransaction
        +reserveSlot(User, Vehicle, String) Reservation
        +cancelReservation(String, User)
    }
    class FileLogger { +logTransaction() +logReservation() +readTransactions() }

    ParkingManager --> AllocationPolicy
    ParkingManager --> BillingService
    ParkingManager --> FileLogger
    ParkingManager o-- ParkingSlot
    ParkingManager o-- Reservation
    ParkingManager o-- ParkingTransaction
    BillingService --> BillingPolicy
    Reservation --> User
    Reservation --> Vehicle
    Reservation --> ParkingSlot
    ParkingTransaction --> Vehicle
    ParkingTransaction --> ParkingSlot
    ParkingSlot --> VehicleType
```

Exception hierarchy:

```
Exception
 └── ParkingException
      ├── SlotUnavailableException
      ├── InvalidVehicleDetailsException
      ├── DuplicateReservationException
      ├── InvalidExitException
      └── UnauthorizedCancellationException
```

## 4. Design Notes

- **One lock for all slot state.** `ParkingManager` does every allocation, release, promotion and reservation
  inside `synchronized (lock)`. Check-then-assign therefore happens as one step, which is what prevents two
  threads from receiving the same slot.
- **Slot choice.** `NearestSlotPolicy` puts the free, compatible slots in a `PriorityQueue` ordered by the
  vehicle's preferred slot type, then level, then slot id. A bike prefers a bike bay but may use a car bay.
  An electric vehicle needs a charging bay and a heavy vehicle needs a heavy bay.
- **Waiting queue.** Vehicles that cannot be placed join a FIFO `Queue`. After every exit or cancelled
  reservation the queue is scanned in order and any vehicle that now fits is promoted.
- **Billing.** Part hours round up with a one-hour minimum. Each vehicle subclass supplies its own rate
  (and flat fee for heavy vehicles), and `BillingService` can override the policy per type with a lambda.
- **Persistence.** Each completed transaction is appended to `data/transactions.txt` (pipe separated) and each
  reservation event to `data/reservations.csv`.
- **Testable time.** `enterVehicle` and `exitVehicle` have overloads that take a `LocalDateTime`, so the demo
  and the tests can simulate long stays without waiting.

## 5. Console Output Log

Produced by running `java -cp out com.smartparking.main.Main`. Thread order, timestamps and which vehicle
is queued can differ from run to run because entries are truly concurrent; the totals stay the same
(9 parked, 4 queued after Phase 1).

```text

======================================================================
  SMART PARKING & VEHICLE ALLOCATION MANAGEMENT SYSTEM
======================================================================
  Sanjiv J (3122255001166)  |  Sarbesh Karthik T (3122255001169)
  Initial availability: {CAR=5, BIKE=2, ELECTRIC=1, HEAVY=1}

======================================================================
  PHASE 1: 14 vehicles arrive simultaneously (one thread each)
======================================================================
REJECTED  Invalid vehicle number: BAD-NUMBER
  [Entry-TN01AB1002] ENTERED   Car[TN01AB1002, owner=Bala] -> L1-C01(CAR, L1)
  [Entry-TN01AB1003] ENTERED   Car[TN01AB1003, owner=Chitra] -> L1-C02(CAR, L1)
  [Entry-TN01AB1004] ENTERED   Car[TN01AB1004, owner=Deepa] -> L1-C03(CAR, L1)
  [Entry-TN01AB1005] ENTERED   Car[TN01AB1005, owner=Elan] -> L2-C01(CAR, L2)
  [Entry-TN02CD2001] ENTERED   Bike[TN02CD2001, owner=Gokul] -> L1-B01(BIKE, L1)
  [Entry-TN01AB1006] ENTERED   Car[TN01AB1006, owner=Farah] -> L2-C02(CAR, L2)
  [Entry-TN02CD2002] ENTERED   Bike[TN02CD2002, owner=Hema] -> L1-B02(BIKE, L1)
  [Entry-TN02CD2003] QUEUED    Bike[TN02CD2003, owner=Imran] - no suitable slot free (queue size 1)
  [Entry-TN03EV3001] ENTERED   Electric Vehicle[TN03EV3001, owner=Jaya] -> L2-E01(ELECTRIC, L2)
  [Entry-TN03EV3002] QUEUED    Electric Vehicle[TN03EV3002, owner=Karthik] - no suitable slot free (queue size 2)
  [Entry-TN04HV4001] ENTERED   Heavy Vehicle[TN04HV4001, owner=Lorry Co.] -> L2-H01(HEAVY, L2)
  [Entry-TN04HV4002] QUEUED    Heavy Vehicle[TN04HV4002, owner=Mani Transports] - no suitable slot free (queue size 3)
  [Entry-TN01AB1001] QUEUED    Car[TN01AB1001, owner=Arun] - no suitable slot free (queue size 4)

  --- Facility state ---
  Parked vehicles : 9 / 9 slots
    L1-B01   <- TN02CD2001
    L1-B02   <- TN02CD2002
    L1-C01   <- TN01AB1002
    L1-C02   <- TN01AB1003
    L1-C03   <- TN01AB1004
    L2-C01   <- TN01AB1005
    L2-C02   <- TN01AB1006
    L2-E01   <- TN03EV3001
    L2-H01   <- TN04HV4001
  Waiting queue   : 4 [TN02CD2003, TN03EV3002, TN04HV4002, TN01AB1001]
  Free slots      : []

======================================================================
  PHASE 2: five parked vehicles leave simultaneously; queue is promoted
======================================================================
  [Exit-TN01AB1002] EXITED    Car[TN01AB1002, owner=Bala] from L1-C01 after 45 min, charge Rs.20.00
  [Exit-TN01AB1002] PROMOTED  Bike[TN02CD2003, owner=Imran] from waiting queue -> L1-C01(CAR, L1)
  [Exit-TN03EV3001] EXITED    Electric Vehicle[TN03EV3001, owner=Jaya] from L2-E01 after 190 min, charge Rs.60.00
  [Exit-TN03EV3001] PROMOTED  Electric Vehicle[TN03EV3002, owner=Karthik] from waiting queue -> L2-E01(ELECTRIC, L2)
  [Exit-TN01AB1003] EXITED    Car[TN01AB1003, owner=Chitra] from L1-C02 after 600 min, charge Rs.200.00
  [Exit-TN01AB1003] PROMOTED  Car[TN01AB1001, owner=Arun] from waiting queue -> L1-C02(CAR, L1)
  [Exit-TN02CD2001] EXITED    Bike[TN02CD2001, owner=Gokul] from L1-B01 after 25 min, charge Rs.10.00
  [Exit-TN04HV4001] EXITED    Heavy Vehicle[TN04HV4001, owner=Lorry Co.] from L2-H01 after 130 min, charge Rs.190.00
  [Exit-TN04HV4001] PROMOTED  Heavy Vehicle[TN04HV4002, owner=Mani Transports] from waiting queue -> L2-H01(HEAVY, L2)
  +--------------------------------------------+
  | PARKING RECEIPT  T0001                     |
  +--------------------------------------------+
  | Vehicle : TN01AB1002 (Car)                 |
  | Owner   : Bala                             |
  | Slot    : L1-C01                           |
  | Entry   : 04:18                            |
  | Exit    : 05:03                            |
  | Minutes : 45                               |
  | Charge  : Rs.20.00                         |
  +--------------------------------------------+
  +--------------------------------------------+
  | PARKING RECEIPT  T0002                     |
  +--------------------------------------------+
  | Vehicle : TN01AB1003 (Car)                 |
  | Owner   : Chitra                           |
  | Slot    : L1-C02                           |
  | Entry   : 04:18                            |
  | Exit    : 14:18                            |
  | Minutes : 600                              |
  | Charge  : Rs.200.00                        |
  +--------------------------------------------+
  +--------------------------------------------+
  | PARKING RECEIPT  T0005                     |
  +--------------------------------------------+
  | Vehicle : TN02CD2001 (Bike)                |
  | Owner   : Gokul                            |
  | Slot    : L1-B01                           |
  | Entry   : 04:18                            |
  | Exit    : 04:43                            |
  | Minutes : 25                               |
  | Charge  : Rs.10.00                         |
  +--------------------------------------------+
  +--------------------------------------------+
  | PARKING RECEIPT  T0008                     |
  +--------------------------------------------+
  | Vehicle : TN03EV3001 (Electric Vehicle)    |
  | Owner   : Jaya                             |
  | Slot    : L2-E01                           |
  | Entry   : 04:18                            |
  | Exit    : 07:28                            |
  | Minutes : 190                              |
  | Charge  : Rs.60.00                         |
  +--------------------------------------------+
  +--------------------------------------------+
  | PARKING RECEIPT  T0009                     |
  +--------------------------------------------+
  | Vehicle : TN04HV4001 (Heavy Vehicle)       |
  | Owner   : Lorry Co.                        |
  | Slot    : L2-H01                           |
  | Entry   : 04:18                            |
  | Exit    : 06:28                            |
  | Minutes : 130                              |
  | Charge  : Rs.190.00                        |
  +--------------------------------------------+

  --- Facility state ---
  Parked vehicles : 8 / 9 slots
    L1-B02   <- TN02CD2002
    L1-C01   <- TN02CD2003
    L1-C02   <- TN01AB1001
    L1-C03   <- TN01AB1004
    L2-C01   <- TN01AB1005
    L2-C02   <- TN01AB1006
    L2-E01   <- TN03EV3002
    L2-H01   <- TN04HV4002
  Waiting queue   : 0 []
  Free slots      : [L1-B01(BIKE, L1)]

======================================================================
  PHASE 3: reservations and custom exception handling
======================================================================
  Reservation failed: Slot L1-C01 is not available
  Unexpected: Slot L1-C01 is not available
  SlotUnavailableException        -> Slot L1-B02 is not available
  InvalidVehicleDetailsException  -> Invalid vehicle number: 12-ABC
  InvalidExitException            -> Vehicle TN99XX0000 is not parked in the facility

======================================================================
  PHASE 4: reports (streams / lambdas) and file persistence
======================================================================
  Completed transactions (highest charge first):
    T0002  TN01AB1003  L1-C02   600 min  Rs.  200.00
    T0009  TN04HV4001  L2-H01   130 min  Rs.  190.00
    T0008  TN03EV3001  L2-E01   190 min  Rs.   60.00
    T0001  TN01AB1002  L1-C01    45 min  Rs.   20.00
    T0005  TN02CD2001  L1-B01    25 min  Rs.   10.00
  Revenue by vehicle type: {CAR=220.0, BIKE=10.0, ELECTRIC=60.0, HEAVY=190.0}
  Total revenue (var-args): Rs.480.00
  Stays longer than 2 hours: [TN01AB1003, TN04HV4001, TN03EV3001]
  Available slots now (stream): [L1-B01(BIKE, L1)]

  data/transactions.txt (5 records):
    T0001|TN01AB1002|CAR|L1-C01|2026-10-03T04:18:57.551860549|2026-10-03T05:03:57.551860549|45|20.00
    T0008|TN03EV3001|ELECTRIC|L2-E01|2026-10-03T04:18:57.552963631|2026-10-03T07:28:57.552963631|190|60.00
    T0002|TN01AB1003|CAR|L1-C02|2026-10-03T04:18:57.555028823|2026-10-03T14:18:57.555028823|600|200.00
    T0005|TN02CD2001|BIKE|L1-B01|2026-10-03T04:18:57.553090127|2026-10-03T04:43:57.553090127|25|10.00
    T0009|TN04HV4001|HEAVY|L2-H01|2026-10-03T04:18:57.552922614|2026-10-03T06:28:57.552922614|130|190.00
  data/reservations.csv (0 records):

  Simulation complete.
```

## 6. JUnit 5 Execution Results

28 tests in three classes. The tests were run in the development sandbox with a minimal stand-in for the
JUnit annotations (the sandbox has no internet access to download JUnit), and all 28 passed; the
`ConcurrencyTest` class passed on five repeated runs. The block below shows the expected output of
`mvn test` in the Maven Surefire format. Run it yourself and take a screenshot of the real result for submission.

```text
[INFO] -------------------------------------------------------
[INFO]  T E S T S
[INFO] -------------------------------------------------------
[INFO] Running com.smartparking.BillingServiceTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running com.smartparking.ConcurrencyTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running com.smartparking.ReservationAndExceptionTest
[INFO] Tests run: 17, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] Results:
[INFO] Tests run: 28, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

Test coverage by class:

| Test class | Tests | What it verifies |
|---|---|---|
| `BillingServiceTest` | 8 | Rates per vehicle type, rounding up, one-hour minimum, heavy-vehicle fees, negative duration, var-args total, custom policy lambda |
| `ConcurrencyTest` | 3 | 100 threads entering 20 slots give 20 distinct slots and 80 queued; 10 simultaneous exits promote 10 queued vehicles with no duplicates; mixed entries and exits keep the totals consistent |
| `ReservationAndExceptionTest` | 17 | All five custom exceptions, reservation rules, queue promotion, bike fallback, billing on exit, file persistence, stream filtering |

## 7. Instructions to Package into a ZIP File

1. Run the program once so that `data/transactions.txt` and `data/reservations.csv` exist.
2. Run `mvn test` and save screenshots of the console run and the test result into `Project_Report/Output_Screenshots/`.
3. Convert this report to PDF and save it as `Project_Report/Mini_Project_Report.pdf`
   (for example `pandoc Mini_Project_Report.md -o Mini_Project_Report.pdf`, or print it from a Markdown viewer).
4. Delete the `out/` and `target/` folders so the zip stays small.
5. Zip the project folder:
   - Linux / macOS: `zip -r Smart_Parking_Management_System.zip Smart_Parking_Management_System`
   - Windows: right-click the folder, choose **Send to > Compressed (zipped) folder**.
