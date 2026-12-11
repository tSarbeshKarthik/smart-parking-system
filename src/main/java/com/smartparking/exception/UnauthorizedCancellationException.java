package com.smartparking.exception;

public class UnauthorizedCancellationException extends ParkingException {

    private static final long serialVersionUID = 1L;

    public UnauthorizedCancellationException(String message) {
        super(message);
    }
}
