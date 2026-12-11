package com.smartparking.exception;

public class InvalidExitException extends ParkingException {

    private static final long serialVersionUID = 1L;

    public InvalidExitException(String message) {
        super(message);
    }
}
