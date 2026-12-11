package com.smartparking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.smartparking.model.Bike;
import com.smartparking.model.Car;
import com.smartparking.model.ElectricVehicle;
import com.smartparking.model.HeavyVehicle;
import com.smartparking.model.Vehicle;
import com.smartparking.service.BillingService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BillingServiceTest {

    private BillingService billing;

    @BeforeEach
    void setUp() {
        billing = new BillingService();
    }

    @Test
    void carIsChargedTwentyRupeesPerStartedHour() {
        assertEquals(20.0, billing.charge(new Car("TN01AB1001"), 45), 0.001);
        assertEquals(20.0, billing.charge(new Car("TN01AB1001"), 60), 0.001);
        assertEquals(40.0, billing.charge(new Car("TN01AB1001"), 61), 0.001);
        assertEquals(80.0, billing.charge(new Car("TN01AB1001"), 190), 0.001);
    }

    @Test
    void bikeIsChargedTenRupeesPerStartedHour() {
        assertEquals(10.0, billing.charge(new Bike("TN02CD2001"), 25), 0.001);
        assertEquals(30.0, billing.charge(new Bike("TN02CD2001"), 150), 0.001);
    }

    @Test
    void electricVehicleIsChargedFifteenRupeesPerStartedHour() {
        assertEquals(60.0, billing.charge(new ElectricVehicle("TN03EV3001"), 190), 0.001);
    }

    @Test
    void heavyVehicleHasFlatFeePlusHourlyRateAndExtraAxleFee() {
        // 2 axles: 30 + 3 * 50
        assertEquals(180.0, billing.charge(new HeavyVehicle("TN04HV4001"), 130), 0.001);
        // 4 axles: 30 + 20 + 3 * 50
        assertEquals(200.0, billing.charge(new HeavyVehicle("TN04HV4002", "Owner", 4), 130), 0.001);
    }

    @Test
    void zeroMinutesStillBillsMinimumOneHour() {
        assertEquals(1, BillingService.billableHours(0));
        assertEquals(20.0, billing.charge(new Car("TN01AB1001"), 0), 0.001);
    }

    @Test
    void negativeDurationIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> billing.charge(new Car("TN01AB1001"), -5));
    }

    @Test
    void varArgsRevenueAddsAllCharges() {
        com.smartparking.model.ParkingSlot slot = new com.smartparking.model.ParkingSlot("S1", 1, com.smartparking.model.VehicleType.CAR);
        Vehicle v = new Car("TN01AB1001");
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        com.smartparking.model.ParkingTransaction a = new com.smartparking.model.ParkingTransaction(v, slot, now);
        com.smartparking.model.ParkingTransaction b = new com.smartparking.model.ParkingTransaction(v, slot, now);
        a.complete(now.plusHours(1), 20.0);
        b.complete(now.plusHours(2), 40.0);
        assertEquals(60.0, billing.totalRevenue(a, b), 0.001);
    }

    @Test
    void customPolicyOverridesDefaultForOneVehicleType() {
        billing.setPolicy(com.smartparking.model.VehicleType.CAR, (vehicle, hours) -> 5.0 * hours);
        assertEquals(10.0, billing.charge(new Car("TN01AB1001"), 100), 0.001);
        // other vehicle types keep the default rule: 2 started hours * Rs.10
        assertEquals(20.0, billing.charge(new Bike("TN02CD2001"), 100), 0.001);
    }
}
