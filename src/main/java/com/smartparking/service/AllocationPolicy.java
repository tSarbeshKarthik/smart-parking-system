package com.smartparking.service;

import com.smartparking.model.ParkingSlot;
import com.smartparking.model.Vehicle;

import java.util.Collection;
import java.util.Optional;

/** Strategy for choosing a slot for an arriving vehicle (Unit II interface). */
public interface AllocationPolicy {

    Optional<ParkingSlot> selectSlot(Vehicle vehicle, Collection<ParkingSlot> slots);

    default String name() {
        return getClass().getSimpleName();
    }
}
