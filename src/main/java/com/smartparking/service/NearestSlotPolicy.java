package com.smartparking.service;

import com.smartparking.model.ParkingSlot;
import com.smartparking.model.Vehicle;

import java.util.Collection;
import java.util.Comparator;
import java.util.Optional;
import java.util.PriorityQueue;

/**
 * Picks the most suitable free slot: first the vehicle's most preferred slot type,
 * then the lowest level, then the lowest slot id. Uses a PriorityQueue (Unit IV).
 */
public class NearestSlotPolicy implements AllocationPolicy {

    @Override
    public Optional<ParkingSlot> selectSlot(Vehicle vehicle, Collection<ParkingSlot> slots) {
        Comparator<ParkingSlot> order = Comparator
                .comparingInt((ParkingSlot s) -> vehicle.getCompatibleSlotTypes().indexOf(s.getSupportedType()))
                .thenComparingInt(ParkingSlot::getLevel)
                .thenComparing(ParkingSlot::getSlotId);

        PriorityQueue<ParkingSlot> candidates = new PriorityQueue<>(order);
        slots.stream()
                .filter(ParkingSlot::isAvailable)
                .filter(vehicle::canPark)
                .forEach(candidates::add);
        return Optional.ofNullable(candidates.poll());
    }
}
