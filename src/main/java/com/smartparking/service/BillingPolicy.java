package com.smartparking.service;

import com.smartparking.model.Vehicle;

/** Functional interface: how a vehicle is charged for a number of billable hours. */
@FunctionalInterface
public interface BillingPolicy {

    double calculate(Vehicle vehicle, long billableHours);
}
