package com.smartparking.exception;

/** Root of the custom checked-exception hierarchy (Unit III). */
public class ParkingException extends Exception {

    private static final long serialVersionUID = 1L;

    public ParkingException(String message) {
        super(message);
    }
}
