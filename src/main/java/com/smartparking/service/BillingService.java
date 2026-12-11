package com.smartparking.service;

import com.smartparking.model.ParkingTransaction;
import com.smartparking.model.Vehicle;
import com.smartparking.model.VehicleType;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;

/** Applies vehicle-specific billing rules. Minimum charge is one hour; part hours round up. */
public class BillingService {

    private final BillingPolicy defaultPolicy = (v, hours) -> v.getFlatFee() + v.getHourlyRate() * hours;
    private final Map<VehicleType, BillingPolicy> overrides = new EnumMap<>(VehicleType.class);

    public void setPolicy(VehicleType type, BillingPolicy policy) {
        overrides.put(type, policy);
    }

    public static long billableHours(long minutes) {
        if (minutes < 0) {
            throw new IllegalArgumentException("Parking duration cannot be negative: " + minutes);
        }
        return Math.max(1, (minutes + 59) / 60);
    }

    public double charge(Vehicle vehicle, long minutes) {
        long hours = billableHours(minutes);
        return overrides.getOrDefault(vehicle.getType(), defaultPolicy).calculate(vehicle, hours);
    }

    public double charge(Vehicle vehicle, LocalDateTime entry, LocalDateTime exit) {
        return charge(vehicle, Duration.between(entry, exit).toMinutes());
    }

    /** Var-args total of completed transactions (Unit V). */
    public double totalRevenue(ParkingTransaction... transactions) {
        double total = 0;
        for (ParkingTransaction t : transactions) {
            total += t.getCharge();
        }
        return total;
    }

    public double totalRevenue(Collection<ParkingTransaction> transactions) {
        return transactions.stream().mapToDouble(ParkingTransaction::getCharge).sum();
    }
}
