package com.smartparking.exception;

public class DuplicateReservationException extends ParkingException {

    private static final long serialVersionUID = 1L;

    public DuplicateReservationException(String message) {
        super(message);
    }
}
